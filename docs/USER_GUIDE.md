# User Guide — YSAICDS Vault

Welcome to **YSAICDS Vault**, the department information and document management system for the **Yogananda School of AI, Computer and Data Sciences (YSAICDS)**, Shoolini University.

---

## 1. Signing In (Web & Android)

Both platforms share one Supabase Authentication backend:

| Role | Enter in Login Field | Example |
| :--- | :--- | :--- |
| **Super Admin** | Registered email or assigned username | `saurabhsharma7707@gmail.com` |
| **Department Admin** | Employee ID | `SU5001` |
| **Faculty** | Faculty ID / Employee ID | `SU5147` |
| **Staff** | Staff ID / Employee ID | `SU6201` |
| **Read Only** | Assigned username | `auditor_01` |
| **Student** | University Registration Number | `24BCA001` |

### Login Tips
- **Password Visibility:** Tap the eye icon inside the Password field to temporarily view/verify typed characters.
- **Forgot Password:** Click **Forgot Password?**, enter your Username, Employee ID, Registration Number, or Official Email, and check your registered official email inbox for the reset link.
- **Account Invitations:** Clicking a Supabase invitation or recovery email opens the Web app directly to a **Set Your Account Password** prompt. Once saved, the same password works on both Web and Android.
- **Session Timeout:** Sessions automatically expire after **15 minutes of inactivity** for security.

---

## 2. Dashboard & Navigation

- **Stats Cards:** Displays live counts for UG Students, PG Students, PhD Scholars, Faculty Members, Staff Members, and Stored Documents (scoped to your role's RLS permissions).
- **Global Search:** Quickly find authorized students, scholars, faculty, staff, or documents by Name, Registration Number, ID, or keyword.
- **Notices & Deadlines:** View departmental announcements and upcoming deadlines.
- **Theme Switch:** Toggle between Light and Dark modes at any time from the login card, top bar, or Android Settings screen.

---

## 3. UG & PG Student Management

- Navigate to **UG Students** or **PG Students**.
- Search by Registration Number, Name, Roll Number, or Programme; filter by Programme, Semester, Batch, or Status.
- Authorized roles (`Super Admin`, `Department Admin`) can add, edit, change status, import/export Excel sheets, and upload student documents.
- `Faculty` users see only students mapped to them; `Read Only` users have view and download access only.

---

## 4. PhD Scholar Management & 15-Category Vault

- Open **PhD Scholars** to view active and past scholars sorted by Registration Number seniority, plus faculty-wise scholar counts.
- Open any scholar profile to inspect Specialization, Research Supervisor, Co-Supervisor, semester-wise **PhD Marks**, and semester-wise **Progress Reports**.
- Upload, preview, print, download, or manage documents across the **15 official PhD Document Vault categories**:
  1. Guide & Committee Allocation Letter
  2. Synopsis Notice
  3. Synopsis Submission Letter
  4. Synopsis Approval Letter
  5. PhD Marks (Semester-wise)
  6. Progress Report (Every Semester)
  7. Pre-Thesis Notice
  8. Pre-Thesis Submission Letter
  9. Pre-Thesis Approval Letter
  10. Final Thesis Notice
  11. Final Thesis Submission Letter
  12. No Dues Form
  13. Fee Receipt
  14. Plagiarism Report
  15. Final Thesis Approval Letter

---

## 5. Faculty, Staff & Faculty–Student Mapping

- **Faculty Members:** View directory profiles (Designation, Department, Faculty Type, Qualification, Specialization, Contact, Office Details, Profile Photo, and PhD scholar count).
- **Faculty–Student Mapping:** Authorized admins can assign `research_supervisor`, `co_supervisor`, and `academic_assignment` relationships using `faculty_student_assignments`. Faculty accounts automatically gain RLS access to their assigned scholars' profiles and vault documents.
- **Staff Directory:** Manage or view administrative and technical staff records.

---

## 6. User Account Management (Super Admin & Authorized Dept Admin)

Open **Administration → System Users** (Web) or **Drawer / Settings → User Accounts** (Android):

1. **Create Account (`Faculty`, `Staff`, `Student`, `Read Only`, or admin roles for Super Admin):**
   - Select the desired role.
   - Optionally pick an existing Faculty, Staff, or Student record from the directory dropdown to auto-fill details and link the account without creating duplicate records.
   - **Login Username** auto-populates cleanly from the Employee ID or Registration Number.
   - Provide the **Official Email Address** (required for invitations and password recovery).
   - Choose **Set Initial Password Now** or **Send Official Invitation Email**.
2. **Manage Existing Accounts:**
   - **Search & Filter:** Filter by Name, Username, Employee ID, Reg No, Role, or Active/Inactive status.
   - **View / Edit Profile & Role:** Update contact details or authorized role (`Department Admin` cannot view, edit, or create `Super Admin` accounts).
   - **Activate / Deactivate:** Deactivating an account immediately blocks sign-in across both Web and Android.
   - **Invite / Password Reset:** Re-send invite instructions, send password reset email, or set a new password directly.
   - **Delete Login (`Super Admin` only):** Removes the authentication account while preserving underlying Student, Faculty, or Staff departmental records.

---

## 7. Student Vault Portal (Student Accounts)

When a student logs in using their **Registration Number**:
- Navigation opens directly to **My Student Vault Portal**.
- Displays the student's academic profile, linked supervision details, department notices, and authorized downloadable documents.
- Administrative directories, other students' records, global search, and edit/upload/delete controls remain strictly hidden and blocked by backend RLS.

---

## 8. Changing Your Own Password

- **Web:** Open your user badge in the bottom-left sidebar → **Change Password**.
- **Android:** Open **Settings** → **Change Password** (or **Send Password Reset Email**).
