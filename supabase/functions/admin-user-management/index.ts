import { createClient } from 'npm:@supabase/supabase-js@2';

const corsHeaders = {
  'Access-Control-Allow-Origin': '*',
  'Access-Control-Allow-Headers': 'authorization, x-client-info, apikey, content-type',
  'Access-Control-Allow-Methods': 'POST, OPTIONS',
};

const VALID_ROLES = new Set([
  'super_admin',
  'dept_admin',
  'faculty',
  'staff',
  'read_only',
  'student',
]);

const PROTECTED_SUPER_ADMIN_EMAIL = 'saurabhsharma7707@gmail.com';

const PERMISSION_KEYS = [
  // A. Dashboard Access
  'dashboard.view', 'dashboard.stats', 'dashboard.reports', 'dashboard.quick_nav',
  // B. Student Management
  'students.view', 'students.profile', 'students.add', 'students.edit', 'students.delete',
  'students.import', 'students.export', 'students.docs.view', 'students.docs.upload', 'students.docs.download', 'students.docs.delete',
  // C. PhD Scholars Module
  'phd.view', 'phd.profile', 'phd.add', 'phd.edit', 'phd.delete',
  'phd.supervisor.view', 'phd.vault.view', 'phd.docs.upload', 'phd.docs.download', 'phd.docs.delete',
  'phd.marks.view', 'phd.progress.view', 'phd.export',
  // D. Faculty Management
  'faculty.view', 'faculty.profile', 'faculty.assigned_students.view', 'faculty.add', 'faculty.edit', 'faculty.delete',
  'faculty.import', 'faculty.export', 'faculty.docs.upload', 'faculty.docs.download',
  // E. Staff Management
  'staff.view', 'staff.profile', 'staff.add', 'staff.edit', 'staff.delete', 'staff.import', 'staff.export',
  // F. Document Vault
  'vault.view', 'vault.upload', 'vault.download', 'vault.print', 'vault.delete', 'vault.categories.manage', 'vault.restricted.access',
  // G. Templates
  'templates.view', 'templates.download', 'templates.upload', 'templates.edit', 'templates.delete',
  // H. Reports & Administration
  'admin.reports.view', 'admin.export.pdf', 'admin.export.excel', 'admin.logs.view',
  'admin.settings.view', 'admin.settings.modify', 'admin.users.manage', 'admin.permissions.manage',
] as const;

const WRITE_PERMISSION_KEYS = new Set<string>([
  'students.add', 'students.edit', 'students.delete', 'students.import',
  'students.docs.upload', 'students.docs.delete',
  'phd.add', 'phd.edit', 'phd.delete', 'phd.docs.upload', 'phd.docs.delete',
  'faculty.add', 'faculty.edit', 'faculty.delete', 'faculty.import', 'faculty.docs.upload',
  'staff.add', 'staff.edit', 'staff.delete', 'staff.import',
  'vault.upload', 'vault.delete', 'vault.categories.manage', 'vault.restricted.access',
  'templates.upload', 'templates.edit', 'templates.delete',
  'admin.settings.modify', 'admin.users.manage', 'admin.permissions.manage',
]);

function emptyPermissionsMap(): Record<string, boolean> {
  const out: Record<string, boolean> = {};
  for (const key of PERMISSION_KEYS) {
    out[key] = false;
  }
  return out;
}

function getPresetPermissions(preset: string): Record<string, boolean> {
  const out = emptyPermissionsMap();
  if (preset === 'super_admin') {
    for (const key of PERMISSION_KEYS) out[key] = true;
    return out;
  }
  if (preset === 'dept_admin') {
    for (const key of PERMISSION_KEYS) {
      out[key] = !['vault.restricted.access', 'admin.logs.view', 'admin.permissions.manage'].includes(key);
    }
    return out;
  }
  if (preset === 'read_only') {
    for (const key of PERMISSION_KEYS) {
      out[key] = !WRITE_PERMISSION_KEYS.has(key) && key !== 'admin.logs.view' && key !== 'admin.settings.view';
    }
    return out;
  }
  if (preset === 'faculty') {
    const enabled = [
      'dashboard.view', 'dashboard.stats', 'dashboard.reports', 'dashboard.quick_nav',
      'students.view', 'students.profile', 'students.export', 'students.docs.view', 'students.docs.download',
      'phd.view', 'phd.profile', 'phd.supervisor.view', 'phd.vault.view', 'phd.docs.download',
      'phd.marks.view', 'phd.progress.view', 'phd.export',
      'faculty.view', 'faculty.profile', 'faculty.assigned_students.view', 'faculty.docs.download',
      'staff.view', 'staff.profile',
      'vault.view', 'vault.upload', 'vault.download', 'vault.print',
      'templates.view', 'templates.download',
      'admin.reports.view', 'admin.export.pdf', 'admin.export.excel',
    ];
    for (const k of enabled) out[k] = true;
    return out;
  }
  if (preset === 'staff') {
    const enabled = [
      'dashboard.view', 'dashboard.stats', 'dashboard.reports', 'dashboard.quick_nav',
      'students.view', 'students.profile', 'students.export', 'students.docs.view', 'students.docs.download',
      'phd.view', 'phd.profile', 'phd.supervisor.view', 'phd.vault.view', 'phd.docs.download',
      'phd.marks.view', 'phd.progress.view', 'phd.export',
      'faculty.view', 'faculty.profile', 'faculty.assigned_students.view', 'faculty.export', 'faculty.docs.download',
      'staff.view', 'staff.profile', 'staff.export',
      'vault.view', 'vault.upload', 'vault.download', 'vault.print',
      'templates.view', 'templates.download',
      'admin.reports.view', 'admin.export.pdf', 'admin.export.excel',
    ];
    for (const k of enabled) out[k] = true;
    return out;
  }
  if (preset === 'student') {
    for (const k of ['students.profile', 'students.docs.view', 'students.docs.download', 'vault.download', 'vault.print']) {
      out[k] = true;
    }
    return out;
  }
  return out;
}

function resolveEffectivePermissions(profile: Record<string, any> | null | undefined): Record<string, boolean> {
  const role = cleanStr(profile?.role || 'read_only');
  if (role === 'super_admin') {
    return getPresetPermissions('super_admin');
  }
  const base = getPresetPermissions(role);
  const raw = profile?.permissions && typeof profile.permissions === 'object' ? profile.permissions : {};
  const merged = emptyPermissionsMap();
  for (const key of PERMISSION_KEYS) {
    const val = Object.prototype.hasOwnProperty.call(raw, key) ? Boolean(raw[key]) : Boolean(base[key]);
    merged[key] = role === 'read_only' && WRITE_PERMISSION_KEYS.has(key) ? false : val;
  }
  return merged;
}

