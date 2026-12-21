// YSAICDS Vault - Authentication & RBAC Engine (Supabase Auth + public.profiles)
import { VaultDB } from './db.js?v=49';
import { ensureSupabaseClient, callEdgeFunction } from './supabase.js?v=2';
import { resolveEffectivePermissions, evaluatePermission, summarizePermissions } from './permissions.js?v=1';

const LEGACY_SESSION_KEY = 'ysaicds_session';
const LAST_ACTIVE_STORAGE_KEY = 'ysaicds_last_active_at';
const VALID_ROLES = new Set(['super_admin', 'dept_admin', 'faculty', 'staff', 'read_only', 'student']);
const TIMEOUT_MINUTES = 15;

let sessionTimeoutToken = null;
let lastActiveTime = Date.now();

function recordActivityTimestamp(ts = Date.now()) {
  lastActiveTime = ts;
  try {
    if (typeof localStorage !== 'undefined') {
      localStorage.setItem(LAST_ACTIVE_STORAGE_KEY, String(ts));
    }
  } catch (_) {}
}

function getLatestActivityTimestamp() {
  let latest = lastActiveTime;
  try {
    if (typeof localStorage !== 'undefined') {
      const stored = Number(localStorage.getItem(LAST_ACTIVE_STORAGE_KEY) || 0);
      if (Number.isFinite(stored) && stored > latest) {
        latest = stored;
      }
    }
  } catch (_) {}
  return latest;
}

function clearLegacyLocalAuthStorage() {
  try {
    if (typeof sessionStorage !== 'undefined') {
      sessionStorage.removeItem(LEGACY_SESSION_KEY);
    }
    if (typeof localStorage !== 'undefined') {
      localStorage.removeItem(LEGACY_SESSION_KEY);
    }
  } catch (_) {}
}

export class Auth {
  static _currentSession = null;
  static _authListenerBound = false;
  static _pendingPasswordSetup = false;
  static _realtimeChannel = null;
  static _visibilityListenerBound = false;

  static _buildSession(authUser, profile) {
    const email = profile.email || authUser.email || '';
    const loginUsername = profile.username && String(profile.username).trim()
      ? String(profile.username).trim()
      : email;
    const displayName = profile.full_name && String(profile.full_name).trim()
      ? String(profile.full_name).trim()
      : (loginUsername || email || 'User');
    const effectivePermissions = resolveEffectivePermissions(profile);

    return {
      id: authUser.id,
      email,
      username: loginUsername,
      employeeId: profile.employee_id || '',
      linkedFacultyId: profile.linked_faculty_id || '',
      linkedStaffId: profile.linked_staff_id || '',
      linkedStudentRegNo: profile.linked_student_reg_no || '',
      department: profile.department || '',
      designation: profile.designation || '',
      mobile: profile.mobile || '',
      name: displayName,
      role: profile.role,
      status: profile.status,
      permissionPreset: profile.permission_preset || profile.role || 'custom',
      permissions: effectivePermissions,
      hasCustomPermissions: Boolean(profile.has_custom_permissions),
      permissionsUpdatedAt: profile.permissions_updated_at || null,
      permissionsUpdatedByName: profile.permissions_updated_by_name || '',
      permissionSummary: summarizePermissions(effectivePermissions, profile.role),
      loginTime: Date.now()
    };
  }

  static _teardownProfileRealtime(supabase) {
    if (this._realtimeChannel && supabase?.removeChannel) {
      try {
        supabase.removeChannel(this._realtimeChannel);
      } catch (_) {}
    }
    this._realtimeChannel = null;
  }

  static _subscribeProfileRealtime(supabase, userId) {
    if (!supabase?.channel || !userId) return;
    this._teardownProfileRealtime(supabase);
    try {
      this._realtimeChannel = supabase
        .channel(`profile-sync-${userId}`)
        .on(
          'postgres_changes',
          { event: 'UPDATE', schema: 'public', table: 'profiles', filter: `id=eq.${userId}` },
          async () => {
            await this.refreshActiveProfile(true);
          }
        )
        .subscribe();
    } catch (rtErr) {
      console.warn('Profile realtime sync unavailable:', rtErr?.message || rtErr);
    }

    if (!this._visibilityListenerBound && typeof document !== 'undefined') {
      this._visibilityListenerBound = true;
      document.addEventListener('visibilitychange', () => {
        if (document.visibilityState === 'visible' && this.isLoggedIn()) {
          this.refreshActiveProfile(true).catch(() => {});
        }
      });
    }
  }

