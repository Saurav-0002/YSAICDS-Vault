// YSAICDS Vault - Reusable Excel Import & Export Engine
import { VaultDB, sortFacultyBySeniority } from './db.js?v=47';

function loadScript(url) {
  return new Promise((resolve, reject) => {
    if (document.querySelector(`script[src="${url}"]`)) {
      resolve();
      return;
    }
    const script = document.createElement('script');
    script.src = url;
    script.onload = () => resolve();
    script.onerror = () => reject(new Error(`Failed to load external library: ${url}. Please check your internet connection.`));
    document.head.appendChild(script);
  });
}

// Schemas defining columns, mappings, required fields, and sample templates
export const SCHEMAS = {
  ug_students: {
    name: 'UG Students',
    storeName: 'students',
    primaryKey: 'regNo',
    typeFilter: 'UG',
    headers: ['Registration Number', 'Roll Number', 'Student Name', 'Programme', 'Semester', 'Batch', 'Mobile Number', 'Email', 'Admission Date'],
    mapping: {
      'registration number': 'regNo',
      'roll number': 'rollNo',
      'student name': 'name',
      'programme': 'programme',
      'semester': 'semester',
      'batch': 'batch',
      'mobile number': 'mobile',
      'email': 'email',
      'admission date': 'admissionDate'
    },
    required: ['regNo', 'name'],
    sampleData: [
      {
        'Registration Number': 'UG2026001',
        'Roll Number': 'SU-UG-2601',
        'Student Name': 'Aarav Mehta',
        'Programme': 'B.Tech AI & ML',
        'Semester': '1',
        'Batch': '2026-2030',
        'Mobile Number': '9876543201',
        'Email': 'aarav@shooliniuniversity.com',
        'Admission Date': '2026-08-01'
      }
    ]
  },
  pg_students: {
    name: 'PG Students',
    storeName: 'students',
    primaryKey: 'regNo',
    typeFilter: 'PG',
    headers: ['Registration Number', 'Student Name', 'Programme', 'Semester', 'Batch', 'Mobile Number', 'Email', 'Admission Date'],
    mapping: {
      'registration number': 'regNo',
      'student name': 'name',
      'programme': 'programme',
      'semester': 'semester',
      'batch': 'batch',
      'mobile number': 'mobile',
      'email': 'email',
      'admission date': 'admissionDate'
    },
    required: ['regNo', 'name'],
    sampleData: [
      {
        'Registration Number': 'PG2026001',
        'Student Name': 'Isha Sharma',
        'Programme': 'M.Tech Data Science',
        'Semester': '1',
        'Batch': '2026-2028',
        'Mobile Number': '9876543202',
        'Email': 'isha@shooliniuniversity.com',
        'Admission Date': '2026-08-01'
      }
    ]
  },
  phd_students: {
    name: 'PhD Scholars',
    storeName: 'students',
    primaryKey: 'regNo',
    typeFilter: 'PhD',
    headers: ['Sr. No.', 'Student Name', 'Registration No.', 'Designation', 'Specialization', 'Course', 'Type', 'Date of Guide Allocation', 'Year', 'Research Supervisor', 'Co-Supervisor'],
    mapping: {
      'sr. no.': 'srNo',
      'student name': 'name',
      'registration no.': 'regNo',
      'designation': 'designation',
      'specialization': 'specialization',
      'course': 'courseName',
      'type': 'phdType',
      'date of guide allocation': 'guideAllocationDate',
      'year': 'admissionYear',
      'research supervisor': 'supervisor',
      'co-supervisor': 'coSupervisor'
    },
    required: ['regNo', 'name'],
    sampleData: [
      {
        'Sr. No.': '1',
        'Student Name': 'Anitya Gupta',
        'Registration No.': 'DF20234085',
        'Designation': 'Scholar Ramanujan',
        'Specialization': 'PhD CSE',
        'Course': 'PhD CSE',
        'Type': 'Regular',
        'Date of Guide Allocation': '',
        'Year': '2023',
        'Research Supervisor': 'Dr. Pankaj Vaidya',
        'Co-Supervisor': 'None'
      },
      {
        'Sr. No.': '2',
        'Student Name': 'Shubham Sharma',
        'Registration No.': 'DF202454591',
        'Designation': 'Assistant Professor',
        'Specialization': 'PhD CSE',
        'Course': 'PhD CSE',
        'Type': 'Regular',
        'Date of Guide Allocation': '03, August 2024',
        'Year': '2024',
        'Research Supervisor': 'Dr. Pankaj Vaidya',
        'Co-Supervisor': 'None'
      }
    ]
  },
  faculty: {
    name: 'Faculty Members',
    storeName: 'faculty',
    primaryKey: 'facultyId',
    headers: ['T. NO', 'Sr. No.', 'Name of the Faculty', 'Designation', 'Qualification', 'SU Code', 'Contact No.', 'Date of Joining', 'Faculty Type'],
    mapping: {
      't. no': 'tNo',
      'sr. no.': 'srNo',
      'name of the faculty': 'name',
      'designation': 'designation',
      'qualification': 'qualification',
      'su code': 'facultyId',
      'contact no.': 'mobile',
      'date of joining': 'joiningDate',
      'faculty type': 'faculty_type'
    },
    required: ['facultyId', 'name', 'designation', 'faculty_type'],
    sampleData: [
      {
        'T. NO': '1',
        'Sr. No.': '1',
        'Name of the Faculty': 'Prof (Dr)Pankaj Vaidya',
        'Designation': 'Professor (HOS)',
        'Qualification': 'PhD',
        'SU Code': 'SU120',
        'Contact No.': '70185-04231',
        'Date of Joining': '13.08.2010',
        'Faculty Type': 'CSE'
      },
      {
        'T. NO': '2',
        'Sr. No.': '2',
        'Name of the Faculty': 'Dr. Ramesh Kumar',
        'Designation': 'Associate Professor',
        'Qualification': 'PhD in Mathematics',
        'SU Code': 'SU2045',
        'Contact No.': '98151-92970',
        'Date of Joining': '10.05.2018',
        'Faculty Type': 'Mathematics'
      }
    ]
  },
  staff: {
    name: 'Staff Directory',
    storeName: 'staff',
    primaryKey: 'staffId',
    headers: ['Sr. No.', 'Name', 'Designation', 'SU Code', 'Contact', 'Date of Joining'],
    mapping: {
      'sr. no.': 'srNo',
      'name': 'name',
      'designation': 'designation',
      'su code': 'staffId',
      'contact': 'mobile',
      'date of joining': 'joiningDate'
    },
    required: ['staffId', 'name', 'designation'],
    sampleData: [
      { 'Sr. No.': '1', 'Name': 'Er. Raj Kumar', 'Designation': 'Lab Technician', 'SU Code': 'SU251', 'Contact': '98164-81695', 'Date of Joining': '01.11.2011' },
      { 'Sr. No.': '2', 'Name': 'Mr. Saurabh Sharma', 'Designation': 'Office Assistant', 'SU Code': 'SU5147', 'Contact': '70186-94873', 'Date of Joining': '17.03.2020' },
      { 'Sr. No.': '3', 'Name': 'Mr. Dinesh Kashyap', 'Designation': 'Lab Technician', 'SU Code': 'SU364', 'Contact': '82196-66496', 'Date of Joining': '14.08.2012' },
      { 'Sr. No.': '4', 'Name': 'Mr. Sanjay', 'Designation': 'Lab Technician', 'SU Code': 'SU5090', 'Contact': '62840-45713', 'Date of Joining': '' },
      { 'Sr. No.': '5', 'Name': 'Mrs. Sapna Jaiswal', 'Designation': 'Business Analyst', 'SU Code': 'SU975', 'Contact': '89883-37862', 'Date of Joining': '' },
      { 'Sr. No.': '6', 'Name': 'Mrs. Diksha Garg', 'Designation': 'Lab Technician', 'SU Code': 'SU1291', 'Contact': '70183-97483', 'Date of Joining': '' },
      { 'Sr. No.': '7', 'Name': 'Mr. Narender', 'Designation': 'Lab Technician', 'SU Code': 'SU1548', 'Contact': '78761-82499', 'Date of Joining': '15.05.2025' }
    ]
  }
};

