// YSAICDS Vault - Deterministic Faculty-Wise Student Mapping & Counting Utilities

const ASSIGNMENT_TYPE_LABELS = {
  research_supervisor: 'Research Supervisor',
  co_supervisor: 'Co-Supervisor',
  academic_assignment: 'Academic Assignment'
};

export function normalizeFacultyPersonName(rawName) {
  return String(rawName || '')
    .toLowerCase()
    .replace(/\b(prof\.?|professor|dr\.?|mr\.?|mrs\.?|ms\.?|er\.?|hod|hos)\b/g, ' ')
    .replace(/[().]/g, ' ')
    .replace(/\s+/g, ' ')
    .trim();
}

export function normalizeStudentCategory(student) {
  const raw = String(student?.type || student?.studentType || '').trim().toUpperCase();
  if (raw === 'PHD' || raw === 'PH.D' || raw === 'PH.D.') return 'PhD';
  if (raw === 'PG') return 'PG';
  if (raw === 'UG') return 'UG';
  const prog = String(student?.programme || student?.courseName || '').toLowerCase();
  if (prog.includes('ph.d') || prog.includes('phd')) return 'PhD';
  if (prog.startsWith('m.') || prog.includes('mca') || prog.includes('mba') || prog.includes('m.tech') || prog.includes('m.sc')) return 'PG';
  return raw || 'UG';
}

export function isStudentStatusActive(student) {
  const st = String(student?.status || 'active').trim().toLowerCase();
  return st === 'active';
}

export function buildUniqueCanonicalFacultyLookup(allFaculty = []) {
  const counts = new Map();
  const byCanonical = new Map();
  for (const fac of allFaculty) {
    const canon = normalizeFacultyPersonName(fac?.name);
    if (!canon) continue;
    counts.set(canon, (counts.get(canon) || 0) + 1);
    byCanonical.set(canon, fac);
  }
  const uniqueMap = new Map();
  for (const [canon, count] of counts.entries()) {
    if (count === 1) {
      uniqueMap.set(canon, byCanonical.get(canon));
    }
  }
  return uniqueMap;
}

export function matchFacultyForStudentField(rawIdentifier, allFaculty = [], uniqueCanonicalMap = null) {
  const raw = String(rawIdentifier || '').trim();
  if (!raw) return null;
  const lower = raw.toLowerCase();

  // 1. Exact Faculty ID match
  const byId = allFaculty.find(f => String(f?.facultyId || '').trim().toLowerCase() === lower);
  if (byId) return byId;

  // 2. Exact Email match
  if (raw.includes('@')) {
    const byEmail = allFaculty.find(f => String(f?.email || '').trim().toLowerCase() === lower);
    if (byEmail) return byEmail;
  }

  // 3. Unique canonical full-name match (no substring/partial guessing)
  const canon = normalizeFacultyPersonName(raw);
  if (!canon) return null;
  const map = uniqueCanonicalMap || buildUniqueCanonicalFacultyLookup(allFaculty);
  return map.get(canon) || null;
}

export function doesFacultyMatchSession(faculty, session, allAssignments = []) {
  if (!faculty || !session) return false;
  const facId = String(faculty.facultyId || '').trim().toLowerCase();
  const sessLinkedId = String(session.linkedFacultyId || session.employeeId || '').trim().toLowerCase();
  if (facId && sessLinkedId && facId === sessLinkedId) return true;

  const facEmail = String(faculty.email || '').trim().toLowerCase();
  const sessEmail = String(session.email || '').trim().toLowerCase();
  if (facEmail && sessEmail && facEmail === sessEmail) return true;

  return allAssignments.some(a => {
    const aFacId = String(a?.facultyId || '').trim().toLowerCase();
    const aEmail = String(a?.facultyEmail || '').trim().toLowerCase();
    const uidMatch = a?.facultyUserId && session.id && a.facultyUserId === session.id;
    const emailMatch = aEmail && sessEmail && aEmail === sessEmail;
    return (uidMatch || emailMatch) && aFacId && aFacId === facId;
  });
}

