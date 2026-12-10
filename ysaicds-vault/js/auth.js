// YSAICDS Vault - Authentication & RBAC Engine (Supabase Auth + public.profiles)
import { VaultDB } from './db.js?v=46';
import { ensureSupabaseClient } from './supabase.js?v=1';

const LEGACY_SESSION_KEY = 'ysaicds_session';
const VALID_ROLES = new Set(['super_admin', 'dept_admin', 'faculty', 'staff', 'read_only']);
const TIMEOUT_MINUTES = 15;

let sessionTimeoutToken = null;
let lastActiveTime = Date.now();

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

  static _buildSession(authUser, profile) {
    const email = profile.email || authUser.email || '';
    const displayName = profile.full_name && String(profile.full_name).trim()
      ? String(profile.full_name).trim()
      : (email || 'User');

    return {
      id: authUser.id,
      email,
      username: email,
      name: displayName,
      role: profile.role,
      status: profile.status,
      loginTime: Date.now()
    };
  }

  static _bindAuthStateListener(supabase) {
    if (this._authListenerBound || !supabase?.auth?.onAuthStateChange) return;
    this._authListenerBound = true;

    supabase.auth.onAuthStateChange((event) => {
      if (event === 'SIGNED_OUT') {
        const wasLoggedIn = this._currentSession !== null;
        this._currentSession = null;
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
      .select('id, email, full_name, role, status')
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
      const { data: { session: sbSession }, error: sessErr } = await supabase.auth.getSession();
      if (sessErr || !sbSession) {
        this._currentSession = null;
        return null;
      }

      const { data: { user }, error: userErr } = await supabase.auth.getUser();
      if (userErr || !user) {
        this._currentSession = null;
        try { await supabase.auth.signOut({ scope: 'local' }); } catch (_) {}
        return null;
      }

      const profile = await this._fetchAndValidateProfile(supabase, user);
      this._currentSession = this._buildSession(user, profile);
      return this._currentSession;
    } catch (err) {
      console.warn('Supabase session restore skipped:', err?.message || err);
      this._currentSession = null;
      return null;
    }
  }

  // Login user via Supabase Auth & verify public.profiles
  static async login(email, password) {
    clearLegacyLocalAuthStorage();

    const cleanEmail = String(email || '').trim();
    if (!cleanEmail || !password) {
      throw new Error('Please enter both email address and password.');
    }

    const supabase = await ensureSupabaseClient();
    this._bindAuthStateListener(supabase);

    const { data, error } = await supabase.auth.signInWithPassword({
      email: cleanEmail,
      password
    });

    if (error || !data?.user) {
      const msg = String(error?.message || '').toLowerCase();
      if (msg.includes('invalid login credentials') || msg.includes('invalid credentials')) {
        throw new Error('Invalid email or password.');
      }
      if (msg.includes('email not confirmed')) {
        throw new Error('Email address is not confirmed. Please confirm your account before signing in.');
      }
      throw new Error(error?.message || 'Authentication failed. Please try again.');
    }

    const profile = await this._fetchAndValidateProfile(supabase, data.user);
    const session = this._buildSession(data.user, profile);

    this._currentSession = session;
    this.resetActivityTimer();

    try {
      await VaultDB.addLog(
        session.username,
        session.name,
        'USER_LOGIN',
        `User successfully logged in via Supabase Auth with role: ${session.role}`
      );
    } catch (logErr) {
      console.warn('Unable to write login audit log:', logErr);
    }

    return session;
  }

  // Logout current user
  static async logout(reason = 'user_request') {
    const session = this.getCurrentSession();
    this._currentSession = null;
    clearLegacyLocalAuthStorage();
    this.clearActivityTimer();

    try {
      const supabase = await ensureSupabaseClient();
      await supabase.auth.signOut();
    } catch (err) {
      console.warn('Supabase signOut warning:', err);
    }

    if (session) {
      try {
        const logDetails = reason === 'timeout' ? 'Session timed out due to inactivity.' : 'User logged out manually.';
        await VaultDB.addLog(session.username, session.name, 'USER_LOGOUT', logDetails);
      } catch (logErr) {
        console.warn('Unable to write logout audit log:', logErr);
      }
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
    lastActiveTime = Date.now();
    this.clearActivityTimer();

    // Check every 30 seconds for session timeout
    sessionTimeoutToken = setInterval(() => {
      const now = Date.now();
      const diffMs = now - lastActiveTime;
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
          lastActiveTime = Date.now();
        }
      }, { passive: true });
    });
  }

  // Role Permissions Check Helper
  static hasPermission(action) {
    const session = this.getCurrentSession();
    if (!session) return false;

    const role = session.role;

    // Super Admin has permissions for EVERYTHING
    if (role === 'super_admin') return true;

    // RBAC rules mapping
    switch (action) {
      case 'view_dashboard':
      case 'view_students':
      case 'view_faculty':
      case 'view_staff':
      case 'view_notices':
      case 'view_documents':
      case 'download_documents':
        return true; // All roles can read

      case 'manage_system_users':
      case 'view_system_logs':
      case 'manage_backups':
        return role === 'super_admin'; // Super admin only

      case 'edit_students':
      case 'edit_faculty':
      case 'edit_staff':
        return role === 'dept_admin'; // Department admin only

      case 'issue_noc':
        return role === 'dept_admin';

      case 'upload_documents':
        return ['dept_admin', 'faculty', 'staff'].includes(role);

      case 'update_personal_profile':
        return ['dept_admin', 'faculty'].includes(role);

      default:
        return false;
    }
  }
}
