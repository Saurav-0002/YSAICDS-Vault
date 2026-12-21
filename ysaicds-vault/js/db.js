// YSAICDS Vault - Supabase PostgreSQL & Cloud Storage Database Layer
import { ensureSupabaseClient, callEdgeFunction } from './supabase.js?v=2';
import { VaultStorage, STORAGE_BUCKET } from './storage.js?v=2';

const SUPER_ADMIN_EMAIL = 'saurabhsharma7707@gmail.com';
const LEGACY_INDEXED_DB_NAME = 'YsaicdsVaultDB';
const IDB_RETIRED_KEY = 'ysaicds_idb_retired_v1';

// Helper kept for compatibility with callers expecting hashPassword export
export async function hashPassword(password) {
  const msgBuffer = new TextEncoder().encode(password);
  const hashBuffer = await crypto.subtle.digest('SHA-256', msgBuffer);
  const hashArray = Array.from(new Uint8Array(hashBuffer));
  return hashArray.map(b => b.toString(16).padStart(2, '0')).join('');
}

function isInlineBinaryData(val) {
  if (!val || typeof val !== 'string') return false;
  if (VaultStorage.isStorageRef(val)) return false;
  return (
    val.startsWith('data:') ||
    val.startsWith('JVBERi') ||
    val.startsWith('iVBORw0KGgo') ||
    val.startsWith('/9j/') ||
    val.startsWith('UEsDB')
  );
}

function toValidDateOrNull(val) {
  if (!val || typeof val !== 'string') return null;
  const trimmed = val.trim();
  if (!trimmed) return null;
  if (/^\d{4}-\d{2}-\d{2}$/.test(trimmed)) return trimmed;
  const parsed = new Date(trimmed);
  if (Number.isNaN(parsed.getTime())) return null;
  return parsed.toISOString().split('T')[0];
}

function normalizePersonNameForMatch(name) {
  return String(name || '')
    .toLowerCase()
    .replace(/\b(prof\.?|dr\.?|mr\.?|mrs\.?|ms\.?|er\.?|hod|hos)\b/g, ' ')
    .replace(/[().]/g, ' ')
    .replace(/\s+/g, ' ')
    .trim();
}

function isUuid(val) {
  return /^[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12}$/i.test(String(val || '').trim());
}

async function getCurrentAuthContext(supabase) {
  try {
    const { data: { session } } = await supabase.auth.getSession();
    return session?.user || null;
  } catch (_) {
    return null;
  }
}

async function offloadStudentBinariesToStorage(student) {
  if (!student || !student.regNo) return student;
  const reg = VaultStorage.sanitizeSegment(student.regNo, 'scholar');
  const clone = structuredClone(student);

  if (isInlineBinaryData(clone.nocFile)) {
    clone.nocFile = await VaultStorage.uploadFile(
      `students/${reg}/noc_${Date.now()}.pdf`,
      clone.nocFile
    );
  }
  if (isInlineBinaryData(clone.photo)) {
    clone.photo = await VaultStorage.uploadFile(
      `students/${reg}/photo_${Date.now()}`,
      clone.photo
    );
  }
  if (isInlineBinaryData(clone.noDuesFile)) {
    clone.noDuesFile = await VaultStorage.uploadFile(
      `students/${reg}/no_dues_${Date.now()}`,
      clone.noDuesFile
    );
  }
  if (isInlineBinaryData(clone.plagiarismFile)) {
    clone.plagiarismFile = await VaultStorage.uploadFile(
      `students/${reg}/plagiarism_${Date.now()}`,
      clone.plagiarismFile
    );
  }
  if (isInlineBinaryData(clone.feeSlipFile)) {
    clone.feeSlipFile = await VaultStorage.uploadFile(
      `students/${reg}/fee_slip_${Date.now()}`,
      clone.feeSlipFile
    );
  }

  const directFileKeys = [
    'racCommitteeOrder', 'guideAllocationLetter', 'synopsisNotice', 'synopsisSubmission',
    'synopsisApproval', 'progressReportNotice', 'preThesisNotice', 'preThesisSubmission',
    'preThesisApproval', 'finalThesisNotice', 'thesisSubmission', 'thesisApproval'
  ];
  for (const fk of directFileKeys) {
    if (isInlineBinaryData(clone[fk])) {
      clone[fk] = await VaultStorage.uploadFile(
        `students/${reg}/${fk}_${Date.now()}`,
        clone[fk]
      );
    }
  }

  if (clone.vault && typeof clone.vault === 'object') {
    for (const [slotKey, entry] of Object.entries(clone.vault)) {
      if (entry && isInlineBinaryData(entry.fileBase64)) {
        const safeName = VaultStorage.sanitizeSegment(entry.name || `${slotKey}.pdf`, `${slotKey}.pdf`);
        entry.fileBase64 = await VaultStorage.uploadFile(
          `students/${reg}/${slotKey}_${Date.now()}_${safeName}`,
          entry.fileBase64
        );
        entry.storagePath = VaultStorage.extractPath(entry.fileBase64);
      }
    }
  }

  if (Array.isArray(clone.vaultFiles)) {
    for (let i = 0; i < clone.vaultFiles.length; i++) {
      const vf = clone.vaultFiles[i];
      if (vf && isInlineBinaryData(vf.fileBase64)) {
        const safeName = VaultStorage.sanitizeSegment(vf.name || `vault_${i}.pdf`, `vault_${i}.pdf`);
        vf.fileBase64 = await VaultStorage.uploadFile(
          `students/${reg}/other_${Date.now()}_${i}_${safeName}`,
          vf.fileBase64
        );
        vf.storagePath = VaultStorage.extractPath(vf.fileBase64);
      }
    }
  }

  if (Array.isArray(clone.documents)) {
    for (let i = 0; i < clone.documents.length; i++) {
      const doc = clone.documents[i];
      if (doc && isInlineBinaryData(doc.fileBase64)) {
        const safeName = VaultStorage.sanitizeSegment(doc.name || `doc_${i}.pdf`, `doc_${i}.pdf`);
        doc.fileBase64 = await VaultStorage.uploadFile(
          `students/${reg}/doc_${Date.now()}_${i}_${safeName}`,
          doc.fileBase64
        );
      }
      if (doc && isInlineBinaryData(doc.file)) {
        const safeName = VaultStorage.sanitizeSegment(doc.name || `doc_${i}.pdf`, `doc_${i}.pdf`);
        doc.file = await VaultStorage.uploadFile(
          `students/${reg}/doc_${Date.now()}_${i}_${safeName}`,
          doc.file
        );
      }
    }
  }

  if (Array.isArray(clone.progressReports)) {
    for (let i = 0; i < clone.progressReports.length; i++) {
      const pr = clone.progressReports[i];
      if (pr && isInlineBinaryData(pr.file)) {
        pr.file = await VaultStorage.uploadFile(
          `students/${reg}/progress_sem${pr.semester || i}_${Date.now()}.pdf`,
          pr.file
        );
      }
    }
  }

  if (Array.isArray(clone.phdMarks)) {
    for (let i = 0; i < clone.phdMarks.length; i++) {
      const mk = clone.phdMarks[i];
      if (mk && isInlineBinaryData(mk.fileBase64)) {
        const safeName = VaultStorage.sanitizeSegment(mk.name || `marks_${i}.pdf`, `marks_${i}.pdf`);
        mk.fileBase64 = await VaultStorage.uploadFile(
          `students/${reg}/marks_${Date.now()}_${i}_${safeName}`,
          mk.fileBase64
        );
      }
    }
  }

  if (Array.isArray(clone.committeeHistory)) {
    for (let i = 0; i < clone.committeeHistory.length; i++) {
      const ch = clone.committeeHistory[i];
      if (ch && isInlineBinaryData(ch.fileBase64)) {
        const safeName = VaultStorage.sanitizeSegment(ch.fileName || `committee_${i}.pdf`, `committee_${i}.pdf`);
        ch.fileBase64 = await VaultStorage.uploadFile(
          `students/${reg}/committee_hist_${Date.now()}_${i}_${safeName}`,
          ch.fileBase64
        );
      }
    }
  }

  if (clone.discontinuationNotice && isInlineBinaryData(clone.discontinuationNotice.fileBase64)) {
    const safeName = VaultStorage.sanitizeSegment(clone.discontinuationNotice.name || 'discontinuation.pdf');
    clone.discontinuationNotice.fileBase64 = await VaultStorage.uploadFile(
      `students/${reg}/discontinuation_${Date.now()}_${safeName}`,
      clone.discontinuationNotice.fileBase64
    );
  }

  return clone;
}