export class ExcelEngine {
  // Helper to construct a worksheet consistently for templates and exports
  static createWorksheet(moduleKey, dataRows) {
    const config = SCHEMAS[moduleKey];
    if (!config) throw new Error('Invalid schema configuration.');

    const headerRow = config.headers;
    const colCount = headerRow.length;

    // Check if the module has a special title row (e.g. staff)
    if (moduleKey === 'staff') {
      const ws = {};
      const titleText = 'Yogananda School of AI, Computer and Data Sciences Staff';

      // Row 1: Merged title
      headerRow.forEach((_, ci) => {
        const cellAddr = XLSX.utils.encode_cell({ r: 0, c: ci });
        ws[cellAddr] = { v: ci === 0 ? titleText : '', t: 's', s: { font: { bold: true } } };
      });

      // Row 2: Column headers
      headerRow.forEach((h, ci) => {
        const cellAddr = XLSX.utils.encode_cell({ r: 1, c: ci });
        ws[cellAddr] = { v: h, t: 's' };
      });

      // Data rows starting at row 3 (index 2)
      dataRows.forEach((row, ri) => {
        headerRow.forEach((h, ci) => {
          const cellAddr = XLSX.utils.encode_cell({ r: ri + 2, c: ci });
          ws[cellAddr] = { v: row[h] !== undefined ? row[h] : '', t: 's' };
        });
      });

      ws['!ref'] = XLSX.utils.encode_range({ s: { r: 0, c: 0 }, e: { r: dataRows.length + 1, c: colCount - 1 } });
      ws['!merges'] = [{ s: { r: 0, c: 0 }, e: { r: 0, c: colCount - 1 } }];
      ws['!cols'] = headerRow.map(h => ({ wch: Math.max(h.length + 4, 18) }));

      return ws;
    } else {
      // Standard structure: Row 1 is column headers, Row 2 onwards is data
      const aoa = [headerRow];
      dataRows.forEach(row => {
        const r = [];
        headerRow.forEach(h => {
          r.push(row[h] !== undefined ? row[h] : '');
        });
        aoa.push(r);
      });

      const ws = XLSX.utils.aoa_to_sheet(aoa);
      ws['!cols'] = headerRow.map(h => ({ wch: Math.max(h.length + 4, 18) }));
      return ws;
    }
  }

