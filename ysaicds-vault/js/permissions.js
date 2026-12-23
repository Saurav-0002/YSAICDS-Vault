// YSAICDS Vault — Granular User-Wise Access & Permission Engine (65 Atomic Permissions, 8 Groups, 6 Presets)

export const PERMISSION_GROUPS = [
  {
    id: 'A',
    code: 'dashboard',
    title: 'A. Dashboard Access',
    icon: 'fa-chart-pie',
    permissions: [
      { key: 'dashboard.view', label: 'View Dashboard', desc: 'Open main dashboard overview' },
      { key: 'dashboard.stats', label: 'View Department Statistics', desc: 'View live UG/PG/PhD/Faculty/Staff counts' },
      { key: 'dashboard.reports', label: 'View Reports', desc: 'Access dashboard summary charts & reports' },
      { key: 'dashboard.quick_nav', label: 'View Quick Navigation Tools', desc: 'Use dashboard shortcut cards & quick actions' },
    ],
  },
  {
    id: 'B',
    code: 'students',
    title: 'B. Student Management',
    icon: 'fa-user-graduate',
    permissions: [
      { key: 'students.view', label: 'View Student List', desc: 'Browse UG & PG student directories' },
      { key: 'students.profile', label: 'View Student Profiles', desc: 'Open individual student profile records' },
      { key: 'students.add', label: 'Add Students', desc: 'Create new UG & PG student records', write: true },
      { key: 'students.edit', label: 'Edit Student Records', desc: 'Modify existing UG & PG student fields', write: true },
      { key: 'students.delete', label: 'Delete Student Records', desc: 'Remove UG & PG student entries', write: true },
      { key: 'students.import', label: 'Import Student Excel', desc: 'Bulk import UG/PG students from Excel', write: true },
      { key: 'students.export', label: 'Export Student Excel', desc: 'Export UG/PG lists to Excel spreadsheets' },
      { key: 'students.docs.view', label: 'View Student Documents', desc: 'View uploaded UG/PG student vault documents' },
      { key: 'students.docs.upload', label: 'Upload Student Documents', desc: 'Upload files to UG/PG student vault', write: true },
      { key: 'students.docs.download', label: 'Download Documents', desc: 'Download UG/PG student documents' },
      { key: 'students.docs.delete', label: 'Delete Documents', desc: 'Delete UG/PG student documents', write: true },
    ],
  },
  {
    id: 'C',
    code: 'phd',
    title: 'C. PhD Scholars Module',
    icon: 'fa-graduation-cap',
    permissions: [
      { key: 'phd.view', label: 'View PhD Scholars', desc: 'Access PhD Scholars module & seniority list' },
      { key: 'phd.profile', label: 'View PhD Student Profiles', desc: 'Open detailed PhD scholar profile view' },
      { key: 'phd.add', label: 'Add PhD Scholars', desc: 'Enroll new PhD scholar records', write: true },
      { key: 'phd.edit', label: 'Edit PhD Scholar Records', desc: 'Update PhD scholar metadata & status', write: true },
      { key: 'phd.delete', label: 'Delete PhD Scholar Records', desc: 'Delete PhD scholar records', write: true },
      { key: 'phd.supervisor.view', label: 'View Supervisor Information', desc: 'View Research Supervisor & Co-Supervisor details' },
      { key: 'phd.vault.view', label: 'View Student Vault', desc: 'Browse 15-category PhD Document Vault' },
      { key: 'phd.docs.upload', label: 'Upload PhD Documents', desc: 'Upload documents into PhD Vault categories', write: true },
      { key: 'phd.docs.download', label: 'Download PhD Documents', desc: 'Download documents from PhD Vault' },
      { key: 'phd.docs.delete', label: 'Delete PhD Documents', desc: 'Remove documents from PhD Vault', write: true },
      { key: 'phd.marks.view', label: 'View Semester-wise Marks', desc: 'View PhD course work semester-wise marks' },
      { key: 'phd.progress.view', label: 'View Progress Reports', desc: 'View semester progress report records' },
      { key: 'phd.export', label: 'Export PhD Records', desc: 'Export PhD scholars & seniority lists to Excel' },
    ],
  },
  {
    id: 'D',
    code: 'faculty',
    title: 'D. Faculty Management',
    icon: 'fa-chalkboard-user',
    permissions: [
      { key: 'faculty.view', label: 'View Faculty Directory', desc: 'Browse seniority-ordered Faculty Directory' },
      { key: 'faculty.profile', label: 'View Faculty Profiles', desc: 'Open detailed Faculty member profiles' },
      { key: 'faculty.assigned_students.view', label: 'View Students Assigned to Faculty', desc: 'View Students Under This Faculty mapping & counts' },
      { key: 'faculty.add', label: 'Add Faculty', desc: 'Add new Faculty directory records', write: true },
      { key: 'faculty.edit', label: 'Edit Faculty', desc: 'Edit Faculty profiles & student assignments', write: true },
      { key: 'faculty.delete', label: 'Delete Faculty', desc: 'Delete Faculty records', write: true },
      { key: 'faculty.import', label: 'Import Faculty Excel', desc: 'Bulk import Faculty list from Excel', write: true },
      { key: 'faculty.export', label: 'Export Faculty Excel', desc: 'Export Faculty list preserving seniority order' },
      { key: 'faculty.docs.upload', label: 'Upload Faculty Documents', desc: 'Upload Faculty documents & photos', write: true },
      { key: 'faculty.docs.download', label: 'Download Faculty Documents', desc: 'Download Faculty files & CVs' },
    ],
  },
  {
    id: 'E',
    code: 'staff',
    title: 'E. Staff Management',
    icon: 'fa-users-cog',
    permissions: [
      { key: 'staff.view', label: 'View Staff Directory', desc: 'Browse Staff directory listing' },
      { key: 'staff.profile', label: 'View Staff Profiles', desc: 'Open Staff profile & contact details' },
      { key: 'staff.add', label: 'Add Staff', desc: 'Add new Staff records', write: true },
      { key: 'staff.edit', label: 'Edit Staff', desc: 'Edit existing Staff records', write: true },
      { key: 'staff.delete', label: 'Delete Staff', desc: 'Delete Staff directory entries', write: true },
      { key: 'staff.import', label: 'Import Staff Excel', desc: 'Bulk import Staff directory from Excel', write: true },
      { key: 'staff.export', label: 'Export Staff Excel', desc: 'Export Staff directory to Excel' },
    ],
  },
  {
    id: 'F',
    code: 'vault',
    title: 'F. Document Vault',
    icon: 'fa-folder-open',
    permissions: [
      { key: 'vault.view', label: 'View Documents', desc: 'Access Central Document Repository' },
      { key: 'vault.upload', label: 'Upload Documents', desc: 'Upload departmental & official documents', write: true },
      { key: 'vault.download', label: 'Download Documents', desc: 'Download files via secure signed URLs' },
      { key: 'vault.print', label: 'Print Documents', desc: 'Preview & print documents' },
      { key: 'vault.delete', label: 'Delete Documents', desc: 'Delete documents from Vault & Storage', write: true },
      { key: 'vault.categories.manage', label: 'Manage Document Categories', desc: 'Manage repository category organization', write: true },
      { key: 'vault.restricted.access', label: 'Access Restricted Documents', desc: 'View/handle confidential restricted documents', write: true },
    ],
  },
  {
    id: 'G',
    code: 'templates',
    title: 'G. Templates',
    icon: 'fa-file-alt',
    permissions: [
      { key: 'templates.view', label: 'View Templates', desc: 'Browse official notices & document templates' },
      { key: 'templates.download', label: 'Download Templates', desc: 'Download & generate official templates/NOCs' },
      { key: 'templates.upload', label: 'Upload Templates', desc: 'Upload new department templates', write: true },
      { key: 'templates.edit', label: 'Edit Templates', desc: 'Edit or customize existing templates', write: true },
      { key: 'templates.delete', label: 'Delete Templates', desc: 'Delete templates from repository', write: true },
    ],
  },
  {
    id: 'H',
    code: 'admin',
    title: 'H. Reports & Administration',
    icon: 'fa-shield-alt',
    permissions: [
      { key: 'admin.reports.view', label: 'View Reports', desc: 'Access departmental reports & analytics' },
      { key: 'admin.export.pdf', label: 'Export PDF', desc: 'Generate and export PDF reports' },
      { key: 'admin.export.excel', label: 'Export Excel', desc: 'Export system reports to Excel' },
      { key: 'admin.logs.view', label: 'View Activity Logs', desc: 'Inspect departmental activity & audit logs' },
      { key: 'admin.settings.view', label: 'View System Settings', desc: 'Open System Settings & configuration info' },
      { key: 'admin.settings.modify', label: 'Modify System Settings', desc: 'Modify backups, notice settings & configs', write: true },
      { key: 'admin.users.manage', label: 'Manage User Accounts', desc: 'Create, edit, activate/deactivate user logins', write: true },
      { key: 'admin.permissions.manage', label: 'Manage User Permissions', desc: 'Assign, copy, reset & revoke user permissions', write: true },
    ],
  },
];