async function offloadPersonBinariesToStorage(folder, idValue, person) {
  const safeId = VaultStorage.sanitizeSegment(idValue, 'record');
  const clone = structuredClone(person);

  if (isInlineBinaryData(clone.photo)) {
    clone.photo = await VaultStorage.uploadFile(
      `${folder}/${safeId}/photo_${Date.now()}`,
      clone.photo
    );
  }

  if (Array.isArray(clone.documents)) {
    for (let i = 0; i < clone.documents.length; i++) {
      const d = clone.documents[i];
      if (d && isInlineBinaryData(d.file)) {
        const safeName = VaultStorage.sanitizeSegment(d.name || `doc_${i}.pdf`);
        d.file = await VaultStorage.uploadFile(
          `${folder}/${safeId}/doc_${Date.now()}_${i}_${safeName}`,
          d.file
        );
      }
      if (d && isInlineBinaryData(d.fileBase64)) {
        const safeName = VaultStorage.sanitizeSegment(d.name || `doc_${i}.pdf`);
        d.fileBase64 = await VaultStorage.uploadFile(
          `${folder}/${safeId}/doc_${Date.now()}_${i}_${safeName}`,
          d.fileBase64
        );
      }
    }
  }

  return clone;
}

function toSupabaseStudentRow(s) {
  return {
    reg_no: String(s.regNo).trim(),
    roll_no: s.rollNo ? String(s.rollNo).trim() : null,
    name: String(s.name || '').trim(),
    student_type: s.type || 'UG',
    programme: s.programme ? String(s.programme).trim() : null,
    semester: s.semester != null && String(s.semester).trim() !== '' ? String(s.semester).trim() : null,
    batch: s.batch ? String(s.batch).trim() : (s.admissionYear ? String(s.admissionYear).trim() : null),
    mobile: s.mobile ? String(s.mobile).trim() : null,
    email: s.email ? String(s.email).trim() : null,
    admission_date: toValidDateOrNull(s.admissionDate),
    status: s.status || 'active',
    profile_data: s,
    updated_at: new Date().toISOString()
  };
}

function fromSupabaseStudentRow(row) {
  if (!row) return undefined;
  const pd = row.profile_data && typeof row.profile_data === 'object' ? row.profile_data : {};
  const result = {
    ...pd,
    regNo: row.reg_no,
    name: row.name || pd.name || '',
    type: row.student_type || pd.type || 'UG',
    status: row.status || pd.status || 'active'
  };
  if (row.roll_no != null && pd.rollNo === undefined) result.rollNo = row.roll_no;
  if (row.programme != null && pd.programme === undefined) result.programme = row.programme;
  if (row.semester != null && pd.semester === undefined) result.semester = row.semester;
  if (row.batch != null && pd.batch === undefined && pd.admissionYear === undefined) result.batch = row.batch;
  if (row.mobile != null && pd.mobile === undefined) result.mobile = row.mobile;
  if (row.email != null && pd.email === undefined) result.email = row.email;
  if (row.admission_date != null && pd.admissionDate === undefined) result.admissionDate = row.admission_date;
  return result;
}

export function parsePositiveSeniorityOrder(val) {
  if (val === null || val === undefined || val === '') return null;
  const num = Number(val);
  return Number.isInteger(num) && num > 0 ? num : null;
}

export function sortFacultyBySeniority(list) {
  if (!Array.isArray(list)) return [];
  return [...list].sort((a, b) => {
    const rankA = parsePositiveSeniorityOrder(a?.seniorityOrder)
      ?? parsePositiveSeniorityOrder(a?.tNo)
      ?? Number.MAX_SAFE_INTEGER;
    const rankB = parsePositiveSeniorityOrder(b?.seniorityOrder)
      ?? parsePositiveSeniorityOrder(b?.tNo)
      ?? Number.MAX_SAFE_INTEGER;
    if (rankA !== rankB) return rankA - rankB;

    const tsA = a?.createdAt ? Date.parse(a.createdAt) : Number.MAX_SAFE_INTEGER;
    const tsB = b?.createdAt ? Date.parse(b.createdAt) : Number.MAX_SAFE_INTEGER;
    if (Number.isFinite(tsA) && Number.isFinite(tsB) && tsA !== tsB) return tsA - tsB;
    return 0;
  });
}

function toSupabaseFacultyRow(f) {
  const resolvedOrder = parsePositiveSeniorityOrder(f.seniorityOrder)
    ?? parsePositiveSeniorityOrder(f.tNo);
  const profilePayload = { ...f };
  if (resolvedOrder !== null) {
    profilePayload.seniorityOrder = resolvedOrder;
  }
  return {
    faculty_id: String(f.facultyId).trim(),
    name: String(f.name || '').trim(),
    email: f.email ? String(f.email).trim() : null,
    designation: f.designation ? String(f.designation).trim() : null,
    department: f.department ? String(f.department).trim() : (f.faculty_type || null),
    status: f.status || 'active',
    seniority_order: resolvedOrder,
    profile_data: profilePayload,
    updated_at: new Date().toISOString()
  };
}

function fromSupabaseFacultyRow(row) {
  if (!row) return undefined;
  const pd = row.profile_data && typeof row.profile_data === 'object' ? row.profile_data : {};
  const resolvedOrder = parsePositiveSeniorityOrder(row.seniority_order)
    ?? parsePositiveSeniorityOrder(pd.seniorityOrder)
    ?? parsePositiveSeniorityOrder(pd.tNo);
  return {
    ...pd,
    facultyId: row.faculty_id,
    name: row.name || pd.name || '',
    email: row.email || pd.email || '',
    designation: row.designation || pd.designation || '',
    department: row.department || pd.department || '',
    faculty_type: pd.faculty_type || (String(row.department || '').toLowerCase().includes('math') ? 'Mathematics' : 'CSE'),
    seniorityOrder: resolvedOrder,
    createdAt: row.created_at || pd.createdAt || null,
    status: row.status || pd.status || 'active'
  };
}

function toSupabaseStaffRow(s) {
  return {
    staff_id: String(s.staffId).trim(),
    name: String(s.name || '').trim(),
    email: s.email ? String(s.email).trim() : null,
    designation: s.designation ? String(s.designation).trim() : null,
    department: s.department ? String(s.department).trim() : null,
    status: s.status || 'active',
    profile_data: s,
    updated_at: new Date().toISOString()
  };
}

function fromSupabaseStaffRow(row) {
  if (!row) return undefined;
  const pd = row.profile_data && typeof row.profile_data === 'object' ? row.profile_data : {};
  return {
    ...pd,
    staffId: row.staff_id,
    name: row.name || pd.name || '',
    email: row.email || pd.email || '',
    designation: row.designation || pd.designation || '',
    department: row.department || pd.department || '',
    status: row.status || pd.status || 'active'
  };
}

function fromSupabaseDocumentRow(row) {
  if (!row) return undefined;
  const meta = row.metadata && typeof row.metadata === 'object' ? row.metadata : {};
  const storageRef = row.storage_path
    ? `sb://${row.bucket_name || STORAGE_BUCKET}/${row.storage_path}`
    : (meta.fileBase64 || '');

  return {
    ...meta,
    docId: row.doc_id,
    name: meta.name || row.file_name || row.doc_id,
    category: row.category || meta.category || 'Others',
    studentRegNo: row.student_reg_no || meta.studentRegNo || '',
    facultyId: row.faculty_id || meta.facultyId || '',
    staffId: row.staff_id || meta.staffId || '',
    storagePath: row.storage_path || '',
    bucketName: row.bucket_name || STORAGE_BUCKET,
    mimeType: row.mime_type || meta.mimeType || '',
    fileSize: row.file_size || meta.fileSize || 0,
    fileBase64: storageRef,
    uploadDate: meta.uploadDate || row.created_at
  };
}

function fromSupabaseTemplateRow(row) {
  if (!row) return undefined;
  const content = row.content && typeof row.content === 'object' ? row.content : {};
  return {
    ...content,
    templateId: row.template_id,
    name: row.name || content.name || '',
    category: row.category || content.category || '',
    storagePath: row.storage_path || content.storagePath || '',
    isActive: row.is_active !== false,
    createdAt: row.created_at,
    updatedAt: row.updated_at || content.updatedAt
  };
}

const PROFILE_SELECT_COLS = 'id, email, full_name, role, status, username, employee_id, linked_faculty_id, linked_staff_id, linked_student_reg_no, department, designation, mobile, qualification, faculty_type, specialization, permission_preset, permissions, has_custom_permissions, permissions_updated_at, permissions_updated_by, permissions_updated_by_name, invited_at, last_password_reset_at, created_at, updated_at';

