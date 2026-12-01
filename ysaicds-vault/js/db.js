// YSAICDS Vault - IndexedDB Database Layer

const DB_NAME = 'YsaicdsVaultDB';
const DB_VERSION = 1;

export async function hashPassword(password) {
  const msgUint8 = new TextEncoder().encode(password);
  const hashBuffer = await crypto.subtle.digest('SHA-256', msgUint8);
  const hashArray = Array.from(new Uint8Array(hashBuffer));
  return hashArray.map(b => b.toString(16).padStart(2, '0')).join('');
}

export class VaultDB {
  static open() {
    if (!window.indexedDB) {
      return Promise.reject(new Error("Your browser does not support or has blocked IndexedDB storage (often happens in strict Private/Incognito modes). Please enable site storage or use a standard browser tab."));
    }
    return new Promise((resolve, reject) => {
      try {
        const request = indexedDB.open(DB_NAME, DB_VERSION);

        request.onupgradeneeded = (e) => {
          const db = e.target.result;
          
          // Users store (username is key)
          if (!db.objectStoreNames.contains('users')) {
            db.createObjectStore('users', { keyPath: 'username' });
          }
          // Students store (registration number is key)
          if (!db.objectStoreNames.contains('students')) {
            db.createObjectStore('students', { keyPath: 'regNo' });
          }
          // Faculty store (facultyId is key)
          if (!db.objectStoreNames.contains('faculty')) {
            db.createObjectStore('faculty', { keyPath: 'facultyId' });
          }
          // Staff store (staffId is key)
          if (!db.objectStoreNames.contains('staff')) {
            db.createObjectStore('staff', { keyPath: 'staffId' });
          }
          // Documents store (docId is key)
          if (!db.objectStoreNames.contains('documents')) {
            db.createObjectStore('documents', { keyPath: 'docId' });
          }
          // Templates store (templateId is key)
          if (!db.objectStoreNames.contains('templates')) {
            db.createObjectStore('templates', { keyPath: 'templateId' });
          }
          // Activity logs (auto-incrementing ID)
          if (!db.objectStoreNames.contains('activity_logs')) {
            db.createObjectStore('activity_logs', { keyPath: 'id', autoIncrement: true });
          }
          // Settings store (key is keyPath)
          if (!db.objectStoreNames.contains('settings')) {
            db.createObjectStore('settings', { keyPath: 'key' });
          }
        };

        request.onsuccess = (e) => resolve(e.target.result);
        request.onerror = (e) => reject(e.target.error || new Error("Database open error"));
        request.onblocked = () => reject(new Error("IndexedDB database is blocked by another tab or session. Please close all other tabs of YSAICDS Vault and reload."));
      } catch (err) {
        reject(err);
      }
    });
  }