  static async loadLibraries() {
    await Promise.all([
      loadScript('https://cdn.jsdelivr.net/npm/xlsx@0.18.5/dist/xlsx.full.min.js'),
      loadScript('https://cdn.jsdelivr.net/npm/exceljs@4.3.0/dist/exceljs.min.js')
    ]);
  }

  // Download sample Excel template based on configuration
  static async downloadTemplate(moduleKey) {
    await this.loadLibraries();
    const config = SCHEMAS[moduleKey];
    if (!config) throw new Error('Invalid template module selection.');

    try {
      const templateSetting = await VaultDB.get('settings', `excel_template_${moduleKey}`);
      if (templateSetting && templateSetting.value) {
        // Download the exact uploaded template directly
        const binaryString = atob(templateSetting.value);
        const len = binaryString.length;
        const bytes = new Uint8Array(len);
        for (let i = 0; i < len; i++) {
          bytes[i] = binaryString.charCodeAt(i);
        }
        const blob = new Blob([bytes.buffer], { type: 'application/vnd.openxmlformats-officedocument.spreadsheetml.sheet' });
        const url = window.URL.createObjectURL(blob);
        const anchor = document.createElement('a');
        anchor.href = url;
        anchor.download = `${moduleKey}_sample_template.xlsx`;
        anchor.click();
        window.URL.revokeObjectURL(url);
        return;
      }
    } catch (err) {
      console.error("Failed to download template from settings store, falling back:", err);
    }

    const ws = ExcelEngine.createWorksheet(moduleKey, config.sampleData);
    const wb = XLSX.utils.book_new();
    XLSX.utils.book_append_sheet(wb, ws, config.name);

    XLSX.writeFile(wb, `${moduleKey}_sample_template.xlsx`);
  }

  // Helper to parse Excel numeric serial dates safely in UTC without timezone day-shift
  static parseExcelDate(val) {
    if (val === undefined || val === null || val === '') return '';
    if (val instanceof Date && !isNaN(val.getTime())) {
      const y = val.getUTCFullYear();
      const m = String(val.getUTCMonth() + 1).padStart(2, '0');
      const d = String(val.getUTCDate()).padStart(2, '0');
      return `${y}-${m}-${d}`;
    }
    const strVal = String(val).trim();
    if (!strVal) return '';

    // Numeric Excel serial date (e.g. 40000+): convert in UTC to preserve exact date
    if (/^\d{5}(\.\d+)?$/.test(strVal)) {
      const serial = parseFloat(strVal);
      const date = new Date(Math.round((serial - 25569) * 86400 * 1000));
      const y = date.getUTCFullYear();
      const m = String(date.getUTCMonth() + 1).padStart(2, '0');
      const d = String(date.getUTCDate()).padStart(2, '0');
      return `${y}-${m}-${d}`;
    }

    // Preserve exact non-serial text value from Excel without modifying/assuming
    return strVal;
  }

  // Extract normalized 2D cell grid directly from worksheet range
  static extractWorksheetGrid(worksheet) {
    if (!worksheet || !worksheet['!ref']) return [];
    const range = XLSX.utils.decode_range(worksheet['!ref']);
    const rowCount = range.e.r + 1;
    const colCount = range.e.c + 1;
    const rows = Array.from({ length: rowCount }, () => Array(colCount).fill(''));

    for (let r = range.s.r; r <= range.e.r; r++) {
      for (let c = range.s.c; c <= range.e.c; c++) {
        const addr = XLSX.utils.encode_cell({ r, c });
        const cell = worksheet[addr];
        if (!cell) continue;
        let val = '';
        if (cell.t === 'd' && cell.v instanceof Date) {
          val = ExcelEngine.parseExcelDate(cell.v);
        } else if (cell.t === 'n' && cell.z && XLSX.SSF && typeof XLSX.SSF.is_date === 'function' && XLSX.SSF.is_date(cell.z)) {
          val = ExcelEngine.parseExcelDate(cell.v);
        } else if (cell.v !== undefined && cell.v !== null) {
          val = String(cell.v).trim();
        } else if (cell.w !== undefined && cell.w !== null) {
          val = String(cell.w).trim();
        }
        rows[r][c] = val;
      }
    }
    return rows;
  }