export function computeFacultyStudentSummary(faculty, allFaculty = [], allStudents = [], allAssignments = []) {
  if (!faculty) {
    return {
      students: [],
      explicitAssignments: [],
      totalCount: 0,
      phdCount: 0,
      ugCount: 0,
      pgCount: 0,
      activeCount: 0,
      inactiveCount: 0
    };
  }

  const facIdLower = String(faculty.facultyId || '').trim().toLowerCase();
  const facEmailLower = String(faculty.email || '').trim().toLowerCase();
  const uniqueCanonicalMap = buildUniqueCanonicalFacultyLookup(allFaculty);
  const canonicalFacName = normalizeFacultyPersonName(faculty.name);
  const isUniqueFacName = canonicalFacName && uniqueCanonicalMap.get(canonicalFacName)?.facultyId === faculty.facultyId;

  const studentsByReg = new Map();
  for (const st of allStudents) {
    const regKey = String(st?.regNo || '').trim().toLowerCase();
    if (regKey) studentsByReg.set(regKey, st);
  }

  // Track unique students keyed by lowercase regNo, collecting deduplicated assignment types.
  const entriesByReg = new Map();
  const ensureEntry = (regNo, studentObj = null) => {
    const cleanReg = String(regNo || '').trim();
    const key = cleanReg.toLowerCase();
    if (!key) return null;
    if (!entriesByReg.has(key)) {
      const st = studentObj || studentsByReg.get(key) || null;
      const category = st ? normalizeStudentCategory(st) : 'UG';
      const programme = st
        ? (st.courseName || st.programme || st.course || st.specialization || category || '-')
        : '-';
      entriesByReg.set(key, {
        regNo: st?.regNo || cleanReg,
        name: st?.name || cleanReg,
        category,
        programme,
        status: String(st?.status || 'active').trim().toLowerCase(),
        isActive: isStudentStatusActive(st),
        assignmentTypes: new Set(),
        explicitAssignmentIds: [],
        notes: [],
        student: st
      });
    }
    return entriesByReg.get(key);
  };

  // Source 1: Explicit faculty_student_assignments rows (matched by verified ID or email)
  const facExplicitAssignments = allAssignments.filter(a => {
    const aId = String(a?.facultyId || '').trim().toLowerCase();
    const aEmail = String(a?.facultyEmail || '').trim().toLowerCase();
    return (facIdLower && aId === facIdLower) || (facEmailLower && aEmail === facEmailLower);
  });

  for (const a of facExplicitAssignments) {
    const entry = ensureEntry(a.studentRegNo);
    if (!entry) continue;
    if (a.assignmentType) entry.assignmentTypes.add(a.assignmentType);
    if (a.id) entry.explicitAssignmentIds.push(a.id);
    if (a.notes && !entry.notes.includes(a.notes)) entry.notes.push(a.notes);
  }

  // Source 2 & 3: Verified ID fields + PhD Supervisor / Co-Supervisor fields on student records
  for (const st of allStudents) {
    const cat = normalizeStudentCategory(st);

    // Explicit Faculty ID fields if stored on student record
    const supId = String(st?.supervisorId || '').trim().toLowerCase();
    const coSupId = String(st?.coSupervisorId || '').trim().toLowerCase();
    const acadFacId = String(st?.facultyId || st?.academicAdvisorId || '').trim().toLowerCase();

    let matchedSup = Boolean(facIdLower && supId && supId === facIdLower);
    let matchedCoSup = Boolean(facIdLower && coSupId && coSupId === facIdLower);
    const matchedAcad = Boolean(facIdLower && acadFacId && acadFacId === facIdLower);

    if (cat === 'PhD') {
      const supRaw = String(st?.racSupervisor || st?.supervisor || '').trim();
      if (!matchedSup && supRaw) {
        if (facIdLower && supRaw.toLowerCase() === facIdLower) {
          matchedSup = true;
        } else if (facEmailLower && supRaw.toLowerCase() === facEmailLower) {
          matchedSup = true;
        } else if (isUniqueFacName && normalizeFacultyPersonName(supRaw) === canonicalFacName) {
          matchedSup = true;
        }
      }

      const coSupRaw = String(st?.coSupervisor || '').trim();
      if (!matchedCoSup && coSupRaw) {
        if (facIdLower && coSupRaw.toLowerCase() === facIdLower) {
          matchedCoSup = true;
        } else if (facEmailLower && coSupRaw.toLowerCase() === facEmailLower) {
          matchedCoSup = true;
        } else if (isUniqueFacName && normalizeFacultyPersonName(coSupRaw) === canonicalFacName) {
          matchedCoSup = true;
        }
      }
    }

    if (matchedSup || matchedCoSup || matchedAcad) {
      const entry = ensureEntry(st.regNo, st);
      if (!entry) continue;
      if (matchedSup) entry.assignmentTypes.add('research_supervisor');
      if (matchedCoSup) entry.assignmentTypes.add('co_supervisor');
      if (matchedAcad) entry.assignmentTypes.add('academic_assignment');
    }
  }

  const orderWeight = { research_supervisor: 1, co_supervisor: 2, academic_assignment: 3 };
  const list = Array.from(entriesByReg.values()).map(item => {
    const types = Array.from(item.assignmentTypes).sort((a, b) => (orderWeight[a] || 9) - (orderWeight[b] || 9));
    return {
      ...item,
      assignmentTypes: types,
      assignmentLabels: types.map(t => ASSIGNMENT_TYPE_LABELS[t] || t)
    };
  }).sort((a, b) => {
    if (a.category !== b.category) {
      const catRank = { PhD: 1, PG: 2, UG: 3 };
      return (catRank[a.category] || 9) - (catRank[b.category] || 9);
    }
    return a.name.localeCompare(b.name);
  });

  return {
    students: list,
    explicitAssignments: facExplicitAssignments,
    totalCount: list.length,
    phdCount: list.filter(s => s.category === 'PhD').length,
    ugCount: list.filter(s => s.category === 'UG').length,
    pgCount: list.filter(s => s.category === 'PG').length,
    activeCount: list.filter(s => s.isActive).length,
    inactiveCount: list.filter(s => !s.isActive).length
  };
}

export function buildAllFacultySummaries(allFaculty = [], allStudents = [], allAssignments = []) {
  const map = new Map();
  for (const fac of allFaculty) {
    map.set(fac.facultyId, computeFacultyStudentSummary(fac, allFaculty, allStudents, allAssignments));
  }
  return map;
}
