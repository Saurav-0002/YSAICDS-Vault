import { VaultDB } from './db.js?v=49';
import { Auth } from './auth.js?v=48';
import {
  PERMISSION_PRESETS,
  PERMISSION_KEYS,
  resolveEffectivePermissions,
  summarizePermissions,
  getPresetLabel,
  renderPermissionConfiguratorHtml,
  bindPermissionConfigurator
} from './permissions.js?v=2';

const ROLE_LABELS = {
  super_admin: 'Super Admin',
  dept_admin: 'Department Admin',
  faculty: 'Faculty',
  staff: 'Staff',
  read_only: 'Read Only',
  student: 'Student'
};

export function escHtml(val) {
  return String(val ?? '')
    .replace(/&/g, '&amp;')
    .replace(/</g, '&lt;')
    .replace(/>/g, '&gt;')
    .replace(/"/g, '&quot;')
    .replace(/'/g, '&#39;');
}

function safeUiErrorMessage(err, fallback = 'Operation failed. Please try again.') {
  const raw = typeof err === 'string' ? err : (err?.message || '');
  const trimmed = String(raw || '').split('\n')[0].trim();
  if (!trimmed) return fallback;
  if (/is not a function|cannot read propert|undefined is not|referenceerror|syntaxerror|typeerror/i.test(trimmed)) {
    return fallback;
  }
  return trimmed.length > 240 ? `${trimmed.slice(0, 237)}...` : trimmed;
}

function showModalInlineError(el, message) {
  if (!el) return;
  el.textContent = message;
  el.classList.remove('d-none');
}

function clearModalInlineError(el) {
  if (!el) return;
  el.textContent = '';
  el.classList.add('d-none');
}

function roleBadgeClass(role) {
  switch (role) {
    case 'super_admin': return 'badge-danger';
    case 'dept_admin': return 'badge-warning';
    case 'faculty': return 'badge-primary';
    case 'staff': return 'badge-info';
    case 'student': return 'badge-success';
    default: return 'badge-secondary';
  }
}

function formatDateShort(iso) {
  if (!iso) return '-';
  try {
    return new Date(iso).toLocaleDateString(undefined, { year: 'numeric', month: 'short', day: 'numeric' });
  } catch (_) {
    return '-';
  }
}

function formatDateTimeShort(iso) {
  if (!iso) return '-';
  try {
    return new Date(iso).toLocaleString(undefined, {
      year: 'numeric', month: 'short', day: 'numeric', hour: '2-digit', minute: '2-digit'
    });
  } catch (_) {
    return '-';
  }
}

function renderLinkedBadge(u) {
  if (u.linkedFacultyId) return `<span class="badge badge-primary" style="font-size:0.72rem;">Faculty: ${escHtml(u.linkedFacultyId)}</span>`;
  if (u.linkedStaffId) return `<span class="badge badge-info" style="font-size:0.72rem;">Staff: ${escHtml(u.linkedStaffId)}</span>`;
  if (u.linkedStudentRegNo) return `<span class="badge badge-success" style="font-size:0.72rem;">Student: ${escHtml(u.linkedStudentRegNo)}</span>`;
  if (u.employeeId) return `<span class="badge badge-secondary" style="font-size:0.72rem;">Emp ID: ${escHtml(u.employeeId)}</span>`;
  return '<span class="text-muted" style="font-size:0.78rem;">Directory Unlinked</span>';
}

function renderAssignedPermissionsSummary(u) {
  const effective = resolveEffectivePermissions(u);
  const summary = summarizePermissions(effective, u.role);
  const presetLabel = u.hasCustomPermissions ? 'Custom Access' : getPresetLabel(u.permissionPreset || u.role).split('–')[0].trim();
  const badgeClass = u.role === 'super_admin'
    ? 'badge-danger'
    : (u.hasCustomPermissions ? 'badge-warning' : (u.role === 'read_only' ? 'badge-secondary' : 'badge-info'));
  return `
    <div>
      <span class="badge ${badgeClass}" style="font-size:0.72rem;">${escHtml(presetLabel)}</span>
      ${u.hasCustomPermissions ? '<span class="badge badge-primary" style="font-size:0.68rem; margin-left:0.2rem;">CUSTOM</span>' : ''}
    </div>
    <div class="text-muted" style="font-size:0.75rem; margin-top:0.2rem;">
      <strong>${summary.enabled}/${summary.total}</strong> permissions
    </div>
  `;
}

function renderUsersRows(users, session, activeTab = 'users') {
  if (!users.length) {
    return `<tr><td colspan="6" class="text-center text-muted" style="padding:2rem;">No user accounts match your search/filter criteria.</td></tr>`;
  }
  const isSuperAdmin = session.role === 'super_admin';
  const canManageUsers = isSuperAdmin || Auth.hasPermission('admin.users.manage');
  const canManagePerms = isSuperAdmin || Auth.hasPermission('admin.permissions.manage');

  return users.map(u => {
    const isProtectedPrimary = String(u.email || '').toLowerCase() === 'saurabhsharma7707@gmail.com';
    const isSelf = u.id === session.id;
    const canDelete = isSuperAdmin && !isProtectedPrimary && !isSelf;
    const canEditTargetPerms = canManagePerms && (isSuperAdmin || (!['super_admin', 'dept_admin'].includes(u.role) && !isSelf));
    const permUpdatedMeta = u.permissionsUpdatedAt
      ? `${formatDateShort(u.permissionsUpdatedAt)}${u.permissionsUpdatedByName ? ` • ${u.permissionsUpdatedByName}` : ''}`
      : formatDateShort(u.createdAt);

    return `
      <tr>
        <td>
          <div class="font-semibold" style="font-family: monospace; color: var(--primary);">${escHtml(u.username || u.email)}</div>
          <div style="margin-top:0.2rem;">${renderLinkedBadge(u)}</div>
        </td>
        <td>
          <div class="font-semibold">${escHtml(u.name)}</div>
          <div class="text-muted" style="font-size:0.78rem;">${escHtml(u.email)}</div>
          ${u.department || u.designation ? `<div class="text-muted" style="font-size:0.74rem;">${escHtml([u.designation, u.department].filter(Boolean).join(' • '))}</div>` : ''}
        </td>
        <td>
          <span class="badge ${roleBadgeClass(u.role)}">${escHtml(ROLE_LABELS[u.role] || String(u.role || '').toUpperCase())}</span>
          <div style="margin-top:0.25rem;">
            <span class="badge ${u.status === 'active' ? 'badge-success' : 'badge-danger'}" style="font-size:0.68rem;">
              ${u.status === 'active' ? 'ACTIVE' : 'INACTIVE'}
            </span>
          </div>
        </td>
        <td>${renderAssignedPermissionsSummary(u)}</td>
        <td style="font-size:0.78rem; white-space:nowrap;">${escHtml(permUpdatedMeta)}</td>
        <td class="text-right">
          <div class="flex gap-1 justify-end flex-wrap">
            ${canEditTargetPerms ? `
              <button class="btn btn-primary btn-sm um-perm-btn" data-id="${escHtml(u.id)}" title="Configure / Edit Permissions">
                <i class="fas fa-sliders-h"></i>${activeTab === 'permissions' ? ' Configure' : ''}
              </button>
              ${!isProtectedPrimary ? `
                <button class="btn btn-secondary btn-sm um-copy-perm-btn" data-id="${escHtml(u.id)}" title="Copy Permissions from Another User">
                  <i class="fas fa-copy"></i>
                </button>
                <button class="btn btn-secondary btn-sm um-reset-perm-btn" data-id="${escHtml(u.id)}" title="Reset to Default Role Permissions">
                  <i class="fas fa-undo"></i>
                </button>
                <button class="btn btn-warning btn-sm um-revoke-perm-btn" data-id="${escHtml(u.id)}" title="Revoke All Custom Permissions">
                  <i class="fas fa-ban"></i>
                </button>
              ` : ''}
              <button class="btn btn-secondary btn-sm um-perm-history-btn" data-id="${escHtml(u.id)}" title="View Permission History">
                <i class="fas fa-history"></i>
              </button>
            ` : ''}
            ${activeTab !== 'permissions' ? `
              <button class="btn btn-secondary btn-sm um-view-btn" data-id="${escHtml(u.id)}" title="View Account Profile">
                <i class="fas fa-id-card"></i>
              </button>
              ${canManageUsers ? `
                <button class="btn btn-secondary btn-sm um-edit-btn" data-id="${escHtml(u.id)}" title="Edit Account & Role">
                  <i class="fas fa-user-edit"></i>
                </button>
                ${!isProtectedPrimary && !isSelf ? `
                  <button class="btn btn-secondary btn-sm um-toggle-btn" data-id="${escHtml(u.id)}" title="${u.status === 'active' ? 'Deactivate Account' : 'Activate Account'}">
                    <i class="fas ${u.status === 'active' ? 'fa-user-slash' : 'fa-user-check'}"></i>
                  </button>
                ` : ''}
                <button class="btn btn-secondary btn-sm um-invite-btn" data-id="${escHtml(u.id)}" title="Send Invitation Email">
                  <i class="fas fa-envelope-open-text"></i>
                </button>
                <button class="btn btn-secondary btn-sm um-reset-btn" data-id="${escHtml(u.id)}" title="Reset or Set Password">
                  <i class="fas fa-key"></i>
                </button>
              ` : ''}
              ${canDelete ? `
                <button class="btn btn-danger btn-sm um-delete-btn" data-id="${escHtml(u.id)}" title="Delete Login Account">
                  <i class="fas fa-trash-alt"></i>
                </button>
              ` : ''}
            ` : ''}
          </div>
        </td>
      </tr>
    `;
  }).join('');
}

export async function renderUserManagementView(session) {
  let users = [];
  let loadError = '';
  try {
    users = await VaultDB.listSystemUsers();
  } catch (err) {
    loadError = err?.message || 'Unable to load users from server.';
    try {
      users = await VaultDB.getAll('users');
    } catch (_) {}
  }

  window.__vaultUsersCache = users;

  const total = users.length;
  const activeCount = users.filter(u => u.status === 'active').length;
  const customPermCount = users.filter(u => u.hasCustomPermissions).length;
  const facultyCount = users.filter(u => u.role === 'faculty').length;
  const staffCount = users.filter(u => u.role === 'staff').length;
  const studentCount = users.filter(u => u.role === 'student').length;
  const isSuperAdmin = session.role === 'super_admin';
  const canManageUsers = isSuperAdmin || Auth.hasPermission('admin.users.manage');
  const canManagePerms = isSuperAdmin || Auth.hasPermission('admin.permissions.manage');
  const initialTab = (!canManageUsers && canManagePerms)
    ? 'permissions'
    : (window.__vaultUmActiveTab === 'permissions' && canManagePerms ? 'permissions' : 'users');
  window.__vaultUmActiveTab = initialTab;

  return `
    <div class="panel animate-fade-in">
      <div class="panel-header flex-wrap gap-2">
        <div>
          <h3 class="panel-title"><i class="fas fa-users-cog"></i> User Account &amp; Permission Management</h3>
          <p class="text-muted" style="font-size:0.85rem; margin-top:0.25rem;">
            Create accounts and customize granular module &amp; action permissions per user across Web &amp; Android.
          </p>
        </div>
        <div class="flex gap-2 flex-wrap">
          ${canManageUsers ? `
            <button class="btn btn-primary btn-sm um-quick-create" data-role="faculty">
              <i class="fas fa-chalkboard-teacher"></i> Create Faculty Account
            </button>
            <button class="btn btn-secondary btn-sm um-quick-create" data-role="staff">
              <i class="fas fa-user-shield"></i> Create Staff Account
            </button>
            <button class="btn btn-secondary btn-sm um-quick-create" data-role="student">
              <i class="fas fa-user-graduate"></i> Create Student Account
            </button>
            <button id="um-add-generic-btn" class="btn btn-secondary btn-sm">
              <i class="fas fa-plus"></i> Other Role
            </button>
          ` : ''}
          ${canManagePerms ? `
            <button id="um-global-perm-history-btn" class="btn btn-secondary btn-sm">
              <i class="fas fa-history"></i> Permission Audit History
            </button>
          ` : ''}
        </div>
      </div>

      ${loadError ? `
        <div class="badge badge-warning" style="display:block; margin-top:0.75rem; padding:0.65rem 0.9rem; white-space:normal;">
          <i class="fas fa-exclamation-triangle"></i> Edge Function warning: ${escHtml(loadError)}
        </div>
      ` : ''}

      <div class="dashboard-grid" style="margin-top:1.25rem; grid-template-columns: repeat(auto-fit, minmax(140px, 1fr));">
        <div class="widget-card">
          <div class="widget-info"><span class="widget-title">Total Users</span><span class="widget-value">${total}</span></div>
          <div class="widget-icon primary"><i class="fas fa-users"></i></div>
        </div>
        <div class="widget-card">
          <div class="widget-info"><span class="widget-title">Active</span><span class="widget-value">${activeCount}</span></div>
          <div class="widget-icon success"><i class="fas fa-user-check"></i></div>
        </div>
        <div class="widget-card">
          <div class="widget-info"><span class="widget-title">Custom Permissions</span><span class="widget-value">${customPermCount}</span></div>
          <div class="widget-icon warning"><i class="fas fa-sliders-h"></i></div>
        </div>
        <div class="widget-card">
          <div class="widget-info"><span class="widget-title">Faculty Users</span><span class="widget-value">${facultyCount}</span></div>
          <div class="widget-icon info"><i class="fas fa-user-tie"></i></div>
        </div>
        <div class="widget-card">
          <div class="widget-info"><span class="widget-title">Staff Users</span><span class="widget-value">${staffCount}</span></div>
          <div class="widget-icon secondary"><i class="fas fa-id-badge"></i></div>
        </div>
        <div class="widget-card">
          <div class="widget-info"><span class="widget-title">Student Users</span><span class="widget-value">${studentCount}</span></div>
          <div class="widget-icon primary"><i class="fas fa-graduation-cap"></i></div>
        </div>
      </div>

      <div class="um-tabs-bar">
        ${canManageUsers ? `
          <button type="button" class="um-tab-btn ${initialTab === 'users' ? 'active' : ''}" data-um-tab="users">
            <i class="fas fa-users"></i> User Accounts Directory
          </button>
        ` : ''}
        ${canManagePerms ? `
          <button type="button" class="um-tab-btn ${initialTab === 'permissions' ? 'active' : ''}" data-um-tab="permissions">
            <i class="fas fa-user-lock"></i> Manage Permissions (65 Controls)
          </button>
        ` : ''}
      </div>

      <div class="flex gap-2 flex-wrap align-center" style="margin-top:1rem; background:var(--background); padding:0.9rem; border-radius:var(--radius-md);">
        <div style="flex:2; min-width:210px; position:relative;">
          <input type="text" id="um-search-input" class="form-control" placeholder="Search Name, Username, Employee ID, Reg No, or Email..." style="padding-left:2.2rem;">
          <i class="fas fa-search" style="position:absolute; left:0.8rem; top:50%; transform:translateY(-50%); color:var(--text-muted);"></i>
        </div>
        <select id="um-role-filter" class="form-control" style="flex:1; min-width:140px; padding-left:0.9rem;">
          <option value="">All Account Types</option>
          ${isSuperAdmin ? '<option value="super_admin">Super Admin</option>' : ''}
          ${isSuperAdmin ? '<option value="dept_admin">Department Admin</option>' : ''}
          <option value="faculty">Faculty</option>
          <option value="staff">Staff</option>
          <option value="read_only">Read Only</option>
          <option value="student">Student</option>
        </select>
        <select id="um-status-filter" class="form-control" style="flex:1; min-width:130px; padding-left:0.9rem;">
          <option value="">All Statuses</option>
          <option value="active">Active</option>
          <option value="inactive">Inactive</option>
        </select>
        <select id="um-perm-filter" class="form-control" style="flex:1; min-width:170px; padding-left:0.9rem;">
          <option value="">All Permission Profiles</option>
          <option value="custom_only">Custom Permissions Only</option>
          <option value="has_write">Has Write / Edit / Delete Access</option>
          <option value="phd_access">Has PhD Module Access</option>
          <option value="phd_edit">Can Add / Edit PhD Scholars</option>
          <option value="student_edit">Can Add / Edit Students</option>
          <option value="vault_delete">Can Delete Documents</option>
          <option value="admin_manage">Has User / Permission Admin</option>
        </select>
      </div>

      <div class="table-container" style="margin-top:1rem;">
        <table class="data-table">
          <thead>
            <tr>
              <th>Employee ID / Reg No</th>
              <th>User Name &amp; Dept</th>
              <th>Account Type &amp; Status</th>
              <th>Assigned Permissions</th>
              <th>Last Updated</th>
              <th class="text-right">Actions</th>
            </tr>
          </thead>
          <tbody id="um-users-tbody">
            ${renderUsersRows(users, session, initialTab)}
          </tbody>
        </table>
      </div>
    </div>
  `;
}

export async function bindUserManagementEvents(appController, UI) {
  const session = Auth.getCurrentSession();
  if (!session) return;
  const isSuperAdmin = session.role === 'super_admin';
  const canManagePerms = isSuperAdmin || Auth.hasPermission('admin.permissions.manage');

  const getFilteredUsers = () => {
    const q = (document.getElementById('um-search-input')?.value || '').toLowerCase().trim();
    const roleFilter = document.getElementById('um-role-filter')?.value || '';
    const statusFilter = document.getElementById('um-status-filter')?.value || '';
    const permFilter = document.getElementById('um-perm-filter')?.value || '';
    const all = window.__vaultUsersCache || [];
    return all.filter(u => {
      if (roleFilter && u.role !== roleFilter) return false;
      if (statusFilter && u.status !== statusFilter) return false;
      if (permFilter) {
        const eff = resolveEffectivePermissions(u);
        if (permFilter === 'custom_only' && !u.hasCustomPermissions) return false;
        if (permFilter === 'has_write' && !(eff['students.edit'] || eff['phd.edit'] || eff['faculty.edit'] || eff['staff.edit'] || eff['vault.upload'] || eff['vault.delete'])) return false;
        if (permFilter === 'phd_access' && !eff['phd.view']) return false;
        if (permFilter === 'phd_edit' && !(eff['phd.add'] || eff['phd.edit'] || eff['phd.delete'])) return false;
        if (permFilter === 'student_edit' && !(eff['students.add'] || eff['students.edit'] || eff['students.delete'])) return false;
        if (permFilter === 'vault_delete' && !(eff['vault.delete'] || eff['phd.docs.delete'] || eff['students.docs.delete'])) return false;
        if (permFilter === 'admin_manage' && !(eff['admin.users.manage'] || eff['admin.permissions.manage'])) return false;
      }
      if (!q) return true;
      return [
        u.name,
        u.username,
        u.email,
        u.employeeId,
        u.linkedFacultyId,
        u.linkedStaffId,
        u.linkedStudentRegNo,
        u.department,
        u.designation,
        u.permissionPreset
      ].some(v => String(v || '').toLowerCase().includes(q));
    });
  };

  const refreshTableOnly = () => {
    const tbody = document.getElementById('um-users-tbody');
    if (tbody) {
      const tab = window.__vaultUmActiveTab || 'users';
      tbody.innerHTML = renderUsersRows(getFilteredUsers(), session, tab);
      bindRowButtons();
    }
  };

  document.querySelectorAll('[data-um-tab]').forEach(btn => {
    btn.onclick = () => {
      const nextTab = btn.getAttribute('data-um-tab') || 'users';
      window.__vaultUmActiveTab = nextTab;
      document.querySelectorAll('[data-um-tab]').forEach(b => b.classList.toggle('active', b === btn));
      refreshTableOnly();
    };
  });

  ['um-search-input', 'um-role-filter', 'um-status-filter', 'um-perm-filter'].forEach(id => {
    const el = document.getElementById(id);
    if (el) {
      el.addEventListener(id === 'um-search-input' ? 'input' : 'change', refreshTableOnly);
    }
  });

  const openCreateAccountModal = async (initialRole = 'faculty') => {
    let facultyList = [];
    let staffList = [];
    let studentList = [];
    try {
      [facultyList, staffList, studentList] = await Promise.all([
        VaultDB.getAll('faculty').catch(() => []),
        VaultDB.getAll('staff').catch(() => []),
        VaultDB.getAll('students').catch(() => [])
      ]);
    } catch (_) {}

    const existingUsers = window.__vaultUsersCache || [];
    const linkedFacIds = new Set(existingUsers.map(u => String(u.linkedFacultyId || '').toLowerCase()).filter(Boolean));
    const linkedStaffIds = new Set(existingUsers.map(u => String(u.linkedStaffId || '').toLowerCase()).filter(Boolean));
    const linkedStuRegs = new Set(existingUsers.map(u => String(u.linkedStudentRegNo || '').toLowerCase()).filter(Boolean));

    const allowedRoles = isSuperAdmin
      ? ['faculty', 'staff', 'student', 'dept_admin', 'read_only', 'super_admin']
      : ['faculty', 'staff', 'student', 'read_only'];

    const roleOptionsHtml = allowedRoles.map(r =>
      `<option value="${r}" ${r === initialRole ? 'selected' : ''}>${escHtml(ROLE_LABELS[r])}</option>`
    ).join('');

    const bodyHtml = `
      <form id="um-create-form" class="flex flex-column gap-2">
        <div class="form-group">
          <label class="form-label">Account Role *</label>
          <select id="um-c-role" class="form-control" style="padding-left:0.9rem;">${roleOptionsHtml}</select>
        </div>

        <div id="um-c-directory-picker-wrap" class="form-group">
          <label class="form-label" id="um-c-picker-label">Link Existing Record (Optional Auto-Fill)</label>
          <select id="um-c-picker" class="form-control" style="padding-left:0.9rem;">
            <option value="">-- Select record or enter manually --</option>
          </select>
        </div>

        <div class="grid-2" style="display:grid; grid-template-columns:1fr 1fr; gap:0.75rem;">
          <div class="form-group" id="um-c-id-wrap">
            <label class="form-label" id="um-c-id-label">Employee ID *</label>
            <input type="text" id="um-c-id" class="form-control" placeholder="e.g. SU5147" style="padding-left:0.9rem;" required>
          </div>
          <div class="form-group">
            <label class="form-label">Login Username (Auto-Populated)</label>
            <input type="text" id="um-c-username" class="form-control" readonly style="padding-left:0.9rem; background:var(--background); font-family:monospace; font-weight:700;">
          </div>
        </div>

        <div class="grid-2" style="display:grid; grid-template-columns:1fr 1fr; gap:0.75rem;">
          <div class="form-group">
            <label class="form-label">Full Name *</label>
            <input type="text" id="um-c-name" class="form-control" placeholder="Full Name" style="padding-left:0.9rem;" required>
          </div>
          <div class="form-group">
            <label class="form-label">Official Email (For Invite &amp; Recovery) *</label>
            <input type="email" id="um-c-email" class="form-control" placeholder="official@shooliniuniversity.com" style="padding-left:0.9rem;" required>
          </div>
        </div>

        <div class="grid-2" id="um-c-dept-row" style="display:grid; grid-template-columns:1fr 1fr; gap:0.75rem;">
          <div class="form-group">
            <label class="form-label">Mobile Number</label>
            <input type="text" id="um-c-mobile" class="form-control" placeholder="Optional" style="padding-left:0.9rem;">
          </div>
          <div class="form-group">
            <label class="form-label" id="um-c-dept-label">Department</label>
            <input type="text" id="um-c-department" class="form-control" value="YSAICDS" style="padding-left:0.9rem;">
          </div>
        </div>

        <div id="um-c-fac-extra" class="grid-2" style="display:grid; grid-template-columns:1fr 1fr; gap:0.75rem;">
          <div class="form-group">
            <label class="form-label">Designation</label>
            <input type="text" id="um-c-designation" class="form-control" placeholder="e.g. Assistant Professor" style="padding-left:0.9rem;">
          </div>
          <div class="form-group">
            <label class="form-label">Qualification</label>
            <input type="text" id="um-c-qualification" class="form-control" placeholder="e.g. Ph.D" style="padding-left:0.9rem;">
          </div>
          <div class="form-group">
            <label class="form-label">Faculty Type</label>
            <input type="text" id="um-c-faculty-type" class="form-control" placeholder="Regular / Adjunct" style="padding-left:0.9rem;">
          </div>
          <div class="form-group">
            <label class="form-label">Specialization</label>
            <input type="text" id="um-c-specialization" class="form-control" placeholder="e.g. AI / ML" style="padding-left:0.9rem;">
          </div>
        </div>

        <div id="um-c-student-extra" class="d-none" style="background:var(--background); padding:0.7rem; border-radius:var(--radius-sm); font-size:0.84rem;">
          <strong>Linked Student Info:</strong> <span id="um-c-student-meta">Select an existing student record above or enter exact Registration Number.</span>
        </div>

        <div class="grid-2" style="display:grid; grid-template-columns:1fr 1fr; gap:0.75rem;">
          <div class="form-group">
            <label class="form-label">Credential Setup Mode</label>
            <select id="um-c-setup-mode" class="form-control" style="padding-left:0.9rem;">
              <option value="password">Set Initial Password Now</option>
              <option value="invite">Send Official Invitation Email</option>
            </select>
          </div>
          <div class="form-group">
            <label class="form-label">Account Status</label>
            <select id="um-c-status" class="form-control" style="padding-left:0.9rem;">
              <option value="active">Active</option>
              <option value="inactive">Inactive</option>
            </select>
          </div>
        </div>

        <div id="um-c-password-wrap" class="form-group">
          <label class="form-label">Initial Password (Min 6 characters) *</label>
          <div class="input-wrapper">
            <input type="password" id="um-c-password" class="form-control has-toggle" placeholder="Minimum 6 characters" style="padding-left:0.9rem;">
            <button type="button" class="password-toggle-btn um-toggle-input-pwd" data-target="um-c-password" title="Show password">
              <i class="fas fa-eye"></i>
            </button>
          </div>
          <label style="display:flex; align-items:center; gap:0.45rem; font-size:0.8rem; margin-top:0.45rem; cursor:pointer;">
            <input type="checkbox" id="um-c-send-reset-check"> Also send password setup/reset instructions to official email
          </label>
        </div>

        ${canManagePerms ? `
          <div class="form-group" style="margin-top:0.35rem;">
            <label class="form-label" style="display:flex; align-items:center; gap:0.45rem;">
              <i class="fas fa-user-lock text-primary"></i>
              <span>Configure User Permissions</span>
            </label>
            <div id="um-c-perm-container">
              ${renderPermissionConfiguratorHtml({
                idPrefix: 'um-c-perm',
                targetRole: initialRole,
                preset: initialRole,
                callerSession: session,
                expandFirst: false
              })}
            </div>
          </div>
        ` : ''}

        <div id="um-c-error" class="d-none" role="alert" style="background:#fef2f2; border:1px solid #fecaca; color:#b91c1c; padding:0.65rem 0.85rem; border-radius:var(--radius-sm); font-size:0.84rem; font-weight:500;"></div>

        <div class="flex justify-end gap-2" style="margin-top:0.9rem;">
          <button type="button" class="btn btn-secondary" id="um-c-cancel">Cancel</button>
          <button type="submit" class="btn btn-primary" id="um-c-submit">
            <i class="fas fa-user-plus"></i> Create Account
          </button>
        </div>
      </form>
    `;

    UI.openModal('Create Synchronized User Account', bodyHtml);
    document.getElementById('um-c-cancel').onclick = () => UI.closeModal();

    const errBox = document.getElementById('um-c-error');
    const roleSel = document.getElementById('um-c-role');
    const pickerWrap = document.getElementById('um-c-directory-picker-wrap');
    const picker = document.getElementById('um-c-picker');
    const pickerLabel = document.getElementById('um-c-picker-label');
    const idLabel = document.getElementById('um-c-id-label');
    const idInput = document.getElementById('um-c-id');
    const usernameInput = document.getElementById('um-c-username');
    const nameInput = document.getElementById('um-c-name');
    const emailInput = document.getElementById('um-c-email');
    const mobileInput = document.getElementById('um-c-mobile');
    const deptInput = document.getElementById('um-c-department');
    const desigInput = document.getElementById('um-c-designation');
    const qualInput = document.getElementById('um-c-qualification');
    const facTypeInput = document.getElementById('um-c-faculty-type');
    const specInput = document.getElementById('um-c-specialization');
    const facExtra = document.getElementById('um-c-fac-extra');
    const stuExtra = document.getElementById('um-c-student-extra');
    const stuMeta = document.getElementById('um-c-student-meta');
    const deptRow = document.getElementById('um-c-dept-row');
    const setupSel = document.getElementById('um-c-setup-mode');
    const pwdWrap = document.getElementById('um-c-password-wrap');
    const pwdInput = document.getElementById('um-c-password');
    const permContainer = document.getElementById('um-c-perm-container');
    const permController = permContainer
      ? bindPermissionConfigurator(permContainer, {
          idPrefix: 'um-c-perm',
          targetRole: initialRole,
          callerSession: session
        })
      : null;

    document.querySelectorAll('.um-toggle-input-pwd').forEach(btn => {
      btn.onclick = () => {
        const target = document.getElementById(btn.getAttribute('data-target'));
        if (!target) return;
        const hidden = target.type === 'password';
        target.type = hidden ? 'text' : 'password';
        const icon = btn.querySelector('i');
        if (icon) icon.className = hidden ? 'fas fa-eye-slash' : 'fas fa-eye';
      };
    });

    const syncUsernamePreview = () => {
      const r = roleSel.value;
      if (r === 'super_admin') {
        usernameInput.value = idInput.value.trim() || emailInput.value.trim();
      } else {
        usernameInput.value = idInput.value.trim();
      }
    };

    const syncRoleUi = () => {
      const r = roleSel.value;
      idInput.value = '';
      nameInput.value = '';
      emailInput.value = '';
      mobileInput.value = '';
      desigInput.value = '';
      qualInput.value = '';
      facTypeInput.value = '';
      specInput.value = '';

      facExtra.classList.toggle('d-none', r !== 'faculty');
      stuExtra.classList.toggle('d-none', r !== 'student');
      deptRow.classList.toggle('d-none', r === 'student');

      if (r === 'faculty') {
        pickerWrap.classList.remove('d-none');
        pickerLabel.innerText = 'Select Existing Faculty Member (or enter new ID below)';
        idLabel.innerText = 'Faculty ID / Employee ID *';
        idInput.placeholder = 'e.g. SU5147';
        idInput.required = true;
        picker.innerHTML = `<option value="">-- Choose existing Faculty record --</option>` +
          facultyList.map(f => {
            const hasAcc = linkedFacIds.has(String(f.facultyId || '').toLowerCase());
            return `<option value="${escHtml(f.facultyId)}" ${hasAcc ? 'disabled' : ''}>${escHtml(f.facultyId)} — ${escHtml(f.name)}${hasAcc ? ' (Account exists)' : ''}</option>`;
          }).join('');
      } else if (r === 'staff') {
        pickerWrap.classList.remove('d-none');
        pickerLabel.innerText = 'Select Existing Staff Member (or enter new ID below)';
        idLabel.innerText = 'Staff ID / Employee ID *';
        idInput.placeholder = 'e.g. SU6201';
        idInput.required = true;
        picker.innerHTML = `<option value="">-- Choose existing Staff record --</option>` +
          staffList.map(s => {
            const hasAcc = linkedStaffIds.has(String(s.staffId || '').toLowerCase());
            return `<option value="${escHtml(s.staffId)}" ${hasAcc ? 'disabled' : ''}>${escHtml(s.staffId)} — ${escHtml(s.name)}${hasAcc ? ' (Account exists)' : ''}</option>`;
          }).join('');
      } else if (r === 'student') {
        pickerWrap.classList.remove('d-none');
        pickerLabel.innerText = 'Select Existing Student Record (Required Association) *';
        idLabel.innerText = 'Student Registration Number *';
        idInput.placeholder = 'e.g. 24BCA001';
        idInput.required = true;
        stuMeta.innerText = 'Select an existing student record above or enter exact Registration Number.';
        picker.innerHTML = `<option value="">-- Choose existing Student record --</option>` +
          studentList.map(st => {
            const hasAcc = linkedStuRegs.has(String(st.regNo || '').toLowerCase());
            return `<option value="${escHtml(st.regNo)}" ${hasAcc ? 'disabled' : ''}>${escHtml(st.regNo)} — ${escHtml(st.name)} (${escHtml(st.type || '')} ${escHtml(st.programme || '')})${hasAcc ? ' (Account exists)' : ''}</option>`;
          }).join('');
      } else if (r === 'dept_admin') {
        pickerWrap.classList.add('d-none');
        idLabel.innerText = 'Employee ID *';
        idInput.placeholder = 'e.g. SU5001';
        idInput.required = true;
      } else if (r === 'read_only') {
        pickerWrap.classList.add('d-none');
        idLabel.innerText = 'Assigned Login Username *';
        idInput.placeholder = 'e.g. auditor_01';
        idInput.required = true;
      } else {
        pickerWrap.classList.add('d-none');
        idLabel.innerText = 'Assigned Username (Optional, defaults to Email)';
        idInput.placeholder = 'Optional custom username';
        idInput.required = false;
      }
      syncUsernamePreview();
    };

    picker.onchange = () => {
      const val = picker.value;
      const r = roleSel.value;
      if (!val) return;
      if (r === 'faculty') {
        const f = facultyList.find(x => x.facultyId === val);
        if (f) {
          idInput.value = f.facultyId || '';
          nameInput.value = f.name || '';
          emailInput.value = f.email || '';
          mobileInput.value = f.mobile || '';
          deptInput.value = f.department || 'YSAICDS';
          desigInput.value = f.designation || '';
          qualInput.value = f.qualification || '';
          facTypeInput.value = f.facultyType || '';
          specInput.value = f.specialization || '';
        }
      } else if (r === 'staff') {
        const s = staffList.find(x => x.staffId === val);
        if (s) {
          idInput.value = s.staffId || '';
          nameInput.value = s.name || '';
          emailInput.value = s.email || '';
          mobileInput.value = s.mobile || '';
          deptInput.value = s.department || 'YSAICDS';
          desigInput.value = s.designation || '';
        }
      } else if (r === 'student') {
        const st = studentList.find(x => x.regNo === val);
        if (st) {
          idInput.value = st.regNo || '';
          nameInput.value = st.name || '';
          emailInput.value = st.email || '';
          mobileInput.value = st.mobile || '';
          stuMeta.innerHTML = `${escHtml(st.name)} &bull; Programme: <strong>${escHtml(st.programme || 'N/A')}</strong> &bull; Semester: <strong>${escHtml(st.semester || 'N/A')}</strong> &bull; Status: <strong>${escHtml(st.status || 'active')}</strong>`;
        }
      }
      syncUsernamePreview();
    };

    roleSel.onchange = () => {
      clearModalInlineError(errBox);
      syncRoleUi();
      if (permController) {
        permController.setRoleAndPreset(roleSel.value, roleSel.value);
      }
    };
    [idInput, nameInput, emailInput, pwdInput].forEach(inp => {
      if (inp) inp.addEventListener('input', () => clearModalInlineError(errBox));
    });
    idInput.oninput = syncUsernamePreview;
    emailInput.oninput = syncUsernamePreview;
    setupSel.onchange = () => {
      clearModalInlineError(errBox);
      const isInvite = setupSel.value === 'invite';
      pwdWrap.classList.toggle('d-none', isInvite);
      pwdInput.required = !isInvite;
    };

    syncRoleUi();
    pwdInput.required = setupSel.value !== 'invite';

    let isCreatingAccount = false;
    document.getElementById('um-create-form').onsubmit = async (e) => {
      e.preventDefault();
      if (isCreatingAccount) return;
      clearModalInlineError(errBox);

      const role = roleSel.value;
      const setupMode = setupSel.value;
      const password = pwdInput.value;
      const idVal = idInput.value.trim();
      const fullName = nameInput.value.trim();
      const officialEmail = emailInput.value.trim();
      const generatedUsername = usernameInput.value.trim();

      if (role === 'student' && !idVal) {
        const msg = 'Student Registration Number is required.';
        showModalInlineError(errBox, msg);
        appController.showToast(msg, 'danger');
        return;
      }
      if (['faculty', 'staff', 'dept_admin'].includes(role) && !idVal) {
        const msg = 'Employee ID is required for this role.';
        showModalInlineError(errBox, msg);
        appController.showToast(msg, 'danger');
        return;
      }
      if (role === 'read_only' && !idVal) {
        const msg = 'Assigned login username is required for Read Only accounts.';
        showModalInlineError(errBox, msg);
        appController.showToast(msg, 'danger');
        return;
      }
      if (!fullName) {
        const msg = 'Full Name is required.';
        showModalInlineError(errBox, msg);
        appController.showToast(msg, 'danger');
        return;
      }
      if (!/^[^\s@]+@[^\s@]+\.[^\s@]+$/.test(officialEmail)) {
        const msg = 'Please enter a valid official email address.';
        showModalInlineError(errBox, msg);
        appController.showToast(msg, 'danger');
        return;
      }
      if (!generatedUsername) {
        const msg = 'Login Username could not be determined.';
        showModalInlineError(errBox, msg);
        appController.showToast(msg, 'danger');
        return;
      }
      if (setupMode === 'password' && password.length < 6) {
        const msg = 'Initial password must be at least 6 characters.';
        showModalInlineError(errBox, msg);
        appController.showToast(msg, 'danger');
        return;
      }

      const submitBtn = document.getElementById('um-c-submit');
      const cancelBtn = document.getElementById('um-c-cancel');
      isCreatingAccount = true;
      submitBtn.disabled = true;
      if (cancelBtn) cancelBtn.disabled = true;
      submitBtn.innerHTML = `<i class="fas fa-spinner fa-spin"></i> Creating Account...`;

      try {
        const permState = permController ? permController.getState() : null;
        const payload = {
          role,
          fullName,
          officialEmail,
          employeeId: ['faculty', 'staff', 'dept_admin'].includes(role) ? idVal : null,
          regNo: role === 'student' ? idVal : null,
          username: generatedUsername,
          mobile: mobileInput.value.trim(),
          department: role === 'student' ? null : deptInput.value.trim(),
          designation: role === 'faculty' || role === 'staff' ? desigInput.value.trim() : null,
          qualification: role === 'faculty' ? qualInput.value.trim() : null,
          facultyType: role === 'faculty' ? facTypeInput.value.trim() : null,
          specialization: role === 'faculty' ? specInput.value.trim() : null,
          status: document.getElementById('um-c-status').value,
          setupMode,
          password: setupMode === 'password' ? password : '',
          sendResetEmail: Boolean(document.getElementById('um-c-send-reset-check')?.checked),
          ...(permState ? { permissionPreset: permState.preset, permissions: permState.permissions } : {}),
          redirectTo: `${window.location.origin}${window.location.pathname}`
        };

        const result = await VaultDB.createSystemUser(payload);
        appController.showToast(escHtml(result.message || 'Account created successfully.'), 'success');
        UI.closeModal();
        await appController.navigateTo('admin_users');
      } catch (err) {
        const safeMsg = safeUiErrorMessage(err, 'Unable to create user account. Please verify your details and try again.');
        showModalInlineError(errBox, safeMsg);
        appController.showToast(escHtml(safeMsg), 'danger');
        isCreatingAccount = false;
        submitBtn.disabled = false;
        if (cancelBtn) cancelBtn.disabled = false;
        submitBtn.innerHTML = `<i class="fas fa-user-plus"></i> Create Account`;
      }
    };
  };

  document.querySelectorAll('.um-quick-create').forEach(btn => {
    btn.onclick = () => openCreateAccountModal(btn.getAttribute('data-role') || 'faculty');
  });
  const addGenericBtn = document.getElementById('um-add-generic-btn');
  if (addGenericBtn) {
    addGenericBtn.onclick = () => openCreateAccountModal(isSuperAdmin ? 'dept_admin' : 'read_only');
  }

  const openPermissionHistoryModal = async (targetUser = null) => {
    UI.openModal(
      targetUser ? `Permission Audit History: ${escHtml(targetUser.name)}` : 'System Permission Audit History',
      `<div class="text-center p-4"><i class="fas fa-spinner fa-spin" style="font-size:1.75rem; color:var(--primary);"></i><p class="text-muted" style="margin-top:0.5rem;">Loading permission audit trail...</p></div>`
    );
    try {
      const history = await VaultDB.listPermissionAuditHistory(targetUser?.id || null, 100);
      const listHtml = history.length === 0
        ? `<div class="text-center text-muted" style="padding:2rem;">No permission audit history entries recorded yet.</div>`
        : history.map(item => `
            <div class="perm-history-item">
              <div class="flex justify-between align-center flex-wrap gap-1">
                <div>
                  <span class="badge badge-primary" style="font-size:0.72rem;">${escHtml(item.action || 'UPDATED')}</span>
                  <strong style="margin-left:0.35rem;">${escHtml(item.target_name || item.target_username)}</strong>
                  <span class="text-muted" style="font-size:0.78rem;">(${escHtml(item.target_username)})</span>
                </div>
                <span class="text-muted" style="font-size:0.76rem;">${escHtml(formatDateTimeShort(item.created_at))}</span>
              </div>
              <div style="font-size:0.84rem; margin-top:0.35rem;">${escHtml(item.summary || '')}</div>
              <div class="text-muted" style="font-size:0.76rem; margin-top:0.25rem;">
                Changed by: <strong>${escHtml(item.admin_name || item.admin_username || 'Administrator')}</strong>
                &bull; Preset: <code>${escHtml(item.previous_preset || '-')}</code> &rarr; <code>${escHtml(item.new_preset || '-')}</code>
              </div>
            </div>
          `).join('');

      UI.openModal(
        targetUser ? `Permission Audit History: ${escHtml(targetUser.name)}` : 'System Permission Audit History',
        `
          <div class="flex flex-column gap-2" style="max-height:65vh; overflow-y:auto;">
            ${listHtml}
          </div>
          <div class="flex justify-end" style="margin-top:0.9rem;">
            <button type="button" class="btn btn-secondary" id="um-hist-close">Close</button>
          </div>
        `
      );
      document.getElementById('um-hist-close').onclick = () => UI.closeModal();
    } catch (err) {
      UI.openModal('Permission History Error', `<p class="text-danger">${escHtml(safeUiErrorMessage(err))}</p><div class="flex justify-end"><button class="btn btn-secondary" id="um-hist-err-close">Close</button></div>`);
      document.getElementById('um-hist-err-close').onclick = () => UI.closeModal();
    }
  };

  const globalHistBtn = document.getElementById('um-global-perm-history-btn');
  if (globalHistBtn) {
    globalHistBtn.onclick = () => openPermissionHistoryModal(null);
  }

  const openCopyPermissionsModal = (targetUser) => {
    const allUsers = (window.__vaultUsersCache || []).filter(x => x.id !== targetUser.id);
    UI.openModal(`Copy Permissions to ${escHtml(targetUser.name)}`, `
      <form id="um-copy-perm-form" class="flex flex-column gap-3">
        <p class="text-muted" style="font-size:0.86rem; margin:0;">
          Select another user whose effective permissions you want to copy to <strong>${escHtml(targetUser.name)}</strong> (${escHtml(ROLE_LABELS[targetUser.role] || targetUser.role)}).
          ${targetUser.role === 'read_only' ? '<br><strong>Note:</strong> Read-Only guard will keep write permissions blocked.' : ''}
        </p>
        <div class="form-group">
          <label class="form-label">Source User Account *</label>
          <select id="um-cp-source" class="form-control" style="padding-left:0.9rem;" required>
            <option value="">-- Choose source user --</option>
            ${allUsers.map(src => {
              const sSum = summarizePermissions(resolveEffectivePermissions(src), src.role);
              return `<option value="${escHtml(src.id)}">${escHtml(src.name)} (${escHtml(src.username)}) — ${escHtml(ROLE_LABELS[src.role] || src.role)} [${sSum.enabled}/${sSum.total}]</option>`;
            }).join('')}
          </select>
        </div>
        <div id="um-copy-err" class="d-none" role="alert" style="background:#fef2f2; border:1px solid #fecaca; color:#b91c1c; padding:0.65rem 0.85rem; border-radius:var(--radius-sm); font-size:0.84rem;"></div>
        <div class="flex justify-end gap-2">
          <button type="button" class="btn btn-secondary" id="um-copy-cancel">Cancel</button>
          <button type="submit" class="btn btn-primary" id="um-copy-submit"><i class="fas fa-copy"></i> Copy Permissions</button>
        </div>
      </form>
    `);
    document.getElementById('um-copy-cancel').onclick = () => UI.closeModal();
    const errBox = document.getElementById('um-copy-err');
    document.getElementById('um-copy-perm-form').onsubmit = async (e) => {
      e.preventDefault();
      clearModalInlineError(errBox);
      const sourceId = document.getElementById('um-cp-source').value;
      if (!sourceId) return;
      const btn = document.getElementById('um-copy-submit');
      btn.disabled = true;
      btn.innerHTML = `<i class="fas fa-spinner fa-spin"></i> Copying...`;
      try {
        const res = await VaultDB.copyUserPermissions(targetUser.id, sourceId);
        appController.showToast(escHtml(res.message), 'success');
        UI.closeModal();
        await appController.navigateTo('admin_users');
      } catch (err) {
        const msg = safeUiErrorMessage(err);
        showModalInlineError(errBox, msg);
        appController.showToast(escHtml(msg), 'danger');
        btn.disabled = false;
        btn.innerHTML = `<i class="fas fa-copy"></i> Copy Permissions`;
      }
    };
  };

  const openPermissionManagerModal = (u) => {
    const effective = resolveEffectivePermissions(u);
    const isProtectedPrimary = String(u.email || '').toLowerCase() === 'saurabhsharma7707@gmail.com';
    const currentPreset = u.hasCustomPermissions ? 'custom' : (u.permissionPreset || u.role);

    UI.openModal(`Configure Permissions: ${escHtml(u.name)}`, `
      <div class="flex flex-column gap-3">
        <div class="flex justify-between align-center flex-wrap gap-2" style="background:var(--background); padding:0.75rem 0.9rem; border-radius:var(--radius-sm); font-size:0.84rem;">
          <div>
            <strong>${escHtml(u.name)}</strong> &bull;
            <code style="color:var(--primary);">${escHtml(u.username)}</code> &bull;
            <span class="badge ${roleBadgeClass(u.role)}">${escHtml(ROLE_LABELS[u.role] || u.role)}</span>
          </div>
          <div class="flex gap-1 flex-wrap">
            ${!isProtectedPrimary ? `
              <button type="button" class="btn btn-secondary btn-xs" id="um-pm-copy"><i class="fas fa-copy"></i> Copy from User</button>
              <button type="button" class="btn btn-secondary btn-xs" id="um-pm-reset"><i class="fas fa-undo"></i> Reset Defaults</button>
              <button type="button" class="btn btn-warning btn-xs" id="um-pm-revoke"><i class="fas fa-ban"></i> Revoke All</button>
            ` : ''}
            <button type="button" class="btn btn-secondary btn-xs" id="um-pm-history"><i class="fas fa-history"></i> History</button>
          </div>
        </div>

        <div id="um-pm-cfg-host">
          ${renderPermissionConfiguratorHtml({
            idPrefix: 'um-pm',
            targetRole: u.role,
            preset: currentPreset,
            permissions: effective,
            callerSession: session,
            expandFirst: true
          })}
        </div>

        <div id="um-pm-error" class="d-none" role="alert" style="background:#fef2f2; border:1px solid #fecaca; color:#b91c1c; padding:0.65rem 0.85rem; border-radius:var(--radius-sm); font-size:0.84rem;"></div>

        <div class="flex justify-end gap-2">
          <button type="button" class="btn btn-secondary" id="um-pm-cancel">Close</button>
          ${!isProtectedPrimary ? `
            <button type="button" class="btn btn-primary" id="um-pm-save">
              <i class="fas fa-save"></i> Save User Permissions
            </button>
          ` : ''}
        </div>
      </div>
    `);

    document.getElementById('um-pm-cancel').onclick = () => UI.closeModal();
    const errBox = document.getElementById('um-pm-error');
    const host = document.getElementById('um-pm-cfg-host');
    const ctrl = bindPermissionConfigurator(host, {
      idPrefix: 'um-pm',
      targetRole: u.role,
      callerSession: session
    });

    const copyBtn = document.getElementById('um-pm-copy');
    if (copyBtn) copyBtn.onclick = () => openCopyPermissionsModal(u);

    const histBtn = document.getElementById('um-pm-history');
    if (histBtn) histBtn.onclick = () => openPermissionHistoryModal(u);

    const resetBtn = document.getElementById('um-pm-reset');
    if (resetBtn) {
      resetBtn.onclick = async () => {
        if (!confirm(`Reset ${u.name}'s permissions to default "${ROLE_LABELS[u.role] || u.role}" preset?`)) return;
        try {
          const res = await VaultDB.resetUserPermissions(u.id);
          appController.showToast(escHtml(res.message), 'success');
          UI.closeModal();
          await appController.navigateTo('admin_users');
        } catch (err) {
          showModalInlineError(errBox, safeUiErrorMessage(err));
        }
      };
    }

    const revokeBtn = document.getElementById('um-pm-revoke');
    if (revokeBtn) {
      revokeBtn.onclick = async () => {
        if (!confirm(`WARNING: Revoke ALL module and action permissions for "${u.name}"? They will lose access to protected modules until re-granted.`)) return;
        try {
          const res = await VaultDB.revokeUserPermissions(u.id);
          appController.showToast(escHtml(res.message), 'warning');
          UI.closeModal();
          await appController.navigateTo('admin_users');
        } catch (err) {
          showModalInlineError(errBox, safeUiErrorMessage(err));
        }
      };
    }

    const saveBtn = document.getElementById('um-pm-save');
    if (saveBtn) {
      let saving = false;
      saveBtn.onclick = async () => {
        if (saving) return;
        clearModalInlineError(errBox);
        const state = ctrl.getState();
        saving = true;
        saveBtn.disabled = true;
        saveBtn.innerHTML = `<i class="fas fa-spinner fa-spin"></i> Saving Permissions...`;
        try {
          const res = await VaultDB.updateUserPermissions(u.id, state.preset, state.permissions);
          appController.showToast(escHtml(res.message), 'success');
          UI.closeModal();
          await appController.navigateTo('admin_users');
        } catch (err) {
          const msg = safeUiErrorMessage(err, 'Unable to save user permissions.');
          showModalInlineError(errBox, msg);
          appController.showToast(escHtml(msg), 'danger');
          saving = false;
          saveBtn.disabled = false;
          saveBtn.innerHTML = `<i class="fas fa-save"></i> Save User Permissions`;
        }
      };
    }
  };

  function bindRowButtons() {
    const findUser = (id) => (window.__vaultUsersCache || []).find(u => u.id === id);

    document.querySelectorAll('.um-perm-btn').forEach(btn => {
      btn.onclick = () => {
        const u = findUser(btn.getAttribute('data-id'));
        if (u) openPermissionManagerModal(u);
      };
    });

    document.querySelectorAll('.um-copy-perm-btn').forEach(btn => {
      btn.onclick = () => {
        const u = findUser(btn.getAttribute('data-id'));
        if (u) openCopyPermissionsModal(u);
      };
    });

    document.querySelectorAll('.um-reset-perm-btn').forEach(btn => {
      btn.onclick = async () => {
        const u = findUser(btn.getAttribute('data-id'));
        if (!u) return;
        if (!confirm(`Reset ${u.name}'s permissions back to default ${ROLE_LABELS[u.role] || u.role} permissions?`)) return;
        try {
          const res = await VaultDB.resetUserPermissions(u.id);
          appController.showToast(escHtml(res.message), 'success');
          await appController.navigateTo('admin_users');
        } catch (err) {
          appController.showToast(escHtml(safeUiErrorMessage(err)), 'danger');
        }
      };
    });

    document.querySelectorAll('.um-revoke-perm-btn').forEach(btn => {
      btn.onclick = async () => {
        const u = findUser(btn.getAttribute('data-id'));
        if (!u) return;
        if (!confirm(`CONFIRM REVOCATION: Revoke ALL custom and module permissions for "${u.name}" (${u.username})?`)) return;
        try {
          const res = await VaultDB.revokeUserPermissions(u.id);
          appController.showToast(escHtml(res.message), 'warning');
          await appController.navigateTo('admin_users');
        } catch (err) {
          appController.showToast(escHtml(safeUiErrorMessage(err)), 'danger');
        }
      };
    });

    document.querySelectorAll('.um-perm-history-btn').forEach(btn => {
      btn.onclick = () => {
        const u = findUser(btn.getAttribute('data-id'));
        if (u) openPermissionHistoryModal(u);
      };
    });

    document.querySelectorAll('.um-view-btn').forEach(btn => {
      btn.onclick = () => {
        const u = findUser(btn.getAttribute('data-id'));
        if (!u) return;
        UI.openModal(`Account Profile: ${escHtml(u.name)}`, `
          <div class="flex flex-column gap-2" style="font-size:0.9rem;">
            <div style="display:grid; grid-template-columns:1fr 1fr; gap:0.6rem; background:var(--background); padding:0.9rem; border-radius:var(--radius-md);">
              <div><strong>Login Username:</strong><br><span style="font-family:monospace; color:var(--primary);">${escHtml(u.username)}</span></div>
              <div><strong>Official Email:</strong><br>${escHtml(u.email)}</div>
              <div><strong>Role:</strong><br>${escHtml(ROLE_LABELS[u.role] || u.role)}</div>
              <div><strong>Status:</strong><br>${escHtml(String(u.status || '').toUpperCase())}</div>
              <div><strong>Employee ID:</strong><br>${escHtml(u.employeeId || '-')}</div>
              <div><strong>Student Reg No:</strong><br>${escHtml(u.linkedStudentRegNo || '-')}</div>
              <div><strong>Department:</strong><br>${escHtml(u.department || '-')}</div>
              <div><strong>Designation:</strong><br>${escHtml(u.designation || '-')}</div>
              <div><strong>Mobile:</strong><br>${escHtml(u.mobile || '-')}</div>
              <div><strong>Created Date:</strong><br>${formatDateShort(u.createdAt)}</div>
              ${u.invitedAt ? `<div><strong>Last Invite:</strong><br>${formatDateShort(u.invitedAt)}</div>` : ''}
              ${u.lastPasswordResetAt ? `<div><strong>Last Password Reset:</strong><br>${formatDateShort(u.lastPasswordResetAt)}</div>` : ''}
            </div>
            <div class="flex justify-end" style="margin-top:0.5rem;">
              <button class="btn btn-secondary" id="um-v-close">Close</button>
            </div>
          </div>
        `);
        document.getElementById('um-v-close').onclick = () => UI.closeModal();
      };
    });

    document.querySelectorAll('.um-edit-btn').forEach(btn => {
      btn.onclick = () => {
        const u = findUser(btn.getAttribute('data-id'));
        if (!u) return;
        const isProtectedPrimary = String(u.email || '').toLowerCase() === 'saurabhsharma7707@gmail.com';
        const allowedRoles = isSuperAdmin
          ? ['super_admin', 'dept_admin', 'faculty', 'staff', 'read_only', 'student']
          : ['faculty', 'staff', 'read_only', 'student'];

        UI.openModal(`Edit User: ${escHtml(u.name)}`, `
          <form id="um-edit-form" class="flex flex-column gap-2">
            <div class="grid-2" style="display:grid; grid-template-columns:1fr 1fr; gap:0.75rem;">
              <div class="form-group">
                <label class="form-label">Login Username *</label>
                <input type="text" id="um-e-username" class="form-control" value="${escHtml(u.username)}" style="padding-left:0.9rem; font-family:monospace;" ${u.linkedStudentRegNo ? 'readonly' : ''} required>
              </div>
              <div class="form-group">
                <label class="form-label">Official Email *</label>
                <input type="email" id="um-e-email" class="form-control" value="${escHtml(u.email)}" style="padding-left:0.9rem;" required>
              </div>
            </div>
            <div class="grid-2" style="display:grid; grid-template-columns:1fr 1fr; gap:0.75rem;">
              <div class="form-group">
                <label class="form-label">Full Name *</label>
                <input type="text" id="um-e-name" class="form-control" value="${escHtml(u.name)}" style="padding-left:0.9rem;" required>
              </div>
              <div class="form-group">
                <label class="form-label">Employee ID</label>
                <input type="text" id="um-e-empid" class="form-control" value="${escHtml(u.employeeId)}" style="padding-left:0.9rem;">
              </div>
            </div>
            <div class="grid-2" style="display:grid; grid-template-columns:1fr 1fr; gap:0.75rem;">
              <div class="form-group">
                <label class="form-label">Security Role</label>
                <select id="um-e-role" class="form-control" style="padding-left:0.9rem;" ${isProtectedPrimary ? 'disabled' : ''}>
                  ${allowedRoles.map(r => `<option value="${r}" ${u.role === r ? 'selected' : ''}>${escHtml(ROLE_LABELS[r])}</option>`).join('')}
                </select>
              </div>
              <div class="form-group">
                <label class="form-label">Status</label>
                <select id="um-e-status" class="form-control" style="padding-left:0.9rem;" ${isProtectedPrimary ? 'disabled' : ''}>
                  <option value="active" ${u.status === 'active' ? 'selected' : ''}>Active</option>
                  <option value="inactive" ${u.status !== 'active' ? 'selected' : ''}>Inactive</option>
                </select>
              </div>
            </div>
            <div class="grid-2" style="display:grid; grid-template-columns:1fr 1fr; gap:0.75rem;">
              <div class="form-group">
                <label class="form-label">Department</label>
                <input type="text" id="um-e-dept" class="form-control" value="${escHtml(u.department)}" style="padding-left:0.9rem;">
              </div>
              <div class="form-group">
                <label class="form-label">Designation</label>
                <input type="text" id="um-e-desig" class="form-control" value="${escHtml(u.designation)}" style="padding-left:0.9rem;">
              </div>
            </div>
            <div class="form-group">
              <label class="form-label">Mobile Number</label>
              <input type="text" id="um-e-mobile" class="form-control" value="${escHtml(u.mobile)}" style="padding-left:0.9rem;">
            </div>
            <div id="um-e-error" class="d-none" role="alert" style="background:#fef2f2; border:1px solid #fecaca; color:#b91c1c; padding:0.65rem 0.85rem; border-radius:var(--radius-sm); font-size:0.84rem; font-weight:500;"></div>
            <div class="flex justify-end gap-2" style="margin-top:0.75rem;">
              <button type="button" class="btn btn-secondary" id="um-e-cancel">Cancel</button>
              <button type="submit" class="btn btn-primary" id="um-e-save">Save Changes</button>
            </div>
          </form>
        `);
        document.getElementById('um-e-cancel').onclick = () => UI.closeModal();
        const editErrBox = document.getElementById('um-e-error');
        let isUpdatingAccount = false;
        document.getElementById('um-edit-form').onsubmit = async (e) => {
          e.preventDefault();
          if (isUpdatingAccount) return;
          clearModalInlineError(editErrBox);

          const saveBtn = document.getElementById('um-e-save');
          isUpdatingAccount = true;
          saveBtn.disabled = true;
          saveBtn.innerHTML = `<i class="fas fa-spinner fa-spin"></i> Saving...`;
          try {
            const res = await VaultDB.updateSystemUser({
              userId: u.id,
              username: document.getElementById('um-e-username').value.trim(),
              officialEmail: document.getElementById('um-e-email').value.trim(),
              fullName: document.getElementById('um-e-name').value.trim(),
              employeeId: document.getElementById('um-e-empid').value.trim(),
              role: document.getElementById('um-e-role').value,
              status: document.getElementById('um-e-status').value,
              department: document.getElementById('um-e-dept').value.trim(),
              designation: document.getElementById('um-e-desig').value.trim(),
              mobile: document.getElementById('um-e-mobile').value.trim()
            });
            appController.showToast(escHtml(res.message), 'success');
            UI.closeModal();
            await appController.navigateTo('admin_users');
          } catch (err) {
            const safeMsg = safeUiErrorMessage(err, 'Unable to update user account.');
            showModalInlineError(editErrBox, safeMsg);
            appController.showToast(escHtml(safeMsg), 'danger');
            isUpdatingAccount = false;
            saveBtn.disabled = false;
            saveBtn.innerText = 'Save Changes';
          }
        };
      };
    });

    document.querySelectorAll('.um-toggle-btn').forEach(btn => {
      btn.onclick = async () => {
        const u = findUser(btn.getAttribute('data-id'));
        if (!u) return;
        const nextStatus = u.status === 'active' ? 'inactive' : 'active';
        try {
          const res = await VaultDB.toggleSystemUserStatus(u.id, nextStatus);
          appController.showToast(res.message, 'success');
          appController.navigateTo('admin_users');
        } catch (err) {
          appController.showToast(err.message, 'danger');
        }
      };
    });

    document.querySelectorAll('.um-invite-btn').forEach(btn => {
      btn.onclick = async () => {
        const u = findUser(btn.getAttribute('data-id'));
        if (!u) return;
        try {
          const res = await VaultDB.sendUserInvite(u.id, `${window.location.origin}${window.location.pathname}`);
          appController.showToast(res.message, 'success');
        } catch (err) {
          appController.showToast(err.message, 'danger');
        }
      };
    });

    document.querySelectorAll('.um-reset-btn').forEach(btn => {
      btn.onclick = () => {
        const u = findUser(btn.getAttribute('data-id'));
        if (!u) return;
        UI.openModal(`Password Management: ${escHtml(u.name)}`, `
          <div class="flex flex-column gap-3">
            <div style="background:var(--background); padding:0.9rem; border-radius:var(--radius-md);">
              <h5 style="margin-bottom:0.35rem;">Send Official Password Reset Email</h5>
              <p class="text-muted" style="font-size:0.83rem;">Dispatches Supabase password recovery instructions to <strong>${escHtml(u.email)}</strong>.</p>
              <button type="button" id="um-r-email-btn" class="btn btn-secondary btn-sm" style="margin-top:0.5rem;">
                <i class="fas fa-paper-plane"></i> Send Reset Email
              </button>
            </div>
            <form id="um-r-pwd-form" class="flex flex-column gap-2" style="border-top:1px solid var(--border); padding-top:0.9rem;">
              <h5 style="margin:0;">Set / Reset Password Directly</h5>
              <div class="input-wrapper">
                <input type="password" id="um-r-newpwd" class="form-control has-toggle" placeholder="Minimum 6 characters" style="padding-left:0.9rem;" required>
                <button type="button" class="password-toggle-btn" id="um-r-eye"><i class="fas fa-eye"></i></button>
              </div>
              <div id="um-r-error" class="d-none" role="alert" style="background:#fef2f2; border:1px solid #fecaca; color:#b91c1c; padding:0.65rem 0.85rem; border-radius:var(--radius-sm); font-size:0.84rem; font-weight:500;"></div>
              <div class="flex justify-end gap-2" style="margin-top:0.5rem;">
                <button type="button" class="btn btn-secondary" id="um-r-cancel">Close</button>
                <button type="submit" class="btn btn-primary" id="um-r-submit">Update Password</button>
              </div>
            </form>
          </div>
        `);
        const pwdErrBox = document.getElementById('um-r-error');
        document.getElementById('um-r-cancel').onclick = () => UI.closeModal();
        document.getElementById('um-r-eye').onclick = () => {
          const inp = document.getElementById('um-r-newpwd');
          const icon = document.querySelector('#um-r-eye i');
          const h = inp.type === 'password';
          inp.type = h ? 'text' : 'password';
          if (icon) icon.className = h ? 'fas fa-eye-slash' : 'fas fa-eye';
        };
        document.getElementById('um-r-email-btn').onclick = async () => {
          clearModalInlineError(pwdErrBox);
          try {
            const res = await VaultDB.sendUserPasswordReset(u.id, `${window.location.origin}${window.location.pathname}`);
            appController.showToast(escHtml(res.message), 'success');
          } catch (err) {
            const safeMsg = safeUiErrorMessage(err, 'Unable to send password reset email.');
            showModalInlineError(pwdErrBox, safeMsg);
            appController.showToast(escHtml(safeMsg), 'danger');
          }
        };
        let isUpdatingPwd = false;
        document.getElementById('um-r-pwd-form').onsubmit = async (e) => {
          e.preventDefault();
          if (isUpdatingPwd) return;
          clearModalInlineError(pwdErrBox);
          const pwd = document.getElementById('um-r-newpwd').value;
          if (pwd.length < 6) {
            const msg = 'Password must be at least 6 characters.';
            showModalInlineError(pwdErrBox, msg);
            appController.showToast(msg, 'danger');
            return;
          }
          const btn = document.getElementById('um-r-submit');
          isUpdatingPwd = true;
          if (btn) {
            btn.disabled = true;
            btn.innerHTML = `<i class="fas fa-spinner fa-spin"></i> Updating...`;
          }
          try {
            const res = await VaultDB.setSystemUserPassword(u.id, pwd);
            appController.showToast(escHtml(res.message), 'success');
            UI.closeModal();
          } catch (err) {
            const safeMsg = safeUiErrorMessage(err, 'Unable to update password.');
            showModalInlineError(pwdErrBox, safeMsg);
            appController.showToast(escHtml(safeMsg), 'danger');
            isUpdatingPwd = false;
            if (btn) {
              btn.disabled = false;
              btn.innerText = 'Update Password';
            }
          }
        };
      };
    });

    document.querySelectorAll('.um-delete-btn').forEach(btn => {
      btn.onclick = async () => {
        const u = findUser(btn.getAttribute('data-id'));
        if (!u) return;
        if (!confirm(`Permanently delete login account for "${u.name}" (${u.username})? Departmental student/faculty/staff records will NOT be deleted.`)) {
          return;
        }
        try {
          const res = await VaultDB.deleteSystemUser(u.id);
          appController.showToast(res.message, 'success');
          appController.navigateTo('admin_users');
        } catch (err) {
          appController.showToast(err.message, 'danger');
        }
      };
    });
  }

  bindRowButtons();
}

export async function renderStudentPortalView(session) {
  const regNo = session.linkedStudentRegNo || session.username || '';
  const student = regNo ? await VaultDB.get('students', regNo).catch(() => null) : null;
  const assignments = regNo ? await VaultDB.getFacultyStudentAssignments(regNo).catch(() => []) : [];
  const noticesSetting = await VaultDB.get('settings', 'notices').catch(() => null);
  const notices = Array.isArray(noticesSetting?.value) ? noticesSetting.value : [];
  const allDocs = await VaultDB.getAll('documents').catch(() => []);
  const myDocs = allDocs.filter(d => String(d.studentRegNo || '').trim().toLowerCase() === String(regNo).trim().toLowerCase());

  if (!student) {
    return `
      <div class="panel text-center">
        <i class="fas fa-user-graduate" style="font-size:3rem; color:var(--primary); margin-bottom:0.75rem;"></i>
        <h3>Student Record Not Linked</h3>
        <p class="text-muted">No student record was accessible for Registration Number <strong>${escHtml(regNo)}</strong>. Please contact your Department Administrator.</p>
      </div>
    `;
  }

  const embeddedDocs = Array.isArray(student.documents) ? student.documents.map(d => ({
    name: d.name || d.category || 'Document',
    category: d.category || d.slot || 'Student Document',
    fileBase64: d.fileBase64 || d.file || '',
    uploadDate: d.uploadDate || ''
  })) : [];

  const combinedDocs = [];
  const seenKeys = new Set();
  for (const d of [...myDocs, ...embeddedDocs]) {
    const key = `${d.category}|${d.name}|${d.fileBase64}`;
    if (!d.fileBase64 || seenKeys.has(key)) continue;
    seenKeys.add(key);
    combinedDocs.push(d);
  }

  const supText = assignments.length
    ? assignments.map(a => `${a.assignmentType.replace('_', ' ').toUpperCase()}: ${a.facultyId || a.facultyEmail || 'Assigned Faculty'}`).join(' | ')
    : [student.supervisor ? `Supervisor: ${student.supervisor}` : '', student.coSupervisor ? `Co-Supervisor: ${student.coSupervisor}` : ''].filter(Boolean).join(' | ');

  return `
    <div class="panel animate-fade-in" style="border-left: 5px solid var(--primary);">
      <div class="flex justify-between align-center flex-wrap gap-2">
        <div>
          <h2 style="margin:0;">My Student Vault Portal</h2>
          <p class="text-muted" style="margin-top:0.25rem;">Welcome, <strong>${escHtml(student.name)}</strong> &bull; Registration Number: <span style="font-family:monospace; font-weight:700;">${escHtml(student.regNo)}</span></p>
        </div>
        <span class="badge badge-success">${escHtml(String(student.status || 'active').toUpperCase())}</span>
      </div>
    </div>

    <div class="panel" style="margin-top:1rem;">
      <h3 class="panel-title"><i class="fas fa-id-card"></i> Academic Profile</h3>
      <div style="display:grid; grid-template-columns:repeat(auto-fit, minmax(190px, 1fr)); gap:0.85rem; margin-top:1rem;">
        <div><strong>Student Type:</strong><br>${escHtml(student.type || '-')}</div>
        <div><strong>Programme:</strong><br>${escHtml(student.programme || '-')}</div>
        <div><strong>Semester:</strong><br>${escHtml(student.semester || '-')}</div>
        <div><strong>Batch:</strong><br>${escHtml(student.batch || '-')}</div>
        ${student.specialization ? `<div><strong>Specialization:</strong><br>${escHtml(student.specialization)}</div>` : ''}
        <div><strong>Official Email:</strong><br>${escHtml(session.email || student.email || '-')}</div>
        ${student.mobile ? `<div><strong>Mobile:</strong><br>${escHtml(student.mobile)}</div>` : ''}
        ${supText ? `<div style="grid-column:1 / -1;"><strong>Academic Supervision:</strong><br>${escHtml(supText)}</div>` : ''}
      </div>
    </div>

    <div class="panel" style="margin-top:1rem;">
      <h3 class="panel-title"><i class="fas fa-folder-open"></i> My Authorized Documents (${combinedDocs.length})</h3>
      ${combinedDocs.length === 0 ? `
        <p class="text-muted" style="margin-top:0.75rem;">No uploaded documents are currently available in your Vault.</p>
      ` : `
        <div class="table-container" style="margin-top:0.85rem;">
          <table class="data-table">
            <thead>
              <tr>
                <th>Document Name</th>
                <th>Category</th>
                <th>Uploaded</th>
                <th class="text-right">View / Download</th>
              </tr>
            </thead>
            <tbody>
              ${combinedDocs.map(d => {
                const cKey = window.cacheDoc(d.fileBase64, d.name);
                return `
                  <tr>
                    <td class="font-semibold">${escHtml(d.name)}</td>
                    <td><span class="badge badge-info">${escHtml(d.category)}</span></td>
                    <td>${formatDateShort(d.uploadDate)}</td>
                    <td class="text-right">
                      <button class="btn btn-secondary btn-sm" onclick="window.viewDocByKey('${cKey}')"><i class="fas fa-eye"></i></button>
                      <button class="btn btn-secondary btn-sm" onclick="window.downloadDocByKey('${cKey}')"><i class="fas fa-download"></i></button>
                      <button class="btn btn-secondary btn-sm" onclick="window.printDocByKey('${cKey}')"><i class="fas fa-print"></i></button>
                    </td>
                  </tr>
                `;
              }).join('')}
            </tbody>
          </table>
        </div>
      `}
    </div>

    ${notices.length > 0 ? `
      <div class="panel" style="margin-top:1rem;">
        <h3 class="panel-title"><i class="fas fa-bullhorn"></i> Department Notices</h3>
        <div class="flex flex-column gap-2" style="margin-top:0.75rem;">
          ${notices.slice(0, 6).map(n => `
            <div style="background:var(--background); padding:0.75rem; border-radius:var(--radius-sm);">
              <div class="font-semibold">${escHtml(n.title || 'Notice')}</div>
              <div class="text-muted" style="font-size:0.84rem; margin-top:0.2rem;">${escHtml(n.description || n.content || '')}</div>
            </div>
          `).join('')}
        </div>
      </div>
    ` : ''}
  `;
}

export function openForgotPasswordModal(UI, appController) {
  UI.openModal('Reset Account Password', `
    <form id="um-forgot-form" class="flex flex-column gap-2">
      <p class="text-muted" style="font-size:0.88rem; margin:0;">
        Enter your <strong>Username</strong>, <strong>Employee ID</strong> (e.g. SU5147), <strong>Registration Number</strong> (e.g. 24BCA001), or <strong>Official Email</strong>. Reset instructions will be sent to your registered official email address.
      </p>
      <div class="form-group" style="margin-top:0.5rem;">
        <label class="form-label">Username / Employee ID / Registration Number / Email *</label>
        <input type="text" id="um-fp-identifier" class="form-control" placeholder="e.g. SU5147 or 24BCA001" style="padding-left:0.9rem;" required>
      </div>
      <div class="flex justify-end gap-2" style="margin-top:0.75rem;">
        <button type="button" class="btn btn-secondary" id="um-fp-cancel">Cancel</button>
        <button type="submit" class="btn btn-primary" id="um-fp-submit">Send Reset Instructions</button>
      </div>
    </form>
  `);
  document.getElementById('um-fp-cancel').onclick = () => UI.closeModal();
  document.getElementById('um-forgot-form').onsubmit = async (e) => {
    e.preventDefault();
    const btn = document.getElementById('um-fp-submit');
    btn.disabled = true;
    try {
      const res = await Auth.requestPasswordReset(document.getElementById('um-fp-identifier').value.trim());
      appController.showToast(res.message || 'Password reset request processed.', 'success');
      UI.closeModal();
    } catch (err) {
      appController.showToast(err.message, 'danger');
      btn.disabled = false;
    }
  };
}

export function openChangePasswordModal(UI, appController, { forced = false } = {}) {
  UI.openModal(forced ? 'Set Your Account Password' : 'Change Account Password', `
    <form id="um-changepwd-form" class="flex flex-column gap-2">
      <p class="text-muted" style="font-size:0.88rem; margin:0;">
        ${forced
          ? 'Please set a strong password for your YSAICDS Vault account. You can then sign in across both Website and Android using your Username / ID.'
          : 'Update your account password. Changes synchronize immediately across Website and Android.'}
      </p>
      <div class="form-group" style="margin-top:0.4rem;">
        <label class="form-label">New Password (Min 6 characters) *</label>
        <div class="input-wrapper">
          <input type="password" id="um-cp-new" class="form-control has-toggle" placeholder="Enter new password" style="padding-left:0.9rem;" required>
          <button type="button" class="password-toggle-btn" id="um-cp-eye1"><i class="fas fa-eye"></i></button>
        </div>
      </div>
      <div class="form-group">
        <label class="form-label">Confirm Password *</label>
        <div class="input-wrapper">
          <input type="password" id="um-cp-confirm" class="form-control has-toggle" placeholder="Confirm new password" style="padding-left:0.9rem;" required>
          <button type="button" class="password-toggle-btn" id="um-cp-eye2"><i class="fas fa-eye"></i></button>
        </div>
      </div>
      <div class="flex justify-end gap-2" style="margin-top:0.75rem;">
        ${forced ? '' : '<button type="button" class="btn btn-secondary" id="um-cp-cancel">Cancel</button>'}
        <button type="submit" class="btn btn-primary" id="um-cp-submit">Save Password</button>
      </div>
    </form>
  `);

  const bindEye = (btnId, inpId) => {
    const btn = document.getElementById(btnId);
    const inp = document.getElementById(inpId);
    if (btn && inp) {
      btn.onclick = () => {
        const h = inp.type === 'password';
        inp.type = h ? 'text' : 'password';
        const icon = btn.querySelector('i');
        if (icon) icon.className = h ? 'fas fa-eye-slash' : 'fas fa-eye';
      };
    }
  };
  bindEye('um-cp-eye1', 'um-cp-new');
  bindEye('um-cp-eye2', 'um-cp-confirm');

  const cancelBtn = document.getElementById('um-cp-cancel');
  if (cancelBtn) cancelBtn.onclick = () => UI.closeModal();

  document.getElementById('um-changepwd-form').onsubmit = async (e) => {
    e.preventDefault();
    const p1 = document.getElementById('um-cp-new').value;
    const p2 = document.getElementById('um-cp-confirm').value;
    if (p1.length < 6) {
      appController.showToast('Password must be at least 6 characters.', 'danger');
      return;
    }
    if (p1 !== p2) {
      appController.showToast('Passwords do not match.', 'danger');
      return;
    }
    const btn = document.getElementById('um-cp-submit');
    btn.disabled = true;
    try {
      await Auth.updateMyPassword(p1);
      appController.showToast('Password updated successfully!', 'success');
      UI.closeModal();
    } catch (err) {
      appController.showToast(err.message, 'danger');
      btn.disabled = false;
    }
  };
}

export function openAboutAppModal(UI) {
  UI.openModal('About YSAICDS Vault', `
    <div class="flex flex-column gap-3" style="font-size:0.9rem;">
      <div style="display:flex; align-items:center; gap:0.85rem; background:var(--background); padding:0.9rem; border-radius:var(--radius-md);">
        <img src="images/ysaicds-logo.jpg" alt="YSAICDS Logo" style="width:54px; height:54px; border-radius:50%; object-fit:cover; border:2px solid var(--primary);">
        <div>
          <div class="font-bold" style="font-size:1.05rem;">YSAICDS Vault <span class="badge badge-info" style="font-size:0.74rem;">v2.0.0</span></div>
          <div class="text-muted" style="font-size:0.82rem;">Department Information &amp; Document Management System</div>
        </div>
      </div>

      <div style="display:grid; grid-template-columns:1fr; gap:0.5rem; padding:0.25rem 0;">
        <div><strong>Department Context:</strong> Yogananda School of AI, Computer and Data Sciences (YSAICDS), Shoolini University</div>
        <div><strong>Project Maintainer:</strong> Saurav Sharma</div>
        <div><strong>Platforms:</strong> Web Application (HTML/CSS/JS on Vercel) &amp; Native Android App (Kotlin / Jetpack Compose)</div>
        <div><strong>Cloud Backend:</strong> Supabase (PostgreSQL with Row-Level Security, Supabase Auth, Edge Functions &amp; Private Storage bucket <code>ysaicds-vault-documents</code>)</div>
        <div><strong>Source Repository:</strong> <a href="https://github.com/Saurav-0002/YSAICDS-Vault" target="_blank" rel="noopener noreferrer">github.com/Saurav-0002/YSAICDS-Vault</a></div>
      </div>

      <div style="background:var(--background); padding:0.85rem; border-radius:var(--radius-sm); font-size:0.83rem; color:var(--text-muted); line-height:1.45;">
        <strong>Privacy &amp; Data Protection Summary:</strong> Authentication is handled securely via Supabase Auth with zero plaintext password storage and a 15-minute session inactivity timeout. Access to student, PhD scholar, faculty, staff, and document records is enforced server-side by PostgreSQL Row-Level Security (RLS) policies. Maintained independently by Saurav Sharma for YSAICDS departmental workflows without asserting formal institutional ownership or endorsement.
      </div>

      <div style="font-size:0.78rem; color:var(--text-muted); text-align:center;">
        &copy; 2026 Saurav Sharma &bull; Built for YSAICDS, Shoolini University
      </div>

      <div class="flex justify-end">
        <button type="button" class="btn btn-secondary" id="um-about-close">Close</button>
      </div>
    </div>
  `);
  const closeBtn = document.getElementById('um-about-close');
  if (closeBtn) closeBtn.onclick = () => UI.closeModal();
}