function fromSupabaseProfileRow(row) {
  if (!row) return undefined;
  return {
    id: row.id,
    username: row.username || row.email,
    email: row.email,
    name: row.full_name || row.username || row.email,
    role: row.role,
    status: row.status || 'active',
    employeeId: row.employee_id || '',
    linkedFacultyId: row.linked_faculty_id || '',
    linkedStaffId: row.linked_staff_id || '',
    linkedStudentRegNo: row.linked_student_reg_no || '',
    department: row.department || '',
    designation: row.designation || '',
    mobile: row.mobile || '',
    qualification: row.qualification || '',
    facultyType: row.faculty_type || '',
    specialization: row.specialization || '',
    permissionPreset: row.permission_preset || row.role || 'custom',
    permissions: row.permissions && typeof row.permissions === 'object' ? row.permissions : {},
    hasCustomPermissions: Boolean(row.has_custom_permissions),
    permissionsUpdatedAt: row.permissions_updated_at || null,
    permissionsUpdatedBy: row.permissions_updated_by || null,
    permissionsUpdatedByName: row.permissions_updated_by_name || '',
    invitedAt: row.invited_at || null,
    lastPasswordResetAt: row.last_password_reset_at || null,
    createdAt: row.created_at,
    updatedAt: row.updated_at || row.created_at
  };
}

function fromSupabaseAssignmentRow(row) {
  if (!row) return undefined;
  return {
    id: row.id,
    studentRegNo: row.student_reg_no,
    facultyId: row.faculty_id || '',
    facultyUserId: row.faculty_user_id || '',
    facultyEmail: row.faculty_email || '',
    assignmentType: row.assignment_type,
    notes: row.notes || '',
    assignedBy: row.assigned_by || '',
    createdAt: row.created_at,
    updatedAt: row.updated_at
  };
}

export class VaultDB {
  // Retire legacy browser IndexedDB store once so no stale local testing data lingers
  static retireLegacyIndexedDB() {
    try {
      if (typeof localStorage !== 'undefined' && localStorage.getItem(IDB_RETIRED_KEY) === 'true') {
        return;
      }
      if (typeof window !== 'undefined' && window.indexedDB && typeof window.indexedDB.deleteDatabase === 'function') {
        const req = window.indexedDB.deleteDatabase(LEGACY_INDEXED_DB_NAME);
        req.onsuccess = () => {
          try { localStorage.setItem(IDB_RETIRED_KEY, 'true'); } catch (_) {}
        };
        req.onerror = () => {};
        req.onblocked = () => {};
      } else if (typeof localStorage !== 'undefined') {
        localStorage.setItem(IDB_RETIRED_KEY, 'true');
      }
    } catch (_) {}
  }

  static async init(onProgress) {
    if (onProgress) onProgress('Connecting to Supabase Cloud...');
    this.retireLegacyIndexedDB();

    // Remove legacy local auth token keys if still present
    try {
      if (typeof sessionStorage !== 'undefined') sessionStorage.removeItem('ysaicds_session');
      if (typeof localStorage !== 'undefined') localStorage.removeItem('ysaicds_session');
    } catch (_) {}

    let supabase;
    try {
      supabase = await ensureSupabaseClient();
    } catch (err) {
      console.warn('Supabase client not yet initialized:', err?.message || err);
      return;
    }

    // Only verify cloud tables when an authenticated Supabase user session exists
    const authUser = await getCurrentAuthContext(supabase);
    if (!authUser) {
      if (onProgress) onProgress('Ready for Supabase Sign In...');
      return;
    }

    if (onProgress) onProgress('Verifying cloud settings & faculty schema...');
    try {
      const allFaculty = await this.getAll('faculty');
      for (const fac of allFaculty) {
        if (!fac.faculty_type) {
          const spec = String(fac.specialization || '').toLowerCase();
          const dept = String(fac.department || '').toLowerCase();
          const des = String(fac.designation || '').toLowerCase();
          fac.faculty_type = (spec.includes('math') || dept.includes('math') || des.includes('math')) ? 'Mathematics' : 'CSE';
          await this.put('faculty', fac);
        }
      }
    } catch (err) {
      console.warn('Cloud init check note:', err?.message || err);
    }
  }

  // Get all items in a cloud table
  static async getAll(storeName) {
    const supabase = await ensureSupabaseClient();

    switch (storeName) {
      case 'students': {
        const { data, error } = await supabase
          .from('students')
          .select('*')
          .order('created_at', { ascending: false });
        if (error) throw new Error(error.message);
        return (data || []).map(fromSupabaseStudentRow);
      }
      case 'faculty': {
        const { data, error } = await supabase
          .from('faculty')
          .select('*')
          .order('seniority_order', { ascending: true, nullsFirst: false })
          .order('created_at', { ascending: true });
        if (error) throw new Error(error.message);
        return sortFacultyBySeniority((data || []).map(fromSupabaseFacultyRow));
      }
      case 'staff': {
        const { data, error } = await supabase
          .from('staff')
          .select('*')
          .order('created_at', { ascending: false });
        if (error) throw new Error(error.message);
        return (data || []).map(fromSupabaseStaffRow);
      }
      case 'documents': {
        const { data, error } = await supabase
          .from('documents')
          .select('*')
          .order('created_at', { ascending: false });
        if (error) throw new Error(error.message);
        return (data || []).map(fromSupabaseDocumentRow);
      }
      case 'templates': {
        const { data, error } = await supabase
          .from('templates')
          .select('*')
          .order('created_at', { ascending: false });
        if (error) throw new Error(error.message);
        return (data || []).map(fromSupabaseTemplateRow);
      }
      case 'activity_logs': {
        const { data, error } = await supabase
          .from('activity_logs')
          .select('*')
          .order('created_at', { ascending: false });
        if (error) {
          // Non-super-admin users cannot read activity_logs under RLS; return empty cleanly
          return [];
        }
        return (data || []).map(r => ({
          id: r.id,
          userId: r.username || r.user_id || 'SYSTEM',
          username: r.username || '',
          userName: r.user_name || r.username || 'System',
          action: r.action,
          details: r.details || '',
          timestamp: r.created_at
        }));
      }
      case 'settings': {
        const { data, error } = await supabase
          .from('app_settings')
          .select('key, value');
        if (error) throw new Error(error.message);
        return (data || []).map(r => ({ key: r.key, value: r.value }));
      }
      case 'users': {
        const { data, error } = await supabase
          .from('profiles')
          .select(PROFILE_SELECT_COLS)
          .order('created_at', { ascending: false });
        if (error) throw new Error(error.message);
        return (data || []).map(fromSupabaseProfileRow);
      }
      case 'faculty_student_assignments': {
        const { data, error } = await supabase
          .from('faculty_student_assignments')
          .select('*')
          .order('created_at', { ascending: false });
        if (error) throw new Error(error.message);
        return (data || []).map(fromSupabaseAssignmentRow);
      }
      default:
        throw new Error(`Unknown store: ${storeName}`);
    }
  }

  // Get a single record by primary key
  static async get(storeName, key) {
    if (key === undefined || key === null || key === '') return undefined;
    const supabase = await ensureSupabaseClient();

    switch (storeName) {
      case 'students': {
        const { data, error } = await supabase
          .from('students')
          .select('*')
          .eq('reg_no', String(key).trim())
          .maybeSingle();
        if (error) throw new Error(error.message);
        return fromSupabaseStudentRow(data);
      }
      case 'faculty': {
        const { data, error } = await supabase
          .from('faculty')
          .select('*')
          .eq('faculty_id', String(key).trim())
          .maybeSingle();
        if (error) throw new Error(error.message);
        return fromSupabaseFacultyRow(data);
      }
      case 'staff': {
        const { data, error } = await supabase
          .from('staff')
          .select('*')
          .eq('staff_id', String(key).trim())
          .maybeSingle();
        if (error) throw new Error(error.message);
        return fromSupabaseStaffRow(data);
      }
      case 'documents': {
        const { data, error } = await supabase
          .from('documents')
          .select('*')
          .eq('doc_id', String(key).trim())
          .maybeSingle();
        if (error) throw new Error(error.message);
        return fromSupabaseDocumentRow(data);
      }
      case 'templates': {
        const { data, error } = await supabase
          .from('templates')
          .select('*')
          .eq('template_id', String(key).trim())
          .maybeSingle();
        if (error) throw new Error(error.message);
        return fromSupabaseTemplateRow(data);
      }
      case 'settings': {
        const { data, error } = await supabase
          .from('app_settings')
          .select('key, value')
          .eq('key', String(key))
          .maybeSingle();
        if (error) throw new Error(error.message);
        return data ? { key: data.key, value: data.value } : undefined;
      }
      case 'users': {
        const cleanKey = String(key).trim();
        const col = isUuid(cleanKey) ? 'id' : (cleanKey.includes('@') ? 'email' : 'username');
        const { data, error } = await supabase
          .from('profiles')
          .select(PROFILE_SELECT_COLS)
          .eq(col, cleanKey)
          .maybeSingle();
        if (error) throw new Error(error.message);
        return fromSupabaseProfileRow(data);
      }
      case 'activity_logs': {
        const { data, error } = await supabase
          .from('activity_logs')
          .select('*')
          .eq('id', key)
          .maybeSingle();
        if (error) return undefined;
        return data ? {
          id: data.id,
          userId: data.username,
          username: data.username,
          userName: data.user_name,
          action: data.action,
          details: data.details,
          timestamp: data.created_at
        } : undefined;
      }
      default:
        throw new Error(`Unknown store: ${storeName}`);
    }
  }