  static async init(onProgress) {
    if (onProgress) onProgress('Checking user directory...');
    const users = await this.getAll('users');
    if (users.length === 0) {
      if (onProgress) onProgress('Seeding default accounts...');
      const defaultUsers = [
        {
          username: 'admin@ysaicds.in',
          name: 'Super Admin',
          role: 'super_admin',
          passwordHash: await hashPassword('Admin@123'),
          status: 'active'
        },
        {
          username: 'deptadmin@ysaicds.in',
          name: 'Department Admin',
          role: 'dept_admin',
          passwordHash: await hashPassword('Dept@123'),
          status: 'active'
        },
        {
          username: 'faculty@ysaicds.in',
          name: 'Faculty User',
          role: 'faculty',
          passwordHash: await hashPassword('Faculty@123'),
          status: 'active'
        },
        {
          username: 'staff@ysaicds.in',
          name: 'Staff User',
          role: 'staff',
          passwordHash: await hashPassword('Staff@123'),
          status: 'active'
        },
        {
          username: 'guest@ysaicds.in',
          name: 'Guest Read Only',
          role: 'read_only',
          passwordHash: await hashPassword('Guest@123'),
          status: 'active'
        }
      ];

      for (const u of defaultUsers) {
        await this.put('users', u);
      }
      
      // Log DB seeding
      await this.addLog('SYSTEM', 'System', 'SEED_DB', 'Initialized database with default accounts and schemas.');
    }

    if (onProgress) onProgress('Checking student directories...');
    const students = await this.getAll('students');
    if (students.length === 0) {
      if (onProgress) onProgress('Seeding student profiles...');
      const defaultStudents = [
        {
          regNo: 'UG2023001',
          rollNo: 'SU-UG-2301',
          name: 'Saurabh Sharma',
          type: 'UG',
          programme: 'B.Tech AI & ML',
          semester: '6',
          batch: '2023-2027',
          mobile: '9876543210',
          email: 'saurabh.ug@shooliniuniversity.com',
          admissionDate: '2023-08-01',
          status: 'active',
          nocIssued: 'yes',
          nocNumber: 'NOC/UG/2026/001',
          nocIssueDate: '2026-05-15',
          nocPurpose: 'Summer Research Internship at IIT Delhi',
          nocFile: 'data:application/pdf;base64,JVBERi0xLjQKJcfs...'
        },
        {
          regNo: 'UG2023002',
          rollNo: 'SU-UG-2302',
          name: 'Aditya Kumar',
          type: 'UG',
          programme: 'B.Tech Computer Science',
          semester: '6',
          batch: '2023-2027',
          mobile: '9876543211',
          email: 'aditya.ug@shooliniuniversity.com',
          admissionDate: '2023-08-01',
          status: 'active',
          nocIssued: 'no'
        },
        {
          regNo: 'UG2023003',
          rollNo: 'SU-UG-2303',
          name: 'Tanvi Sen',
          type: 'UG',
          programme: 'B.Tech Data Science',
          semester: '4',
          batch: '2024-2028',
          mobile: '9876543212',
          email: 'tanvi.ug@shooliniuniversity.com',
          admissionDate: '2024-08-02',
          status: 'active',
          nocIssued: 'no'
        },
        {
          regNo: 'PG2025001',
          name: 'Rohan Verma',
          type: 'PG',
          programme: 'M.Tech Data Science',
          semester: '2',
          batch: '2025-2027',
          mobile: '8765432109',
          email: 'rohan.pg@shooliniuniversity.com',
          admissionDate: '2025-08-10',
          status: 'active',
          nocIssued: 'yes',
          nocNumber: 'NOC/PG/2026/012',
          nocIssueDate: '2026-06-20',
          nocPurpose: 'Industry Internship at Microsoft',
          nocFile: ''
        },
        {
          regNo: 'PG2025002',
          name: 'Sneha Mehta',
          type: 'PG',
          programme: 'M.Sc AI & Bioinformatics',
          semester: '2',
          batch: '2025-2027',
          mobile: '8765432110',
          email: 'sneha.pg@shooliniuniversity.com',
          admissionDate: '2025-08-10',
          status: 'active',
          nocIssued: 'no'
        }
      ];

      for (const s of defaultStudents) {
        await this.put('students', s);
      }
    }

    // One-time cleanup: Remove all PhD testing data (test student records, imported PhD Excel template,
    // uploaded PhD test PDFs/documents, and PhD testing logs) while leaving genuine future records untouched.
    try {
      const purgedFlag = await this.get('settings', 'phd_testing_data_purged_v1');
      if (!purgedFlag || purgedFlag.value !== true) {
        const INVALID_TEST_REGNOS = /^(committee|course|coursework|specialization|specialisation|supervisor|designation|null|undefined)$/i;
        const removedPhdRegNos = new Set(['phd2024001', 'df202563096', 'df202499101', 'df202150021']);
        const removedPhdNames = new Set(['dr. devendra dev', 'devendra dev', 'nitesh sharma', 'sonu kumar', 'dr. rohit chauhan', 'rohit chauhan']);

        const existingStudents = await this.getAll('students');
        for (const st of existingStudents) {
          const isPhdRecord = String(st.type || '').trim().toUpperCase() === 'PHD';
          const isCorruptTestKey = st.regNo && INVALID_TEST_REGNOS.test(String(st.regNo).trim());
          if (isPhdRecord || isCorruptTestKey) {
            if (st.regNo) removedPhdRegNos.add(String(st.regNo).trim().toLowerCase());
            if (st.name) removedPhdNames.add(String(st.name).trim().toLowerCase());
            await this.delete('students', st.regNo);
          }
        }

        // Remove any imported PhD Excel template/file saved in settings
        await this.delete('settings', 'excel_template_phd_students');

        // Clean dummy test PhD scholar references from tasks & deadlines
        const existingTasks = await this.get('settings', 'tasks');
        if (existingTasks && Array.isArray(existingTasks.value)) {
          const cleanedTasks = existingTasks.value.filter(t => !/devendra\s+dev/i.test(String(t.text || '')));
          if (cleanedTasks.length !== existingTasks.value.length) {
            await this.put('settings', { ...existingTasks, value: cleanedTasks });
          }
        }
        const existingDeadlines = await this.get('settings', 'deadlines');
        if (existingDeadlines && Array.isArray(existingDeadlines.value)) {
          const cleanedDeadlines = existingDeadlines.value.filter(d => !/devendra\s+dev/i.test(String(d.title || '')));
          if (cleanedDeadlines.length !== existingDeadlines.value.length) {
            await this.put('settings', { ...existingDeadlines, value: cleanedDeadlines });
          }
        }

        // Remove any uploaded/generated test PhD documents in the documents store
        const existingDocs = await this.getAll('documents');
        for (const doc of existingDocs) {
          const docRegNo = String(doc.studentRegNo || '').trim().toLowerCase();
          const docStudentName = String(doc.studentName || '').trim().toLowerCase();
          const docCategory = String(doc.category || '').trim().toLowerCase();
          const docType = String(doc.docType || '').trim().toLowerCase();
          const docName = String(doc.name || '').trim().toLowerCase();
          const matchesRemovedScholar = (docRegNo && removedPhdRegNos.has(docRegNo)) || (docStudentName && removedPhdNames.has(docStudentName));
          const isPhdRepoDoc = docCategory === 'phd' || docType.includes('phd');
          const matchesSeedId = /^initial_rgc_order_|^phd2024001|^df202563096|^df202499101|^df202150021/.test(docName);
          if (matchesRemovedScholar || isPhdRepoDoc || matchesSeedId) {
            await this.delete('documents', doc.docId);
          }
        }

        // Remove PhD testing activity logs while preserving login, UG/PG, faculty, staff, and system logs
        const existingLogs = await this.getAll('activity_logs');
        for (const log of existingLogs) {
          const action = String(log.action || '').trim().toUpperCase();
          const details = String(log.details || '').trim().toLowerCase();
          const isPhdAction = action === 'DOCUMENT_INGEST' || action === 'ARCHIVE_COMMITTEE' || action === 'SET_PASSOUT';
          const mentionsRemovedPhd =
            details.includes('phd') ||
            details.includes('rgc') ||
            details.includes('rac') ||
            Array.from(removedPhdRegNos).some(r => r && details.includes(r)) ||
            Array.from(removedPhdNames).some(n => n && details.includes(n));
          if (isPhdAction || (action.includes('IMPORT') && details.includes('phd')) || mentionsRemovedPhd) {
            await this.delete('activity_logs', log.id);
          }
        }

        await this.put('settings', {
          key: 'phd_testing_data_purged_v1',
          value: true,
          purgedAt: new Date().toISOString()
        });
        console.log('IndexedDB Cleanup: Purged all PhD testing data; database ready for genuine records.');
      }
    } catch (purgeErr) {
      console.warn('PhD testing data purge error:', purgeErr);
    }

    // Schema normalization for any genuine PhD scholars entered in the future
    try {
      const allStudents = await this.getAll('students');
      let migratedAny = false;

      const INVALID_CORRUPT_REGNOS = /^(committee|course|coursework|specialization|specialisation|supervisor|designation|null|undefined)$/i;
      const validByName = new Map();
      for (const st of allStudents) {
        if (st && st.regNo && !INVALID_CORRUPT_REGNOS.test(String(st.regNo).trim()) && st.name) {
          validByName.set(String(st.name).trim().toLowerCase(), st);
        }
      }

      for (const s of allStudents) {
        if (s && s.regNo && INVALID_CORRUPT_REGNOS.test(String(s.regNo).trim())) {
          const oldKey = s.regNo;
          const matchValid = s.name ? validByName.get(String(s.name).trim().toLowerCase()) : null;
          if (matchValid) {
            if (s.vault && Object.keys(s.vault).length > 0) {
              matchValid.vault = { ...(s.vault || {}), ...(matchValid.vault || {}) };
            }
            if (Array.isArray(s.vaultFiles) && s.vaultFiles.length > 0 && (!matchValid.vaultFiles || matchValid.vaultFiles.length === 0)) {
              matchValid.vaultFiles = s.vaultFiles;
            }
            if (Array.isArray(s.documents) && s.documents.length > 0 && (!matchValid.documents || matchValid.documents.length === 0)) {
              matchValid.documents = s.documents;
            }
            if (Array.isArray(s.progressReports) && s.progressReports.length > 0 && (!matchValid.progressReports || matchValid.progressReports.length === 0)) {
              matchValid.progressReports = s.progressReports;
            }
            if (Array.isArray(s.committeeHistory) && s.committeeHistory.length > 0 && (!matchValid.committeeHistory || matchValid.committeeHistory.length === 0)) {
              matchValid.committeeHistory = s.committeeHistory;
            }
            if (Array.isArray(s.phdMarks) && s.phdMarks.length > 0 && (!matchValid.phdMarks || matchValid.phdMarks.length === 0)) {
              matchValid.phdMarks = s.phdMarks;
            }
            await this.put('students', matchValid);
            await this.delete('students', oldKey);
            migratedAny = true;
            continue;
          }

          const emailIdMatch = s.email ? String(s.email).trim().match(/^([a-z0-9]+)@shooliniuniversity\.com$/i) : null;
          if (emailIdMatch) {
            s.regNo = emailIdMatch[1].toUpperCase();
            delete s.email;
            if (s.specialization && (/\bfor\s+conducting\s+research\s+work\b/i.test(s.specialization) || /\b(?:PHD|DF)\d+\s+Prof\b/i.test(s.specialization) || /^(?:Ph\.?D\.?\s+)?(?:Reg\.?|Registration|Course|Committee|Name|No\.?|Scholar|Candidate)$/i.test(s.specialization.trim()))) {
              delete s.specialization;
            }
            if (s.courseName && /\bfor\s+conducting\s+research\s+work\b/i.test(s.courseName)) {
              s.courseName = s.courseName.replace(/\s+for\s+conducting\s+research\s+work.*$/i, '').trim();
            }
            if (s.courseName && /\b(?:PHD|DF)\d+\s+Prof\b/i.test(s.courseName)) {
              s.courseName = s.courseName.replace(/\s+(?:PHD|DF)\d+.*$/i, '').trim();
            }
            await this.put('students', s);
            await this.delete('students', oldKey);
            validByName.set(String(s.name || '').trim().toLowerCase(), s);
            migratedAny = true;
            continue;
          }

          await this.delete('students', oldKey);
          migratedAny = true;
          continue;
        }

        if (s.type === 'PhD') {
          let updated = false;

          if (s.researchArea !== undefined) {
            s.specialization = s.researchArea;
            delete s.researchArea;
            updated = true;
          }
          if (s.enrollNo !== undefined) {
            delete s.enrollNo;
            updated = true;
          }
          if (s.email && s.regNo && s.email.trim().toLowerCase() === `${String(s.regNo).trim().toLowerCase()}@shooliniuniversity.com`) {
            delete s.email;
            updated = true;
          }
          if (s.specialization && (
            /\bfor\s+conducting\s+research\s+work\b/i.test(s.specialization) ||
            /\b(?:PHD|DF)\d+\s+Prof\b/i.test(s.specialization) ||
            /^(?:Ph\.?D\.?\s+)?(?:Reg\.?|Registration|Course|Committee|Name|No\.?|Scholar|Candidate)$/i.test(s.specialization.trim())
          )) {
            delete s.specialization;
            updated = true;
          }
          if (s.courseName && /\bfor\s+conducting\s+research\s+work\b/i.test(s.courseName)) {
            s.courseName = s.courseName.replace(/\s+for\s+conducting\s+research\s+work.*$/i, '').trim();
            updated = true;
          }
          if (s.courseName && /\b(?:PHD|DF)\d+\s+Prof\b/i.test(s.courseName)) {
            s.courseName = s.courseName.replace(/\s+(?:PHD|DF)\d+.*$/i, '').trim();
            updated = true;
          }
          if (!Array.isArray(s.modifications)) {
            s.modifications = [];
            updated = true;
          }
          if (!Array.isArray(s.committeeHistory)) {
            s.committeeHistory = [];
            updated = true;
          }
          if (Array.isArray(s.progressReports)) {
            s.progressReports.forEach(pr => {
              if (pr.status === 'approved' || pr.status === 'submitted') {
                pr.status = 'Submitted';
                updated = true;
              } else if (pr.status === 'pending' || !pr.status) {
                pr.status = 'Not Submitted';
                updated = true;
              }
            });
          }

          if (updated) {
            await this.put('students', s);
            migratedAny = true;
          }
        }
      }
      if (migratedAny) {
        console.log('IndexedDB Migration: Successfully updated PhD scholars with required profile, committee history, and progress records.');
      }
    } catch (migError) {
      console.error('IndexedDB Migration Error:', migError);
    }

    if (onProgress) onProgress('Checking system settings...');
    const settings = await this.getAll('settings');
    if (settings.length === 0) {
      await this.put('settings', {
        key: 'notices',
        value: [
          { id: 1, title: 'PhD Thesis Synopsis Presentation Schedule', date: '2026-07-02', desc: 'The synopsis presentations for the current PhD cohort will start from July 15th, 2026. All RGC members are requested to attend.', attachment: null },
          { id: 2, title: 'NOC Guidelines for Summer Internships', date: '2026-06-28', desc: 'Students applying for summer internships must submit their company offer letters along with the NOC request form to the Department Admin.', attachment: null },
          { id: 3, title: 'Guest Lecture: AI Trends in 2026', date: '2026-06-25', desc: 'A guest lecture on "Emerging Trends in Generative AI" will be held on July 8th in Seminar Hall 3.', attachment: null }
        ]
      });

      await this.put('settings', {
        key: 'tasks',
        value: [
          { id: 2, text: 'Verify internship NOC request from Sneha Mehta', deadline: '2026-07-08', status: 'pending' },
          { id: 3, text: 'Approve RGC panel selection letters', deadline: '2026-07-12', status: 'pending' }
        ]
      });

      await this.put('settings', {
        key: 'deadlines',
        value: [
          { id: 2, title: 'Thesis Submission - Sneha Mehta', date: '2026-08-20' }
        ]
      });
    }
    if (onProgress) onProgress('Checking faculty directory...');
    const faculty = await this.getAll('faculty');
    if (faculty.length === 0) {
      if (onProgress) onProgress('Seeding faculty profiles...');
      const defaultFaculty = [
        {
          facultyId: 'SU120',
          name: 'Prof. (Dr.) Pankaj Vaidya',
          designation: 'Professor (HOS)',
          qualification: 'Ph.D. in Computer Science',
          specialization: 'Artificial Intelligence',
          email: 'pankaj.vaidya@shooliniuniversity.com',
          mobile: '7018504231',
          officeDetails: 'Block C, Room 301',
          joiningDate: '2010-08-13',
          photo: '',
          documents: [],
          faculty_type: 'CSE'
        },
        {
          facultyId: 'SU1143',
          name: 'Dr. Raj Kumar',
          designation: 'Associate Professor',
          qualification: 'Ph.D. in Computer Science',
          specialization: 'Machine Learning',
          email: 'raj.kumar@shooliniuniversity.com',
          mobile: '9815192970',
          officeDetails: 'Block C, Room 302',
          joiningDate: '2015-07-15',
          photo: '',
          documents: [],
          faculty_type: 'CSE'
        },
        {
          facultyId: 'SU2045',
          name: 'Dr. Ramesh Kumar',
          designation: 'Associate Professor',
          qualification: 'Ph.D. in Mathematics',
          specialization: 'Discrete Mathematics',
          email: 'ramesh.kumar@shooliniuniversity.com',
          mobile: '9876543204',
          officeDetails: 'Block B, Room 204',
          joiningDate: '2018-05-10',
          photo: '',
          documents: [],
          faculty_type: 'Mathematics'
        },
        {
          facultyId: 'SU2099',
          name: 'Prof. Anil Joshi',
          designation: 'Professor',
          qualification: 'Ph.D. in Applied Mathematics',
          specialization: 'Linear Algebra & Statistics',
          email: 'anil.joshi@shooliniuniversity.com',
          mobile: '9876543209',
          officeDetails: 'Block B, Room 205',
          joiningDate: '2012-04-12',
          photo: '',
          documents: [],
          faculty_type: 'Mathematics'
        }
      ];
      for (const f of defaultFaculty) {
        await this.put('faculty', f);
      }
    }

    if (onProgress) onProgress('Checking staff directory...');
    const staff = await this.getAll('staff');
    if (staff.length === 0) {
      if (onProgress) onProgress('Seeding staff profiles...');
      const defaultStaff = [
        { staffId: 'SU251', name: 'Er. Raj Kumar', designation: 'Lab Technician', mobile: '98164-81695', joiningDate: '2011-11-01', photo: '', documents: [], srNo: '1' },
        { staffId: 'SU5147', name: 'Mr. Saurabh Sharma', designation: 'Office Assistant', mobile: '70186-94873', joiningDate: '2020-03-17', photo: '', documents: [], srNo: '2' },
        { staffId: 'SU364', name: 'Mr. Dinesh Kashyap', designation: 'Lab Technician', mobile: '82196-66496', joiningDate: '2012-08-14', photo: '', documents: [], srNo: '3' },
        { staffId: 'SU5090', name: 'Mr. Sanjay', designation: 'Lab Technician', mobile: '62840-45713', joiningDate: '', photo: '', documents: [], srNo: '4' },
        { staffId: 'SU975', name: 'Mrs. Sapna Jaiswal', designation: 'Business Analyst', mobile: '89883-37862', joiningDate: '', photo: '', documents: [], srNo: '5' },
        { staffId: 'SU1291', name: 'Mrs. Diksha Garg', designation: 'Lab Technician', mobile: '70183-97483', joiningDate: '', photo: '', documents: [], srNo: '6' },
        { staffId: 'SU1548', name: 'Mr. Narender', designation: 'Lab Technician', mobile: '78761-82499', joiningDate: '2025-05-15', photo: '', documents: [], srNo: '7' }
      ];
      for (const s of defaultStaff) {
        await this.put('staff', s);
      }
    }

    if (onProgress) onProgress('Verifying faculty schemas...');
    // Idempotent Migration: Ensure all faculty records have faculty_type set to 'CSE' or 'Mathematics'
    const allFaculty = await this.getAll('faculty');
    for (const fac of allFaculty) {
      if (!fac.faculty_type) {
        const spec = String(fac.specialization || '').toLowerCase();
        const dept = String(fac.department || '').toLowerCase();
        const des = String(fac.designation || '').toLowerCase();
        
        if (spec.includes('math') || dept.includes('math') || des.includes('math')) {
          fac.faculty_type = 'Mathematics';
        } else {
          fac.faculty_type = 'CSE';
        }
        await this.put('faculty', fac);
      }
    }
  }