  static async refreshActiveProfile(forceRender = false) {
    if (!this._currentSession?.id) return null;
    try {
      const supabase = await ensureSupabaseClient();
      const { data: profile, error } = await supabase
        .from('profiles')
        .select('id, email, full_name, role, status, username, employee_id, linked_faculty_id, linked_staff_id, linked_student_reg_no, department, designation, mobile, permission_preset, permissions, has_custom_permissions, permissions_updated_at, permissions_updated_by_name')
        .eq('id', this._currentSession.id)
        .maybeSingle();

      if (error || !profile) return this._currentSession;
      if (String(profile.status || '').trim().toLowerCase() !== 'active') {
        await this.logout('account_deactivated');
        return null;
      }

      const prevUpdatedAt = this._currentSession.permissionsUpdatedAt || '';
      const prevRole = this._currentSession.role;
      const nextSession = this._buildSession({ id: this._currentSession.id, email: profile.email }, profile);
      const changed = prevUpdatedAt !== (nextSession.permissionsUpdatedAt || '') ||
        prevRole !== nextSession.role ||
        JSON.stringify(this._currentSession.permissions) !== JSON.stringify(nextSession.permissions);

      this._currentSession = nextSession;
      if (changed && forceRender && typeof window !== 'undefined' && window.app && typeof window.app.render === 'function') {
        if (typeof window.app.showToast === 'function') {
          window.app.showToast('Your access permissions were updated by an administrator.', 'info');
        }
        window.app.render();
      }
      return this._currentSession;
    } catch (err) {
      console.warn('refreshActiveProfile skipped:', err?.message || err);
      return this._currentSession;
    }
  }

  static hasPendingPasswordSetup() {
    return this._pendingPasswordSetup;
  }

  static clearPendingPasswordSetup() {
    this._pendingPasswordSetup = false;
  }

  static _detectPasswordSetupFromUrl() {
    if (typeof window === 'undefined') return false;
    try {
      const hash = String(window.location.hash || '').toLowerCase();
      const search = String(window.location.search || '').toLowerCase();
      return (
        hash.includes('type=recovery') ||
        hash.includes('type=invite') ||
        search.includes('type=recovery') ||
        search.includes('type=invite')
      );
    } catch (_) {
      return false;
    }
  }

  static _bindAuthStateListener(supabase) {
    if (this._authListenerBound || !supabase?.auth?.onAuthStateChange) return;
    this._authListenerBound = true;

    supabase.auth.onAuthStateChange((event) => {
      if (event === 'PASSWORD_RECOVERY') {
        this._pendingPasswordSetup = true;
      }
      if (event === 'SIGNED_OUT') {
        const wasLoggedIn = this._currentSession !== null;
        this._currentSession = null;
        this._pendingPasswordSetup = false;
        clearLegacyLocalAuthStorage();
        this.clearActivityTimer();
        if (wasLoggedIn && typeof window !== 'undefined' && window.app && typeof window.app.render === 'function') {
          window.app.render();
        }
      }
    });
  }

  static async _fetchAndValidateProfile(supabase, authUser) {
    const { data: profile, error: profileError } = await supabase
      .from('profiles')
      .select('id, email, full_name, role, status, username, employee_id, linked_faculty_id, linked_staff_id, linked_student_reg_no, department, designation, mobile, permission_preset, permissions, has_custom_permissions, permissions_updated_at, permissions_updated_by_name')
      .eq('id', authUser.id)
      .maybeSingle();

    if (profileError) {
      try { await supabase.auth.signOut({ scope: 'local' }); } catch (_) {}
      throw new Error(`Unable to verify user profile: ${profileError.message}`);
    }

    if (!profile) {
      try { await supabase.auth.signOut({ scope: 'local' }); } catch (_) {}
      throw new Error('User profile not found in system. Please contact the administrator.');
    }

    if (String(profile.status || '').trim().toLowerCase() !== 'active') {
      try { await supabase.auth.signOut({ scope: 'local' }); } catch (_) {}
      throw new Error('This account is inactive. Please contact the administrator.');
    }

    if (!profile.role || !VALID_ROLES.has(profile.role)) {
      try { await supabase.auth.signOut({ scope: 'local' }); } catch (_) {}
      throw new Error('Account role is missing or invalid. Please contact the administrator.');
    }

    return profile;
  }