  // Upsert a record into cloud database (offloading binary attachments to Supabase Storage)
  static async put(storeName, value) {
    const supabase = await ensureSupabaseClient();
    const authUser = await getCurrentAuthContext(supabase);

    switch (storeName) {
      case 'students': {
        const prepared = await offloadStudentBinariesToStorage(value);
        const row = toSupabaseStudentRow(prepared);
        const { error } = await supabase
          .from('students')
          .upsert(row, { onConflict: 'reg_no' });
        if (error) throw new Error(error.message);

        // Best-effort sync of supervisor / co-supervisor mappings to faculty_student_assignments
        try {
          await this.syncStudentSupervisorAssignments(prepared);
        } catch (syncErr) {
          console.warn('Assignment sync note:', syncErr?.message || syncErr);
        }
        return row.reg_no;
      }
      case 'faculty': {
        const prepared = await offloadPersonBinariesToStorage('faculty', value.facultyId, value);
        const row = toSupabaseFacultyRow(prepared);
        if (row.seniority_order === null) {
          const { data: existingFac } = await supabase
            .from('faculty')
            .select('seniority_order')
            .eq('faculty_id', row.faculty_id)
            .maybeSingle();
          if (existingFac && parsePositiveSeniorityOrder(existingFac.seniority_order) !== null) {
            row.seniority_order = parsePositiveSeniorityOrder(existingFac.seniority_order);
          } else {
            const { data: maxRows } = await supabase
              .from('faculty')
              .select('seniority_order')
              .order('seniority_order', { ascending: false, nullsFirst: false })
              .limit(1);
            const currentMax = maxRows && maxRows[0] ? (parsePositiveSeniorityOrder(maxRows[0].seniority_order) || 0) : 0;
            row.seniority_order = currentMax + 1;
          }
          row.profile_data = { ...(row.profile_data || {}), seniorityOrder: row.seniority_order };
        }
        const { error } = await supabase
          .from('faculty')
          .upsert(row, { onConflict: 'faculty_id' });
        if (error) throw new Error(error.message);
        return row.faculty_id;
      }
      case 'staff': {
        const prepared = await offloadPersonBinariesToStorage('staff', value.staffId, value);
        const row = toSupabaseStaffRow(prepared);
        const { error } = await supabase
          .from('staff')
          .upsert(row, { onConflict: 'staff_id' });
        if (error) throw new Error(error.message);
        return row.staff_id;
      }
      case 'documents': {
        const clone = structuredClone(value);
        const docId = String(clone.docId || `DOC_${Date.now()}`).trim();
        const safeCat = VaultStorage.sanitizeSegment(clone.category || 'Others', 'Others');
        const safeName = VaultStorage.sanitizeSegment(clone.name || `${docId}.pdf`, `${docId}.pdf`);

        let storagePath = clone.storagePath || '';
        let fileSize = clone.fileSize || 0;
        let mimeType = clone.mimeType || '';

        if (isInlineBinaryData(clone.fileBase64)) {
          const blob = VaultStorage.dataURLtoBlob(clone.fileBase64);
          if (blob) {
            fileSize = blob.size;
            mimeType = blob.type || mimeType;
          }
          const storageRef = await VaultStorage.uploadFile(
            `repository/${safeCat}/${docId}_${safeName}`,
            clone.fileBase64,
            mimeType
          );
          storagePath = VaultStorage.extractPath(storageRef);
          clone.fileBase64 = storageRef;
        } else if (VaultStorage.isStorageRef(clone.fileBase64)) {
          storagePath = VaultStorage.extractPath(clone.fileBase64);
        }

        // Validate optional student FK so manual non-DB entries don't violate foreign key
        let validStudentRegNo = null;
        if (clone.studentRegNo && String(clone.studentRegNo).trim()) {
          const candidateReg = String(clone.studentRegNo).trim();
          const { data: stuExists } = await supabase
            .from('students')
            .select('reg_no')
            .eq('reg_no', candidateReg)
            .maybeSingle();
          if (stuExists?.reg_no) validStudentRegNo = stuExists.reg_no;
        }

        const row = {
          doc_id: docId,
          student_reg_no: validStudentRegNo,
          faculty_id: clone.facultyId || null,
          staff_id: clone.staffId || null,
          file_name: clone.name || docId,
          storage_path: storagePath,
          bucket_name: STORAGE_BUCKET,
          category: clone.category || 'Others',
          mime_type: mimeType || null,
          file_size: fileSize || null,
          uploaded_by: authUser?.id || null,
          metadata: clone
        };

        const { error } = await supabase
          .from('documents')
          .upsert(row, { onConflict: 'doc_id' });
        if (error) throw new Error(error.message);
        return row.doc_id;
      }
      case 'templates': {
        const clone = structuredClone(value);
        const tid = String(clone.templateId || `TMPL_${Date.now()}`).trim();
        let latestStoragePath = clone.storagePath || '';

        if (isInlineBinaryData(clone.fileContent)) {
          const safeName = VaultStorage.sanitizeSegment(`${clone.name || tid}.docx`);
          const ref = await VaultStorage.uploadFile(`templates/${tid}/${Date.now()}_${safeName}`, clone.fileContent);
          clone.fileContent = ref;
          latestStoragePath = VaultStorage.extractPath(ref);
        }

        if (Array.isArray(clone.versions)) {
          for (let i = 0; i < clone.versions.length; i++) {
            const v = clone.versions[i];
            if (v && isInlineBinaryData(v.fileContent)) {
              const safeName = VaultStorage.sanitizeSegment(v.fileName || `v${v.version || i + 1}.docx`);
              const ref = await VaultStorage.uploadFile(
                `templates/${tid}/v${v.version || i + 1}_${Date.now()}_${safeName}`,
                v.fileContent
              );
              v.fileContent = ref;
              latestStoragePath = VaultStorage.extractPath(ref);
            } else if (v && VaultStorage.isStorageRef(v.fileContent)) {
              latestStoragePath = VaultStorage.extractPath(v.fileContent);
            }
          }
        }

        const row = {
          template_id: tid,
          name: clone.name || tid,
          category: clone.category || null,
          storage_path: latestStoragePath || null,
          content: clone,
          is_active: clone.isActive !== false,
          created_by: authUser?.id || null,
          updated_at: new Date().toISOString()
        };

        const { error } = await supabase
          .from('templates')
          .upsert(row, { onConflict: 'template_id' });
        if (error) throw new Error(error.message);
        return row.template_id;
      }
      case 'settings': {
        const row = {
          key: String(value.key),
          value: value.value ?? {},
          updated_by: authUser?.id || null,
          updated_at: new Date().toISOString()
        };
        const { error } = await supabase
          .from('app_settings')
          .upsert(row, { onConflict: 'key' });
        if (error) throw new Error(error.message);
        return row.key;
      }
      case 'activity_logs': {
        const row = {
          user_id: authUser?.id || null,
          username: value.userId || value.username || authUser?.email || 'SYSTEM',
          user_name: value.userName || value.name || 'System',
          action: value.action || 'EVENT',
          details: value.details || ''
        };
        const { data, error } = await supabase
          .from('activity_logs')
          .insert(row)
          .select('id')
          .maybeSingle();
        if (error) throw new Error(error.message);
        return data?.id;
      }
      case 'users': {
        const email = String(value.email || value.username || '').trim();
        if (!email) throw new Error('User email is required.');
        if (email.toLowerCase() === SUPER_ADMIN_EMAIL.toLowerCase() && (value.role !== 'super_admin' || value.status !== 'active')) {
          throw new Error('The primary Super Admin account cannot be downgraded or deactivated.');
        }

        const existing = await this.get('users', value.id || email);
        if (!existing) {
          throw new Error('New users must be registered/invited through Supabase Auth so they receive a valid Auth user ID before updating their profile role.');
        }

        const { error } = await supabase
          .from('profiles')
          .update({
            full_name: value.name || value.full_name || existing.name,
            role: value.role || existing.role,
            status: value.status || existing.status,
            updated_at: new Date().toISOString()
          })
          .eq('id', existing.id);
        if (error) throw new Error(error.message);
        return existing.email;
      }
      default:
        throw new Error(`Unknown store: ${storeName}`);
    }
  }