function sanitizePermissionsAssignment(params: {
  targetRole: string;
  targetEmail?: string;
  requestedPreset?: string;
  requestedPermissions?: Record<string, unknown> | null;
  caller: Record<string, any>;
}): { ok: true; preset: string; permissions: Record<string, boolean>; hasCustom: boolean } | { ok: false; error: string; status: number } {
  const isCallerSuperAdmin = params.caller.role === 'super_admin';
  const callerEffective = resolveEffectivePermissions(params.caller);
  const targetEmailLower = String(params.targetEmail || '').toLowerCase();

  if (targetEmailLower === PROTECTED_SUPER_ADMIN_EMAIL || params.targetRole === 'super_admin') {
    if (!isCallerSuperAdmin) {
      return { ok: false, error: 'Forbidden: Only Super Admin can manage Super Admin permissions.', status: 403 };
    }
    return { ok: true, preset: 'super_admin', permissions: getPresetPermissions('super_admin'), hasCustom: false };
  }

  const presetCandidate = cleanStr(params.requestedPreset || params.targetRole);
  const validPresets = new Set(['super_admin', 'dept_admin', 'faculty', 'staff', 'read_only', 'student', 'custom']);
  const preset = validPresets.has(presetCandidate) ? presetCandidate : 'custom';

  const base = preset === 'custom'
    ? getPresetPermissions(params.targetRole)
    : getPresetPermissions(preset);

  const incoming = params.requestedPermissions && typeof params.requestedPermissions === 'object'
    ? params.requestedPermissions
    : null;

  const finalPerms = emptyPermissionsMap();
  for (const key of PERMISSION_KEYS) {
    let enabled = incoming && Object.prototype.hasOwnProperty.call(incoming, key)
      ? Boolean(incoming[key])
      : Boolean(base[key]);

    if (params.targetRole === 'read_only' && WRITE_PERMISSION_KEYS.has(key)) {
      enabled = false;
    }

    if (enabled && !isCallerSuperAdmin && !callerEffective[key]) {
      return {
        ok: false,
        error: `Forbidden: You cannot grant permission "${key}" higher than your own authority.`,
        status: 403,
      };
    }

    finalPerms[key] = enabled;
  }

  const roleDefaults = getPresetPermissions(params.targetRole);
  const differsFromRoleDefault = PERMISSION_KEYS.some((k) => Boolean(finalPerms[k]) !== Boolean(roleDefaults[k]));
  const hasCustom = preset === 'custom' || differsFromRoleDefault;

  return { ok: true, preset, permissions: finalPerms, hasCustom };
}

const PROFILE_COLUMNS = [
  'id',
  'email',
  'full_name',
  'role',
  'status',
  'username',
  'employee_id',
  'linked_faculty_id',
  'linked_staff_id',
  'linked_student_reg_no',
  'department',
  'designation',
  'mobile',
  'qualification',
  'faculty_type',
  'specialization',
  'permission_preset',
  'permissions',
  'has_custom_permissions',
  'permissions_updated_at',
  'permissions_updated_by',
  'permissions_updated_by_name',
  'invited_at',
  'last_password_reset_at',
  'created_by',
  'created_at',
  'updated_at',
].join(', ');

function jsonResponse(body: Record<string, unknown>, status = 200): Response {
  return new Response(JSON.stringify(body), {
    status,
    headers: {
      ...corsHeaders,
      'Content-Type': 'application/json',
    },
  });
}

function cleanStr(value: unknown): string {
  return typeof value === 'string' ? value.trim() : '';
}

function cleanOptional(value: unknown): string | null {
  const s = cleanStr(value);
  return s.length > 0 ? s : null;
}

function isValidEmail(email: string): boolean {
  return /^[^\s@]+@[^\s@]+\.[^\s@]+$/.test(email);
}

function escapeIlike(value: string): string {
  return value.replace(/[\\%_]/g, (m) => `\\${m}`);
}

function getEnvClients() {
  const supabaseUrl = Deno.env.get('SUPABASE_URL') ?? '';
  const anonKey = Deno.env.get('SUPABASE_ANON_KEY') ?? '';
  const serviceRoleKey = Deno.env.get('SUPABASE_SERVICE_ROLE_KEY') ?? '';

  if (!supabaseUrl || !anonKey || !serviceRoleKey) {
    throw new Error('Server configuration is incomplete.');
  }

  const adminClient = createClient(supabaseUrl, serviceRoleKey, {
    auth: { autoRefreshToken: false, persistSession: false },
  });
  const anonClient = createClient(supabaseUrl, anonKey, {
    auth: { autoRefreshToken: false, persistSession: false },
  });

  return { adminClient, anonClient };
}

async function authenticateCaller(req: Request, adminClient: ReturnType<typeof createClient>) {
  const authHeader = req.headers.get('Authorization') ?? '';
  const jwt = authHeader.startsWith('Bearer ') ? authHeader.slice(7).trim() : '';
  if (!jwt) {
    return { error: jsonResponse({ error: 'Authentication required.' }, 401) };
  }

  const { data: userData, error: userErr } = await adminClient.auth.getUser(jwt);
  if (userErr || !userData?.user) {
    return { error: jsonResponse({ error: 'Invalid or expired session.' }, 401) };
  }

  const { data: callerProfile, error: profErr } = await adminClient
    .from('profiles')
    .select(PROFILE_COLUMNS)
    .eq('id', userData.user.id)
    .maybeSingle();

  if (profErr || !callerProfile) {
    return { error: jsonResponse({ error: 'Caller profile not found.' }, 403) };
  }

  if (callerProfile.status !== 'active') {
    return { error: jsonResponse({ error: 'Caller account is inactive.' }, 403) };
  }

  if (['read_only', 'student'].includes(callerProfile.role)) {
    return { error: jsonResponse({ error: 'Forbidden: Administrative privileges required.' }, 403) };
  }

  const callerPerms = resolveEffectivePermissions(callerProfile);
  if (callerProfile.role !== 'super_admin' && !callerPerms['admin.users.manage'] && !callerPerms['admin.permissions.manage']) {
    return { error: jsonResponse({ error: 'Forbidden: Administrative user/permission access required.' }, 403) };
  }

  return { caller: callerProfile, callerPerms };
}

async function writePermissionAuditLog(
  adminClient: ReturnType<typeof createClient>,
  params: {
    caller: Record<string, any>;
    target: Record<string, any>;
    action: string;
    previousPreset: string | null;
    newPreset: string | null;
    previousPermissions: Record<string, boolean>;
    newPermissions: Record<string, boolean>;
    summary: string;
  },
) {
  try {
    const { error } = await adminClient.from('permission_audit_logs').insert({
      admin_user_id: params.caller.id,
      admin_username: params.caller.username || params.caller.email || '',
      admin_name: params.caller.full_name || params.caller.username || params.caller.email || '',
      target_user_id: params.target.id,
      target_username: params.target.username || params.target.email || '',
      target_name: params.target.full_name || params.target.username || params.target.email || '',
      action: params.action,
      previous_preset: params.previousPreset,
      new_preset: params.newPreset,
      previous_permissions: params.previousPermissions,
      new_permissions: params.newPermissions,
      summary: params.summary,
    });
    if (error) {
      console.warn('Permission audit log write skipped:', error.message);
    }
  } catch (err) {
    console.warn('Permission audit log write skipped:', err instanceof Error ? err.message : String(err));
  }
}

async function writeAuditLog(
  adminClient: ReturnType<typeof createClient>,
  caller: Record<string, any>,
  action: string,
  details: string,
) {
  try {
    const { error } = await adminClient.from('activity_logs').insert({
      user_id: caller.id,
      username: caller.username || caller.email,
      user_name: caller.full_name || caller.username || caller.email,
      action,
      details,
    });
    if (error) {
      console.warn('Audit log write skipped:', error.message);
    }
  } catch (err) {
    console.warn('Audit log write skipped:', err instanceof Error ? err.message : String(err));
  }
}

