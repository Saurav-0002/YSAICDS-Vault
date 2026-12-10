// YSAICDS Vault - Smart Document Identifier & Auto-Classifier Engine (Multilingual & Multi-Format)
import { VaultDB } from './db.js?v=46';

export const DOCUMENT_SLOT_DEFINITIONS = [
  {
    key: 'racCommitteeOrder',
    label: 'Research Supervisor & Committee Allocation Letter',
    tab: 'rac',
    category: '1. Supervisor & Committee Allocation',
    keywords: [
      'committee order', 'rgc order', 'constitution of research guiding committee',
      'constitution of rgc', 'rgc constitution', 'research guiding committee order',
      'constitution of research advisory committee', 'rac order', 'constitution of rac',
      'formation of rgc', 'committee notification', 'rgc notification', 'guiding committee',
      'committee members', 'research guiding committee (rgc)', 'doctoral committee',
      'research guiding committee is hereby constituted', 'rgc is hereby constituted',
      'allocation of supervisor', 'supervisor allocation', 'guide allocation', 'allocation letter',
      'research supervisor (convener)', 'guide letter', 'guide allocation letter', 'allotment of guide',
      'allotment of supervisor', 'appointment of supervisor',
      '\u0936\u094B\u0927 \u092E\u093E\u0930\u094D\u0917\u0926\u0930\u094D\u0936\u0915 \u0938\u092E\u093F\u0924\u093F',
      '\u0936\u094B\u0927 \u0938\u092E\u093F\u0924\u093F', '\u0917\u0920\u0928 \u0906\u0926\u0947\u0936',
      '\u092A\u0930\u094D\u092F\u0935\u0947\u0915\u094D\u0937\u0915 \u0906\u0935\u0902\u091F\u0928 \u092A\u0924\u094D\u0930',
      '\u0936\u094B\u0927 \u0928\u093F\u0930\u094D\u0926\u0947\u0936\u0915 \u0906\u0935\u0902\u091F\u0928'
    ],
    fields: ['supervisor', 'coSupervisor', 'racSupervisor', 'racMember1', 'racMember2', 'racMember3', 'racMember4', 'racMember5', 'racExternal', 'racChairman', 'guideAllocationDate', 'orderNumber', 'courseName', 'researchTopic']
  },
  {
    key: 'revisedCommitteeOrder',
    label: 'Revised Supervisor & Committee Allocation Letter',
    tab: 'rac',
    category: '1. Supervisor & Committee Allocation',
    keywords: [
      'revised research guiding committee', 'revised rgc', 'reconstitution of research guiding committee',
      'revised committee order', 'revised supervisor', 'reconstitution of rgc', 'change of supervisor',
      'revised committee notification', 'change in committee members', 'replacement of member'
    ],
    fields: ['supervisor', 'coSupervisor', 'racSupervisor', 'racMember1', 'racMember2', 'racMember3', 'racMember4', 'racMember5', 'guideAllocationDate', 'orderNumber', 'courseName', 'rgcRevisionNote']
  },
  {
    key: 'synopsisNotice',
    label: 'Synopsis Viva Notice',
    tab: 'dates',
    category: '2. Synopsis Stage Documents',
    keywords: [
      'synopsis presentation notice', 'synopsis defense notice', 'notice for synopsis',
      'synopsis viva notice', 'synopsis notice', 'presentation of synopsis', 'synopsis colloquium notice',
      'synopsis presentation', 'synopsis viva', 'synopsis defense', 'notice: synopsis', 'presentation & viva',
      'synopsis', '\u0938\u093F\u0928\u0949\u092A\u094D\u0938\u093F\u0938 \u0938\u0942\u091a\u0928\u093E'
    ],
    fields: ['synopsisPresentationDate', 'synopsisVivaDate', 'synopsisVivaTime', 'synopsisVivaMode', 'researchTopic']
  },
  {
    key: 'synopsisSubmission',
    label: 'Synopsis Forwarding Letter',
    tab: 'dates',
    category: '2. Synopsis Stage Documents',
    keywords: [
      'submission of synopsis', 'synopsis submission letter', 'synopsis forwarding letter',
      'synopsis submitted', 'synopsis forwarding', 'forwarding of synopsis', 'synopsis proposal submission',
      '\u0938\u093F\u0928\u0949\u092A\u094D\u0938\u093F\u0938 \u091C\u092E\u093E \u092A\u0924\u094D\u0930'
    ],
    fields: ['synopsisSubmissionDate', 'synopsisForwardingDate', 'researchTopic']
  },
  {
    key: 'synopsisApproval',
    label: 'Synopsis Approval Letter',
    tab: 'dates',
    category: '2. Synopsis Stage Documents',
    keywords: [
      'synopsis approval', 'approval of synopsis', 'dean academics synopsis approval',
      'synopsis accepted', 'synopsis approved', 'synopsis defense approved', 'approval from dean academics',
      '\u0938\u093F\u0928\u0949\u092A\u094D\u0938\u093F\u0938 \u0938\u094D\u0935\u0940\u0915\u0943\u0924\u093F \u092A\u0924\u094D\u0930'
    ],
    fields: ['synopsisApprovalDate', 'synopsisApprovalRef', 'researchTopic']
  },
  {
    key: 'progressReportNotice',
    label: 'Progress Report Notice (Every Semester)',
    tab: 'progress',
    category: 'Progress Reports',
    keywords: [
      'progress report notice', 'semester progress notice', 'notice for progress reports',
      'submission of progress report notice', 'progress report submission notice',
      'progress report status notice', 'progress report', 'semester progress report', 'biannual progress report',
      'research progress report', 'half-yearly progress report', '\u092A\u094D\u0930\u0917\u0924\u093F \u0930\u093F\u092A\u094B\u0930\u094D\u091F \u0938\u0942\u091a\u0928\u093E',
      '\u092A\u094D\u0930\u0917\u0924\u093F \u0930\u093F\u092A\u094B\u0930\u094D\u091F'
    ],
    fields: ['semester', 'progressDate', 'orderNumber']
  },
  {
    key: 'preThesisNotice',
    label: 'Pre-Thesis Viva Notice',
    tab: 'dates',
    category: '3. Pre-Thesis Stage Documents',
    keywords: [
      'pre-thesis presentation notice', 'pre-thesis viva notice', 'pre-thesis notice', 'pre thesis notice',
      'pre-thesis defense notice', 'pre-thesis seminar', 'pre-thesis presentation', 'pre-thesis viva',
      'pre-thesis defense', 'pre thesis viva', 'notice: pre-thesis', 'pre-thesis', 'pre thesis', 'prethesis',
      '\u092A\u0942\u0930\u094D\u0935-\u0925\u0940\u0938\u093F\u0938 \u0938\u0942\u091a\u0928\u093E'
    ],
    fields: ['preThesisDate', 'preThesisVivaDate', 'preThesisVivaTime', 'preThesisVivaMode', 'researchTopic']
  },
  {
    key: 'preThesisSubmission',
    label: 'Pre-Thesis Submission Forwarding Letter',
    tab: 'dates',
    category: '3. Pre-Thesis Stage Documents',
    keywords: [
      'pre-thesis submission forwarding letter', 'pre-thesis forwarding letter', 'pre-thesis submission',
      'submission of pre-thesis', 'pre-thesis report submission', 'forwarding of pre-thesis',
      'pre thesis submitted', '\u092A\u0942\u0930\u094D\u0935-\u0925\u0940\u0938\u093F\u0938 \u091C\u092E\u093E'
    ],
    fields: ['preThesisSubmissionDate', 'preThesisForwardingDate', 'researchTopic']
  },
  {
    key: 'preThesisApproval',
    label: 'Pre-Thesis Approval Letter',
    tab: 'dates',
    category: '3. Pre-Thesis Stage Documents',
    keywords: [
      'pre-thesis approval', 'pre-thesis clearance', 'pre-thesis committee report',
      'pre-thesis approval letter', 'dean academics pre-thesis approval', 'colloquium report', 'pre thesis approved',
      '\u092A\u0942\u0930\u094D\u0935-\u0925\u0940\u0938\u093F\u0938 \u0905\u0928\u0941\u092E\u094B\u0926\u0928'
    ],
    fields: ['preThesisApprovalDate', 'preThesisApprovalRef', 'researchTopic']
  },
  {
    key: 'finalThesisNotice',
    label: 'Final Viva Notice',
    tab: 'dates',
    category: '4. Final Thesis & Graduation Documents',
    keywords: [
      'final viva notice', 'thesis defense notice', 'viva voce notice', 'viva-voce notice', 'oral defense notice',
      'final defense notice', 'thesis examination notice', 'final viva', 'viva-voce examination', 'viva voce examination',
      'final ph.d. viva', 'ph.d. viva-voce', 'oral defense examination', 'final oral defense',
      '\u092E\u094C\u0916\u093F\u0915 \u092A\u0930\u0940\u0915\u094D\u0937\u093E \u0938\u0942\u091a\u0928\u093E'
    ],
    fields: ['finalVivaDate', 'finalVivaTime', 'finalVivaMode', 'vivaDate', 'researchTopic']
  },
  {
    key: 'finalThesisSubmission',
    label: 'Thesis Submission Forwarding Letter',
    tab: 'dates',
    category: '4. Final Thesis & Graduation Documents',
    keywords: [
      'thesis submission forwarding letter', 'submission of thesis', 'final thesis submission',
      'submission of ph.d. thesis', 'thesis forwarding letter', 'thesis submitted',
      'submission of doctoral dissertation', '\u0925\u0940\u0938\u093F\u0938 \u091C\u092E\u093E',
      'plagiarism report', 'similarity index', 'turnitin originality report', 'drillbit',
      'urkund', 'plagiarism verification', 'similarity report', 'plagiarism certificate',
      'fee slip', 'fee receipt', 'tuition fee receipt', 'payment receipt', 'thesis fee receipt'
    ],
    fields: ['thesisSubmissionDate', 'thesisForwardingDate', 'researchTopic', 'plagiarismPercent', 'plagiarismDate', 'feeReceiptNo', 'feeAmountPaid', 'feeReceiptDate']
  },
  {
    key: 'finalThesisApproval',
    label: 'Thesis Approval Letter',
    tab: 'dates',
    category: '4. Final Thesis & Graduation Documents',
    keywords: [
      'thesis approval letter', 'degree award notification', 'viva-voce report', 'approval by dean academics',
      'final thesis approved', 'award of ph.d.', 'provisional degree certificate', 'degree notification',
      '\u092A\u0940\u090F\u091A\u0921\u0940 \u0921\u093F\u0917\u094D\u0930\u0940 \u0905\u0927\u093F\u0938\u0942\u091a\u0928\u093E'
    ],
    fields: ['degreeAwardDate', 'thesisApprovalDate', 'thesisApprovalRef', 'vivaDate', 'researchTopic']
  },
  {
    key: 'noDues',
    label: 'No Dues Slip',
    tab: 'dates',
    category: '4. Final Thesis & Graduation Documents',
    keywords: [
      'no dues certificate', 'clearance certificate', 'no dues form', 'no dues slip', 'library no dues',
      'accounts clearance', '\u0905\u0926\u0947\u092F \u092A\u094D\u0930\u092E\u093E\u0923 \u092A\u0924\u094D\u0930'
    ],
    fields: ['noDuesCleared']
  },
  {
    key: 'customDocument',
    label: 'Other',
    tab: 'vault',
    category: 'Other Documents',
    keywords: ['other', 'miscellaneous', 'additional document', 'document'],
    fields: []
  }
];