  // Delete a record (and clean up associated Storage files where applicable)
  static async delete(storeName, key) {
    const supabase = await ensureSupabaseClient();

    switch (storeName) {
      case 'students': {
        const existing = await this.get('students', key);
        if (existing) {
          const refs = VaultStorage.collectStorageRefs(existing);
          for (const ref of refs) {
            await VaultStorage.deleteFile(ref);
          }
        }
        // Clean up any documents rows linked directly to this student
        const { data: linkedDocs } = await supabase
          .from('documents')
          .select('doc_id, storage_path, bucket_name')
          .eq('student_reg_no', String(key).trim());
        for (const ld of (linkedDocs || [])) {
          if (ld.storage_path) await VaultStorage.deleteFile(`sb://${ld.bucket_name || STORAGE_BUCKET}/${ld.storage_path}`);
          await supabase.from('documents').delete().eq('doc_id', ld.doc_id);
        }

        const { error } = await supabase.from('students').delete().eq('reg_no', String(key).trim());
        if (error) throw new Error(error.message);
        return true;
      }
      case 'faculty': {
        const existing = await this.get('faculty', key);
        if (existing) {
          const refs = VaultStorage.collectStorageRefs(existing);
          for (const ref of refs) {
            await VaultStorage.deleteFile(ref);
          }
        }
        const { error } = await supabase.from('faculty').delete().eq('faculty_id', String(key).trim());
        if (error) throw new Error(error.message);
        return true;
      }
      case 'staff': {
        const existing = await this.get('staff', key);
        if (existing) {
          const refs = VaultStorage.collectStorageRefs(existing);
          for (const ref of refs) {
            await VaultStorage.deleteFile(ref);
          }
        }
        const { error } = await supabase.from('staff').delete().eq('staff_id', String(key).trim());
        if (error) throw new Error(error.message);
        return true;
      }
      case 'documents': {
        const existing = await this.get('documents', key);
        if (existing?.storagePath) {
          await VaultStorage.deleteFile(`sb://${existing.bucketName || STORAGE_BUCKET}/${existing.storagePath}`);
        } else if (existing?.fileBase64 && VaultStorage.isStorageRef(existing.fileBase64)) {
          await VaultStorage.deleteFile(existing.fileBase64);
        }
        const { error } = await supabase.from('documents').delete().eq('doc_id', String(key).trim());
        if (error) throw new Error(error.message);
        return true;
      }
      case 'templates': {
        const existing = await this.get('templates', key);
        if (existing) {
          const refs = VaultStorage.collectStorageRefs(existing);
          for (const ref of refs) {
            await VaultStorage.deleteFile(ref);
          }
        }
        const { error } = await supabase.from('templates').delete().eq('template_id', String(key).trim());
        if (error) throw new Error(error.message);
        return true;
      }
      case 'settings': {
        const { error } = await supabase.from('app_settings').delete().eq('key', String(key));
        if (error) throw new Error(error.message);
        return true;
      }
      case 'activity_logs': {
        const { error } = await supabase.from('activity_logs').delete().eq('id', key);
        if (error) throw new Error(error.message);
        return true;
      }
      case 'users': {
        const existing = await this.get('users', key);
        if (!existing) return false;
        if (String(existing.email || '').toLowerCase() === SUPER_ADMIN_EMAIL.toLowerCase()) {
          throw new Error('The primary Super Admin account cannot be deactivated or deleted.');
        }
        const { error } = await supabase
          .from('profiles')
          .update({ status: 'inactive', updated_at: new Date().toISOString() })
          .eq('id', existing.id);
        if (error) throw new Error(error.message);
        return true;
      }
      default:
        throw new Error(`Unknown store: ${storeName}`);
    }
  }

  // Faculty-Student Mapping CRUD (Phase 3)
  static async getFacultyStudentAssignments(studentRegNo = null) {
    const supabase = await ensureSupabaseClient();
    let query = supabase
      .from('faculty_student_assignments')
      .select('*')
      .order('created_at', { ascending: false });
    if (studentRegNo) {
      query = query.eq('student_reg_no', String(studentRegNo).trim());
    }
    const { data, error } = await query;
    if (error) throw new Error(error.message);
    return (data || []).map(fromSupabaseAssignmentRow);
  }

  static async saveFacultyStudentAssignment({ studentRegNo, facultyId = null, facultyUserId = null, facultyEmail = '', assignmentType, notes = '' }) {
    const supabase = await ensureSupabaseClient();
    const authUser = await getCurrentAuthContext(supabase);
    const cleanReg = String(studentRegNo || '').trim();
    if (!cleanReg) throw new Error('Student registration number is required for assignment.');
    if (!['research_supervisor', 'co_supervisor', 'academic_assignment'].includes(assignmentType)) {
      throw new Error('Invalid assignment type.');
    }

    let resolvedEmail = String(facultyEmail || '').trim().toLowerCase() || null;
    let resolvedUserId = facultyUserId || null;

    if (facultyId && !resolvedEmail) {
      const fac = await this.get('faculty', facultyId);
      if (fac?.email) resolvedEmail = String(fac.email).trim().toLowerCase();
    }

    if (resolvedEmail && !resolvedUserId) {
      try {
        const prof = await this.get('users', resolvedEmail);
        if (prof?.id) resolvedUserId = prof.id;
      } catch (_) {}
    }

    // Avoid duplicates for the same (student, faculty, assignment_type)
    const existingList = await this.getFacultyStudentAssignments(cleanReg);
    const duplicate = existingList.find(a =>
      a.assignmentType === assignmentType &&
      ((facultyId && a.facultyId === facultyId) || (resolvedEmail && a.facultyEmail && a.facultyEmail.toLowerCase() === resolvedEmail))
    );
    if (duplicate) {
      const { data, error } = await supabase
        .from('faculty_student_assignments')
        .update({
          faculty_user_id: resolvedUserId || duplicate.facultyUserId || null,
          faculty_email: resolvedEmail || duplicate.facultyEmail || null,
          notes: notes || duplicate.notes || '',
          updated_at: new Date().toISOString()
        })
        .eq('id', duplicate.id)
        .select('*')
        .single();
      if (error) throw new Error(error.message);
      return fromSupabaseAssignmentRow(data);
    }

    const row = {
      student_reg_no: cleanReg,
      faculty_id: facultyId || null,
      faculty_user_id: resolvedUserId || null,
      faculty_email: resolvedEmail,
      assignment_type: assignmentType,
      notes: notes || '',
      assigned_by: authUser?.id || null
    };
    const { data, error } = await supabase
      .from('faculty_student_assignments')
      .insert(row)
      .select('*')
      .single();
    if (error) throw new Error(error.message);
    return fromSupabaseAssignmentRow(data);
  }

  static async deleteFacultyStudentAssignment(assignmentId) {
    const supabase = await ensureSupabaseClient();
    const { error } = await supabase
      .from('faculty_student_assignments')
      .delete()
      .eq('id', assignmentId);
    if (error) throw new Error(error.message);
    return true;
  }

  static async syncStudentSupervisorAssignments(student) {
    if (!student || !student.regNo) return;
    const supabase = await ensureSupabaseClient();
    const authUser = await getCurrentAuthContext(supabase);
    if (!authUser) return;

    // Only admins can write faculty_student_assignments under RLS
    const myProfile = await this.get('users', authUser.id).catch(() => null);
    if (!myProfile || !['super_admin', 'dept_admin'].includes(myProfile.role)) return;

    const allFaculty = await this.getAll('faculty').catch(() => []);
    if (!allFaculty.length) return;

    const canonicalCounts = new Map();
    for (const f of allFaculty) {
      const c = normalizePersonNameForMatch(f.name);
      if (c) canonicalCounts.set(c, (canonicalCounts.get(c) || 0) + 1);
    }

    const matchFaculty = (rawIdOrName, explicitId = '') => {
      const cleanExplicitId = String(explicitId || '').trim().toLowerCase();
      if (cleanExplicitId) {
        const byExplicit = allFaculty.find(f => String(f.facultyId || '').trim().toLowerCase() === cleanExplicitId);
        if (byExplicit) return byExplicit;
      }
      const raw = String(rawIdOrName || '').trim();
      if (!raw) return null;
      const lower = raw.toLowerCase();
      const byId = allFaculty.find(f => String(f.facultyId || '').trim().toLowerCase() === lower);
      if (byId) return byId;
      if (raw.includes('@')) {
        const byEmail = allFaculty.find(f => f.email && f.email.trim().toLowerCase() === lower);
        if (byEmail) return byEmail;
      }
      const target = normalizePersonNameForMatch(raw);
      if (!target || canonicalCounts.get(target) !== 1) return null;
      return allFaculty.find(f => normalizePersonNameForMatch(f.name) === target) || null;
    };

    const existingList = await this.getFacultyStudentAssignments(student.regNo).catch(() => []);

    const syncRoleAssignment = async (matchedFac, assignmentType, note) => {
      const sameRoleRows = existingList.filter(a => a.assignmentType === assignmentType);
      if (matchedFac) {
        const matchedIdLower = String(matchedFac.facultyId || '').trim().toLowerCase();
        for (const stale of sameRoleRows) {
          if (String(stale.facultyId || '').trim().toLowerCase() !== matchedIdLower) {
            await this.deleteFacultyStudentAssignment(stale.id).catch(() => null);
          }
        }
        await this.saveFacultyStudentAssignment({
          studentRegNo: student.regNo,
          facultyId: matchedFac.facultyId,
          facultyEmail: matchedFac.email || '',
          assignmentType,
          notes: note
        });
      } else {
        // Supervisor or co-supervisor cleared on student profile: remove auto-synced stale links only
        for (const stale of sameRoleRows) {
          if (String(stale.notes || '').startsWith('Synced from ')) {
            await this.deleteFacultyStudentAssignment(stale.id).catch(() => null);
          }
        }
      }
    };

    const supName = student.racSupervisor || student.supervisor || '';
    const supFac = matchFaculty(supName, student.supervisorId || '');
    await syncRoleAssignment(supFac, 'research_supervisor', 'Synced from student supervisor record');

    const coSupFac = matchFaculty(student.coSupervisor || '', student.coSupervisorId || '');
    await syncRoleAssignment(coSupFac, 'co_supervisor', 'Synced from student co-supervisor record');
  }