export const PERMISSION_KEYS = PERMISSION_GROUPS.flatMap((g) => g.permissions.map((p) => p.key));

export const WRITE_PERMISSION_KEYS = new Set(
  PERMISSION_GROUPS.flatMap((g) => g.permissions.filter((p) => p.write).map((p) => p.key))
);

export const PERMISSION_PRESETS = [
  { id: 'super_admin', label: 'Super Admin – Full System Access', badge: 'Full System Access' },
  { id: 'dept_admin', label: 'Department Admin – Department Administration', badge: 'Department Admin' },
  { id: 'faculty', label: 'Faculty – Faculty Academic Access', badge: 'Faculty Access' },
  { id: 'staff', label: 'Staff – Administrative Access', badge: 'Staff Access' },
  { id: 'read_only', label: 'Read Only – View and Download Only', badge: 'View & Download Only' },
  { id: 'custom', label: 'Custom Access – Individually Configured', badge: 'Custom Access' },
];

export function emptyPermissionsMap() {
  const out = {};
  for (const key of PERMISSION_KEYS) out[key] = false;
  return out;
}

export function getPresetPermissions(preset, fallbackRole = 'read_only') {
  const out = emptyPermissionsMap();
  const target = preset === 'custom' ? fallbackRole : preset;
  if (target === 'super_admin') {
    for (const k of PERMISSION_KEYS) out[k] = true;
    return out;
  }
  if (target === 'dept_admin') {
    for (const k of PERMISSION_KEYS) {
      out[k] = !['vault.restricted.access', 'admin.logs.view', 'admin.permissions.manage'].includes(k);
    }
    return out;
  }
  if (target === 'read_only') {
    for (const k of PERMISSION_KEYS) {
      out[k] = !WRITE_PERMISSION_KEYS.has(k) && k !== 'admin.logs.view' && k !== 'admin.settings.view';
    }
    return out;
  }
  if (target === 'faculty') {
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
  if (target === 'staff') {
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
  if (target === 'student') {
    for (const k of ['students.profile', 'students.docs.view', 'students.docs.download', 'vault.download', 'vault.print']) {
      out[k] = true;
    }
    return out;
  }
  return out;
}

export function resolveEffectivePermissions(profile) {
  const role = (profile?.role || 'read_only').trim();
  if (role === 'super_admin') {
    return getPresetPermissions('super_admin');
  }
  const base = getPresetPermissions(role);
  const raw = profile?.permissions && typeof profile.permissions === 'object' ? profile.permissions : {};
  const merged = emptyPermissionsMap();
  for (const key of PERMISSION_KEYS) {
    const hasOwn = Object.prototype.hasOwnProperty.call(raw, key);
    const val = hasOwn ? Boolean(raw[key]) : Boolean(base[key]);
    merged[key] = role === 'read_only' && WRITE_PERMISSION_KEYS.has(key) ? false : val;
  }
  return merged;
}

const LEGACY_PERMISSION_MAP = {
  view_dashboard: ['dashboard.view'],
  view_students: ['students.view', 'phd.view'],
  edit_students: ['students.add', 'students.edit', 'phd.add', 'phd.edit'],
  view_faculty: ['faculty.view', 'faculty.profile'],
  edit_faculty: ['faculty.add', 'faculty.edit'],
  view_staff: ['staff.view', 'staff.profile'],
  edit_staff: ['staff.add', 'staff.edit'],
  view_documents: ['vault.view', 'phd.vault.view', 'students.docs.view', 'templates.view'],
  upload_documents: ['vault.upload', 'phd.docs.upload', 'students.docs.upload', 'faculty.docs.upload', 'templates.upload'],
  download_documents: ['vault.download', 'phd.docs.download', 'students.docs.download', 'faculty.docs.download', 'templates.download'],
  view_notices: ['templates.view', 'templates.download'],
  issue_noc: ['students.edit', 'students.docs.upload'],
  manage_system_users: ['admin.users.manage'],
  manage_department_users: ['admin.users.manage', 'admin.permissions.manage'],
  manage_permissions: ['admin.permissions.manage'],
  view_system_logs: ['admin.logs.view'],
  manage_backups: ['admin.settings.modify'],
};

export function evaluatePermission(session, actionOrKey) {
  if (!session || session.status !== 'active') return false;
  if (actionOrKey === 'is_student_only') return session.role === 'student';
  if (actionOrKey === 'change_own_password' || actionOrKey === 'update_personal_profile') return true;
  if (session.role === 'super_admin') return true;

  const perms = session.permissions || resolveEffectivePermissions(session);
  if (session.role === 'read_only' && WRITE_PERMISSION_KEYS.has(actionOrKey)) {
    return false;
  }

  if (Object.prototype.hasOwnProperty.call(perms, actionOrKey)) {
    return Boolean(perms[actionOrKey]);
  }

  if (Array.isArray(LEGACY_PERMISSION_MAP[actionOrKey])) {
    const keys = LEGACY_PERMISSION_MAP[actionOrKey];
    if (session.role === 'read_only' && keys.every((k) => WRITE_PERMISSION_KEYS.has(k))) {
      return false;
    }
    return keys.some((k) => Boolean(perms[k]));
  }

  return false;
}

export function summarizePermissions(permsMap, role = '') {
  if (role === 'super_admin') {
    return {
      enabled: PERMISSION_KEYS.length,
      total: PERMISSION_KEYS.length,
      label: `All ${PERMISSION_KEYS.length}/${PERMISSION_KEYS.length} Full Access`,
      groups: PERMISSION_GROUPS.map((g) => ({
        id: g.id,
        title: g.title,
        enabled: g.permissions.length,
        total: g.permissions.length,
      })),
    };
  }
  const map = permsMap || {};
  let enabled = 0;
  const groups = PERMISSION_GROUPS.map((g) => {
    let ge = 0;
    for (const p of g.permissions) {
      if (map[p.key]) {
        ge += 1;
        enabled += 1;
      }
    }
    return { id: g.id, title: g.title, enabled: ge, total: g.permissions.length };
  });
  return {
    enabled,
    total: PERMISSION_KEYS.length,
    label: `${enabled}/${PERMISSION_KEYS.length} Permissions`,
    groups,
  };
}

export function getPresetLabel(presetId) {
  const found = PERMISSION_PRESETS.find((p) => p.id === presetId);
  if (found) return found.label;
  if (presetId === 'student') return 'Student – Portal Access';
  return presetId || 'Custom Access';
}

export function renderPermissionConfiguratorHtml({
  idPrefix = 'perm-cfg',
  targetRole = 'faculty',
  preset = 'faculty',
  permissions = null,
  callerSession = null,
  expandFirst = true,
} = {}) {
  const resolved = permissions ? { ...permissions } : getPresetPermissions(preset === 'custom' ? targetRole : preset, targetRole);
  const summary = summarizePermissions(resolved, targetRole);
  const isTargetReadOnly = targetRole === 'read_only';
  const isTargetSuperAdmin = targetRole === 'super_admin';
  const isCallerSuperAdmin = callerSession?.role === 'super_admin';

  const presetOptionsHtml = PERMISSION_PRESETS.map((p) => {
    const disabled = !isCallerSuperAdmin && p.id === 'super_admin' ? 'disabled' : '';
    return `<option value="${p.id}" ${preset === p.id ? 'selected' : ''} ${disabled}>${p.label}</option>`;
  }).join('');

  const groupsHtml = PERMISSION_GROUPS.map((grp, idx) => {
    const gStats = summary.groups[idx];
    const allChecked = gStats.enabled === gStats.total;
    const isOpen = expandFirst && idx === 0;

    const itemsHtml = grp.permissions.map((perm) => {
      const writeBlocked = isTargetReadOnly && Boolean(perm.write);
      const authBlocked = !isTargetSuperAdmin && !isCallerSuperAdmin && !evaluatePermission(callerSession, perm.key);
      const isDisabled = isTargetSuperAdmin || writeBlocked || authBlocked;
      const isChecked = isTargetSuperAdmin ? true : (writeBlocked ? false : Boolean(resolved[perm.key]));
      const lockHint = isTargetSuperAdmin
        ? 'Fixed Super Admin capability'
        : (writeBlocked ? 'Blocked for Read-Only role' : (authBlocked ? 'Exceeds your own authority' : ''));

      return `
        <label class="perm-item-card ${isChecked ? 'is-enabled' : ''} ${isDisabled ? 'is-disabled' : ''}" title="${lockHint || perm.desc}">
          <div class="perm-item-text">
            <div class="perm-item-title">
              ${perm.label}
              ${perm.write ? '<span class="perm-write-tag">WRITE</span>' : '<span class="perm-read-tag">READ</span>'}
            </div>
            <div class="perm-item-desc">${lockHint || perm.desc}</div>
          </div>
          <input type="checkbox"
                 class="perm-toggle-cb"
                 data-perm-key="${perm.key}"
                 data-group-id="${grp.id}"
                 data-is-write="${perm.write ? '1' : '0'}"
                 ${isChecked ? 'checked' : ''}
                 ${isDisabled ? 'disabled' : ''}>
        </label>
      `;
    }).join('');

    return `
      <div class="perm-group-box ${isOpen ? 'is-open' : ''}" data-perm-group="${grp.id}">
        <div class="perm-group-header" data-toggle-group="${grp.id}">
          <div class="perm-group-title-wrap">
            <i class="fas ${grp.icon} text-primary"></i>
            <span class="perm-group-title">${grp.title}</span>
            <span class="perm-group-counter" data-group-counter="${grp.id}">${gStats.enabled}/${gStats.total}</span>
          </div>
          <div class="perm-group-actions">
            ${!isTargetSuperAdmin ? `
              <button type="button" class="btn btn-outline btn-xs perm-select-all-btn" data-select-group="${grp.id}" data-mode="all">Select All</button>
              <button type="button" class="btn btn-outline btn-xs perm-deselect-all-btn" data-select-group="${grp.id}" data-mode="none">Deselect All</button>
            ` : ''}
            <i class="fas fa-chevron-down perm-group-chevron"></i>
          </div>
        </div>
        <div class="perm-group-body">
          <div class="perm-items-grid">${itemsHtml}</div>
        </div>
      </div>
    `;
  }).join('');

  return `
    <div id="${idPrefix}-root" class="perm-configurator" data-target-role="${targetRole}">
      <div class="perm-cfg-toolbar">
        <div class="perm-preset-field">
          <label class="form-label" style="margin-bottom:0.35rem;font-size:0.82rem;">Permission Preset Template</label>
          <select id="${idPrefix}-preset" class="form-control" ${isTargetSuperAdmin ? 'disabled' : ''}>
            ${presetOptionsHtml}
          </select>
        </div>
        <div class="perm-summary-pill">
          <i class="fas fa-key"></i>
          <span id="${idPrefix}-summary-text">${summary.enabled} of ${summary.total} Permissions Enabled</span>
        </div>
      </div>
      ${isTargetReadOnly ? `
        <div class="perm-guard-banner">
          <i class="fas fa-lock"></i>
          <span><strong>Read-Only Guard Active:</strong> Write, upload, edit, delete, and administrative permissions remain locked for Read-Only accounts.</span>
        </div>
      ` : ''}
      ${isTargetSuperAdmin ? `
        <div class="perm-guard-banner">
          <i class="fas fa-crown"></i>
          <span><strong>Super Admin Policy:</strong> Primary Super Admin retains unrestricted full access across all ${PERMISSION_KEYS.length} permissions.</span>
        </div>
      ` : ''}
      <div class="perm-groups-accordion">
        ${groupsHtml}
      </div>
    </div>
  `;
}

export function bindPermissionConfigurator(container, {
  idPrefix = 'perm-cfg',
  targetRole = 'faculty',
  callerSession = null,
  onChange = null,
} = {}) {
  const root = container.querySelector(`#${idPrefix}-root`);
  if (!root) return null;

  let currentRole = targetRole;
  const presetSel = root.querySelector(`#${idPrefix}-preset`);
  const summaryEl = root.querySelector(`#${idPrefix}-summary-text`);

  const readState = () => {
    const perms = emptyPermissionsMap();
    root.querySelectorAll('.perm-toggle-cb').forEach((cb) => {
      const k = cb.getAttribute('data-perm-key');
      if (k) perms[k] = cb.checked;
    });
    return {
      preset: presetSel ? presetSel.value : 'custom',
      permissions: perms,
      summary: summarizePermissions(perms, currentRole),
    };
  };

  const refreshCounters = () => {
    const state = readState();
    if (summaryEl) {
      summaryEl.textContent = `${state.summary.enabled} of ${state.summary.total} Permissions Enabled`;
    }
    state.summary.groups.forEach((gs) => {
      const badge = root.querySelector(`[data-group-counter="${gs.id}"]`);
      if (badge) badge.textContent = `${gs.enabled}/${gs.total}`;
    });
    if (typeof onChange === 'function') onChange(state);
    return state;
  };

  const applyMapToCheckboxes = (map, roleOverride = currentRole) => {
    currentRole = roleOverride;
    const isReadOnly = currentRole === 'read_only';
    const isSuper = currentRole === 'super_admin';
    const isCallerSuper = callerSession?.role === 'super_admin';

    root.querySelectorAll('.perm-toggle-cb').forEach((cb) => {
      const k = cb.getAttribute('data-perm-key');
      const isWrite = cb.getAttribute('data-is-write') === '1';
      const writeBlocked = isReadOnly && isWrite;
      const authBlocked = !isSuper && !isCallerSuper && !evaluatePermission(callerSession, k);
      cb.disabled = isSuper || writeBlocked || authBlocked;
      cb.checked = isSuper ? true : (writeBlocked || authBlocked ? false : Boolean(map[k]));
      const card = cb.closest('.perm-item-card');
      if (card) {
        card.classList.toggle('is-enabled', cb.checked);
        card.classList.toggle('is-disabled', cb.disabled);
      }
    });
    refreshCounters();
  };

  root.querySelectorAll('[data-toggle-group]').forEach((hdr) => {
    hdr.addEventListener('click', (e) => {
      if (e.target.closest('button')) return;
      const grpBox = hdr.closest('.perm-group-box');
      if (grpBox) grpBox.classList.toggle('is-open');
    });
  });

  root.querySelectorAll('[data-select-group]').forEach((btn) => {
    btn.addEventListener('click', (e) => {
      e.preventDefault();
      e.stopPropagation();
      const grpId = btn.getAttribute('data-select-group');
      const mode = btn.getAttribute('data-mode');
      const enable = mode === 'all';
      root.querySelectorAll(`.perm-toggle-cb[data-group-id="${grpId}"]`).forEach((cb) => {
        if (!cb.disabled) {
          cb.checked = enable;
          cb.closest('.perm-item-card')?.classList.toggle('is-enabled', enable);
        }
      });
      if (presetSel && presetSel.value !== 'custom') presetSel.value = 'custom';
      refreshCounters();
    });
  });

  root.querySelectorAll('.perm-toggle-cb').forEach((cb) => {
    cb.addEventListener('change', () => {
      cb.closest('.perm-item-card')?.classList.toggle('is-enabled', cb.checked);
      if (presetSel && presetSel.value !== 'custom') presetSel.value = 'custom';
      refreshCounters();
    });
  });

  if (presetSel) {
    presetSel.addEventListener('change', () => {
      const p = presetSel.value;
      if (p !== 'custom') {
        applyMapToCheckboxes(getPresetPermissions(p, currentRole), currentRole);
      } else {
        refreshCounters();
      }
    });
  }

  refreshCounters();
  return {
    getState: readState,
    setRoleAndPreset: (newRole, newPreset = null) => {
      const p = newPreset || newRole;
      if (presetSel) {
        presetSel.value = PERMISSION_PRESETS.some((x) => x.id === p) ? p : 'custom';
        presetSel.disabled = newRole === 'super_admin';
      }
      applyMapToCheckboxes(getPresetPermissions(p, newRole), newRole);
    },
    applyMap: (map) => applyMapToCheckboxes(map, currentRole),
  };
}