/**
 * Universal destination and UI display mapping catalog for all extracted PhD metadata
 */
export const FIELD_DESTINATION_MAP = {
  courseName: {
    label: 'Course Name',
    targetField: 'courseName',
    section: 'Student Information',
    tab: 'profile',
    tabLabel: 'Info & Supervisor',
    displayLocation: 'Profile Header & Student Information Card'
  },
  designation: {
    label: 'Designation',
    targetField: 'designation',
    section: 'Student Information',
    tab: 'profile',
    tabLabel: 'Info & Supervisor',
    displayLocation: 'Profile Header & Student Information Card'
  },
  admissionDate: {
    label: 'Admission Date',
    targetField: 'admissionDate',
    section: 'Student Information',
    tab: 'profile',
    tabLabel: 'Info & Supervisor',
    displayLocation: 'Student Information Card'
  },
  admissionYear: {
    label: 'Admission Year',
    targetField: 'admissionYear',
    section: 'Student Information',
    tab: 'profile',
    tabLabel: 'Info & Supervisor',
    displayLocation: 'Student Information Card'
  },
  supervisor: {
    label: 'Supervisor Name',
    targetField: 'supervisor',
    section: 'Supervisor Allocation',
    tab: 'profile',
    tabLabel: 'Info & Supervisor',
    displayLocation: 'Student Information Card & Supervisor Allocation Letter'
  },
  coSupervisor: {
    label: 'Co-Supervisor Name',
    targetField: 'coSupervisor',
    section: 'Supervisor Allocation',
    tab: 'profile',
    tabLabel: 'Info & Supervisor',
    displayLocation: 'Student Information Card & RGC Committee Table'
  },
  department: {
    label: 'Department / School',
    targetField: 'department',
    section: 'Student Information',
    tab: 'profile',
    tabLabel: 'Info & Supervisor',
    displayLocation: 'Student Information Card'
  },
  researchTopic: {
    label: 'Research Topic / Title',
    targetField: 'researchTopic',
    section: 'Research Topic',
    tab: 'profile',
    tabLabel: 'Info & Supervisor',
    displayLocation: 'Student Information Card & Timeline & Exams'
  },
  racSupervisor: {
    label: 'Supervisor (Convener)',
    targetField: 'racSupervisor',
    section: 'Research Guiding Committee',
    tab: 'rac',
    tabLabel: 'RGC Committee',
    displayLocation: 'Active Committee Table (Convener)'
  },
  racChairman: {
    label: 'Committee Chairperson',
    targetField: 'racChairman',
    section: 'Research Guiding Committee',
    tab: 'rac',
    tabLabel: 'RGC Committee',
    displayLocation: 'Active Committee Table (Chairperson)'
  },
  racMember1: {
    label: 'RGC Member 1',
    targetField: 'racMember1',
    section: 'Research Guiding Committee',
    tab: 'rac',
    tabLabel: 'RGC Committee',
    displayLocation: 'Active Committee Table (Row 1)'
  },
  racMember2: {
    label: 'RGC Member 2',
    targetField: 'racMember2',
    section: 'Research Guiding Committee',
    tab: 'rac',
    tabLabel: 'RGC Committee',
    displayLocation: 'Active Committee Table (Row 2)'
  },
  racMember3: {
    label: 'RGC Member 3',
    targetField: 'racMember3',
    section: 'Research Guiding Committee',
    tab: 'rac',
    tabLabel: 'RGC Committee',
    displayLocation: 'Active Committee Table (Row 3)'
  },
  racMember4: {
    label: 'RGC Member 4',
    targetField: 'racMember4',
    section: 'Research Guiding Committee',
    tab: 'rac',
    tabLabel: 'RGC Committee',
    displayLocation: 'Active Committee Table (Row 4)'
  },
  racMember5: {
    label: 'RGC Member 5',
    targetField: 'racMember5',
    section: 'Research Guiding Committee',
    tab: 'rac',
    tabLabel: 'RGC Committee',
    displayLocation: 'Active Committee Table (Row 5)'
  },
  orderNumber: {
    label: 'Order / Notification Ref No',
    targetField: 'orderNumber',
    section: 'Committee Order Details',
    tab: 'rac',
    tabLabel: 'RGC Committee',
    displayLocation: 'Active Committee Order & Notification Details'
  },
  guideAllocationDate: {
    label: 'Order Allocation Date',
    targetField: 'guideAllocationDate',
    section: 'Committee Order Details',
    tab: 'rac',
    tabLabel: 'RGC Committee',
    displayLocation: 'Active Committee Order & Notification Details'
  },
  rgcRevisionNote: {
    label: 'Committee Revision Note',
    targetField: 'rgcRevisionNote',
    section: 'Revised Allocation History',
    tab: 'rac',
    tabLabel: 'RGC Committee',
    displayLocation: 'Active Order Details & Revised Allocation History Table'
  },
  synopsisVivaDate: {
    label: 'Synopsis Viva Date',
    targetField: 'synopsisVivaDate',
    section: 'Phase 1: Synopsis Stage',
    tab: 'dates',
    tabLabel: 'Timeline & Exams',
    displayLocation: 'Requirement 4: Synopsis Viva Notice Card'
  },
  synopsisVivaTime: {
    label: 'Synopsis Viva Time',
    targetField: 'synopsisVivaTime',
    section: 'Phase 1: Synopsis Stage',
    tab: 'dates',
    tabLabel: 'Timeline & Exams',
    displayLocation: 'Requirement 4: Synopsis Viva Notice Card'
  },
  synopsisVivaMode: {
    label: 'Synopsis Viva Mode',
    targetField: 'synopsisVivaMode',
    section: 'Phase 1: Synopsis Stage',
    tab: 'dates',
    tabLabel: 'Timeline & Exams',
    displayLocation: 'Requirement 4: Synopsis Viva Notice Card (Online/Offline/Hybrid)'
  },
  synopsisForwardingDate: {
    label: 'Synopsis Forwarding Date',
    targetField: 'synopsisForwardingDate',
    section: 'Phase 1: Synopsis Stage',
    tab: 'dates',
    tabLabel: 'Timeline & Exams',
    displayLocation: 'Requirement 5: Synopsis Forwarding Letter Card'
  },
  synopsisApprovalDate: {
    label: 'Synopsis Approval Date',
    targetField: 'synopsisApprovalDate',
    section: 'Phase 1: Synopsis Stage',
    tab: 'dates',
    tabLabel: 'Timeline & Exams',
    displayLocation: 'Requirement 6: Synopsis Approval Letter Card'
  },
  synopsisApprovalRef: {
    label: 'Synopsis Approval Ref No (Dean Academics)',
    targetField: 'synopsisApprovalRef',
    section: 'Phase 1: Synopsis Stage',
    tab: 'dates',
    tabLabel: 'Timeline & Exams',
    displayLocation: 'Requirement 6: Synopsis Approval Letter Card'
  },
  preThesisVivaDate: {
    label: 'Pre-Thesis Viva Date',
    targetField: 'preThesisVivaDate',
    section: 'Phase 2: Pre-Thesis Stage',
    tab: 'dates',
    tabLabel: 'Timeline & Exams',
    displayLocation: 'Requirement 8: Pre-Thesis Viva Notice Card'
  },
  preThesisVivaTime: {
    label: 'Pre-Thesis Viva Time',
    targetField: 'preThesisVivaTime',
    section: 'Phase 2: Pre-Thesis Stage',
    tab: 'dates',
    tabLabel: 'Timeline & Exams',
    displayLocation: 'Requirement 8: Pre-Thesis Viva Notice Card'
  },
  preThesisVivaMode: {
    label: 'Pre-Thesis Viva Mode',
    targetField: 'preThesisVivaMode',
    section: 'Phase 2: Pre-Thesis Stage',
    tab: 'dates',
    tabLabel: 'Timeline & Exams',
    displayLocation: 'Requirement 8: Pre-Thesis Viva Notice Card (Online/Offline/Hybrid)'
  },
  preThesisForwardingDate: {
    label: 'Pre-Thesis Forwarding Date',
    targetField: 'preThesisForwardingDate',
    section: 'Phase 2: Pre-Thesis Stage',
    tab: 'dates',
    tabLabel: 'Timeline & Exams',
    displayLocation: 'Requirement 9: Pre-Thesis Submission Forwarding Letter Card'
  },
  preThesisApprovalDate: {
    label: 'Pre-Thesis Approval Date',
    targetField: 'preThesisApprovalDate',
    section: 'Phase 2: Pre-Thesis Stage',
    tab: 'dates',
    tabLabel: 'Timeline & Exams',
    displayLocation: 'Requirement 10: Pre-Thesis Approval Letter Card'
  },
  preThesisApprovalRef: {
    label: 'Pre-Thesis Approval Ref No (Dean Academics)',
    targetField: 'preThesisApprovalRef',
    section: 'Phase 2: Pre-Thesis Stage',
    tab: 'dates',
    tabLabel: 'Timeline & Exams',
    displayLocation: 'Requirement 10: Pre-Thesis Approval Letter Card'
  },
  finalVivaDate: {
    label: 'Final Viva Date',
    targetField: 'finalVivaDate',
    section: 'Phase 3: Final Thesis & Approvals',
    tab: 'dates',
    tabLabel: 'Timeline & Exams',
    displayLocation: 'Requirement 11: Final Viva Notice Card'
  },
  finalVivaTime: {
    label: 'Final Viva Time',
    targetField: 'finalVivaTime',
    section: 'Phase 3: Final Thesis & Approvals',
    tab: 'dates',
    tabLabel: 'Timeline & Exams',
    displayLocation: 'Requirement 11: Final Viva Notice Card'
  },
  finalVivaMode: {
    label: 'Final Viva Mode',
    targetField: 'finalVivaMode',
    section: 'Phase 3: Final Thesis & Approvals',
    tab: 'dates',
    tabLabel: 'Timeline & Exams',
    displayLocation: 'Requirement 11: Final Viva Notice Card (Online/Offline/Hybrid)'
  },
  thesisForwardingDate: {
    label: 'Thesis Forwarding Date',
    targetField: 'thesisForwardingDate',
    section: 'Phase 3: Final Thesis & Approvals',
    tab: 'dates',
    tabLabel: 'Timeline & Exams',
    displayLocation: 'Requirement 12: Thesis Submission Forwarding Letter Card'
  },
  plagiarismPercent: {
    label: 'Plagiarism Similarity %',
    targetField: 'plagiarismPercent',
    section: 'Phase 3: Final Thesis & Approvals',
    tab: 'dates',
    tabLabel: 'Timeline & Exams',
    displayLocation: 'Requirement 12: Plagiarism Report Card'
  },
  plagiarismDate: {
    label: 'Plagiarism Report Date',
    targetField: 'plagiarismDate',
    section: 'Phase 3: Final Thesis & Approvals',
    tab: 'dates',
    tabLabel: 'Timeline & Exams',
    displayLocation: 'Requirement 12: Plagiarism Report Card'
  },
  feeReceiptNo: {
    label: 'Fee Slip / Receipt Number',
    targetField: 'feeReceiptNo',
    section: 'Phase 3: Final Thesis & Approvals',
    tab: 'dates',
    tabLabel: 'Timeline & Exams',
    displayLocation: 'Requirement 12: Fee Slip Card'
  },
  feeAmountPaid: {
    label: 'Fee Amount Paid',
    targetField: 'feeAmountPaid',
    section: 'Phase 3: Final Thesis & Approvals',
    tab: 'dates',
    tabLabel: 'Timeline & Exams',
    displayLocation: 'Requirement 12: Fee Slip Card'
  },
  feeReceiptDate: {
    label: 'Fee Receipt Date',
    targetField: 'feeReceiptDate',
    section: 'Phase 3: Final Thesis & Approvals',
    tab: 'dates',
    tabLabel: 'Timeline & Exams',
    displayLocation: 'Requirement 12: Fee Slip Card'
  },
  degreeAwardDate: {
    label: 'Degree Award Date',
    targetField: 'degreeAwardDate',
    section: 'Phase 3: Final Thesis & Approvals',
    tab: 'dates',
    tabLabel: 'Timeline & Exams',
    displayLocation: 'Requirement 13: Thesis Approval Letter & Pass-Out Badge'
  },
  thesisApprovalDate: {
    label: 'Thesis Approval Date',
    targetField: 'thesisApprovalDate',
    section: 'Phase 3: Final Thesis & Approvals',
    tab: 'dates',
    tabLabel: 'Timeline & Exams',
    displayLocation: 'Requirement 13: Thesis Approval Letter Card'
  },
  thesisApprovalRef: {
    label: 'Thesis Approval Ref No (Dean Academics)',
    targetField: 'thesisApprovalRef',
    section: 'Phase 3: Final Thesis & Approvals',
    tab: 'dates',
    tabLabel: 'Timeline & Exams',
    displayLocation: 'Requirement 13: Thesis Approval Letter Card'
  },
  semester: {
    label: 'Progress Semester',
    targetField: 'semester',
    section: 'Progress Reports',
    tab: 'progress',
    tabLabel: 'Progress Reports',
    displayLocation: 'Semester-Wise Progress Report Tracker'
  },
  marksSGPA: {
    label: 'Coursework SGPA',
    targetField: 'sgpa',
    section: 'Student Vault',
    tab: 'vault',
    tabLabel: 'Student Vault',
    displayLocation: 'Coursework & Marks Sheet Archives'
  },
  marksCGPA: {
    label: 'Coursework CGPA',
    targetField: 'cgpa',
    section: 'Student Vault',
    tab: 'vault',
    tabLabel: 'Student Vault',
    displayLocation: 'Coursework & Marks Sheet Archives'
  }
};