  // Log activities to Supabase activity_logs
  static async addLog(userId, userName, action, details) {
    try {
      await this.put('activity_logs', {
        userId,
        userName,
        action,
        details,
        timestamp: new Date().toISOString()
      });
    } catch (e) {
      console.warn('Activity log note:', e?.message || e);
    }
  }

  // Export full cloud database backup JSON
  static async exportBackup() {
    const backup = {};
    const stores = ['students', 'faculty', 'staff', 'documents', 'templates', 'faculty_student_assignments', 'activity_logs', 'settings'];
    for (const store of stores) {
      backup[store] = await this.getAll(store).catch(() => []);
    }
    return JSON.stringify(backup, null, 2);
  }

  // Restore cloud database records from JSON backup
  static async importBackup(backupJSON) {
    const backup = JSON.parse(backupJSON);
    const orderedStores = ['students', 'faculty', 'staff', 'templates', 'documents', 'settings'];

    for (const storeName of orderedStores) {
      const items = backup[storeName];
      if (!Array.isArray(items)) continue;
      for (const item of items) {
        await this.put(storeName, item);
      }
    }

    if (Array.isArray(backup.faculty_student_assignments)) {
      for (const a of backup.faculty_student_assignments) {
        if (a?.studentRegNo && a?.assignmentType) {
          await this.saveFacultyStudentAssignment(a).catch(() => {});
        }
      }
    }

    await this.addLog('SYSTEM', 'System', 'RESTORE_BACKUP', 'Cloud database successfully restored from JSON backup.');
  }

  // Clean data reset (never introduces demo records and never deletes auth/profiles/templates)
  static async resetToDefaultSeed() {
    const storesToClear = ['documents', 'faculty_student_assignments', 'students', 'faculty', 'staff'];
    const supabase = await ensureSupabaseClient();

    for (const st of storesToClear) {
      if (st === 'faculty_student_assignments') {
        const list = await this.getAll(st);
        for (const row of list) {
          await this.deleteFacultyStudentAssignment(row.id);
        }
      } else {
        const keyProp = st === 'students' ? 'regNo' : st === 'faculty' ? 'facultyId' : st === 'staff' ? 'staffId' : 'docId';
        const list = await this.getAll(st);
        for (const item of list) {
          await this.delete(st, item[keyProp]);
        }
      }
    }

    await this.put('settings', { key: 'notices', value: [] });
    await this.put('settings', { key: 'tasks', value: [] });
    await this.put('settings', { key: 'deadlines', value: [] });
    await supabase.auth.getSession();
    await this.addLog('SYSTEM', 'System', 'CLEAN_RESET', 'Cloud database cleared cleanly while preserving Super Admin, schemas, RLS, and templates.');
  }

  // Append a modification entry to a student's audit trail
  static async logStudentModification(regNo, type, description, modifiedBy = 'Admin') {
    const student = await this.get('students', regNo);
    if (!student) return null;
    if (!Array.isArray(student.modifications)) student.modifications = [];
    const entry = {
      date: new Date().toISOString().split('T')[0],
      timestamp: new Date().toISOString(),
      type: type || 'PROFILE_UPDATE',
      description: description || 'Profile information updated.',
      modifiedBy: modifiedBy || 'Admin'
    };
    student.modifications.unshift(entry);
    await this.put('students', student);
    return entry;
  }

  // Set Pass-Out / Graduated status for PhD scholar
  static async setStudentPassOutStatus(regNo, isPassOut, passOutData = {}, modifiedBy = 'Dean Academics') {
    const student = await this.get('students', regNo);
    if (!student) return null;
    if (!Array.isArray(student.modifications)) student.modifications = [];

    if (isPassOut) {
      student.status = 'completed';
      student.designation = 'PhD Graduate / Alumnus';
      if (passOutData.degreeAwardDate) student.degreeAwardDate = passOutData.degreeAwardDate;
      if (passOutData.thesisApprovalRef) student.thesisApprovalRef = passOutData.thesisApprovalRef;

      const entry = {
        date: new Date().toISOString().split('T')[0],
        timestamp: new Date().toISOString(),
        type: 'PASS_OUT_GRADUATION',
        description: passOutData.note || 'Scholar completed all PhD requirements, defended final thesis viva, and moved to Pass-Out List. Profile and vault records permanently retained.',
        modifiedBy: modifiedBy || 'Dean Academics'
      };
      student.modifications.unshift(entry);
    } else {
      student.status = 'active';
      student.designation = 'Research Scholar';
      const entry = {
        date: new Date().toISOString().split('T')[0],
        timestamp: new Date().toISOString(),
        type: 'STATUS_REVERTED',
        description: 'Scholar status reverted from Pass-Out to Present Students list.',
        modifiedBy: modifiedBy || 'System Admin'
      };
      student.modifications.unshift(entry);
    }

    await this.put('students', student);
    return student;
  }

  // Archive previous RGC committee order and set new active committee
  static async archiveCommitteeRevision(regNo, newCommitteeData, modifiedBy = 'Dean Office') {
    const student = await this.get('students', regNo);
    if (!student) return null;
    if (!Array.isArray(student.committeeHistory)) student.committeeHistory = [];
    if (!Array.isArray(student.modifications)) student.modifications = [];

    const previousSnapshot = {
      orderNumber: student.orderNumber || 'Previous Order',
      allocationDate: student.guideAllocationDate || student.admissionDate || 'N/A',
      supervisor: student.racSupervisor || student.supervisor || 'N/A',
      coSupervisor: student.coSupervisor || '',
      courseName: student.courseName || student.specialization || 'PhD CSE',
      members: [student.racMember1, student.racMember2, student.racMember3, student.racMember4, student.racMember5].filter(Boolean),
      note: student.rgcRevisionNote || 'Previous active RGC committee record.',
      fileName: (student.vault && student.vault.racCommitteeOrder) ? student.vault.racCommitteeOrder.name : 'Previous_Committee_Order.pdf',
      fileBase64: (student.vault && student.vault.racCommitteeOrder) ? student.vault.racCommitteeOrder.fileBase64 : student.racCommitteeOrder || null,
      archivedAt: new Date().toISOString()
    };
    student.committeeHistory.unshift(previousSnapshot);

    if (newCommitteeData.supervisor) {
      student.supervisor = newCommitteeData.supervisor;
      student.racSupervisor = newCommitteeData.supervisor;
      student.racChairman = newCommitteeData.supervisor;
    }
    if (newCommitteeData.coSupervisor !== undefined) student.coSupervisor = newCommitteeData.coSupervisor;
    if (newCommitteeData.courseName) {
      student.courseName = newCommitteeData.courseName;
      student.specialization = newCommitteeData.courseName;
    }
    if (newCommitteeData.orderNumber) student.orderNumber = newCommitteeData.orderNumber;
    if (newCommitteeData.allocationDate) student.guideAllocationDate = newCommitteeData.allocationDate;
    if (newCommitteeData.rgcRevisionNote) student.rgcRevisionNote = newCommitteeData.rgcRevisionNote;

    delete student.racMember1;
    delete student.racMember2;
    delete student.racMember3;
    delete student.racMember4;
    delete student.racMember5;
    delete student.racExternal;

    if (Array.isArray(newCommitteeData.members)) {
      newCommitteeData.members.forEach((m, idx) => {
        student[`racMember${idx + 1}`] = m;
      });
      student.racMembers = [
        { sNo: 1, name: student.racSupervisor, role: 'Chairmen (Guide/Supervisor)', school: 'Yogananda School of AI, Computer & Data Sciences' },
        ...newCommitteeData.members.map((m, idx) => ({
          sNo: idx + 2,
          name: m,
          role: 'Member',
          school: 'Yogananda School of AI, Computer & Data Sciences'
        }))
      ];
    }

    if (newCommitteeData.fileBase64) {
      student.racCommitteeOrder = newCommitteeData.fileBase64;
      student.guideAllocationLetter = newCommitteeData.fileBase64;
      if (!student.vault) student.vault = {};
      student.vault.racCommitteeOrder = {
        name: newCommitteeData.fileName || `Revised_RGC_Order_${student.regNo}.pdf`,
        uploadDate: new Date().toISOString(),
        fileBase64: newCommitteeData.fileBase64,
        slot: 'revisedCommitteeOrder',
        slotKey: 'revisedCommitteeOrder'
      };
      student.vault.revisedCommitteeOrder = student.vault.racCommitteeOrder;
      student.vault.guideLetter = student.vault.racCommitteeOrder;
    }

    const modDesc = `Revised RGC Committee constituted vide order ${newCommitteeData.orderNumber || student.orderNumber || ''}. New Supervisor: ${student.racSupervisor}. Previous committee archived to history.`;
    student.modifications.unshift({
      date: new Date().toISOString().split('T')[0],
      timestamp: new Date().toISOString(),
      type: 'RGC_REVISED',
      description: modDesc,
      modifiedBy: modifiedBy || 'Dean Office'
    });

    await this.put('students', student);
    return student;
  }