  // Get all items in a store
  static async getAll(storeName) {
    const db = await this.open();
    return new Promise((resolve, reject) => {
      const tx = db.transaction(storeName, 'readonly');
      const store = tx.objectStore(storeName);
      const request = store.getAll();
      request.onsuccess = () => {
        db.close();
        resolve(request.result);
      };
      request.onerror = () => {
        db.close();
        reject(request.error);
      };
    });
  }

  // Get a single item
  static async get(storeName, key) {
    const db = await this.open();
    return new Promise((resolve, reject) => {
      const tx = db.transaction(storeName, 'readonly');
      const store = tx.objectStore(storeName);
      const request = store.get(key);
      request.onsuccess = () => {
        db.close();
        resolve(request.result);
      };
      request.onerror = () => {
        db.close();
        reject(request.error);
      };
    });
  }

  // Add or update an item
  static async put(storeName, value) {
    const db = await this.open();
    return new Promise((resolve, reject) => {
      const tx = db.transaction(storeName, 'readwrite');
      const store = tx.objectStore(storeName);
      const request = store.put(value);
      request.onsuccess = () => {
        db.close();
        resolve(request.result);
      };
      request.onerror = () => {
        db.close();
        reject(request.error);
      };
    });
  }

  // Delete an item
  static async delete(storeName, key) {
    const db = await this.open();
    return new Promise((resolve, reject) => {
      const tx = db.transaction(storeName, 'readwrite');
      const store = tx.objectStore(storeName);
      const request = store.delete(key);
      request.onsuccess = () => {
        db.close();
        resolve(true);
      };
      request.onerror = () => {
        db.close();
        reject(request.error);
      };
    });
  }