async function assertNoProfileDuplicates(
  adminClient: ReturnType<typeof createClient>,
  params: {
    excludeUserId?: string;
    email?: string | null;
    username?: string | null;
    employeeId?: string | null;
    linkedFacultyId?: string | null;
    linkedStaffId?: string | null;
    linkedStudentRegNo?: string | null;
  },
): Promise<string | null> {
  if (params.email) {
    let q = adminClient
      .from('profiles')
      .select('id')
      .ilike('email', escapeIlike(params.email))
      .limit(1);
    if (params.excludeUserId) q = q.neq('id', params.excludeUserId);
    const { data } = await q;
    if (data && data.length > 0) {
      return `An account with official email "${params.email}" already exists.`;
    }
  }

  if (params.username) {
    let q = adminClient
      .from('profiles')
      .select('id')
      .ilike('username', escapeIlike(params.username))
      .limit(1);
    if (params.excludeUserId) q = q.neq('id', params.excludeUserId);
    const { data } = await q;
    if (data && data.length > 0) {
      return `Login username "${params.username}" is already assigned to another account.`;
    }
  }

  if (params.employeeId) {
    let q = adminClient
      .from('profiles')
      .select('id')
      .ilike('employee_id', escapeIlike(params.employeeId))
      .limit(1);
    if (params.excludeUserId) q = q.neq('id', params.excludeUserId);
    const { data } = await q;
    if (data && data.length > 0) {
      return `Employee ID "${params.employeeId}" is already linked to another user account.`;
    }
  }

  if (params.linkedFacultyId) {
    let q = adminClient
      .from('profiles')
      .select('id')
      .ilike('linked_faculty_id', escapeIlike(params.linkedFacultyId))
      .limit(1);
    if (params.excludeUserId) q = q.neq('id', params.excludeUserId);
    const { data } = await q;
    if (data && data.length > 0) {
      return `Faculty ID "${params.linkedFacultyId}" already has an active user login account.`;
    }
  }

  if (params.linkedStaffId) {
    let q = adminClient
      .from('profiles')
      .select('id')
      .ilike('linked_staff_id', escapeIlike(params.linkedStaffId))
      .limit(1);
    if (params.excludeUserId) q = q.neq('id', params.excludeUserId);
    const { data } = await q;
    if (data && data.length > 0) {
      return `Staff ID "${params.linkedStaffId}" already has an active user login account.`;
    }
  }

  if (params.linkedStudentRegNo) {
    let q = adminClient
      .from('profiles')
      .select('id')
      .ilike('linked_student_reg_no', escapeIlike(params.linkedStudentRegNo))
      .limit(1);
    if (params.excludeUserId) q = q.neq('id', params.excludeUserId);
    const { data } = await q;
    if (data && data.length > 0) {
      return `Student Registration Number "${params.linkedStudentRegNo}" already has an account.`;
    }
  }

  return null;
}