  // Batch update semester progress reports for multiple students from a single Progress Report Notice
  static async batchUpdateProgressReports(noticeInfo, studentUpdates, modifiedBy = 'Dean Academics') {
    const results = [];
    for (const update of studentUpdates) {
      const student = await this.get('students', update.regNo);
      if (!student) continue;

      if (!Array.isArray(student.progressReports)) student.progressReports = [];
      if (!Array.isArray(student.modifications)) student.modifications = [];

      const targetSem = String(noticeInfo.semester || update.semester || '1');
      let existingPr = student.progressReports.find(pr => String(pr.semester) === targetSem);

      if (existingPr) {
        existingPr.status = update.status || 'Submitted';
        if (noticeInfo.date) existingPr.submissionDate = noticeInfo.date;
        if (update.remarks) existingPr.remarks = update.remarks;
        else existingPr.remarks = `Updated via Progress Notice ${noticeInfo.orderNumber || ''} (${update.status})`;
      } else {
        const nextId = student.progressReports.length + 1;
        existingPr = {
          id: nextId,
          semester: targetSem,
          status: update.status || 'Submitted',
          submissionDate: noticeInfo.date || new Date().toISOString().split('T')[0],
          remarks: update.remarks || `Notified via Progress Notice ${noticeInfo.orderNumber || ''} (${update.status})`,
          file: noticeInfo.fileBase64 || null
        };
        student.progressReports.push(existingPr);
      }

      if (!student.vault) student.vault = {};
      if (noticeInfo.fileBase64) {
        student.progressReportNotice = noticeInfo.fileBase64;
        student.vault['progressReportNotice'] = {
          name: noticeInfo.fileName || `Progress_Report_Notice_${student.regNo}.pdf`,
          uploadDate: new Date().toISOString(),
          fileBase64: noticeInfo.fileBase64,
          slot: 'progressReportNotice',
          slotKey: 'progressReportNotice'
        };
      }

      student.modifications.unshift({
        date: new Date().toISOString().split('T')[0],
        timestamp: new Date().toISOString(),
        type: 'PROGRESS_REPORT_UPDATE',
        description: `Semester ${targetSem} progress status marked '${update.status || 'Submitted'}' via Progress Report Notice ${noticeInfo.orderNumber || ''}.`,
        modifiedBy: modifiedBy || 'Dean Academics'
      });

      await this.put('students', student);
      results.push({ regNo: student.regNo, name: student.name, semester: targetSem, status: existingPr.status });
    }
    return results;
  }