  // Log activities
  static async addLog(userId, userName, action, details) {
    const log = {
      userId,
      userName,
      action,
      details,
      timestamp: new Date().toISOString()
    };
    try {
      await this.put('activity_logs', log);
    } catch (e) {
      console.error('Failed to write activity log', e);
    }
  }

  // Export database
  static async exportBackup() {
    const backup = {};
    const stores = ['users', 'students', 'faculty', 'staff', 'documents', 'templates', 'activity_logs', 'settings'];
    for (const store of stores) {
      backup[store] = await this.getAll(store);
    }
    return JSON.stringify(backup, null, 2);
  }

  // Restore database
  static async importBackup(backupJSON) {
    const backup = JSON.parse(backupJSON);
    const db = await this.open();
    
    // Clear and restore each store
    const stores = Object.keys(backup);
    for (const storeName of stores) {
      await new Promise((resolve, reject) => {
        const tx = db.transaction(storeName, 'readwrite');
        const store = tx.objectStore(storeName);
        const clearReq = store.clear();
        clearReq.onsuccess = () => {
          let count = 0;
          const items = backup[storeName];
          if (items.length === 0) {
            resolve();
            return;
          }
          items.forEach(item => {
            const addReq = store.put(item);
            addReq.onsuccess = () => {
              count++;
              if (count === items.length) resolve();
            };
            addReq.onerror = (e) => reject(e.target.error);
          });
        };
        clearReq.onerror = (e) => reject(e.target.error);
      });
    }
    db.close();
    await this.addLog('SYSTEM', 'System', 'RESTORE_BACKUP', 'Database successfully restored from JSON backup.');
  }