  // Restore active authenticated Supabase session on startup
  static async restoreSession() {
    clearLegacyLocalAuthStorage();

    let supabase;
    try {
      supabase = await ensureSupabaseClient();
    } catch (err) {
      this._currentSession = null;
      return null;
    }

    this._bindAuthStateListener(supabase);

    try {
      if (this._detectPasswordSetupFromUrl()) {
        this._pendingPasswordSetup = true;
      }

      const { data: { session: initialSession }, error: sessErr } = await supabase.auth.getSession();
      if (sessErr || !initialSession) {
        this._currentSession = null;
        return null;
      }

      let activeSession = initialSession;
      const expiresAtMs = activeSession.expires_at ? Number(activeSession.expires_at) * 1000 : 0;
      if (!expiresAtMs || (expiresAtMs - Date.now() < 60_000)) {
        try {
          const { data: refreshed, error: refreshErr } = await supabase.auth.refreshSession();
          if (!refreshErr && refreshed?.session) {
            activeSession = refreshed.session;
          }
        } catch (_) {}
      }

      let { data: { user }, error: userErr } = await supabase.auth.getUser();
      if ((userErr || !user) && activeSession?.refresh_token) {
        try {
          const { data: refreshed, error: refreshErr } = await supabase.auth.refreshSession();
          if (!refreshErr && refreshed?.session) {
            const retryUserRes = await supabase.auth.getUser();
            user = retryUserRes?.data?.user || refreshed?.user || null;
            userErr = retryUserRes?.error || null;
          }
        } catch (_) {}
      }

      if (userErr || !user) {
        const msg = String(userErr?.message || '').toLowerCase();
        const isTransientNetworkError = msg.includes('failed to fetch') || msg.includes('network') || msg.includes('timeout');
        this._currentSession = null;
        if (!isTransientNetworkError) {
          try { await supabase.auth.signOut({ scope: 'local' }); } catch (_) {}
        }
        return null;
      }

      const profile = await this._fetchAndValidateProfile(supabase, user);
      this._currentSession = this._buildSession(user, profile);
      this._subscribeProfileRealtime(supabase, user.id);
      this.resetActivityTimer();

      if (this._pendingPasswordSetup && typeof window !== 'undefined' && window.history?.replaceState) {
        window.history.replaceState({}, document.title, window.location.pathname);
      }

      return this._currentSession;
    } catch (err) {
      console.warn('Supabase session restore skipped:', err?.message || err);
      this._currentSession = null;
      return null;
    }
  }

  // Login user via Username / Employee ID / Registration Number / Email through Supabase Edge Function
  static async login(identifier, password) {
    clearLegacyLocalAuthStorage();

    const cleanIdentifier = String(identifier || '').trim();
    if (!cleanIdentifier || !password) {
      throw new Error('Please enter both Username / ID and password.');
    }

    const supabase = await ensureSupabaseClient();
    this._bindAuthStateListener(supabase);

    const authResult = await callEdgeFunction('auth-username-login', {
      action: 'login',
      identifier: cleanIdentifier,
      password
    });

    if (!authResult?.session?.access_token || !authResult?.session?.refresh_token) {
      throw new Error('Authentication failed. Invalid server session response.');
    }

    const { data: sessionData, error: setSessionErr } = await supabase.auth.setSession({
      access_token: authResult.session.access_token,
      refresh_token: authResult.session.refresh_token
    });

    const authUser = sessionData?.user || authResult.user;
    if (setSessionErr || !authUser) {
      throw new Error(setSessionErr?.message || 'Unable to establish authenticated session.');
    }

    const profile = await this._fetchAndValidateProfile(supabase, authUser);
    const session = this._buildSession(authUser, profile);

    this._currentSession = session;
    this._subscribeProfileRealtime(supabase, authUser.id);
    this.resetActivityTimer();

    try {
      await VaultDB.addLog(
        session.username,
        session.name,
        'USER_LOGIN',
        `User logged in (${session.username}) with role: ${session.role}`
      );
    } catch (logErr) {
      console.warn('Unable to write login audit log:', logErr);
    }

    return session;
  }