Deno.serve(async (req: Request) => {
  if (req.method === 'OPTIONS') {
    return new Response('ok', { headers: corsHeaders });
  }

  if (req.method !== 'POST') {
    return jsonResponse({ error: 'Method not allowed.' }, 405);
  }

  try {
    const { adminClient, anonClient } = getEnvClients();
    const authResult = await authenticateCaller(req, adminClient);
    if ('error' in authResult) {
      return authResult.error;
    }
    const caller = authResult.caller;
    const callerPerms = authResult.callerPerms;
    const isSuperAdmin = caller.role === 'super_admin';
    const canManageUsers = isSuperAdmin || Boolean(callerPerms['admin.users.manage']);
    const canManagePermissions = isSuperAdmin || Boolean(callerPerms['admin.permissions.manage']);

    const body = await req.json().catch(() => ({}));
    const action = cleanStr(body?.action);

    if (action === 'list_users') {
      let query = adminClient
        .from('profiles')
        .select(PROFILE_COLUMNS)
        .order('created_at', { ascending: false });

      if (!isSuperAdmin) {
        query = query.neq('role', 'super_admin');
      }

      const { data, error } = await query;
      if (error) {
        return jsonResponse({ error: error.message }, 500);
      }

      return jsonResponse({ users: data ?? [] });
    }

    if (action === 'create_user') {
      if (!canManageUsers) {
        return jsonResponse({ error: 'Forbidden: You do not have permission to create user accounts.' }, 403);
      }
      const p = body?.payload ?? body ?? {};
      const role = cleanStr(p.role);
      if (!VALID_ROLES.has(role)) {
        return jsonResponse({ error: 'Invalid user role specified.' }, 400);
      }

      if (!isSuperAdmin && (role === 'super_admin' || role === 'dept_admin')) {
        return jsonResponse({
          error: 'Forbidden: Only Super Admin can create Super Admin or Department Admin accounts.',
        }, 403);
      }

      let fullName = cleanStr(p.fullName ?? p.full_name);
      const officialEmail = cleanStr(p.officialEmail ?? p.email).toLowerCase();
      let employeeId = cleanOptional(p.employeeId ?? p.employee_id);
      let regNo = cleanOptional(p.regNo ?? p.linkedStudentRegNo ?? p.linked_student_reg_no);
      const requestedUsername = cleanOptional(p.username);
      const mobile = cleanOptional(p.mobile);
      let department = cleanOptional(p.department);
      let designation = cleanOptional(p.designation);
      const qualification = cleanOptional(p.qualification);
      const facultyType = cleanOptional(p.facultyType ?? p.faculty_type);
      const specialization = cleanOptional(p.specialization);
      const accountStatus = cleanStr(p.status) === 'inactive' ? 'inactive' : 'active';
      const setupMode = cleanStr(p.setupMode) === 'invite' ? 'invite' : 'password';
      const password = typeof p.password === 'string' ? p.password : '';
      const sendResetEmail = Boolean(p.sendResetEmail);
      const redirectTo = cleanOptional(p.redirectTo);

      if (!officialEmail || !isValidEmail(officialEmail)) {
        return jsonResponse({ error: 'A valid official email address is required for invitation and password recovery.' }, 400);
      }

      if (setupMode === 'password' && password.length < 6) {
        return jsonResponse({ error: 'Initial password must be at least 6 characters (or choose Send Invitation Email).' }, 400);
      }

      let linkedFacultyId: string | null = null;
      let linkedStaffId: string | null = null;
      let linkedStudentRegNo: string | null = null;
      let canonicalUsername = '';

      if (role === 'faculty') {
        if (!employeeId) {
          return jsonResponse({ error: 'Employee ID / Faculty ID is mandatory for Faculty accounts.' }, 400);
        }

        const { data: existingFac } = await adminClient
          .from('faculty')
          .select('*')
          .ilike('faculty_id', escapeIlike(employeeId))
          .limit(1)
          .maybeSingle();

        if (existingFac) {
          employeeId = existingFac.faculty_id;
          linkedFacultyId = existingFac.faculty_id;
          if (!fullName) fullName = existingFac.name || '';
          if (!department) department = existingFac.department || 'YSAICDS';
          if (!designation) designation = existingFac.designation || '';
        } else {
          linkedFacultyId = employeeId;
        }

        canonicalUsername = employeeId;
      } else if (role === 'staff') {
        if (!employeeId) {
          return jsonResponse({ error: 'Employee ID / Staff ID is mandatory for Staff accounts.' }, 400);
        }

        const { data: existingStaff } = await adminClient
          .from('staff')
          .select('*')
          .ilike('staff_id', escapeIlike(employeeId))
          .limit(1)
          .maybeSingle();

        if (existingStaff) {
          employeeId = existingStaff.staff_id;
          linkedStaffId = existingStaff.staff_id;
          if (!fullName) fullName = existingStaff.name || '';
          if (!department) department = existingStaff.department || 'YSAICDS';
          if (!designation) designation = existingStaff.designation || '';
        } else {
          linkedStaffId = employeeId;
        }

        canonicalUsername = employeeId;
      } else if (role === 'dept_admin') {
        if (!employeeId) {
          return jsonResponse({ error: 'Employee ID is mandatory for Department Admin accounts.' }, 400);
        }
        canonicalUsername = employeeId;

        const { data: existingFac } = await adminClient
          .from('faculty')
          .select('faculty_id')
          .ilike('faculty_id', escapeIlike(employeeId))
          .limit(1)
          .maybeSingle();
        if (existingFac) {
          linkedFacultyId = existingFac.faculty_id;
        } else {
          const { data: existingStaff } = await adminClient
            .from('staff')
            .select('staff_id')
            .ilike('staff_id', escapeIlike(employeeId))
            .limit(1)
            .maybeSingle();
          if (existingStaff) {
            linkedStaffId = existingStaff.staff_id;
          }
        }
      } else if (role === 'student') {
        if (!regNo) {
          return jsonResponse({ error: 'Student Registration Number is mandatory for Student accounts.' }, 400);
        }

        const { data: existingStudent, error: studentErr } = await adminClient
          .from('students')
          .select('*')
          .ilike('reg_no', escapeIlike(regNo))
          .limit(1)
          .maybeSingle();

        if (studentErr) {
          return jsonResponse({ error: studentErr.message }, 500);
        }

        if (!existingStudent) {
          return jsonResponse({
            error: `No student record found with Registration Number "${regNo}". Create the student record first so no duplicate or unlinked student record is created.`,
          }, 400);
        }

        regNo = existingStudent.reg_no;
        linkedStudentRegNo = existingStudent.reg_no;
        canonicalUsername = existingStudent.reg_no;
        if (!fullName) fullName = existingStudent.name || '';
      } else if (role === 'read_only') {
        canonicalUsername = requestedUsername || employeeId || '';
        if (!canonicalUsername) {
          return jsonResponse({ error: 'Assigned login username is required for Read Only accounts.' }, 400);
        }
      } else if (role === 'super_admin') {
        canonicalUsername = requestedUsername || officialEmail;
      }

      if (!fullName) {
        return jsonResponse({ error: 'Full Name is required.' }, 400);
      }

      const dupError = await assertNoProfileDuplicates(adminClient, {
        email: officialEmail,
        username: canonicalUsername,
        employeeId,
        linkedFacultyId,
        linkedStaffId,
        linkedStudentRegNo,
      });
      if (dupError) {
        return jsonResponse({ error: dupError }, 409);
      }

      let insertedDirectoryRecord: { table: 'faculty' | 'staff'; pkCol: string; pkVal: string } | null = null;
      const rollbackInsertedDirectoryRecord = async () => {
        if (!insertedDirectoryRecord) return;
        try {
          await adminClient
            .from(insertedDirectoryRecord.table)
            .delete()
            .eq(insertedDirectoryRecord.pkCol, insertedDirectoryRecord.pkVal);
        } catch (rbErr) {
          console.warn('Directory rollback skipped:', rbErr instanceof Error ? rbErr.message : String(rbErr));
        }
      };

      // Sync linked departmental directory record BEFORE or WITH auth creation (no duplicate rows).
      if (role === 'faculty' && linkedFacultyId) {
        const { data: existingFac } = await adminClient
          .from('faculty')
          .select('*')
          .eq('faculty_id', linkedFacultyId)
          .maybeSingle();

        const nextFacProfileData = {
          ...(existingFac?.profile_data ?? {}),
          ...(mobile ? { mobile } : {}),
          ...(qualification ? { qualification } : {}),
          ...(facultyType ? { faculty_type: facultyType } : {}),
          ...(specialization ? { specialization } : {}),
          email: officialEmail,
        };

        const facPayload = {
          faculty_id: linkedFacultyId,
          name: fullName,
          email: officialEmail,
          designation: designation ?? existingFac?.designation ?? null,
          department: department ?? existingFac?.department ?? 'YSAICDS',
          status: existingFac?.status ?? 'active',
          profile_data: nextFacProfileData,
          updated_at: new Date().toISOString(),
        };

        const { error: facUpsertErr } = existingFac
          ? await adminClient.from('faculty').update(facPayload).eq('faculty_id', linkedFacultyId)
          : await adminClient.from('faculty').insert(facPayload);

        if (facUpsertErr) {
          return jsonResponse({ error: `Failed to sync faculty directory record: ${facUpsertErr.message}` }, 500);
        }
        if (!existingFac) {
          insertedDirectoryRecord = { table: 'faculty', pkCol: 'faculty_id', pkVal: linkedFacultyId };
        }
      } else if (role === 'staff' && linkedStaffId) {
        const { data: existingStaff } = await adminClient
          .from('staff')
          .select('*')
          .eq('staff_id', linkedStaffId)
          .maybeSingle();

        const nextStaffProfileData = {
          ...(existingStaff?.profile_data ?? {}),
          ...(mobile ? { mobile } : {}),
          email: officialEmail,
        };

        const staffPayload = {
          staff_id: linkedStaffId,
          name: fullName,
          email: officialEmail,
          designation: designation ?? existingStaff?.designation ?? null,
          department: department ?? existingStaff?.department ?? 'YSAICDS',
          status: existingStaff?.status ?? 'active',
          profile_data: nextStaffProfileData,
          updated_at: new Date().toISOString(),
        };

        const { error: staffUpsertErr } = existingStaff
          ? await adminClient.from('staff').update(staffPayload).eq('staff_id', linkedStaffId)
          : await adminClient.from('staff').insert(staffPayload);

        if (staffUpsertErr) {
          return jsonResponse({ error: `Failed to sync staff directory record: ${staffUpsertErr.message}` }, 500);
        }
        if (!existingStaff) {
          insertedDirectoryRecord = { table: 'staff', pkCol: 'staff_id', pkVal: linkedStaffId };
        }
      } else if (role === 'student' && linkedStudentRegNo) {
        const { data: existingStu } = await adminClient
          .from('students')
          .select('email, mobile')
          .eq('reg_no', linkedStudentRegNo)
          .maybeSingle();

        const stuPatch: Record<string, unknown> = {};
        if (officialEmail && (!existingStu?.email || existingStu.email !== officialEmail)) {
          stuPatch.email = officialEmail;
        }
        if (mobile && !existingStu?.mobile) {
          stuPatch.mobile = mobile;
        }
        if (Object.keys(stuPatch).length > 0) {
          stuPatch.updated_at = new Date().toISOString();
          await adminClient.from('students').update(stuPatch).eq('reg_no', linkedStudentRegNo);
        }
      }

      // Validate optional initial user-wise permission configuration before creating Auth user
      const hasExplicitPermConfig = Boolean(p.permissionPreset || (p.permissions && typeof p.permissions === 'object'));
      if (hasExplicitPermConfig && !canManagePermissions) {
        return jsonResponse({ error: 'Forbidden: You do not have permission to configure custom user permissions.' }, 403);
      }
      const permResolution = sanitizePermissionsAssignment({
        targetRole: role,
        targetEmail: officialEmail,
        requestedPreset: p.permissionPreset ? cleanStr(p.permissionPreset) : role,
        requestedPermissions: (p.permissions && typeof p.permissions === 'object') ? p.permissions : null,
        caller,
      });
      if (!permResolution.ok) {
        await rollbackInsertedDirectoryRecord();
        return jsonResponse({ error: permResolution.error }, permResolution.status);
      }

      // Create Supabase Auth user cleanly via Admin API.
      let createdUserId = '';
      const nowIso = new Date().toISOString();

      if (setupMode === 'invite') {
        const { data: inviteData, error: inviteErr } = await adminClient.auth.admin.inviteUserByEmail(
          officialEmail,
          {
            data: { full_name: fullName },
            ...(redirectTo ? { redirectTo } : {}),
          },
        );
        if (inviteErr || !inviteData?.user) {
          await rollbackInsertedDirectoryRecord();
          return jsonResponse({ error: inviteErr?.message || 'Failed to send invitation email.' }, 400);
        }
        createdUserId = inviteData.user.id;
        await adminClient.auth.admin.updateUserById(createdUserId, {
          app_metadata: { role, username: canonicalUsername },
          ban_duration: accountStatus === 'inactive' ? '876000h' : 'none',
        });
      } else {
        const { data: createData, error: createErr } = await adminClient.auth.admin.createUser({
          email: officialEmail,
          password,
          email_confirm: true,
          user_metadata: { full_name: fullName },
          app_metadata: { role, username: canonicalUsername },
          ban_duration: accountStatus === 'inactive' ? '876000h' : 'none',
        });
        if (createErr || !createData?.user) {
          await rollbackInsertedDirectoryRecord();
          return jsonResponse({ error: createErr?.message || 'Failed to create authentication user.' }, 400);
        }
        createdUserId = createData.user.id;
      }

      // Upsert public.profiles linking username, role, and directory association.
      const { data: savedProfile, error: profileErr } = await adminClient
        .from('profiles')
        .upsert({
          id: createdUserId,
          email: officialEmail,
          full_name: fullName,
          role,
          status: accountStatus,
          username: canonicalUsername,
          employee_id: employeeId,
          linked_faculty_id: linkedFacultyId,
          linked_staff_id: linkedStaffId,
          linked_student_reg_no: linkedStudentRegNo,
          department,
          designation,
          mobile,
          qualification,
          faculty_type: facultyType,
          specialization,
          permission_preset: permResolution.preset,
          permissions: permResolution.permissions,
          has_custom_permissions: permResolution.hasCustom,
          permissions_updated_at: nowIso,
          permissions_updated_by: caller.id,
          permissions_updated_by_name: caller.full_name || caller.username || caller.email || '',
          invited_at: setupMode === 'invite' ? nowIso : null,
          created_by: caller.id,
          updated_at: nowIso,
        }, { onConflict: 'id' })
        .select(PROFILE_COLUMNS)
        .single();

      if (profileErr) {
        // Roll back newly created auth user and new directory entry so no orphans remain.
        try {
          await adminClient.auth.admin.deleteUser(createdUserId);
        } catch (delEx) {
          console.warn('Auth rollback skipped:', delEx instanceof Error ? delEx.message : String(delEx));
        }
        await rollbackInsertedDirectoryRecord();
        return jsonResponse({ error: `Failed to save user profile: ${profileErr.message}` }, 500);
      }

      // Backfill faculty_user_id on existing assignments if this faculty member was already assigned students.
      if (linkedFacultyId) {
        try {
          const { error: assignErr } = await adminClient
            .from('faculty_student_assignments')
            .update({
              faculty_user_id: createdUserId,
              faculty_email: officialEmail,
              updated_at: nowIso,
            })
            .eq('faculty_id', linkedFacultyId);
          if (assignErr) {
            console.warn('Assignment backfill skipped:', assignErr.message);
          }
        } catch (assignEx) {
          console.warn('Assignment backfill skipped:', assignEx instanceof Error ? assignEx.message : String(assignEx));
        }
      }

      let resetDispatchNote: string | null = null;
      if (setupMode === 'password' && sendResetEmail) {
        const { error: resetErr } = await anonClient.auth.resetPasswordForEmail(
          officialEmail,
          redirectTo ? { redirectTo } : undefined,
        );
        resetDispatchNote = resetErr
          ? `Account created, but password setup email failed: ${resetErr.message}`
          : 'Password setup instructions sent to official email.';
      }

      await writeAuditLog(
        adminClient,
        caller,
        'CREATE_USER',
        `Created ${role.toUpperCase()} account for ${fullName} (Username: ${canonicalUsername}, Email: ${officialEmail}, Mode: ${setupMode}, Preset: ${permResolution.preset})`,
      );

      await writePermissionAuditLog(adminClient, {
        caller,
        target: savedProfile,
        action: 'CONFIGURE_PERMISSIONS',
        previousPreset: null,
        newPreset: permResolution.preset,
        previousPermissions: {},
        newPermissions: permResolution.permissions,
        summary: `Initial permissions configured on account creation (Preset: ${permResolution.preset}, Custom: ${permResolution.hasCustom ? 'Yes' : 'No'}).`,
      });

      return jsonResponse({
        user: savedProfile,
        message: setupMode === 'invite'
          ? `Invitation email sent to ${officialEmail}. Login username: ${canonicalUsername}.`
          : `User account created. Login username: ${canonicalUsername}.${resetDispatchNote ? ' ' + resetDispatchNote : ''}`,
      }, 201);
    }

    if (action === 'update_user') {
      if (!canManageUsers) {
        return jsonResponse({ error: 'Forbidden: You do not have permission to edit user accounts.' }, 403);
      }
      const p = body?.payload ?? body ?? {};
      const targetUserId = cleanStr(p.userId ?? p.id);
      if (!targetUserId) {
        return jsonResponse({ error: 'Target user ID is required.' }, 400);
      }

      const { data: target, error: targetErr } = await adminClient
        .from('profiles')
        .select(PROFILE_COLUMNS)
        .eq('id', targetUserId)
        .maybeSingle();

      if (targetErr || !target) {
        return jsonResponse({ error: 'User account not found.' }, 404);
      }

      if (!isSuperAdmin && (target.role === 'super_admin' || target.role === 'dept_admin')) {
        return jsonResponse({ error: 'Forbidden: Department Admin cannot modify Super Admin or Department Admin accounts.' }, 403);
      }

      const nextRole = cleanStr(p.role || target.role);
      if (!VALID_ROLES.has(nextRole)) {
        return jsonResponse({ error: 'Invalid role specified.' }, 400);
      }

      if (!isSuperAdmin && (nextRole === 'super_admin' || nextRole === 'dept_admin')) {
        return jsonResponse({ error: 'Forbidden: Only Super Admin can assign Super Admin or Department Admin roles.' }, 403);
      }

      const targetEmailLower = String(target.email || '').toLowerCase();
      if (targetEmailLower === PROTECTED_SUPER_ADMIN_EMAIL && (nextRole !== 'super_admin' || cleanStr(p.status) === 'inactive')) {
        return jsonResponse({ error: 'Primary Super Admin account role and active status must be preserved.' }, 400);
      }

      if (target.id === caller.id && nextRole !== caller.role) {
        return jsonResponse({ error: 'You cannot change your own security role.' }, 400);
      }

      const nextStatus = cleanStr(p.status || target.status) === 'inactive' ? 'inactive' : 'active';
      if (target.id === caller.id && nextStatus !== 'active') {
        return jsonResponse({ error: 'You cannot deactivate your own active account.' }, 400);
      }

      const nextFullName = cleanStr(p.fullName ?? p.full_name ?? target.full_name);
      const nextEmail = cleanStr(p.officialEmail ?? p.email ?? target.email).toLowerCase();
      const nextEmployeeId = p.employeeId !== undefined ? cleanOptional(p.employeeId) : target.employee_id;
      const nextUsername = cleanStr(p.username ?? target.username ?? nextEmployeeId ?? nextEmail);
      const nextDepartment = p.department !== undefined ? cleanOptional(p.department) : target.department;
      const nextDesignation = p.designation !== undefined ? cleanOptional(p.designation) : target.designation;
      const nextMobile = p.mobile !== undefined ? cleanOptional(p.mobile) : target.mobile;
      const nextQualification = p.qualification !== undefined ? cleanOptional(p.qualification) : target.qualification;
      const nextFacultyType = p.facultyType !== undefined ? cleanOptional(p.facultyType) : target.faculty_type;
      const nextSpecialization = p.specialization !== undefined ? cleanOptional(p.specialization) : target.specialization;

      if (!nextFullName || !isValidEmail(nextEmail) || !nextUsername) {
        return jsonResponse({ error: 'Full Name, valid Official Email, and Login Username are required.' }, 400);
      }

      const dupErr = await assertNoProfileDuplicates(adminClient, {
        excludeUserId: target.id,
        email: nextEmail,
        username: nextUsername,
        employeeId: nextEmployeeId,
      });
      if (dupErr) {
        return jsonResponse({ error: dupErr }, 409);
      }

      const authUpdate: Record<string, unknown> = {
        email: nextEmail,
        email_confirm: true,
        user_metadata: { full_name: nextFullName },
        app_metadata: { role: nextRole, username: nextUsername },
        ban_duration: nextStatus === 'inactive' ? '876000h' : 'none',
      };
      if (typeof p.newPassword === 'string' && p.newPassword.length > 0) {
        if (p.newPassword.length < 6) {
          return jsonResponse({ error: 'New password must be at least 6 characters.' }, 400);
        }
        authUpdate.password = p.newPassword;
      }

      const { error: authUpdErr } = await adminClient.auth.admin.updateUserById(target.id, authUpdate);
      if (authUpdErr) {
        return jsonResponse({ error: `Failed to update auth account: ${authUpdErr.message}` }, 400);
      }

      const { data: updatedProfile, error: profUpdErr } = await adminClient
        .from('profiles')
        .update({
          full_name: nextFullName,
          email: nextEmail,
          role: nextRole,
          status: nextStatus,
          username: nextUsername,
          employee_id: nextEmployeeId,
          department: nextDepartment,
          designation: nextDesignation,
          mobile: nextMobile,
          qualification: nextQualification,
          faculty_type: nextFacultyType,
          specialization: nextSpecialization,
          ...(typeof p.newPassword === 'string' && p.newPassword.length >= 6
            ? { last_password_reset_at: new Date().toISOString() }
            : {}),
          updated_at: new Date().toISOString(),
        })
        .eq('id', target.id)
        .select(PROFILE_COLUMNS)
        .single();

      if (profUpdErr) {
        return jsonResponse({ error: profUpdErr.message }, 500);
      }

      // Keep linked directory records synchronized on edit.
      if (target.linked_faculty_id) {
        try {
          const { data: curFac } = await adminClient
            .from('faculty')
            .select('profile_data')
            .eq('faculty_id', target.linked_faculty_id)
            .maybeSingle();
          if (curFac) {
            await adminClient.from('faculty').update({
              name: nextFullName,
              email: nextEmail,
              department: nextDepartment ?? 'YSAICDS',
              designation: nextDesignation,
              profile_data: {
                ...(curFac.profile_data ?? {}),
                email: nextEmail,
                ...(nextMobile ? { mobile: nextMobile } : {}),
                ...(nextQualification ? { qualification: nextQualification } : {}),
                ...(nextFacultyType ? { faculty_type: nextFacultyType } : {}),
                ...(nextSpecialization ? { specialization: nextSpecialization } : {}),
              },
              updated_at: new Date().toISOString(),
            }).eq('faculty_id', target.linked_faculty_id);
          }
        } catch (syncErr) {
          console.warn('Linked faculty sync skipped:', syncErr instanceof Error ? syncErr.message : String(syncErr));
        }
      } else if (target.linked_staff_id) {
        try {
          const { data: curStaff } = await adminClient
            .from('staff')
            .select('profile_data')
            .eq('staff_id', target.linked_staff_id)
            .maybeSingle();
          if (curStaff) {
            await adminClient.from('staff').update({
              name: nextFullName,
              email: nextEmail,
              department: nextDepartment ?? 'YSAICDS',
              designation: nextDesignation,
              profile_data: {
                ...(curStaff.profile_data ?? {}),
                email: nextEmail,
                ...(nextMobile ? { mobile: nextMobile } : {}),
              },
              updated_at: new Date().toISOString(),
            }).eq('staff_id', target.linked_staff_id);
          }
        } catch (syncErr) {
          console.warn('Linked staff sync skipped:', syncErr instanceof Error ? syncErr.message : String(syncErr));
        }
      } else if (target.linked_student_reg_no) {
        try {
          await adminClient.from('students').update({
            email: nextEmail,
            ...(nextMobile ? { mobile: nextMobile } : {}),
            updated_at: new Date().toISOString(),
          }).eq('reg_no', target.linked_student_reg_no);
        } catch (syncErr) {
          console.warn('Linked student sync skipped:', syncErr instanceof Error ? syncErr.message : String(syncErr));
        }
      }

      await writeAuditLog(
        adminClient,
        caller,
        'EDIT_USER',
        `Updated user ${nextFullName} (${nextUsername}): role=${nextRole.toUpperCase()}, status=${nextStatus.toUpperCase()}`,
      );

      return jsonResponse({ user: updatedProfile, message: 'User account updated successfully.' });
    }

    if (action === 'toggle_status') {
      if (!canManageUsers) {
        return jsonResponse({ error: 'Forbidden: You do not have permission to change account status.' }, 403);
      }
      const targetUserId = cleanStr(body?.userId);
      if (!targetUserId) {
        return jsonResponse({ error: 'User ID is required.' }, 400);
      }
      if (targetUserId === caller.id) {
        return jsonResponse({ error: 'You cannot deactivate your own active account.' }, 400);
      }

      const { data: target } = await adminClient
        .from('profiles')
        .select(PROFILE_COLUMNS)
        .eq('id', targetUserId)
        .maybeSingle();

      if (!target) {
        return jsonResponse({ error: 'User account not found.' }, 404);
      }
      if (String(target.email || '').toLowerCase() === PROTECTED_SUPER_ADMIN_EMAIL) {
        return jsonResponse({ error: 'Primary Super Admin account cannot be deactivated.' }, 400);
      }
      if (!isSuperAdmin && (target.role === 'super_admin' || target.role === 'dept_admin')) {
        return jsonResponse({ error: 'Forbidden: Insufficient privileges for this account.' }, 403);
      }

      const nextStatus = cleanStr(body?.status)
        ? (cleanStr(body?.status) === 'active' ? 'active' : 'inactive')
        : (target.status === 'active' ? 'inactive' : 'active');

      const { error: authErr } = await adminClient.auth.admin.updateUserById(target.id, {
        ban_duration: nextStatus === 'inactive' ? '876000h' : 'none',
      });
      if (authErr) {
        return jsonResponse({ error: authErr.message }, 400);
      }

      const { data: updated, error: profErr } = await adminClient
        .from('profiles')
        .update({ status: nextStatus, updated_at: new Date().toISOString() })
        .eq('id', target.id)
        .select(PROFILE_COLUMNS)
        .single();

      if (profErr) {
        return jsonResponse({ error: profErr.message }, 500);
      }

      await writeAuditLog(
        adminClient,
        caller,
        'TOGGLE_USER_STATUS',
        `Set status of ${target.full_name} (${target.username || target.email}) to ${nextStatus.toUpperCase()}`,
      );

      return jsonResponse({
        user: updated,
        message: `Account ${nextStatus === 'active' ? 'activated' : 'deactivated'} successfully.`,
      });
    }

    if (action === 'send_invite' || action === 'send_password_reset') {
      if (!canManageUsers) {
        return jsonResponse({ error: 'Forbidden: You do not have permission to send account invitations or password resets.' }, 403);
      }
      const targetUserId = cleanStr(body?.userId);
      const redirectTo = cleanOptional(body?.redirectTo);
      if (!targetUserId) {
        return jsonResponse({ error: 'User ID is required.' }, 400);
      }

      const { data: target } = await adminClient
        .from('profiles')
        .select(PROFILE_COLUMNS)
        .eq('id', targetUserId)
        .maybeSingle();

      if (!target || !target.email) {
        return jsonResponse({ error: 'User account or official email not found.' }, 404);
      }
      if (!isSuperAdmin && (target.role === 'super_admin' || target.role === 'dept_admin')) {
        return jsonResponse({ error: 'Forbidden: Insufficient privileges for this account.' }, 403);
      }

      if (action === 'send_invite') {
        const { error: inviteErr } = await adminClient.auth.admin.inviteUserByEmail(
          target.email,
          {
            data: { full_name: target.full_name },
            ...(redirectTo ? { redirectTo } : {}),
          },
        );
        // Existing confirmed users cannot be re-invited with inviteUserByEmail; fall back cleanly to password setup/recovery mail.
        if (inviteErr) {
          const { error: resetErr } = await anonClient.auth.resetPasswordForEmail(
            target.email,
            redirectTo ? { redirectTo } : undefined,
          );
          if (resetErr) {
            return jsonResponse({ error: resetErr.message }, 400);
          }
        }
        await adminClient
          .from('profiles')
          .update({ invited_at: new Date().toISOString(), updated_at: new Date().toISOString() })
          .eq('id', target.id);

        await writeAuditLog(
          adminClient,
          caller,
          'SEND_USER_INVITE',
          `Sent invitation / password setup email to ${target.full_name} (${target.email})`,
        );

        return jsonResponse({
          message: `Invitation / password setup instructions sent to ${target.email}.`,
        });
      }

      const { error: resetErr } = await anonClient.auth.resetPasswordForEmail(
        target.email,
        redirectTo ? { redirectTo } : undefined,
      );
      if (resetErr) {
        return jsonResponse({ error: resetErr.message }, 400);
      }

      await adminClient
        .from('profiles')
        .update({ last_password_reset_at: new Date().toISOString(), updated_at: new Date().toISOString() })
        .eq('id', target.id);

      await writeAuditLog(
        adminClient,
        caller,
        'ADMIN_PASSWORD_RESET',
        `Triggered password reset email for ${target.full_name} (${target.email})`,
      );

      return jsonResponse({
        message: `Password reset email sent to ${target.email}.`,
      });
    }

    if (action === 'set_password') {
      if (!canManageUsers) {
        return jsonResponse({ error: 'Forbidden: You do not have permission to set user passwords.' }, 403);
      }
      const targetUserId = cleanStr(body?.userId);
      const newPassword = typeof body?.newPassword === 'string' ? body.newPassword : '';
      if (!targetUserId || newPassword.length < 6) {
        return jsonResponse({ error: 'Valid User ID and password (min 6 chars) are required.' }, 400);
      }

      const { data: target } = await adminClient
        .from('profiles')
        .select(PROFILE_COLUMNS)
        .eq('id', targetUserId)
        .maybeSingle();

      if (!target) {
        return jsonResponse({ error: 'User account not found.' }, 404);
      }
      if (!isSuperAdmin && (target.role === 'super_admin' || target.role === 'dept_admin')) {
        return jsonResponse({ error: 'Forbidden: Insufficient privileges for this account.' }, 403);
      }
      if (String(target.email || '').toLowerCase() === PROTECTED_SUPER_ADMIN_EMAIL && target.id !== caller.id) {
        return jsonResponse({ error: 'Protected Super Admin password cannot be modified by another account.' }, 403);
      }

      const { error: updErr } = await adminClient.auth.admin.updateUserById(target.id, {
        password: newPassword,
      });
      if (updErr) {
        return jsonResponse({ error: updErr.message }, 400);
      }

      await adminClient
        .from('profiles')
        .update({ last_password_reset_at: new Date().toISOString(), updated_at: new Date().toISOString() })
        .eq('id', target.id);

      await writeAuditLog(
        adminClient,
        caller,
        'ADMIN_SET_PASSWORD',
        `Updated credentials for user ${target.full_name} (${target.username || target.email})`,
      );

      return jsonResponse({ message: 'Password updated successfully.' });
    }

    if (action === 'delete_user') {
      if (!isSuperAdmin) {
        return jsonResponse({ error: 'Forbidden: Only Super Admin can delete user accounts.' }, 403);
      }
      const targetUserId = cleanStr(body?.userId);
      if (!targetUserId) {
        return jsonResponse({ error: 'User ID is required.' }, 400);
      }
      if (targetUserId === caller.id) {
        return jsonResponse({ error: 'You cannot delete your own active account.' }, 400);
      }

      const { data: target } = await adminClient
        .from('profiles')
        .select(PROFILE_COLUMNS)
        .eq('id', targetUserId)
        .maybeSingle();

      if (!target) {
        return jsonResponse({ error: 'User account not found.' }, 404);
      }
      if (String(target.email || '').toLowerCase() === PROTECTED_SUPER_ADMIN_EMAIL) {
        return jsonResponse({ error: 'Primary Super Admin account cannot be deleted.' }, 400);
      }

      const { error: delErr } = await adminClient.auth.admin.deleteUser(target.id);
      if (delErr) {
        return jsonResponse({ error: delErr.message }, 400);
      }

      await writeAuditLog(
        adminClient,
        caller,
        'DELETE_USER',
        `Deleted user login account ${target.full_name} (${target.username || target.email})`,
      );

      return jsonResponse({ message: 'User login account deleted cleanly. Departmental directory records remain preserved.' });
    }

    if (action === 'list_permission_history') {
      if (!canManagePermissions) {
        return jsonResponse({ error: 'Forbidden: Only authorized administrators can view permission audit history.' }, 403);
      }
      const targetUserId = cleanStr(body?.userId);
      const limitVal = Math.min(Math.max(Number(body?.limit || 100), 1), 250);
      let q = adminClient
        .from('permission_audit_logs')
        .select('*')
        .order('created_at', { ascending: false })
        .limit(limitVal);
      if (targetUserId) {
        q = q.eq('target_user_id', targetUserId);
      }
      const { data: history, error: histErr } = await q;
      if (histErr) {
        return jsonResponse({ error: histErr.message }, 500);
      }
      return jsonResponse({ history: history ?? [] });
    }

    if (['update_permissions', 'apply_preset', 'copy_permissions', 'reset_permissions', 'revoke_permissions'].includes(action)) {
      if (!canManagePermissions) {
        return jsonResponse({ error: 'Forbidden: Only authorized administrators can modify user permissions.' }, 403);
      }
      const p = body?.payload ?? body ?? {};
      const targetUserId = cleanStr(p.userId ?? p.targetUserId);
      if (!targetUserId) {
        return jsonResponse({ error: 'Target user ID is required.' }, 400);
      }

      const { data: target, error: targetErr } = await adminClient
        .from('profiles')
        .select(PROFILE_COLUMNS)
        .eq('id', targetUserId)
        .maybeSingle();

      if (targetErr || !target) {
        return jsonResponse({ error: 'Target user account not found.' }, 404);
      }

      if (String(target.email || '').toLowerCase() === PROTECTED_SUPER_ADMIN_EMAIL && action !== 'reset_permissions') {
        return jsonResponse({ error: 'Primary Super Admin always retains full system permissions and cannot be restricted.' }, 400);
      }
      if (!isSuperAdmin && (target.role === 'super_admin' || target.role === 'dept_admin')) {
        return jsonResponse({ error: 'Forbidden: Department Admin cannot modify permissions of Super Admin or Department Admin accounts.' }, 403);
      }
      if (target.id === caller.id && !isSuperAdmin) {
        return jsonResponse({ error: 'Forbidden: You cannot modify your own permissions.' }, 403);
      }

      const prevPreset = cleanStr(target.permission_preset || target.role);
      const prevPerms = resolveEffectivePermissions(target);

      let nextPreset = cleanStr(p.preset || p.permissionPreset || target.permission_preset || target.role);
      let requestedPerms: Record<string, unknown> | null = (p.permissions && typeof p.permissions === 'object') ? p.permissions : null;
      let auditAction = 'UPDATE_PERMISSIONS';
      let summaryText = '';

      if (action === 'apply_preset') {
        nextPreset = cleanStr(p.preset || p.permissionPreset);
        requestedPerms = getPresetPermissions(nextPreset === 'custom' ? target.role : nextPreset);
        auditAction = 'APPLY_PRESET';
        summaryText = `Applied preset "${nextPreset}"`;
      } else if (action === 'copy_permissions') {
        const sourceUserId = cleanStr(p.sourceUserId);
        if (!sourceUserId) {
          return jsonResponse({ error: 'Source user ID is required to copy permissions.' }, 400);
        }
        const { data: sourceUser } = await adminClient
          .from('profiles')
          .select(PROFILE_COLUMNS)
          .eq('id', sourceUserId)
          .maybeSingle();
        if (!sourceUser) {
          return jsonResponse({ error: 'Source user account not found.' }, 404);
        }
        nextPreset = 'custom';
        requestedPerms = resolveEffectivePermissions(sourceUser);
        auditAction = 'COPY_PERMISSIONS';
        summaryText = `Copied permissions from ${sourceUser.full_name} (${sourceUser.username || sourceUser.email})`;
      } else if (action === 'reset_permissions') {
        nextPreset = target.role;
        requestedPerms = getPresetPermissions(target.role);
        auditAction = 'RESET_DEFAULT_PERMISSIONS';
        summaryText = `Reset permissions to role default (${target.role})`;
      } else if (action === 'revoke_permissions') {
        nextPreset = 'custom';
        requestedPerms = emptyPermissionsMap();
        auditAction = 'REVOKE_CUSTOM_PERMISSIONS';
        summaryText = 'Revoked all custom/write/module permissions';
      } else {
        auditAction = 'UPDATE_PERMISSIONS';
        summaryText = `Updated individual permissions (Preset: ${nextPreset})`;
      }

      const resolved = sanitizePermissionsAssignment({
        targetRole: target.role,
        targetEmail: target.email,
        requestedPreset: nextPreset,
        requestedPermissions: requestedPerms,
        caller,
      });

      if (!resolved.ok) {
        return jsonResponse({ error: resolved.error }, resolved.status);
      }

      const hasCustomFlag = action === 'reset_permissions'
        ? false
        : (action === 'revoke_permissions' ? true : resolved.hasCustom);
      const nowIso = new Date().toISOString();
      const adminDisplayName = caller.full_name || caller.username || caller.email || '';

      const { data: updatedUser, error: updErr } = await adminClient
        .from('profiles')
        .update({
          permission_preset: resolved.preset,
          permissions: resolved.permissions,
          has_custom_permissions: hasCustomFlag,
          permissions_updated_at: nowIso,
          permissions_updated_by: caller.id,
          permissions_updated_by_name: adminDisplayName,
          updated_at: nowIso,
        })
        .eq('id', target.id)
        .select(PROFILE_COLUMNS)
        .single();

      if (updErr) {
        return jsonResponse({ error: updErr.message }, 500);
      }

      const enabledCount = PERMISSION_KEYS.filter((k) => Boolean(resolved.permissions[k])).length;
      await writePermissionAuditLog(adminClient, {
        caller,
        target,
        action: auditAction,
        previousPreset: prevPreset,
        newPreset: resolved.preset,
        previousPermissions: prevPerms,
        newPermissions: resolved.permissions,
        summary: `${summaryText} (${enabledCount}/${PERMISSION_KEYS.length} enabled).`,
      });

      await writeAuditLog(
        adminClient,
        caller,
        auditAction,
        `${summaryText} for ${target.full_name} (${target.username || target.email})`,
      );

      return jsonResponse({
        user: updatedUser,
        message: `${summaryText} for ${target.full_name}.`,
      });
    }

    return jsonResponse({ error: `Unsupported action: ${action}` }, 400);
  } catch (err) {
    console.error('admin-user-management unexpected error:', err);
    return jsonResponse({ error: 'An unexpected server error occurred while managing the user account. Please try again.' }, 500);
  }
});