  // Unified Document Ingestion Pipeline for Smart Document Classifier & Auto-Filler
  static async commitDocumentIngestion(regNo, docData, fieldUpdates = {}, session = {}) {
    const student = await this.get('students', regNo);
    if (!student) throw new Error(`Scholar record not found for Reg No: ${regNo}`);

    if (!student.vault) student.vault = {};
    if (!Array.isArray(student.modifications)) student.modifications = [];

    const slot = docData.slotKey || 'customDocument';
    const fileName = docData.fileName || `Document_${Date.now()}.pdf`;
    const uploadTimestamp = new Date().toISOString();
    const base64Data = docData.fileBase64 || docData.base64Data || null;

    const vaultRecord = {
      name: fileName,
      uploadDate: uploadTimestamp,
      fileBase64: base64Data,
      slot,
      slotKey: slot,
      extractedData: docData.extractedData || {},
      uploadedBy: session.name || session.username || 'System Admin'
    };

    let revisionNote = '';
    if (slot === 'revisedCommitteeOrder') {
      if (student.racCommitteeOrder || student.racSupervisor || student.orderNumber) {
        if (!Array.isArray(student.committeeHistory)) student.committeeHistory = [];
        student.committeeHistory.unshift({
          orderNumber: student.orderNumber || 'Previous Order',
          allocationDate: student.guideAllocationDate || student.admissionDate || 'N/A',
          supervisor: student.racSupervisor || student.supervisor || 'N/A',
          coSupervisor: student.coSupervisor || '',
          courseName: student.courseName || student.specialization || 'PhD CSE',
          members: [student.racMember1, student.racMember2, student.racMember3, student.racMember4, student.racMember5].filter(Boolean),
          note: student.rgcRevisionNote || 'Previous active RGC committee archived automatically upon uploading Revised RGC Order.',
          fileName: (student.vault && student.vault.racCommitteeOrder) ? student.vault.racCommitteeOrder.name : 'Previous_Committee_Order.pdf',
          fileBase64: (student.vault && student.vault.racCommitteeOrder) ? student.vault.racCommitteeOrder.fileBase64 : student.racCommitteeOrder || null,
          archivedAt: uploadTimestamp
        });
        revisionNote = 'Previous committee automatically archived to history.';
      }
      student.racCommitteeOrder = base64Data;
      student.guideAllocationLetter = base64Data;
      student.vault['racCommitteeOrder'] = vaultRecord;
      student.vault['revisedCommitteeOrder'] = vaultRecord;
      student.vault['guideLetter'] = vaultRecord;
    } else if (slot === 'racCommitteeOrder') {
      student.guideAllocationLetter = base64Data;
      student.racCommitteeOrder = base64Data;
      student.vault['guideLetter'] = vaultRecord;
      student.vault['racCommitteeOrder'] = vaultRecord;
    } else if (slot === 'synopsisNotice') {
      student.synopsisNotice = base64Data;
      student.vault['synopsisNotice'] = vaultRecord;
    } else if (slot === 'synopsisSubmission') {
      student.synopsisSubmission = base64Data;
      student.vault['synopsisSubmission'] = vaultRecord;
    } else if (slot === 'synopsisApproval') {
      student.synopsisApproval = base64Data;
      student.vault['synopsisApproval'] = vaultRecord;
    } else if (slot === 'progressReportNotice') {
      student.progressReportNotice = base64Data;
      student.vault['progressReportNotice'] = vaultRecord;

      const targetSem = String((docData.extractedData && docData.extractedData.semester) || fieldUpdates.semester || '1');
      if (!Array.isArray(student.progressReports)) student.progressReports = [];
      let existingPr = student.progressReports.find(pr => String(pr.semester) === targetSem);
      const docRemarks = (docData.extractedData && docData.extractedData.remarks) || `Notified via ${fileName}`;
      if (existingPr) {
        existingPr.status = 'Submitted';
        existingPr.submissionDate = uploadTimestamp.split('T')[0];
        existingPr.remarks = docRemarks;
        if (base64Data) existingPr.file = base64Data;
      } else {
        student.progressReports.push({
          id: student.progressReports.length + 1,
          semester: targetSem,
          status: 'Submitted',
          submissionDate: uploadTimestamp.split('T')[0],
          remarks: docRemarks,
          file: base64Data
        });
      }
    } else if (slot === 'preThesisNotice') {
      student.preThesisNotice = base64Data;
      student.vault['preThesisNotice'] = vaultRecord;
    } else if (slot === 'preThesisSubmission') {
      student.preThesisSubmission = base64Data;
      student.vault['preThesisSubmission'] = vaultRecord;
    } else if (slot === 'preThesisApproval') {
      student.preThesisApproval = base64Data;
      student.vault['preThesisApproval'] = vaultRecord;
    } else if (slot === 'finalThesisNotice') {
      student.finalThesisNotice = base64Data;
      student.vault['finalThesisNotice'] = vaultRecord;
    } else if (slot === 'thesisSubmission') {
      student.thesisSubmission = base64Data;
      student.vault['thesisSubmission'] = vaultRecord;
    } else if (slot === 'thesisApproval') {
      student.thesisApproval = base64Data;
      student.vault['thesisApproval'] = vaultRecord;
    } else if (slot === 'noDues') {
      student.noDuesCleared = true;
      student.noDuesFile = base64Data;
      student.vault['noDues'] = vaultRecord;
    } else if (slot === 'plagiarismReport') {
      student.plagiarismFile = base64Data;
      student.vault['plagiarismReport'] = vaultRecord;
    } else if (slot === 'feeReceipt') {
      student.feeSlipFile = base64Data;
      student.vault['feeReceipt'] = vaultRecord;
    } else if (slot === 'customDocument') {
      student.vault['customDocument'] = vaultRecord;
      if (!Array.isArray(student.vaultFiles)) student.vaultFiles = [];
      student.vaultFiles.push(vaultRecord);
    } else if (slot === 'marksRecord') {
      if (!Array.isArray(student.phdMarks)) student.phdMarks = [];
      student.phdMarks.push({
        id: Date.now(),
        semester: fieldUpdates.semester || (docData.extractedData && docData.extractedData.semester) || '1',
        name: fileName,
        sgpa: fieldUpdates.marksSGPA || (docData.extractedData && docData.extractedData.marksSGPA) || '',
        cgpa: fieldUpdates.marksCGPA || (docData.extractedData && docData.extractedData.marksCGPA) || '',
        uploadDate: uploadTimestamp,
        fileBase64: base64Data
      });
    } else if (slot === 'discontinuationNotice') {
      student.discontinuationNotice = vaultRecord;
      if (docData.extractedData && docData.extractedData.status) student.status = docData.extractedData.status;
      if (docData.extractedData && docData.extractedData.exitYear) student.exitYear = docData.extractedData.exitYear;
    } else {
      student.vault[slot] = vaultRecord;
    }

    if (slot !== 'marksRecord' && (fieldUpdates.marksSGPA || (docData.extractedData && (docData.extractedData.marksSGPA || docData.extractedData.marksCGPA)))) {
      if (!Array.isArray(student.phdMarks)) student.phdMarks = [];
      student.phdMarks.push({
        id: Date.now(),
        semester: (docData.extractedData && docData.extractedData.semester) || '1',
        name: fileName,
        sgpa: (docData.extractedData && docData.extractedData.marksSGPA) || '',
        cgpa: (docData.extractedData && docData.extractedData.marksCGPA) || '',
        uploadDate: uploadTimestamp,
        fileBase64: base64Data
      });
    }

    let appliedCount = 0;
    const PROTECTED_IDENTITY_KEYS = new Set(['regNo', 'name', 'scholarName', 'type']);
    for (const [key, val] of Object.entries(fieldUpdates)) {
      if (PROTECTED_IDENTITY_KEYS.has(key)) continue;
      if (val !== undefined && val !== null && String(val).trim() !== '') {
        student[key] = val;
        appliedCount++;

        if (key === 'racSupervisor' && !student.supervisor) {
          student.supervisor = val;
        }
        if (key === 'supervisor' && !student.racSupervisor) {
          student.racSupervisor = val;
        }
        if (key === 'researchTopic' && !student.thesisTitle) {
          student.thesisTitle = val;
        }
        if (key === 'courseName' && !student.specialization) {
          student.specialization = val;
        }
      }
    }

    if (!fieldUpdates.racExternal && student.racExternal && (student.racExternal === 'Dr. Ravi Kant' || student.racExternal === 'Dr. Bharti Thakur')) {
      delete student.racExternal;
    }

    const userName = session.name || session.username || 'System Admin';
    const modType = slot === 'revisedCommitteeOrder' ? 'RGC_REVISED' : 'DOCUMENT_INGESTED';
    const modDesc = `Archived '${fileName}' into slot '${slot}'. Applied ${appliedCount} profile field updates. ${revisionNote}`.trim();
    student.modifications.unshift({
      date: new Date().toISOString().split('T')[0],
      timestamp: uploadTimestamp,
      type: modType,
      description: modDesc,
      modifiedBy: userName
    });

    await this.put('students', student);
    await this.addLog(
      session.username || 'admin',
      userName,
      'DOCUMENT_INGEST',
      `Ingested '${fileName}' into vault slot '${slot}' for scholar ${student.name} (${student.regNo}). Updated ${appliedCount} fields.`
    );

    return student;
  }

  // Server-backed User Management operations (Supabase Edge Function: admin-user-management)
  static async listSystemUsers() {
    const res = await callEdgeFunction('admin-user-management', { action: 'list_users' });
    return (res?.users || []).map(fromSupabaseProfileRow);
  }

  static async createSystemUser(payload) {
    const res = await callEdgeFunction('admin-user-management', {
      action: 'create_user',
      payload
    });
    return {
      user: res?.user ? fromSupabaseProfileRow(res.user) : null,
      message: res?.message || 'User account created successfully.'
    };
  }

  static async updateSystemUser(payload) {
    const res = await callEdgeFunction('admin-user-management', {
      action: 'update_user',
      payload
    });
    return {
      user: res?.user ? fromSupabaseProfileRow(res.user) : null,
      message: res?.message || 'User account updated successfully.'
    };
  }

  static async toggleSystemUserStatus(userId, status = null) {
    const res = await callEdgeFunction('admin-user-management', {
      action: 'toggle_status',
      userId,
      status
    });
    return {
      user: res?.user ? fromSupabaseProfileRow(res.user) : null,
      message: res?.message || 'User status updated successfully.'
    };
  }

  static async sendUserInvite(userId, redirectTo = undefined) {
    return await callEdgeFunction('admin-user-management', {
      action: 'send_invite',
      userId,
      redirectTo
    });
  }

  static async sendUserPasswordReset(userId, redirectTo = undefined) {
    return await callEdgeFunction('admin-user-management', {
      action: 'send_password_reset',
      userId,
      redirectTo
    });
  }

  static async setSystemUserPassword(userId, newPassword) {
    return await callEdgeFunction('admin-user-management', {
      action: 'set_password',
      userId,
      newPassword
    });
  }

  static async deleteSystemUser(userId) {
    return await callEdgeFunction('admin-user-management', {
      action: 'delete_user',
      userId
    });
  }

  static async listPermissionAuditHistory(userId = null, limit = 100) {
    const res = await callEdgeFunction('admin-user-management', {
      action: 'list_permission_history',
      userId: userId || '',
      limit
    });
    return res?.history || [];
  }

  static async updateUserPermissions(userId, preset, permissions) {
    const res = await callEdgeFunction('admin-user-management', {
      action: 'update_permissions',
      payload: { userId, preset, permissions }
    });
    return {
      user: res?.user ? fromSupabaseProfileRow(res.user) : null,
      message: res?.message || 'Permissions updated successfully.'
    };
  }

  static async applyPermissionPreset(userId, preset) {
    const res = await callEdgeFunction('admin-user-management', {
      action: 'apply_preset',
      payload: { userId, preset }
    });
    return {
      user: res?.user ? fromSupabaseProfileRow(res.user) : null,
      message: res?.message || 'Permission preset applied successfully.'
    };
  }

  static async copyUserPermissions(userId, sourceUserId) {
    const res = await callEdgeFunction('admin-user-management', {
      action: 'copy_permissions',
      payload: { userId, sourceUserId }
    });
    return {
      user: res?.user ? fromSupabaseProfileRow(res.user) : null,
      message: res?.message || 'Permissions copied successfully.'
    };
  }

  static async resetUserPermissions(userId) {
    const res = await callEdgeFunction('admin-user-management', {
      action: 'reset_permissions',
      payload: { userId }
    });
    return {
      user: res?.user ? fromSupabaseProfileRow(res.user) : null,
      message: res?.message || 'Permissions reset to role defaults.'
    };
  }

  static async revokeUserPermissions(userId) {
    const res = await callEdgeFunction('admin-user-management', {
      action: 'revoke_permissions',
      payload: { userId }
    });
    return {
      user: res?.user ? fromSupabaseProfileRow(res.user) : null,
      message: res?.message || 'All custom permissions revoked.'
    };
  }
}