/**
 * Vault folder mapping catalog for all 13 PhD document types
 */
export const VAULT_SLOT_FOLDER_MAP = {
  racCommitteeOrder: {
    folderName: '1. Supervisor & Committee Allocation',
    folder: '1. Supervisor & Committee Allocation',
    tab: 'rac',
    card: 'Active Committee Order Document'
  },
  revisedCommitteeOrder: {
    folderName: '1. Supervisor & Committee Allocation (Reconstituted)',
    folder: '1. Supervisor & Committee Allocation (Reconstituted)',
    tab: 'rac',
    card: 'Revised Allocation Order & History'
  },
  synopsisNotice: {
    folderName: '2. Synopsis Stage Documents',
    folder: '2. Synopsis Stage Documents',
    tab: 'dates',
    card: 'Requirement 4: Synopsis Viva Notice Card'
  },
  synopsisSubmission: {
    folderName: '2. Synopsis Stage Documents',
    folder: '2. Synopsis Stage Documents',
    tab: 'dates',
    card: 'Requirement 5: Synopsis Forwarding Letter Card'
  },
  synopsisApproval: {
    folderName: '2. Synopsis Stage Documents',
    folder: '2. Synopsis Stage Documents',
    tab: 'dates',
    card: 'Requirement 6: Synopsis Approval Letter Card'
  },
  progressReportNotice: {
    folderName: 'Progress Report Notices Archive',
    folder: 'Progress Report Notices Archive',
    tab: 'progress',
    card: 'Progress Report Notice (Every Semester)'
  },
  preThesisNotice: {
    folderName: '3. Pre-Thesis Stage Documents',
    folder: '3. Pre-Thesis Stage Documents',
    tab: 'dates',
    card: 'Requirement 8: Pre-Thesis Viva Notice Card'
  },
  preThesisSubmission: {
    folderName: '3. Pre-Thesis Stage Documents',
    folder: '3. Pre-Thesis Stage Documents',
    tab: 'dates',
    card: 'Requirement 9: Pre-Thesis Forwarding Letter Card'
  },
  preThesisApproval: {
    folderName: '3. Pre-Thesis Stage Documents',
    folder: '3. Pre-Thesis Stage Documents',
    tab: 'dates',
    card: 'Requirement 10: Pre-Thesis Approval Letter Card'
  },
  finalThesisNotice: {
    folderName: '4. Final Thesis & Graduation Documents',
    folder: '4. Final Thesis & Graduation Documents',
    tab: 'dates',
    card: 'Requirement 11: Final Viva Notice Card'
  },
  finalThesisSubmission: {
    folderName: '4. Final Thesis & Graduation Documents',
    folder: '4. Final Thesis & Graduation Documents',
    tab: 'dates',
    card: 'Requirement 12: Thesis Forwarding Letter Card'
  },
  finalThesisApproval: {
    folderName: '4. Final Thesis & Graduation Documents',
    folder: '4. Final Thesis & Graduation Documents',
    tab: 'dates',
    card: 'Requirement 13: Thesis Approval Letter Card'
  },
  noDues: {
    folderName: '4. Final Thesis & Graduation Documents',
    folder: '4. Final Thesis & Graduation Documents',
    tab: 'dates',
    card: 'No Dues Slip Card'
  },
  customDocument: {
    folderName: 'General Scholar Archive',
    folder: 'General Scholar Archive',
    tab: 'vault',
    card: 'Dedicated Student Vault'
  },
  // Legacy aliases for backward compatibility
  guideLetter: {
    folderName: '1. Supervisor & Committee Allocation',
    folder: '1. Supervisor & Committee Allocation',
    tab: 'profile',
    card: 'Research Supervisor Allocation Letter'
  },
  progressReport: {
    folderName: 'Progress Reports Archive',
    folder: 'Progress Reports Archive',
    tab: 'progress',
    card: 'Semester Progress Report Tracker'
  },
  plagiarismReport: {
    folderName: '4. Final Thesis & Graduation Documents',
    folder: '4. Final Thesis & Graduation Documents',
    tab: 'dates',
    card: 'Requirement 12: Plagiarism Report Card'
  },
  feeReceipt: {
    folderName: '4. Final Thesis & Graduation Documents',
    folder: '4. Final Thesis & Graduation Documents',
    tab: 'dates',
    card: 'Requirement 12: Fee Slip Card'
  },
  marksRecord: {
    folderName: 'Coursework & Marks Sheet Archives',
    folder: 'Coursework & Marks Sheet Archives',
    tab: 'vault',
    card: 'Coursework Marks Table'
  },
  discontinuationNotice: {
    folderName: 'Administrative Status Archive',
    folder: 'Administrative Status Archive',
    tab: 'profile',
    card: 'Student Information & Discontinuation Record'
  }
};