  // Request password reset / setup instructions via official email using username, ID, or email
  static async requestPasswordReset(identifier) {
    const cleanIdentifier = String(identifier || '').trim();
    if (!cleanIdentifier) {
      throw new Error('Please enter your Username, Employee ID, Registration Number, or Email.');
    }

    const redirectTo = typeof window !== 'undefined' && window.location
      ? `${window.location.origin}${window.location.pathname}`
      : undefined;

    return await callEdgeFunction('auth-username-login', {
      action: 'request_password_reset',
      identifier: cleanIdentifier,
      redirectTo
    });
  }

  // Update password for currently signed-in / recovery-link user
  static async updateMyPassword(newPassword) {
    const pwd = String(newPassword || '');
    if (pwd.length < 6) {
      throw new Error('Password must be at least 6 characters.');
    }

    const supabase = await ensureSupabaseClient();
    const { data, error } = await supabase.auth.updateUser({ password: pwd });
    if (error) {
      throw new Error(error.message || 'Unable to update password.');
    }

    this._pendingPasswordSetup = false;

    const session = this.getCurrentSession();
    if (session) {
      try {
        await VaultDB.addLog(
          session.username,
          session.name,
          'PASSWORD_CHANGED',
          'User updated their account password.'
        );
      } catch (_) {}
    }

    return data;
  }

  // Logout current browser session locally (never revoke other browsers/devices via global signOut)
  static async logout(reason = 'user_request') {
    const session = this.getCurrentSession();

    if (session) {
      try {
        const logDetails = reason === 'timeout' ? 'Session timed out due to inactivity.' : 'User logged out manually.';
        await VaultDB.addLog(session.username, session.name, 'USER_LOGOUT', logDetails);
      } catch (logErr) {
        console.warn('Unable to write logout audit log:', logErr);
      }
    }

    this._currentSession = null;
    clearLegacyLocalAuthStorage();
    this.clearActivityTimer();

    try {
      const supabase = await ensureSupabaseClient();
      this._teardownProfileRealtime(supabase);
      await supabase.auth.signOut({ scope: 'local' });
    } catch (err) {
      console.warn('Supabase signOut warning:', err);
    }

    if (typeof window !== 'undefined' && window.location && typeof window.location.reload === 'function') {
      window.location.reload();
    }
  }

  // Get current active verified session
  static getCurrentSession() {
    return this._currentSession;
  }

  // Check if session is logged in
  static isLoggedIn() {
    return this._currentSession !== null;
  }

  // Activity timer resetting
  static resetActivityTimer() {
    recordActivityTimestamp(Date.now());
    this.clearActivityTimer();

    // Check every 30 seconds for session timeout across same-origin tabs
    sessionTimeoutToken = setInterval(() => {
      const now = Date.now();
      const diffMs = now - getLatestActivityTimestamp();
      const diffMin = diffMs / (1000 * 60);

      if (diffMin >= TIMEOUT_MINUTES) {
        this.logout('timeout');
      }
    }, 30000);
  }

  static clearActivityTimer() {
    if (sessionTimeoutToken) {
      clearInterval(sessionTimeoutToken);
      sessionTimeoutToken = null;
    }
  }

  // Initialize event listeners to track user activity
  static trackUserActivity() {
    const events = ['mousedown', 'keydown', 'scroll', 'touchstart', 'mousemove'];
    events.forEach(event => {
      window.addEventListener(event, () => {
        if (this.isLoggedIn()) {
          recordActivityTimestamp(Date.now());
        }
      }, { passive: true });
    });
  }

  // Granular & Role Permissions Check Helper
  static hasPermission(action) {
    const session = this.getCurrentSession();
    return evaluatePermission(session, action);
  }
}