  // Restore database to pristine default seed lists
  static async resetToDefaultSeed() {
    const db = await this.open();
    const stores = ['users', 'students', 'faculty', 'staff', 'documents', 'templates', 'activity_logs', 'settings'];
    
    // Clear all stores
    for (const storeName of stores) {
      await new Promise((resolve, reject) => {
        const tx = db.transaction(storeName, 'readwrite');
        const store = tx.objectStore(storeName);
        const clearReq = store.clear();
        clearReq.onsuccess = () => resolve();
        clearReq.onerror = (e) => reject(e.target.error);
      });
    }
    db.close();
    
    // Seed new default lists
    await this.init();
    await this.addLog('SYSTEM', 'System', 'RESET_SEED', 'Database successfully reset to default seeded profiles.');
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

    // Archive current active committee into committeeHistory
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

    // Update active committee details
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

    // Clear old members then assign new ones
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

    // If new document file provided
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

    // Append modification entry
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

      // Save notice document in scholar vault and profile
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

      // Add to modifications
      student.modifications.unshift({
        date: new Date().toISOString().split('T')[0],
        timestamp: new Date().toISOString(),
        type: 'PROGRESS_REPORT_UPDATE',
        description: `Semester ${targetSem} Progress Report status marked as '${update.status}' via notice ${noticeInfo.orderNumber || ''}.`,
        modifiedBy: modifiedBy || 'Dean Academics'
      });

      await this.put('students', student);
      results.push({ regNo: student.regNo, name: student.name, semester: targetSem, status: update.status });
    }
    return results;
  }

  // Unified document ingestion commit for both Smart Document Upload and Bulk Document Upload
  static async commitDocumentIngestion(studentRegNo, docData, fieldUpdates = {}, session = {}) {
    const student = await this.get('students', studentRegNo);
    if (!student) throw new Error(`Scholar with Registration Number ${studentRegNo} not found.`);

    if (!student.vault) student.vault = {};
    if (!Array.isArray(student.modifications)) student.modifications = [];

    const slot = docData.slotKey || docData.selectedSlot || docData.slot || 'customDocument';
    const fileName = docData.fileName || docData.name || 'Uploaded_Document.pdf';
    const base64Data = docData.fileBase64 || docData.base64Data || null;
    const uploadTimestamp = new Date().toISOString();

    const vaultRecord = {
      name: fileName,
      uploadDate: uploadTimestamp,
      fileBase64: base64Data,
      slot: slot,
      slotKey: slot
    };

    let revisionNote = '';

    // 1. Vault Slot Assignment & Revision Handling
    student.vault[slot] = vaultRecord;

    if (slot === 'racCommitteeOrder') {
      student.racCommitteeOrder = base64Data;
      student.guideAllocationLetter = base64Data;
      student.vault['racCommitteeOrder'] = vaultRecord;
      student.vault['guideLetter'] = vaultRecord; // backward compatibility
    } else if (slot === 'revisedCommitteeOrder') {
      // Reconstitution / Revised Order: Archive previous active committee order
      if (!Array.isArray(student.committeeHistory)) student.committeeHistory = [];
      const prevSnapshot = {
        orderNumber: student.orderNumber || 'Previous Order',
        allocationDate: student.guideAllocationDate || student.admissionDate || 'N/A',
        supervisor: student.racSupervisor || student.supervisor || 'N/A',
        coSupervisor: student.coSupervisor || '',
        courseName: student.courseName || student.specialization || 'PhD CSE',
        members: [student.racMember1, student.racMember2, student.racMember3, student.racMember4, student.racMember5].filter(Boolean),
        note: student.rgcRevisionNote || (docData.extractedData && docData.extractedData.rgcRevisionNote) || 'Archived prior to revised committee order ingest.',
        fileName: (student.vault && student.vault.racCommitteeOrder) ? student.vault.racCommitteeOrder.name : 'Previous_Committee_Order.pdf',
        fileBase64: (student.vault && student.vault.racCommitteeOrder) ? student.vault.racCommitteeOrder.fileBase64 : student.racCommitteeOrder || null,
        archivedAt: uploadTimestamp
      };
      student.committeeHistory.unshift(prevSnapshot);
      student.vault['revisedCommitteeOrder'] = vaultRecord;
      student.vault['racCommitteeOrder'] = vaultRecord;
      student.vault['guideLetter'] = vaultRecord;
      student.racCommitteeOrder = base64Data;
      student.guideAllocationLetter = base64Data;
      revisionNote = `Previous committee order ${prevSnapshot.orderNumber} archived to history.`;
    } else if (slot === 'guideLetter') {
      student.guideAllocationLetter = base64Data;
      student.vault['guideLetter'] = vaultRecord;
      student.racCommitteeOrder = base64Data;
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
    } else if (slot === 'progressReport' || slot === 'progressReportNotice') {
      student.progressReportNotice = base64Data;
      student.vault['progressReportNotice'] = vaultRecord;
      if (!Array.isArray(student.progressReports)) student.progressReports = [];
      const targetSem = String(fieldUpdates.semester || (docData.extractedData && docData.extractedData.semester) || '1');
      let existingPr = student.progressReports.find(pr => String(pr.semester) === targetSem);
      if (existingPr) {
        existingPr.file = base64Data;
        existingPr.status = 'Submitted';
        if (fieldUpdates.submissionDate || (docData.extractedData && docData.extractedData.progressDate)) {
          existingPr.submissionDate = fieldUpdates.submissionDate || docData.extractedData.progressDate;
        }
        if (fieldUpdates.remarks || (docData.extractedData && docData.extractedData.progressRemarks)) {
          existingPr.remarks = fieldUpdates.remarks || docData.extractedData.progressRemarks;
        }
      } else {
        const nextId = student.progressReports.length + 1;
        student.progressReports.push({
          id: nextId,
          semester: targetSem,
          status: 'Submitted',
          submissionDate: (docData.extractedData && docData.extractedData.progressDate) || new Date().toISOString().split('T')[0],
          remarks: (docData.extractedData && docData.extractedData.progressRemarks) || `Semester ${targetSem} progress report uploaded (${fileName})`,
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
    } else if (slot === 'finalThesisSubmission') {
      student.thesisSubmission = base64Data;
      student.vault['finalThesisSubmission'] = vaultRecord;
    } else if (slot === 'finalThesisApproval') {
      student.thesisApproval = base64Data;
      student.vault['finalThesisApproval'] = vaultRecord;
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

    // Auto-record coursework marks if present in academic document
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

    // 2. Apply all selected field updates across student profile sections (never overwrite identity regNo/name)
    let appliedCount = 0;
    const PROTECTED_IDENTITY_KEYS = new Set(['regNo', 'name', 'scholarName', 'type']);
    for (const [key, val] of Object.entries(fieldUpdates)) {
      if (PROTECTED_IDENTITY_KEYS.has(key)) continue;
      if (val !== undefined && val !== null && String(val).trim() !== '') {
        student[key] = val;
        appliedCount++;

        // Sync related fields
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

    // Clean up phantom external expert if not extracted
    if (!fieldUpdates.racExternal && student.racExternal && (student.racExternal === 'Dr. Ravi Kant' || student.racExternal === 'Dr. Bharti Thakur')) {
      delete student.racExternal;
    }

    // 3. Permanent Audit Trail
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

    // 4. Persist to DB
    await this.put('students', student);
    await this.addLog(
      session.username || 'admin',
      userName,
      'DOCUMENT_INGEST',
      `Ingested '${fileName}' into vault slot '${slot}' for scholar ${student.name} (${student.regNo}). Updated ${appliedCount} fields.`
    );

    return student;
  }
}