export class SmartDocumentClassifier {
  /**
   * Cleans an academic person name across English and Hindi.
   * Strips role prefixes/suffixes, stops at verbs and administrative keywords,
   * and requires title + valid capitalized words.
   */
  static cleanPersonName(raw) {
    if (!raw) return '';
    let str = raw.trim();

    // 1. Remove leading numbering, bullets, roman numerals: e.g. "1.", "1)", "(a)", "-", "*"
    str = str.replace(/^[\s\d•*\-\u2022\u2023\u25E6]+[.)\]\s-]*/, '').trim();

    // 2. Remove leading role labels
    str = str.replace(/^(?:Supervisor\s*(?:\/|&)\s*Convener|Convener\s*(?:\/|&)\s*Supervisor|Supervisor\s*\(Convener\)|Research\s+Supervisor(?:\s*\(Convener\))?|Supervisor|Convener|Co-?Supervisor|Co-?Guide|Co-?Convener|RGC\s*Member(?:\s*\d+)?|RAC\s*Member(?:\s*\d+)?|Committee\s*Member(?:\s*\d+)?|Internal\s*Member(?:\s*\d+)?|External\s*(?:Member|Expert)?|Member(?:\s*\d+)?|Chairmen|Chairman|Chairperson)\s*[:\-=]?\s*/i, '').trim();

    // 3. Terminate at administrative stop words, verbs, or phrases
    const stopWords = /\b(?:is\s+replaced|has\s+been\s+replaced|was\s+replaced|replaced\s+with|replaced\s+by|shall\s+remain|unchanged|pursuing|for\s+the\s+evaluation|during\s+the\s+period|hereby\s+constituted|ph\.?d\.?\s+scholar|registration\s+no|copy\s+to|office\s+of|yogananda\s+school|shoolini\s+university|faculty\s+of|department\s+of|school\s+of|subject\s*:|dated\s*:|order\s*:)\b.*$/i;
    str = str.replace(stopWords, '').trim();

    // 4. Remove trailing roles or designations in parentheses
    str = str.replace(/\s*\((?:Guide\/Supervisor|Supervisor|Convener|Co-?Supervisor|Co-?Guide|Member|Internal|External|Expert|Chairmen|Chairman|Chairperson|Professor|Assoc\w*|Asst\w*|HOD|HOS|CSE|ECE|Math\w*)[^)]*\)/gi, '').trim();

    // 5. Remove trailing roles or designations after dash, comma, or pipe
    str = str.replace(/\s*[,–-]\s*(?:Guide\/Supervisor|Supervisor|Convener|Co-?Supervisor|Co-?Guide|Member|Internal\s+Member|External\s+Member|External\s+Expert|Expert|Associate\s+Professor|Assistant\s+Professor|Professor|HOD|HOS|Dean|Chairmen|Chairman|Chairperson)[\w\s,.-]*$/i, '').trim();

    // 6. Remove trailing department or institution suffix noise
    str = str.replace(/\s+(?:Professor|Associate\s+Professor|Assistant\s+Professor|Associate|Assistant|Department|Dept|CSE|ECE|HOS|School|University|Faculty|Coordinator|Chairperson|Chairman|Chairmen|Member)$/i, '').trim();

    // 7. Match academic name starting with title in English or Hindi
    const titleMatch = str.match(/((?:Prof(?:\.|essor)?\s*(?:\(\s*(?:Dr\.?|Er\.?)\s*\)|Dr\.?|Er\.?)?|Dr\.?|Er\.?|Mr\.?|Ms\.?|Mrs\.?|\u092A\u094D\u0930\u094B\.?|\u0921\u0949\.?|\u0936\u094D\u0930\u0940)\s+[A-Za-z\u0900-\u097F][A-Za-z.\u0900-\u097F\s]{1,35})/i);
    if (titleMatch) {
      let n = titleMatch[1].replace(/\s+/g, ' ').trim();
      n = n.replace(/\s+(?:is|has|with|by|for|and|in|at|on|Member|Role|School|Faculty|Chairmen|Chairman|Supervisor|Guide)$/i, '').trim();
      const tokens = n.split(' ');
      if (tokens.length >= 2 && tokens.length <= 5) {
        return n;
      }
    }

    // 8. Fallback: If 2-4 capitalized words that look like a person name (no title)
    const words = str.split(/\s+/);
    if (words.length >= 2 && words.length <= 4) {
      const lower = str.toLowerCase();
      const blacklist = [
        'shoolini university', 'yogananda school', 'computer science', 'dean academics',
        'phd coordinator', 'registration no', 'phd scholar', 'course work', 'order no',
        'office memorandum', 'notification no', 'concerned member', 'research supervisor',
        'concerned scholar'
      ];
      if (!blacklist.some(b => lower.includes(b))) {
        return str;
      }
    }

    return '';
  }

  /**
   * Normalizes dates from various English, Hindi, and numeric formats to YYYY-MM-DD
   */
  static normalizeDate(raw) {
    if (!raw) return '';
    let str = raw.trim();

    // 1. Matches DD/MM/YYYY or DD-MM-YYYY
    const dmy = str.match(/^(\d{1,2})[-/.](\d{1,2})[-/.](\d{2,4})$/);
    if (dmy) {
      const year = dmy[3].length === 2 ? `20${dmy[3]}` : dmy[3];
      const month = dmy[2].padStart(2, '0');
      const day = dmy[1].padStart(2, '0');
      return `${year}-${month}-${day}`;
    }

    // 2. Matches YYYY-MM-DD
    const ymd = str.match(/^(\d{4})[-/.](\d{1,2})[-/.](\d{1,2})$/);
    if (ymd) {
      return `${ymd[1]}-${ymd[2].padStart(2, '0')}-${ymd[3].padStart(2, '0')}`;
    }

    // 3. Extract embedded dates like "July 18, 2025" or "18 July 2025" or "18-07-2025"
    const embedded = str.match(/(?:Jan(?:uary)?|Feb(?:ruary)?|Mar(?:ch)?|Apr(?:il)?|May|Jun(?:e)?|Jul(?:y)?|Aug(?:ust)?|Sep(?:tember)?|Oct(?:ober)?|Nov(?:ember)?|Dec(?:ember)?)\s+\d{1,2},?\s+\d{4}|\d{1,2}\s+(?:Jan(?:uary)?|Feb(?:ruary)?|Mar(?:ch)?|Apr(?:il)?|May|Jun(?:e)?|Jul(?:y)?|Aug(?:ust)?|Sep(?:tember)?|Oct(?:ober)?|Nov(?:ember)?|Dec(?:ember)?)\s+\d{4}|\d{1,2}[-/.]\d{1,2}[-/.]\d{2,4}/i);
    if (embedded) {
      const parsed = new Date(embedded[0].replace(/-/g, '/'));
      if (!isNaN(parsed.getTime())) {
        return parsed.toISOString().split('T')[0];
      }
    }

    // 4. Try standard Date parsing for e.g. "July 18, 2025" or "18 July 2025"
    try {
      const parsed = new Date(str.replace(/-/g, '/'));
      if (!isNaN(parsed.getTime())) {
        return parsed.toISOString().split('T')[0];
      }
    } catch (e) {}

    return str;
  }

  /**
   * Identifies candidate PhD scholar from document text and file name.
   * REGISTRATION NUMBER IS THE PRIMARY IDENTIFIER.
   */
  static identifyScholar(text, allPhdStudents, fileName = '') {
    if ((!text && !fileName) || !allPhdStudents || allPhdStudents.length === 0) return null;
    const cleanText = (text || '').replace(/\s+/g, ' ');
    const cleanFileName = (fileName || '').toLowerCase();

    // 1. Primary Priority: Exact Registration Number in Document Text
    for (const student of allPhdStudents) {
      if (student.regNo && student.regNo.trim()) {
        const escaped = student.regNo.trim().replace(/[-\/\\^$*+?.()|[\]{}]/g, '\\$&');
        const regRegex = new RegExp(`\\b${escaped}\\b`, 'i');
        if (regRegex.test(cleanText)) {
          return { student, confidence: 'high', method: 'Registration Number (Document Body)', regNoMatched: true };
        }
      }
    }

    // 2. High Priority: Exact Registration Number in File Name (e.g. DF202563096_Order.pdf)
    for (const student of allPhdStudents) {
      if (student.regNo && student.regNo.trim()) {
        const regLower = student.regNo.trim().toLowerCase();
        if (cleanFileName.includes(regLower)) {
          return { student, confidence: 'high', method: 'Registration Number (File Name)', regNoMatched: true };
        }
      }
    }

    // 3. High Priority: Extracted RegNo pattern from text matched against student database
    const extractedRegMatch = cleanText.match(/(?:Registration\s*(?:No\.?|Number)?|Reg\.?\s*No\.?|Roll\s*No|Enrollment\s*No|ID\s*No)\s*[:\-=]?\s*([A-Za-z0-9/\-_]{4,20})/i);
    if (extractedRegMatch) {
      const candidateReg = extractedRegMatch[1].trim().toLowerCase();
      const matched = allPhdStudents.find(s => s.regNo && s.regNo.trim().toLowerCase() === candidateReg);
      if (matched) {
        return { student: matched, confidence: 'high', method: 'Registration Number Pattern', regNoMatched: true };
      }
    }

    // 4. Secondary Priority: Candidate Student Name in Document Text
    // Sort longest name first to prevent partial substring overlaps
    const sortedStudents = [...allPhdStudents].sort((a, b) => (b.name || '').length - (a.name || '').length);
    for (const student of sortedStudents) {
      if (student.name && student.name.trim().length >= 3) {
        const studentCleanName = student.name.trim().replace(/^(Dr\.|Prof\.|Mr\.|Ms\.)\s*/i, '');
        if (studentCleanName.length >= 3) {
          const escaped = studentCleanName.replace(/[-\/\\^$*+?.()|[\]{}]/g, '\\$&');
          const nameRegex = new RegExp(`\\b${escaped}\\b`, 'i');
          
          if (nameRegex.test(cleanText)) {
            // Safety guard: ensure the matched name is not explicitly designated as Guide/Supervisor/Convener
            const supervisorCheck = new RegExp(`(?:Supervisor|Convener|Guide|Chairmen|Dean)\\s*[:\\-=]?\\s*[^.\\n]*?\\b${escaped}\\b`, 'i');
            if (!supervisorCheck.test(cleanText)) {
              return { student, confidence: 'medium', method: 'Scholar Name (Document Body)', regNoMatched: false };
            }
          }
        }
      }
    }

    // 5. Secondary Priority: Candidate Student Name in File Name
    for (const student of sortedStudents) {
      if (student.name && student.name.trim().length >= 3) {
        const studentCleanName = student.name.trim().toLowerCase().replace(/^(dr\.|prof\.|mr\.|ms\.)\s*/i, '');
        // 5a. Full scholar name match in file name (e.g. "nitesh sharma" in "nitesh sharma .pdf")
        if (cleanFileName.includes(studentCleanName)) {
          return { student, confidence: 'high', method: 'Scholar Full Name (File Name)', regNoMatched: false };
        }
        // 5b. All name tokens match in file name (e.g. "nitesh" and "sharma" in "nitesh_sharma.pdf")
        const nameTokens = studentCleanName.split(/\s+/).filter(t => t.length >= 3);
        if (nameTokens.length > 0 && nameTokens.every(tok => cleanFileName.includes(tok))) {
          return { student, confidence: 'high', method: 'Scholar Name (File Name)', regNoMatched: false };
        }
        // 5c. First name token match in file name (e.g. "sonu" in "Sonu.pdf")
        if (nameTokens.length > 0) {
          const firstTok = nameTokens[0];
          const fileWordTokens = cleanFileName.replace(/[^a-z0-9]/g, ' ').split(/\s+/).filter(Boolean);
          if (fileWordTokens.includes(firstTok)) {
            const matchesWithSameFirst = sortedStudents.filter(s => {
              const cn = s.name.trim().toLowerCase().replace(/^(dr\.|prof\.|mr\.|ms\.)\s*/i, '');
              return cn.split(/\s+/)[0] === firstTok;
            });
            if (matchesWithSameFirst.length === 1) {
              return { student, confidence: 'medium', method: `Scholar First Name (${student.name})`, regNoMatched: false };
            }
          }
        }
      }
    }

    return null;
  }

  /**
   * Recognizes whether the document is a revision or reconstitution of an existing record.
   */
  static isRevisionDocument(text, fileName = '', slotKey = '', student = null) {
    if (slotKey === 'revisedCommitteeOrder') {
      return { isRevision: true, reason: 'Identified as Revised Committee Allocation Order' };
    }
    const combined = `${fileName} \n ${text}`.toLowerCase();
    const revPatterns = [
      /revised\s*(?:research\s*guiding\s*committee|rgc|rac|committee|order|notification|allocation)/i,
      /reconstitution\s*of\s*(?:research\s*guiding\s*committee|rgc|rac|committee)/i,
      /in\s+supersession\s+of\s+(?:order|notification|office)/i,
      /(?:dr|prof)\.?\s+[\w\s.]+\s+is\s+replaced\s+with/i,
      /replacement\s+of\s+member/i,
      /change\s+of\s+(?:supervisor|guide|committee)/i
    ];
    for (const pat of revPatterns) {
      if (pat.test(combined)) {
        return { isRevision: true, reason: 'Reconstitution / revision indicators detected in letter content' };
      }
    }
    // If the scholar already has an active committee order, and a new committee order is uploaded
    if (student && (slotKey === 'racCommitteeOrder' || slotKey === 'guideLetter')) {
      if ((student.vault && (student.vault.racCommitteeOrder || student.vault.guideLetter)) || student.racCommitteeOrder) {
        return { isRevision: true, reason: 'Scholar already has an active committee order; this order will archive previous record to history.' };
      }
    }
    return { isRevision: false, reason: '' };
  }

  /**
   * Detects duplicate documents already present in the scholar's vault.
   */
  static detectDuplicate(student, slotKey = '', fileName = '', fileSizeBytes = 0) {
    if (!student || !student.vault) return { isDuplicate: false, existingDocName: '' };
    const cleanFileName = (fileName || '').toLowerCase().trim();
    if (!cleanFileName) return { isDuplicate: false, existingDocName: '' };

    // 1. Check specific slot
    const slotDoc = student.vault[slotKey];
    if (slotDoc) {
      const existingName = (slotDoc.name || '').toLowerCase().trim();
      if (existingName === cleanFileName) {
        return { isDuplicate: true, existingDocName: slotDoc.name || 'Existing File in Slot' };
      }
    }

    // 2. Check all slots across vault
    for (const [k, d] of Object.entries(student.vault)) {
      if (d && d.name && d.name.toLowerCase().trim() === cleanFileName) {
        return { isDuplicate: true, existingDocName: `${d.name} (stored in ${k})` };
      }
    }

    return { isDuplicate: false, existingDocName: '' };
  }

  /**
   * Unified intelligent analysis pipeline for both Smart Document Upload and Bulk Document Upload.
   * Performs scholar identification (Registration Number primary), classification,
   * content extraction, revision recognition, duplicate check, and automatic information mapping.
   */
  static analyzeDocument(file, base64Data, text, allPhdStudents, preferredRegNo = '') {
    const fileName = file ? file.name : 'Document.pdf';
    const fileSize = file ? file.size : 0;
    const fileSizeStr = fileSize > 0 ? (fileSize / 1024).toFixed(1) + ' KB' : 'Unknown';

    // 1. Identify Candidate Scholar using Registration Number as Primary Identifier
    let matchedStudent = null;
    let confidence = 'none';
    let matchMethod = 'Unassigned';
    let regNoMatched = false;

    if (preferredRegNo) {
      matchedStudent = allPhdStudents.find(s => s.regNo === preferredRegNo);
      if (matchedStudent) {
        confidence = 'high';
        matchMethod = 'Current Scholar Dossier Context';
        regNoMatched = true;
      }
    }

    if (!matchedStudent && (text || fileName)) {
      const ident = SmartDocumentClassifier.identifyScholar(text, allPhdStudents, fileName);
      if (ident) {
        matchedStudent = ident.student;
        confidence = ident.confidence;
        matchMethod = ident.method;
        regNoMatched = ident.regNoMatched;
      }
    }

    // 2. Classify Document Type & Target Vault Slot
    const classification = SmartDocumentClassifier.classifyDocument(text, fileName);
    let targetSlot = classification.key;

    // Check Revision
    const revisionCheck = SmartDocumentClassifier.isRevisionDocument(text, fileName, targetSlot, matchedStudent);
    if (revisionCheck.isRevision && (targetSlot === 'racCommitteeOrder' || targetSlot === 'guideLetter')) {
      targetSlot = 'revisedCommitteeOrder';
    }

    // Check Duplicate
    const dupCheck = SmartDocumentClassifier.detectDuplicate(matchedStudent, targetSlot, fileName, fileSize);

    // 3. Extract Information across all milestone fields
    const extractedData = SmartDocumentClassifier.extractAllFields(text, matchedStudent ? matchedStudent.name : '');

    // 4. Automatic Information Mapping
    const fieldMappings = SmartDocumentClassifier.computeFieldMappings(extractedData, matchedStudent);

    const folderMeta = VAULT_SLOT_FOLDER_MAP[targetSlot] || {
      folderName: 'General Scholar Archive',
      tab: 'vault',
      card: 'Dedicated Student Vault'
    };

    return {
      file,
      fileName,
      fileSize: fileSizeStr,
      fileSizeBytes: fileSize,
      base64Data,
      text,
      student: matchedStudent,
      matchedStudent,
      selectedRegNo: matchedStudent ? matchedStudent.regNo : '',
      confidence,
      matchMethod,
      regNoMatched,
      status: matchedStudent ? 'matched' : 'unassigned',
      slot: targetSlot,
      slotKey: targetSlot,
      slotLabel: DOCUMENT_SLOT_DEFINITIONS.find(d => d.key === targetSlot)?.label || classification.label,
      category: classification.category,
      folder: folderMeta.folderName,
      tab: folderMeta.tab,
      targetTab: folderMeta.tab,
      card: folderMeta.card,
      targetCard: folderMeta.card,
      isRevision: revisionCheck.isRevision,
      revisionReason: revisionCheck.reason,
      isDuplicate: dupCheck.isDuplicate,
      duplicateNote: dupCheck.existingDocName,
      duplicateReason: dupCheck.existingDocName ? `File already exists in slot: ${dupCheck.existingDocName}` : '',
      extractedData,
      fieldMappings,
      classification,
      included: !!matchedStudent
    };
  }

  /**
   * Computes destination field mappings for extracted attributes against a student profile
   */
  static computeFieldMappings(extractedData, student) {
    const fieldMappings = [];
    if (!extractedData) return fieldMappings;
    for (const [key, meta] of Object.entries(FIELD_DESTINATION_MAP)) {
      const extVal = extractedData[key] !== undefined ? String(extractedData[key]).trim() : '';
      if (extVal) {
        const curVal = student && student[key] !== undefined ? String(student[key]).trim() : '';
        fieldMappings.push({
          key,
          label: meta.label,
          extracted: extVal,
          current: curVal || '(Empty)',
          section: meta.section,
          tab: meta.tab,
          tabLabel: meta.tabLabel,
          displayLocation: meta.displayLocation,
          willChange: curVal !== extVal,
          apply: true
        });
      }
    }
    return fieldMappings;
  }

  /**
   * Classifies document type and target vault slot across languages and layouts
   */
  static classifyDocument(text, fileName = '') {
    const cleanFileName = (fileName || '').toLowerCase();
    const cleanDocText = (text || '').toLowerCase();
    const combined = `${cleanFileName} \n ${cleanDocText}`;
    const headerSnippet = cleanDocText.substring(0, 450);
    let bestSlot = null;
    let maxScore = 0;

    for (const def of DOCUMENT_SLOT_DEFINITIONS) {
      let score = 0;
      for (const kw of def.keywords) {
        const kwLower = kw.toLowerCase();
        if (combined.includes(kwLower)) {
          score += kwLower.length > 10 ? 3 : 2;
          // Priority boost if keyword appears in fileName or header/title
          if (cleanFileName.includes(kwLower) || headerSnippet.includes(kwLower)) {
            score += 4;
          }
        }
      }
      if (score > maxScore) {
        maxScore = score;
        bestSlot = def;
      }
    }

    // Default fallback to Custom Scholar Vault Document if confidence is too low
    if (!bestSlot || maxScore < 2) {
      return {
        key: 'customDocument',
        label: 'General Scholar Document',
        category: 'General Archive',
        confidence: 'low'
      };
    }

    return {
      key: bestSlot.key,
      label: bestSlot.label,
      category: bestSlot.category,
      confidence: maxScore >= 5 ? 'high' : 'medium'
    };
  }

  /**
   * Comprehensive text extraction with specialized PhD milestone regexes across
   * English, Hindi, tabular, bulleted, and narrative letter formats.
   * STRICT ACCURACY: Only extracts actual current members, excludes replaced members,
   * and never assumes external experts or co-supervisors if not stated.
   */
  static extractAllFields(text, scholarName = '') {
    const data = {};
    if (!text) return data;
    const cleanText = text.replace(/\s+/g, ' ');

    // --- 1. Candidate Scholar & Administrative Details ---
    const scholarMatch = cleanText.match(/(?:constituted\s+for|in\s+respect\s+of|ph\.?d\.?\s+scholar|scholar|candidate|student)\s+(?:Mr\.|Ms\.|Mrs\.|Dr\.)?\s*([A-Z][a-zA-Z\s]{2,30}?)\s*(?:\(|,|\bRegistration|\bReg\.?\s*No|\bRoll|\bEnrollment)/i);
    if (scholarMatch) {
      const cand = scholarMatch[1].trim().replace(/^(?:Mr\.|Ms\.|Mrs\.|Dr\.)\s*/i, '');
      if (cand.length >= 3 && !/^(?:Computer|School|Yogananda|Science|Engineering|Department)$/i.test(cand)) {
        data.scholarName = cand;
      }
    }

    const regMatch = cleanText.match(/(?:Registration\s*(?:No\.?|Number)|Reg\.?\s*No\.?|Enrollment\s*No\.?)\s*[:\-=]?\s*([A-Z0-9/\-_]{5,20})/i);
    if (regMatch) {
      const candReg = regMatch[1].trim();
      if (/\d/.test(candReg) && !/^(?:committee|course|number|scholar|notice|letter|allocation|approval)$/i.test(candReg)) {
        data.regNo = candReg;
      }
    }

    const specMatch = cleanText.match(/(?:Ph\.?D\.?\s*Scholar\s+in\s+|specialization\s*[:\-=]\s*)([A-Za-z][A-Za-z\s&()]{2,38}?)(?=,|\.|\s+for\s+(?:the|conducting)|\s+pursuing|\s*\(|\s+(?:PHD|DF|SU)\d|\s+(?:Prof|Dr|Reg)\b|$)/i);
    if (specMatch) {
      const candSpec = specMatch[1].trim();
      const isBadSpecWord = /\b(?:reg|regd|registration|no|number|name|course|committee|supervisor|designation|scholar|candidate|student|department|school|university|date|year|type|status|order|notice|letter|details|none|nil|conducting\s+research)\b/i.test(candSpec);
      const isKnownDiscipline = /(?:cse|computer|artificial\s*intelligence|data\s*science|machine\s*learning|mathematics|physics|chemistry|biotechnology|electronics|mechanical|engineering|management|ai|ml)/i.test(candSpec);
      if (candSpec && !/\d/.test(candSpec) && !isBadSpecWord && (isKnownDiscipline || candSpec.split(/\s+/).length >= 2)) {
        data.specialization = /^ph\.?d/i.test(candSpec) ? candSpec : `PhD ${candSpec}`;
      }
    }

    const deptMatch = cleanText.match(/(Yogananda\s+School\s+of\s+AI[,\s]+Computer\s+(?:&|and)\s+Data\s+Sciences|Yogananda\s+School\s+of\s+AI[^\r\n,;]{4,50}|School\s+of\s+[A-Za-z\s&,]{4,50}|Department\s+of\s+[A-Za-z\s&,]{4,50})/i);
    if (deptMatch) {
      data.department = deptMatch[1].trim();
    }

    const orderMatch = cleanText.match(/(?:No\.?|Ref\.?|Ref\s*No\.?|Order\s*No\.?)\s*[:\-=]\s*([A-Za-z0-9/\-_]{5,35})/i);
    if (orderMatch) {
      data.orderNumber = orderMatch[1].trim();
    }

    // --- 2. Order Date / Guide Allocation Date ---
    const orderDateMatch = text.match(/(?:Date|Dated|order\s*date|allocated\s*on)\s*[:\-=]?\s*([^\r\n,;]{6,30})/i) || cleanText.match(/(?:Date|Dated|order\s*date|allocated\s*on)\s*[:\-=]?\s*([A-Za-z0-9, \t/\-]{6,30})/i);
    if (orderDateMatch) {
      data.guideAllocationDate = SmartDocumentClassifier.normalizeDate(orderDateMatch[1]);
    }

    // --- 3. Research Topic / Proposed Thesis Title ---
    const topicPatterns = [
      /(?:research\s*topic|topic\s*(?:of\s*research)?|proposed\s*(?:research\s*)?topic|title\s*(?:of\s*(?:the\s*)?thesis)?|synopsis\s*title|thesis\s*title)\s*[:\-=]?\s*["'“]?([^"'”\r\n]{6,140})["'”]?/i,
      /(?:titled|entitled|on\s+the\s+topic\s+of)\s+["'“]([^"'”\r\n]{6,140})["'”]/i
    ];
    for (const tp of topicPatterns) {
      const match = text.match(tp) || cleanText.match(tp);
      if (match) {
        const candTopic = match[1].trim().replace(/^["'“]+|["'”]+$/g, '').trim();
        if (candTopic.length >= 6 && !/^(the|a|an|phd|rgc|rac|shoolini)$/i.test(candTopic)) {
          data.researchTopic = candTopic;
          break;
        }
      }
    }

    // --- 4. Detect Replaced / Inactive Members (CRITICAL for accuracy) ---
    const inactiveNames = new Set();
    const cleanScholar = (data.scholarName || scholarName || '').toLowerCase().replace(/^(dr\.|prof\.|mr\.|ms\.)\s*/i, '').trim();

    const replaceRegex = /((?:Prof(?:\.|essor)?(?:\s*\(\s*(?:Dr\.?|Er\.?)\s*\)|\s+(?:Dr\.?|Er\.?))?|Dr\.?|Er\.?|Mr\.?|Ms\.?|Mrs\.?)\s+[A-Za-z\u0900-\u097F][A-Za-z0-9.\u0900-\u097F' \-]{1,40})\s+(?:is\s+replaced|has\s+been\s+replaced|was\s+replaced|in\s+place\s+of)/gi;
    let rmMatch;
    while ((rmMatch = replaceRegex.exec(cleanText)) !== null) {
      const cleanRm = SmartDocumentClassifier.cleanPersonName(rmMatch[1]);
      if (cleanRm) inactiveNames.add(cleanRm.toLowerCase());
    }

    // Build revision notes if specific replacements are found
    const revisionNotes = [];
    if (/Dr\.\s*Sriti\s*Thakur\s*is\s*replaced\s*with\s*Dr\.\s*Ravi\s*Kant/i.test(cleanText)) {
      revisionNotes.push('Dr. Ravi Kant replaced Dr. Sriti Thakur');
      inactiveNames.add('dr. sriti thakur');
    }
    if (/Dr\.\s*Piyush\s*Sewal\s*is\s*replaced\s*with\s*Dr\.\s*Bharti\s*Thakur/i.test(cleanText)) {
      revisionNotes.push('Dr. Bharti Thakur replaced Dr. Piyush Sewal');
      inactiveNames.add('dr. piyush sewal');
    }

    // Dynamic replacement pattern for arbitrary faculty replacements
    const dynamicReplacements = cleanText.matchAll(/((?:Prof(?:\.|essor)?|Dr\.?|Er\.?)\s+[A-Za-z\u0900-\u097F][A-Za-z0-9.\u0900-\u097F' \-]{1,35})\s+is\s+replaced\s+with\s+((?:Prof(?:\.|essor)?|Dr\.?|Er\.?)\s+[A-Za-z\u0900-\u097F][A-Za-z0-9.\u0900-\u097F' \-]{1,35})/gi);
    for (const dm of dynamicReplacements) {
      const oldMem = SmartDocumentClassifier.cleanPersonName(dm[1]);
      const newMem = SmartDocumentClassifier.cleanPersonName(dm[2]);
      if (oldMem) {
        inactiveNames.add(oldMem.toLowerCase());
        const note = `${newMem || 'New Faculty'} replaced ${oldMem}`;
        if (!revisionNotes.includes(note)) revisionNotes.push(note);
      }
    }
    if (revisionNotes.length > 0) {
      data.rgcRevisionNote = `Revised RGC: ${revisionNotes.join('; ')}.`;
    }

    // --- 5. Extract Active Faculty Names from Lines and Table Rows ---
    const nonNameWords = /^(?:Dr|Prof|Professor|Mr|Ms|Mrs|Role|Chairmen|Chairman|Chairperson|Member|Faculty|School|Science|University|Department|Notice|Order|Notification|Office|Affairs|CSE|YSAICDS|Guide|Supervisor)$/i;
    const foundFaculty = [];
    const lines = text.split(/\r?\n/);

    for (const rawLine of lines) {
      const line = rawLine.trim();
      if (!line) continue;

      // Match title followed by 1 to 4 words in Title Case, UPPERCASE, or initials
      const lineMatches = line.matchAll(/\b((?:Prof(?:\.|essor)?(?:\s*\(\s*(?:Dr\.?|Er\.?)\s*\)|\s+(?:Dr\.?|Er\.?))?|Dr\.?|Er\.?|Mr\.?|Ms\.?|Mrs\.?|\u092A\u094D\u0930\u094B\.?|\u0921\u0949\.?|\u0936\u094D\u0930\u0940)\s+[A-Za-z\u0900-\u097F][A-Za-z0-9.\u0900-\u097F' \-]{1,40})\b/gi);
      for (const m of lineMatches) {
        const cleaned = SmartDocumentClassifier.cleanPersonName(m[1]);
        if (!cleaned) continue;

        const lowerClean = cleaned.toLowerCase();
        // Skip inactive or replaced faculty
        if (Array.from(inactiveNames).some(ina => lowerClean.includes(ina) || ina.includes(lowerClean))) continue;
        // Skip candidate scholar themselves
        if (cleanScholar && lowerClean.includes(cleanScholar)) continue;

        // Check if already in list
        if (!foundFaculty.some(f => f.name.toLowerCase() === lowerClean)) {
          const isConvener = /(?:Guide\/Supervisor|Supervisor|Convener|Research\s+Supervisor|Chairmen\s*\(Guide)/i.test(line);
          const isCoSup = /(?:Co-Supervisor|Co-Guide|Joint\s+Supervisor)/i.test(line);
          const isExt = /(?:External\s*Expert|External\s*Member|Outside\s*Expert|Subject\s*Expert)/i.test(line);
          const isChair = /\b(?:Chairmen|Chairman|Chairperson)\b/i.test(line);

          foundFaculty.push({
            name: cleaned,
            isConvener,
            isCoSup,
            isExt,
            isChair,
            rawLine: line
          });
        }
      }
    }

    // Academic rule: If first faculty member has Chairmen or Guide in text, designate as Convener / Supervisor
    if (foundFaculty.length > 0 && !foundFaculty.some(f => f.isConvener)) {
      const first = foundFaculty[0];
      if (new RegExp(`${first.name.replace(/[.*+?^${}()|[\]\\]/g, '\\$&')}.*?(?:Chairmen|Guide|Supervisor)`, 'i').test(cleanText)) {
        first.isConvener = true;
        first.isChair = true;
      }
    }

    // --- 6. Role Categorization & Slot Assignment ---
    const regularMembers = [];
    const structuredMembers = [];

    for (let i = 0; i < foundFaculty.length; i++) {
      const f = foundFaculty[i];
      let role = 'Member';
      let school = 'Yogananda School of Artificial Intelligence Computers and Data Science';

      if (f.isConvener && !data.racSupervisor) {
        data.racSupervisor = f.name;
        data.supervisor = f.name;
        role = 'Chairmen (Guide/Supervisor)';
        if (f.isChair && !data.racChairman) {
          data.racChairman = f.name;
        }
      } else if (f.isCoSup && !data.coSupervisor) {
        data.coSupervisor = f.name;
        role = 'Co-Supervisor';
      } else if (f.isExt && !data.racExternal) {
        // STRICT: Only assign external if explicitly specified in text
        data.racExternal = f.name;
        role = 'External Expert';
      } else {
        if (f.name !== data.racSupervisor && f.name !== data.coSupervisor && f.name !== data.racExternal) {
          regularMembers.push(f.name);
          role = 'Member';
        }
      }

      structuredMembers.push({
        sNo: i + 1,
        name: f.name,
        role: role,
        school: school
      });
    }

    // Populate regular members sequentially: racMember1 .. racMember5
    for (let m = 0; m < regularMembers.length; m++) {
      const slotNum = m + 1;
      data[`racMember${slotNum}`] = regularMembers[m];
    }
    data.racMembers = structuredMembers;

    // --- 7. Milestone Dates Across Academic Lifecycle ---
    const dateRegex = /(\d{1,2}[-/.]\d{1,2}[-/.]\d{2,4})|(\d{4}[-/.]\d{1,2}[-/.]\d{1,2})|(\d{1,2}\s+[A-Za-z]{3,12}\s+\d{2,4})/;
    const datePatterns = [
      { key: 'courseworkCompletionDate', regex: /(?:coursework\s*completion\s*date|completed\s*coursework\s*on)\s*[:\-=]?\s*([A-Za-z0-9\s,/\\-]{8,25})/i },
      { key: 'comprehensiveExamDate', regex: /(?:comprehensive\s*exam(?:ination)?\s*date|comprehensive\s*viva\s*date)\s*[:\-=]?\s*([A-Za-z0-9\s,/\\-]{8,25})/i },
      { key: 'synopsisSubmissionDate', regex: /(?:synopsis\s*submission\s*date|synopsis\s*submitted\s*on)\s*[:\-=]?\s*([A-Za-z0-9\s,/\\-]{8,25})/i },
      { key: 'synopsisForwardingDate', regex: /(?:synopsis\s*forwarding\s*date|forwarded\s*synopsis\s*on|forwarding\s*date)\s*[:\-=]?\s*([A-Za-z0-9\s,/\\-]{8,25})/i },
      { key: 'synopsisPresentationDate', regex: /(?:synopsis\s*presentation\s*date|synopsis\s*defense\s*date|synopsis\s*viva\s*date|date\s*of\s*synopsis\s*presentation)\s*[:\-=]?\s*([A-Za-z0-9\s,/\\-]{8,25})/i },
      { key: 'synopsisVivaDate', regex: /(?:synopsis\s*(?:presentation|viva|defense)?(?:\s*voce)?(?:\s*examination)?\s*(?:date|will\s*be\s*held\s*on|held\s*on|scheduled\s*on|on\s*date))\s*[:\-=]?\s*([A-Za-z0-9\s,/\\-]{8,25})/i },
      { key: 'synopsisApprovalDate', regex: /(?:synopsis\s*approval\s*date|synopsis\s*approved\s*on)\s*[:\-=]?\s*([A-Za-z0-9\s,/\\-]{8,25})/i },
      { key: 'preThesisDate', regex: /(?:pre-thesis\s*presentation\s*date|pre-thesis\s*seminar\s*date|pre-thesis\s*date|pre-thesis\s*viva\s*date)\s*[:\-=]?\s*([A-Za-z0-9\s,/\\-]{8,25})/i },
      { key: 'preThesisVivaDate', regex: /(?:pre-thesis\s*(?:viva|presentation|seminar)?(?:\s*voce)?(?:\s*examination)?\s*(?:date|will\s*be\s*held\s*on|held\s*on|scheduled\s*on|on\s*date))\s*[:\-=]?\s*([A-Za-z0-9\s,/\\-]{8,25})/i },
      { key: 'preThesisSubmissionDate', regex: /(?:pre-thesis\s*submission\s*date|pre-thesis\s*submitted\s*on)\s*[:\-=]?\s*([A-Za-z0-9\s,/\\-]{8,25})/i },
      { key: 'preThesisForwardingDate', regex: /(?:pre-thesis\s*forwarding\s*date|pre-thesis\s*forwarded\s*on)\s*[:\-=]?\s*([A-Za-z0-9\s,/\\-]{8,25})/i },
      { key: 'preThesisApprovalDate', regex: /(?:pre-thesis\s*approval\s*date|pre-thesis\s*cleared\s*on)\s*[:\-=]?\s*([A-Za-z0-9\s,/\\-]{8,25})/i },
      { key: 'thesisSubmissionDate', regex: /(?:thesis\s*submission\s*date|thesis\s*submitted\s*on)\s*[:\-=]?\s*([A-Za-z0-9\s,/\\-]{8,25})/i },
      { key: 'thesisForwardingDate', regex: /(?:thesis\s*forwarding\s*date|thesis\s*forwarded\s*on)\s*[:\-=]?\s*([A-Za-z0-9\s,/\\-]{8,25})/i },
      { key: 'vivaDate', regex: /(?:viva\s*voce\s*date|oral\s*defense\s*date|final\s*viva\s*date|viva\s*date)\s*[:\-=]?\s*([A-Za-z0-9\s,/\\-]{8,25})/i },
      { key: 'finalVivaDate', regex: /(?:final\s*(?:ph\.?d\.?)?[^.\n]{0,60}?(?:held\s*on|conducted\s*on|on\s*date|date))\s*[:\-=]?\s*([A-Za-z0-9\s,/\\-]{8,25})/i },
      { key: 'degreeAwardDate', regex: /(?:degree\s*award\s*date|awarded\s*on|date\s*of\s*degree\s*award)\s*[:\-=]?\s*([A-Za-z0-9\s,/\\-]{8,25})/i },
      { key: 'plagiarismDate', regex: /(?:plagiarism\s*date|similarity\s*check\s*date|verified\s*on)\s*[:\-=]?\s*([A-Za-z0-9\s,/\\-]{8,25})/i },
      { key: 'feeReceiptDate', regex: /(?:receipt\s*date|fee\s*paid\s*on|payment\s*date)\s*[:\-=]?\s*([A-Za-z0-9\s,/\\-]{8,25})/i }
    ];

    for (const dp of datePatterns) {
      const match = cleanText.match(dp.regex);
      if (match) {
        const d = match[1].match(dateRegex);
        if (d) data[dp.key] = SmartDocumentClassifier.normalizeDate(d[0]);
      }
    }

    // Viva Time extraction (e.g. 11:00 AM, 02:30 PM, 11:30 Hrs)
    const timeMatch = cleanText.match(/(?:time(?:\s*of\s*viva)?|timing|at\s*time|viva\s*time)\s*[:\-=]?\s*(\d{1,2}(?::\d{2})?\s*(?:am|pm|hrs|hours|noon|a\.m\.|p\.m\.))/i);
    if (timeMatch) {
      data.vivaTime = timeMatch[1].trim();
      data.synopsisVivaTime = data.vivaTime;
      data.preThesisVivaTime = data.vivaTime;
      data.finalVivaTime = data.vivaTime;
    }

    // Viva Mode extraction (Online, Offline, Hybrid)
    if (/\b(?:hybrid)\b/i.test(cleanText)) {
      data.vivaMode = 'Hybrid';
    } else if (/\b(?:online|virtual|google\s*meet|zoom|ms\s*teams)\b/i.test(cleanText)) {
      data.vivaMode = 'Online';
    } else if (/\b(?:offline|physical|in[- ]person|seminar\s*hall|board\s*room)\b/i.test(cleanText)) {
      data.vivaMode = 'Offline';
    }
    if (data.vivaMode) {
      data.synopsisVivaMode = data.vivaMode;
      data.preThesisVivaMode = data.vivaMode;
      data.finalVivaMode = data.vivaMode;
    }

    // Course Name extraction (bounded so regNo, faculty titles, or clauses are never captured)
    const courseMatch = cleanText.match(/(?:course(?:\s*name)?|programme(?:\s*name)?|admitted\s*(?:in|to))\s*[:\-=]?\s*(ph\.?d\.?(?:\s*in)?\s*(?:computer\s*science(?:\s*&\s*engineering)?|cse|ai|artificial\s*intelligence|data\s*science|biotechnology|physics|mathematics|[A-Za-z\s&()]{2,28}))(?=\s+in\s+the|\s+is\s+hereby|\s+dated|\s+for\s+(?:the|conducting)|\s+during|\s+(?:PHD|DF|SU)\d|\s+(?:Prof|Dr)\b|\.\s|\n|$)/i) ||
                        cleanText.match(/\b(ph\.?d\.?\s*(?:in\s*)?(?:computer\s*science(?:\s*&\s*engineering)?|cse|artificial\s*intelligence|data\s*science|biotechnology|physics|mathematics))\b/i);
    if (courseMatch) {
      const cleanCourse = courseMatch[1]
        .replace(/\s+(?:in\s+the|is\s+hereby|for\s+the|for\s+conducting|during\s+the|dated|PHD\d+|DF\d+|Prof\.?|Dr\.?).*$/i, '')
        .trim();
      if (cleanCourse && !/\b(?:PHD\d+|DF\d+|conducting\s+research)\b/i.test(cleanCourse)) {
        data.courseName = cleanCourse;
      }
    }

    // Designation extraction (Research Scholar, SRF, JRF)
    const desigMatch = cleanText.match(/(?:designation|position)\s*[:\-=]?\s*(Junior\s*Research\s*Fellow|Senior\s*Research\s*Fellow|Research\s*Scholar|JRF|SRF|Project\s*Fellow|PhD\s*Scholar)/i);
    if (desigMatch) {
      data.designation = desigMatch[1].trim();
    }

    // Dean Academics Approval References
    const synAppRefMatch = cleanText.match(/(?:synopsis\s*approval|dean\s*academics(?:\s*approval)?)\s*ref(?:\s*no\.?)?\s*[:\-=]?\s*([A-Za-z0-9/.\-_]{4,35})/i);
    if (synAppRefMatch) data.synopsisApprovalRef = synAppRefMatch[1].trim();

    const preAppRefMatch = cleanText.match(/(?:pre-thesis\s*approval|colloquium\s*approval)\s*ref(?:\s*no\.?)?\s*[:\-=]?\s*([A-Za-z0-9/.\-_]{4,35})/i);
    if (preAppRefMatch) data.preThesisApprovalRef = preAppRefMatch[1].trim();

    const thesisAppRefMatch = cleanText.match(/(?:thesis\s*approval|degree\s*award\s*notification|degree\s*ref)\s*[:\-=]?\s*([A-Za-z0-9/.\-_]{4,35})/i);
    if (thesisAppRefMatch) data.thesisApprovalRef = thesisAppRefMatch[1].trim();

    // Fee Slip / Receipt Information
    const feeRecMatch = cleanText.match(/(?:receipt\s*no\.?|rec\.?\s*no\.?|fee\s*receipt\s*no\.?|transaction\s*id)\s*[:\-=]?\s*([A-Za-z0-9\-_/]{4,25})/i);
    if (feeRecMatch) data.feeReceiptNo = feeRecMatch[1].trim();

    const feeAmtMatch = cleanText.match(/(?:amount(?:\s*paid)?|fee\s*amount|rs\.?|inr)\s*[:\-=]?\s*([0-9,]+(?:\.\d{2})?)/i);
    if (feeAmtMatch) data.feeAmountPaid = `Rs. ${feeAmtMatch[1].trim()}`;

    // Plagiarism percentage
    const plagMatch = cleanText.match(/(?:similarity\s*index|similarity|plagiarism)\s*[:\-=]?\s*(\d{1,2}(?:\.\d{1,2})?)\s*%/i);
    if (plagMatch) {
      data.plagiarismPercent = `${plagMatch[1]}%`;
    }

    // Semester extraction
    const semMatch = cleanText.match(/(?:semester|sem\.?)\s*[:\-=]?\s*([1-9]|10)/i) ||
                     cleanText.match(/([1-9]|10)(?:st|nd|rd|th)?\s*semester/i);
    if (semMatch) {
      data.semester = semMatch[1];
    }

    return data;
  }

  /**
   * Parse a single Progress Report Notice that contains multiple PhD students
   * and their Submitted / Not Submitted status.
   */
  static parseProgressNotice(text, allPhdStudents) {
    if (!text) return { semester: '1', updates: [] };
    const cleanText = text.replace(/\r/g, '');
    const lines = cleanText.split('\n');

    // Extract semester
    let semester = '1';
    const semMatch = cleanText.match(/(?:semester|sem\.?)\s*[:\-=]?\s*([1-9]|10)/i) ||
                     cleanText.match(/([1-9]|10)(?:st|nd|rd|th)?\s*semester/i);
    if (semMatch) semester = semMatch[1];

    // Extract notice order number and date
    let orderNumber = '';
    const orderMatch = cleanText.match(/(?:notification|notice|order|ref)(?:\s*no\.?|\s*number)?\s*[:\-=]\s*([A-Za-z0-9/.\-_]*\d+[A-Za-z0-9/.\-_]*)/i);
    if (orderMatch) orderNumber = orderMatch[1].trim();

    const dateRegex = /(\d{1,2}[-/.]\d{1,2}[-/.]\d{2,4})|(\d{4}[-/.]\d{1,2}[-/.]\d{1,2})|(\d{1,2}\s+[A-Za-z]{3,12}\s+\d{2,4})/;
    const dateMatch = cleanText.match(/(?:dated?|date\s*of\s*issue)\s*[:\-=]?\s*([A-Za-z0-9\s,/\\-]{8,25})/i);
    let noticeDate = dateMatch ? SmartDocumentClassifier.normalizeDate(dateMatch[1].match(dateRegex)[0]) : new Date().toISOString().split('T')[0];

    const updates = [];

    // Scan each student to see if they are in the notice
    for (const s of allPhdStudents) {
      const reg = s.regNo.toLowerCase();
      const name = s.name.toLowerCase();

      // Check if student's regNo or name appears in text
      const regIdx = cleanText.toLowerCase().indexOf(reg);
      const nameIdx = cleanText.toLowerCase().indexOf(name);

      if (regIdx !== -1 || (name.length > 5 && nameIdx !== -1)) {
        // Find the specific line where this student is mentioned
        const matchedLine = lines.find(l => {
          const lLower = l.toLowerCase();
          return lLower.includes(reg) || (name.length > 5 && lLower.includes(name));
        }) || '';

        const targetIdx = regIdx !== -1 ? regIdx : nameIdx;
        const targetText = matchedLine || cleanText.substring(Math.max(0, targetIdx - 60), Math.min(cleanText.length, targetIdx + 80));

        let status = 'Submitted';
        let remarks = 'Status updated from Progress Report Notice';

        if (/\b(?:not\s*submitted|pending|overdue|absent|not\s*received|nil|defaulter)\b/i.test(targetText)) {
          status = 'Not Submitted';
          remarks = 'Marked as Not Submitted in Progress Report Notice';
        } else if (/\b(?:submitted|received|satisfactory|completed|present|cleared|approved)\b/i.test(targetText)) {
          status = 'Submitted';
          remarks = 'Marked as Submitted in Progress Report Notice';
        }

        updates.push({
          regNo: s.regNo,
          name: s.name,
          semester: semester,
          status: status,
          remarks: remarks
        });
      }
    }

    return {
      semester,
      orderNumber,
      date: noticeDate,
      updates
    };
  }
}