  // Parse and validate Excel records client-side with 100% strict column mapping
  static async validateFile(file, moduleKey) {
    await this.loadLibraries();
    const config = SCHEMAS[moduleKey];
    if (!config) throw new Error('Invalid schema module selection.');

    const normHeader = (s) => String(s || '').toLowerCase().replace(/[^a-z0-9]/g, '');

    const MODULE_ALIASES = {
      phd_students: {
        srno: 'srNo', srnumber: 'srNo', sno: 'srNo', serialno: 'srNo', serialnumber: 'srNo',
        studentname: 'name', scholarname: 'name', nameofstudent: 'name', nameofthestudent: 'name',
        nameofscholar: 'name', nameofthescholar: 'name', candidatename: 'name', name: 'name',
        registrationno: 'regNo', registrationnumber: 'regNo', regno: 'regNo', regdno: 'regNo',
        registrationid: 'regNo', regid: 'regNo', scholarid: 'regNo', enrollmentno: 'regNo', enrollmentnumber: 'regNo',
        designation: 'designation', post: 'designation', fellowship: 'designation',
        specialization: 'specialization', specialisation: 'specialization', researcharea: 'specialization',
        areaofresearch: 'specialization', discipline: 'specialization', branch: 'specialization',
        course: 'courseName', coursename: 'courseName', programme: 'courseName', program: 'courseName', degree: 'courseName',
        type: 'phdType', phdtype: 'phdType', admissiontype: 'phdType', enrollmenttype: 'phdType', mode: 'phdType',
        dateofguideallocation: 'guideAllocationDate', guideallocationdate: 'guideAllocationDate',
        allocationdate: 'guideAllocationDate', guideallotmentdate: 'guideAllocationDate',
        year: 'admissionYear', admissionyear: 'admissionYear', yearofadmission: 'admissionYear', joiningyear: 'admissionYear',
        batch: 'batch', academicbatch: 'batch', session: 'batch',
        admissiondate: 'admissionDate', dateofadmission: 'admissionDate',
        researchsupervisor: 'supervisor', supervisor: 'supervisor', supervisorname: 'supervisor',
        guide: 'supervisor', guidename: 'supervisor', researchguide: 'supervisor', nameofsupervisor: 'supervisor',
        cosupervisor: 'coSupervisor', coguide: 'coSupervisor', jointsupervisor: 'coSupervisor', nameofcosupervisor: 'coSupervisor',
        email: 'email', emailid: 'email', emailaddress: 'email', mail: 'email',
        mobile: 'mobile', mobileno: 'mobile', mobilenumber: 'mobile', contact: 'mobile',
        contactno: 'mobile', contactnumber: 'mobile', phone: 'mobile', phoneno: 'mobile', phonenumber: 'mobile',
        department: 'department', school: 'department',
        researchtopic: 'researchTopic', thesistitle: 'researchTopic', topic: 'researchTopic', proposedtopic: 'researchTopic',
        status: 'status', academicstatus: 'status'
      },
      ug_students: {
        registrationno: 'regNo', registrationnumber: 'regNo', regno: 'regNo', regdno: 'regNo', registrationid: 'regNo',
        rollnumber: 'rollNo', rollno: 'rollNo',
        studentname: 'name', nameofthestudent: 'name', nameofstudent: 'name', name: 'name',
        programme: 'programme', program: 'programme', course: 'programme', coursename: 'programme',
        semester: 'semester', sem: 'semester',
        batch: 'batch', year: 'batch',
        mobilenumber: 'mobile', mobile: 'mobile', mobileno: 'mobile', contact: 'mobile', contactno: 'mobile', contactnumber: 'mobile', phone: 'mobile', phonenumber: 'mobile',
        email: 'email', emailid: 'email', emailaddress: 'email', mail: 'email',
        admissiondate: 'admissionDate', dateofadmission: 'admissionDate'
      },
      pg_students: {
        registrationno: 'regNo', registrationnumber: 'regNo', regno: 'regNo', regdno: 'regNo', registrationid: 'regNo',
        studentname: 'name', nameofthestudent: 'name', nameofstudent: 'name', name: 'name',
        programme: 'programme', program: 'programme', course: 'programme', coursename: 'programme',
        semester: 'semester', sem: 'semester',
        batch: 'batch', year: 'batch',
        mobilenumber: 'mobile', mobile: 'mobile', mobileno: 'mobile', contact: 'mobile', contactno: 'mobile', contactnumber: 'mobile', phone: 'mobile', phonenumber: 'mobile',
        email: 'email', emailid: 'email', emailaddress: 'email', mail: 'email',
        admissiondate: 'admissionDate', dateofadmission: 'admissionDate'
      },
      faculty: {
        tno: 'tNo', srno: 'srNo', sno: 'srNo',
        nameofthefaculty: 'name', facultyname: 'name', name: 'name',
        designation: 'designation',
        qualification: 'qualification',
        sucode: 'facultyId', facultyid: 'facultyId', employeeid: 'facultyId', facultycode: 'facultyId',
        contactno: 'mobile', contact: 'mobile', mobile: 'mobile', mobileno: 'mobile', phone: 'mobile',
        dateofjoining: 'joiningDate', joiningdate: 'joiningDate',
        facultytype: 'faculty_type',
        email: 'email', emailid: 'email', specialization: 'specialization'
      },
      staff: {
        srno: 'srNo', sno: 'srNo',
        name: 'name', staffname: 'name', nameofthestaff: 'name',
        designation: 'designation',
        sucode: 'staffId', staffid: 'staffId', employeeid: 'staffId', staffcode: 'staffId',
        contact: 'mobile', contactno: 'mobile', mobile: 'mobile', mobileno: 'mobile', phone: 'mobile',
        dateofjoining: 'joiningDate', joiningdate: 'joiningDate'
      }
    };

    const aliases = MODULE_ALIASES[moduleKey] || {};
    const INVALID_REGNO_WORDS = /^(committee|course|coursework|specialization|specialisation|supervisor|research\s*supervisor|co-?supervisor|designation|sr\.?\s*no\.?|student\s*name|scholar\s*name|registration\s*no\.?|registration\s*number|reg\.?\s*no\.?|type|year|batch|email|contact|mobile|null|undefined|n\/a|na|-+)$/i;

    return new Promise((resolve, reject) => {
      const reader = new FileReader();
      reader.onload = async (e) => {
        try {
          const data = e.target.result;
          const workbook = XLSX.read(data, { type: 'binary', cellDates: false });
          const sheetName = workbook.SheetNames[0];
          const worksheet = workbook.Sheets[sheetName];

          const rows = ExcelEngine.extractWorksheetGrid(worksheet);
          if (rows.length === 0) {
            reject(new Error('The uploaded spreadsheet contains no data.'));
            return;
          }

          // Locate exact header row: require primaryKey + at least 1 other matching column
          let headerRowIndex = -1;
          let bestMatchScore = 0;
          const pKey = config.primaryKey;

          for (let r = 0; r < Math.min(rows.length, 25); r++) {
            const rowContent = (rows[r] || []).map(normHeader).filter(Boolean);
            if (rowContent.length < 2) continue;

            const matchedKeys = new Set();
            rowContent.forEach(cell => {
              if (aliases[cell]) {
                matchedKeys.add(aliases[cell]);
              } else {
                const cfgHeader = Object.keys(config.mapping).find(k => normHeader(k) === cell);
                if (cfgHeader) matchedKeys.add(config.mapping[cfgHeader]);
              }
            });

            if (matchedKeys.has(pKey) && matchedKeys.size >= 2) {
              headerRowIndex = r;
              bestMatchScore = matchedKeys.size;
              break;
            }
            if (matchedKeys.size > bestMatchScore && matchedKeys.size >= 2) {
              bestMatchScore = matchedKeys.size;
              headerRowIndex = r;
            }
          }

          if (headerRowIndex === -1) {
            headerRowIndex = 0;
          }

          // Expand genuine Excel merged cells in data rows ONLY
          const merges = worksheet['!merges'] || [];
          merges.forEach(m => {
            if (m.s.r > headerRowIndex && m.s.r < rows.length) {
              const originVal = rows[m.s.r] && rows[m.s.r][m.s.c] !== undefined ? rows[m.s.r][m.s.c] : '';
              if (originVal !== '') {
                for (let mr = m.s.r; mr <= Math.min(m.e.r, rows.length - 1); mr++) {
                  for (let mc = m.s.c; mc <= Math.min(m.e.c, (rows[mr] ? rows[mr].length - 1 : -1)); mc++) {
                    if (rows[mr][mc] === '') {
                      rows[mr][mc] = originVal;
                    }
                  }
                }
              }
            }
          });
           
           // Read and strictly map each header column index
           const sheetHeaders = (rows[headerRowIndex] || []).map(h => String(h || '').trim());
           const headerMappings = {};
           const columnMatches = [];

           sheetHeaders.forEach((rawHeader, colIdx) => {
             if (!rawHeader) return;
             const cleanSh = normHeader(rawHeader);
             if (!cleanSh) return;

             let mappedKey = aliases[cleanSh];
             if (!mappedKey) {
               const matchedCfgKey = Object.keys(config.mapping).find(k => normHeader(k) === cleanSh);
               if (matchedCfgKey) mappedKey = config.mapping[matchedCfgKey];
             }

             if (mappedKey && headerMappings[mappedKey] === undefined) {
               headerMappings[mappedKey] = colIdx;
               columnMatches.push({
                 colIndex: colIdx,
                 excelHeader: rawHeader,
                 mappedKey
               });
             }
           });

           let primaryColName = pKey;
           if (pKey === 'facultyId') primaryColName = 'SU Code / Faculty ID';
           if (pKey === 'staffId') primaryColName = 'SU Code / Staff ID';
           if (pKey === 'regNo') primaryColName = 'Registration No.';

           if (headerMappings[pKey] === undefined) {
             reject(new Error(`Spreadsheet is missing the required primary column: "${primaryColName}".`));
             return;
           }

           const parsedItems = [];
           const logs = [];
           let imported = 0;
           let updated = 0;
           let failed = 0;
           let facultySequence = 0;

           // Loop each data row starting strictly after the header row
           for (let i = headerRowIndex + 1; i < rows.length; i++) {
             const row = rows[i];
             if (!row || row.length === 0) continue;

             const nonEmptyCells = row.map(c => String(c || '').trim()).filter(Boolean);
             if (nonEmptyCells.length === 0) continue;

             const rowNo = i + 1;
             const item = {};
             const errors = [];

             const primaryIndex = headerMappings[pKey];
             const primaryValue = primaryIndex !== undefined && row[primaryIndex] !== undefined ? String(row[primaryIndex]).trim() : '';

             // Skip single-cell section separator rows or empty primary key rows
             if (!primaryValue || !primaryValue.replace(/[\.\-\_\s]/g, '')) {
               if (nonEmptyCells.length <= 1) continue;
               const nameVal = headerMappings['name'] !== undefined ? String(row[headerMappings['name']] || '').trim() : '';
               if (aliases[normHeader(nameVal)] === 'name') continue;
             }

             // Skip repeated header rows inside multi-page Excel sheets
             if (aliases[normHeader(primaryValue)] === pKey) {
               continue;
             }

             // Guard against non-ID section/header words in Registration No.
             if (pKey === 'regNo' && primaryValue && INVALID_REGNO_WORDS.test(primaryValue.trim())) {
               failed++;
               logs.push({
                 rowNo,
                 primaryId: primaryValue,
                 status: 'Failed',
                 message: `Invalid Registration No. "${primaryValue}" (looks like a label/word, not an ID). Row skipped.`
               });
               continue;
             }
 
             // Read ONLY exact non-empty values from each mapped column
             Object.entries(headerMappings).forEach(([objectKey, colIdx]) => {
               if (colIdx === undefined || row[colIdx] === undefined) return;
               let val = String(row[colIdx]).trim();
               if (!val) return;

               if (objectKey.toLowerCase().includes('date') || objectKey === 'joiningDate' || objectKey === 'guideAllocationDate') {
                 val = ExcelEngine.parseExcelDate(val);
               } else if (objectKey === 'semester') {
                 const num = parseInt(val, 10);
                 if (!isNaN(num) && String(num) === val) val = num;
               }
               item[objectKey] = val;
             });

             if (config.storeName === 'students') {
               item.type = config.typeFilter;
               if (!item.status) item.status = 'active';
             }

             if (moduleKey === 'phd_students') {
               if (item.enrollNo !== undefined) delete item.enrollNo;
             }

             if (moduleKey === 'faculty') {
               facultySequence++;
               item.seniorityOrder = facultySequence;
               if (item.faculty_type) {
                 const type = String(item.faculty_type).trim().toLowerCase();
                 item.faculty_type = (type.includes('math') || type.includes('mathematics')) ? 'Mathematics' : 'CSE';
               } else {
                 const spec = String(item.specialization || '').toLowerCase();
                 item.faculty_type = (spec.includes('math') || spec.includes('mathematics')) ? 'Mathematics' : 'CSE';
               }
             }

             if (config.storeName === 'staff') {
               if (!item.documents) item.documents = [];
               if (!item.srNo) item.srNo = '';
             }

             // Validate strictly required fields (primaryKey + name)
             config.required.forEach(field => {
               if (item[field] === undefined || String(item[field]).trim() === '') {
                 const headerMatch = columnMatches.find(m => m.mappedKey === field);
                 const headerName = headerMatch ? headerMatch.excelHeader : (config.headers.find(h => config.mapping[h.toLowerCase()] === field) || field);
                 errors.push(`Missing required field: "${headerName}"`);
               }
             });

            if (errors.length > 0) {
              failed++;
              logs.push({
                rowNo,
                primaryId: primaryValue || 'UNKNOWN',
                status: 'Failed',
                message: errors.join('; ')
              });
              continue;
            }

            // Check duplicate status against database
            const existing = await VaultDB.get(config.storeName, primaryValue);
            const isDuplicate = !!existing;

            parsedItems.push({
              record: item,
              isDuplicate,
              existingRecord: existing
            });

            if (isDuplicate) {
              updated++;
              logs.push({
                rowNo,
                primaryId: primaryValue,
                status: 'Duplicate',
                message: `Duplicate detected. Will update/overwrite this profile.`
              });
            } else {
              imported++;
              logs.push({
                rowNo,
                primaryId: primaryValue,
                status: 'Valid',
                message: `Ready to import as a new entry.`
              });
            }
          }

          resolve({
            total: rows.length - 1 - headerRowIndex,
            headerRowIndex: headerRowIndex + 1,
            columnMatches,
            parsedItems,
            logs,
            summary: {
              total: parsedItems.length + failed,
              imported,
              updated,
              skipped: 0,
              failed
            }
          });

        } catch (err) {
          reject(err);
        }
      };
      reader.onerror = (err) => reject(err);
      reader.readAsBinaryString(file);
    });
  }

  // Export filtered database records as Excel using the uploaded template as the base
  static async exportData(data, moduleKey, fileName = 'Export') {
    await this.loadLibraries();
    const config = SCHEMAS[moduleKey];
    if (!config) throw new Error('Invalid export schema configuration.');

    const exportRowsData = moduleKey === 'faculty' ? sortFacultyBySeniority(data) : data;

    try {
      // 1. Fetch template from IndexedDB settings store
      const templateSetting = await VaultDB.get('settings', `excel_template_${moduleKey}`);
      
      const workbook = new ExcelJS.Workbook();
      let worksheet;

      if (templateSetting && templateSetting.value) {
        // Load the base64 template
        const binaryString = atob(templateSetting.value);
        const len = binaryString.length;
        const bytes = new Uint8Array(len);
        for (let i = 0; i < len; i++) {
          bytes[i] = binaryString.charCodeAt(i);
        }
        await workbook.xlsx.load(bytes.buffer);
        worksheet = workbook.worksheets[0];

        // 2. Scan template to find all header rows
        const headerRows = []; // array of { rowIndex, pkColIndex, headersMap }
        worksheet.eachRow({ includeEmpty: true }, (row, rIndex) => {
          let pkColIndex = -1;
          row.eachCell({ includeEmpty: true }, (cell, cIndex) => {
            const val = String(cell.value || '').toLowerCase().trim();
            // Check if this cell matches the primary key header name or synonyms
            if (val === config.primaryKey.toLowerCase() || 
                val === 'su code' || 
                val === 'registration no.' || 
                val === 'registration number') {
              pkColIndex = cIndex;
            }
          });

          if (pkColIndex !== -1) {
            const headersMap = {};
            row.eachCell({ includeEmpty: true }, (cell, cIndex) => {
              const val = String(cell.value || '').toLowerCase().trim();
              const headerName = config.headers.find(h => h.toLowerCase() === val);
              if (headerName) {
                const fieldName = config.mapping[headerName.toLowerCase()];
                headersMap[cIndex] = fieldName;
              }
            });
            headerRows.push({ rowIndex: rIndex, pkColIndex, headersMap });
          }
        });

        // If no header rows found (e.g. malformed sheet), throw error
        if (headerRows.length === 0) {
          throw new Error("No header columns matching the schema found in the template.");
        }

        // Helper to get section name
        const getSectionName = (secHeaderRowIndex) => {
          const prevRowIndex = secHeaderRowIndex - 1;
          if (prevRowIndex >= 1) {
            const prevRow = worksheet.getRow(prevRowIndex);
            let name = '';
            prevRow.eachCell({ includeEmpty: false }, (cell) => {
              name += ' ' + String(cell.value || '');
            });
            return name.toLowerCase();
          }
          return '';
        };

        // 3. Identify sections and extract their data rows
        const sections = [];
        headerRows.forEach((hRow, idx) => {
          const startRow = hRow.rowIndex + 1;
          // The endRow is either the row before the next header row's section title, or the sheet count
          let endRow = idx + 1 < headerRows.length ? headerRows[idx + 1].rowIndex - 1 : worksheet.rowCount;
          
          // If there's another section, check if there is a section header row just above it, and back off from it
          if (idx + 1 < headerRows.length) {
            endRow = headerRows[idx + 1].rowIndex - 2; // leave the section header row untouched
          }
          
          const dataRows = [];
          for (let r = startRow; r <= endRow; r++) {
            const row = worksheet.getRow(r);
            const pkVal = String(row.getCell(hRow.pkColIndex).value || '').trim();
            
            let nonEmptyCellCount = 0;
            row.eachCell({ includeEmpty: false }, () => { nonEmptyCellCount++; });

            // Avoid treating empty spacer rows as data rows
            if (pkVal !== '' && nonEmptyCellCount > 0) {
              dataRows.push({ rowIndex: r, pkValue: pkVal });
            }
          }

          sections.push({
            header: hRow,
            startRow,
            endRow,
            dataRows,
            sectionName: getSectionName(hRow.rowIndex)
          });
        });

        // 4. Distribute database records to sections
        const sectionRecords = Array.from({ length: sections.length }, () => []);
        
        const getTargetSectionIndex = (record) => {
          if (sections.length <= 1) return 0;
          
          if (moduleKey === 'faculty') {
            const type = String(record.faculty_type || '').toLowerCase();
            if (type.includes('math')) {
              const idx = sections.findIndex(s => s.sectionName.includes('math') || s.sectionName.includes('mathematics'));
              return idx !== -1 ? idx : 1;
            } else {
              const idx = sections.findIndex(s => s.sectionName.includes('cse'));
              return idx !== -1 ? idx : 0;
            }
          }
          
          if (moduleKey === 'staff') {
            const des = String(record.designation || '').toLowerCase();
            const name = String(record.name || '').toLowerCase();
            if (des.includes('professor') || des.includes('it') || des.includes('system') || name.includes('hemant') || name.includes('mahesh')) {
              const idx = sections.findIndex(s => s.sectionName.includes('it'));
              return idx !== -1 ? idx : 1;
            }
            return 0;
          }
          
          return 0;
        };

        exportRowsData.forEach(item => {
          const secIdx = getTargetSectionIndex(item);
          sectionRecords[secIdx].push(item);
        });

        // 5. Populate each section in-place
        let rowOffset = 0; // Tracks shifted rows due to insertions/deletions

        sections.forEach((section, secIdx) => {
          // Adjust indices according to cumulative rowOffset
          const adjustedStartRow = section.startRow + rowOffset;
          const records = sectionRecords[secIdx];

          // Read formatting from the first data row of this section (if exists)
          const sampleRow = worksheet.getRow(adjustedStartRow);
          const cellStyles = [];
          let sampleHeight = 20;
          if (sampleRow) {
            sampleRow.eachCell({ includeEmpty: true }, (cell, colIdx) => {
              cellStyles[colIdx] = {
                font: cell.font,
                fill: cell.fill,
                border: cell.border,
                alignment: cell.alignment,
                numFmt: cell.numFmt
              };
            });
            sampleHeight = sampleRow.height || 20;
          }

          const templateDataRowsCount = section.dataRows.length;
          
          // Write records
          records.forEach((item, recordIndex) => {
            const targetRowIndex = adjustedStartRow + recordIndex;
            
            if (recordIndex >= templateDataRowsCount) {
              // Need to insert a new row to accommodate extra data
              worksheet.insertRow(targetRowIndex, []);
              rowOffset++; // Increment offset since we added a row
              
              const newRow = worksheet.getRow(targetRowIndex);
              newRow.height = sampleHeight;
              
              // Set styles for the new row
              config.headers.forEach((_, colIndex) => {
                const colNumber = colIndex + 1;
                const cell = newRow.getCell(colNumber);
                if (cellStyles[colNumber]) {
                  cell.font = cellStyles[colNumber].font;
                  cell.fill = cellStyles[colNumber].fill;
                  cell.border = cellStyles[colNumber].border;
                  cell.alignment = cellStyles[colNumber].alignment;
                  cell.numFmt = cellStyles[colNumber].numFmt;
                }
              });
            }

            const targetRow = worksheet.getRow(targetRowIndex);
            config.headers.forEach((h, colIndex) => {
              const colNumber = colIndex + 1;
              const cell = targetRow.getCell(colNumber);
              const objectKey = section.header.headersMap[colNumber];
              
              if (objectKey) {
                let val = '';
                if (objectKey === 'srNo') {
                  val = String(recordIndex + 1);
                } else if (objectKey === 'tNo') {
                  val = (item.tNo !== undefined && item.tNo !== '')
                    ? item.tNo
                    : (item.seniorityOrder ? String(item.seniorityOrder) : String(recordIndex + 1));
                } else if (objectKey === 'courseName') {
                  val = item.courseName || item.programme || item.course || '';
                } else if (objectKey === 'admissionYear') {
                  val = item.admissionYear || item.batch || '';
                } else {
                  val = item[objectKey] !== undefined ? item[objectKey] : '';
                }
                cell.value = val;
              }
            });
          });

          // If the database has fewer records than the template section, clear or delete excess template rows
          if (records.length < templateDataRowsCount) {
            const excessCount = templateDataRowsCount - records.length;
            worksheet.spliceRows(adjustedStartRow + records.length, excessCount);
            rowOffset -= excessCount; // Decrement offset since we removed rows
          }
        });

      } else {
        // Fallback: Generate a standard sheet structure using ExcelJS from scratch if no template has been uploaded yet
        worksheet = workbook.addWorksheet(config.name);
        
        let dataStartRow = 2;
        if (moduleKey === 'staff') {
          // Staff title row
          const titleRow = worksheet.getRow(1);
          titleRow.getCell(1).value = 'Yogananda School of AI, Computer and Data Sciences Staff';
          titleRow.getCell(1).font = { bold: true };
          worksheet.mergeCells(1, 1, 1, config.headers.length);

          const headerRow = worksheet.getRow(2);
          config.headers.forEach((h, ci) => {
            headerRow.getCell(ci + 1).value = h;
            headerRow.getCell(ci + 1).font = { bold: true };
          });
          dataStartRow = 3;
        } else {
          const headerRow = worksheet.getRow(1);
          config.headers.forEach((h, ci) => {
            headerRow.getCell(ci + 1).value = h;
            headerRow.getCell(ci + 1).font = { bold: true };
          });
          dataStartRow = 2;
        }

        // Just write data row-by-row
        exportRowsData.forEach((item, rowIndex) => {
          const targetRowIndex = dataStartRow + rowIndex;
          const targetRow = worksheet.getRow(targetRowIndex);
          config.headers.forEach((h, colIndex) => {
            const colNumber = colIndex + 1;
            const cell = targetRow.getCell(colNumber);
            const objectKey = config.mapping[h.toLowerCase()];
            if (objectKey) {
              let val = '';
              if (h.toLowerCase() === 'sr. no.') {
                val = String(rowIndex + 1);
              } else if (objectKey === 'tNo') {
                val = (item.tNo !== undefined && item.tNo !== '')
                  ? item.tNo
                  : (item.seniorityOrder ? String(item.seniorityOrder) : String(rowIndex + 1));
              } else if (objectKey === 'courseName') {
                val = item.courseName || item.programme || item.course || '';
              } else if (objectKey === 'admissionYear') {
                val = item.admissionYear || item.batch || '';
              } else {
                val = item[objectKey] !== undefined ? item[objectKey] : '';
              }
              cell.value = val;
            }
          });
        });

        // Ensure proper columns width configuration for fallback path only
        worksheet.columns.forEach(column => {
          let maxLen = 0;
          column.eachCell({ includeEmpty: true }, cell => {
            const val = cell.value ? cell.value.toString() : '';
            if (val.length > maxLen) maxLen = val.length;
          });
          column.width = Math.max(maxLen + 4, 18);
        });
      }

      // 6. Generate the Excel file and trigger download
      const buffer = await workbook.xlsx.writeBuffer();
      const blob = new Blob([buffer], { type: 'application/vnd.openxmlformats-officedocument.spreadsheetml.sheet' });
      const url = window.URL.createObjectURL(blob);
      
      const anchor = document.createElement('a');
      anchor.href = url;
      anchor.download = `${fileName}_${new Date().toISOString().split('T')[0]}.xlsx`;
      anchor.click();
      
      window.URL.revokeObjectURL(url);
    } catch (err) {
      console.error(err);
      throw new Error(`Failed to export data using template: ${err.message}`);
    }
  }
}
