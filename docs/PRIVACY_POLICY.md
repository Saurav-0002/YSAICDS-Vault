# Privacy Policy & Data Protection Notice — YSAICDS Vault

**Version:** 2.0.0  
**Last Updated:** 2026-12-15  
**Application:** YSAICDS Vault (Web & Native Android Application)  
**Maintainer:** Saurav Sharma  
**Department Context:** Built for the Yogananda School of AI, Computer and Data Sciences (YSAICDS), Shoolini University

> **[REVIEW REQUIRED]:** Formal institutional Data Controller contact details, official institutional grievance email/office address, formal records retention schedules, and institutional policy sign-off must be reviewed and filled in by authorized YSAICDS / Shoolini University administrators prior to institutional policy publication.

---

## 1. Scope & Purpose

This notice describes how **YSAICDS Vault** collects, processes, stores, and protects information when used by authorized administrators, faculty members, administrative staff, read-only reviewers, and students across the Web application (`https://ysaicds-vault.vercel.app/`) and the Native Android application.

This document describes technical behavior as implemented in the software and does not claim third-party regulatory certifications (such as ISO 27001, SOC 2, or external compliance audits) unless independently verified and added during institutional review.

---

## 2. Information Processed

Depending on your assigned role and authorized departmental actions, the system stores and processes:

1. **Account & Authentication Data:**
   - Official email address (used for invitations and password recovery), login username (Employee ID / Registration Number / email), display name, role (`super_admin`, `dept_admin`, `faculty`, `staff`, `read_only`, or `student`), and account status (`active` / `inactive`).
   - Authentication credentials are managed exclusively by **Supabase Auth**. Plaintext passwords are **never** stored in the PostgreSQL database, Android local storage, browser local storage, or audit logs.
2. **Academic & Directory Records:**
   - **Students & PhD Scholars:** Registration Number, Roll Number, Name, Programme, Semester, Batch, Specialization, admission/status metadata, semester marks/progress entries, and supervisor/co-supervisor assignments.
   - **Faculty & Staff:** Employee/Faculty/Staff ID, Name, Designation, Department, Qualification, Faculty Type, Specialization, Official Email, Mobile Number, Office details, and profile photos.
3. **Uploaded Documents:**
   - PDF, Word, Excel, and image documents uploaded into student/PhD/faculty/staff/departmental categories, stored in the private Supabase Storage bucket `ysaicds-vault-documents`.
4. **Operational & Audit Logs:**
   - Notices, deadlines, tasks, and administrative audit events recorded in `public.activity_logs` (actor username/name, action code, timestamp, non-credential event details).

---

## 3. Authentication, Access Control & Data Isolation

- **Supabase Auth:** Session tokens are issued by Supabase Auth and stored securely by the official `@supabase/supabase-js` and `supabase-kt` SDKs.
- **Inactivity Timeout:** Both Web and Android clients automatically sign out inactive sessions after **15 minutes**.
- **PostgreSQL Row-Level Security (RLS):**
  - **Super Admin & Department Admin:** Access authorized departmental directories; only Super Admin can create/manage Super Admin accounts or inspect system audit logs.
  - **Faculty:** Can access only their own profile, faculty/staff directory, and **students/documents explicitly assigned to them** via `faculty_student_assignments`.
  - **Read-Only Users:** View and download authorized records only; cannot modify or delete data.
  - **Students:** Access strictly their own student record, supervision details, authorized documents, and department notices.
  - **Deactivated Accounts:** Setting an account to `inactive` immediately denies database/storage access via RLS (`current_app_role()` returns `NULL`) and blocks sign-in at the authentication layer.
- **Anti-Enumeration Protection:** Login and forgot-password endpoints (`auth-username-login`) avoid disclosing account existence or email addresses to unauthenticated callers.

---

## 4. Infrastructure & Third-Party Service Processing

Data is transmitted over HTTPS (`android:usesCleartextTraffic="false"` on Android) and processed through:
- **Supabase:** Hosted PostgreSQL database, Authentication, Edge Functions, and private Object Storage (`ysaicds-vault-documents`).
- **Vercel:** Static Web application hosting for `ysaicds-vault/`.

No advertising SDKs, analytics trackers, or third-party data brokers are integrated into either the Android or Web client. (Optional client-side AI OCR scanning on Web runs only if an administrator explicitly supplies their own client-side API key locally.)

---

## 5. Android Permissions

The Native Android application requests only minimal network permissions in `AndroidManifest.xml`:
- `android.permission.INTERNET` — Communicate securely over HTTPS with Supabase.
- `android.permission.ACCESS_NETWORK_STATE` — Detect offline/network conditions and display helpful connectivity status.

File uploads and exports use Android Storage Access Framework / `FileProvider` scoped URI sharing rather than broad storage permissions. Android system backup (`android:allowBackup="false"`) is disabled.

---

## 6. Data Retention, Deletion & Institutional Contact

- **Record Management:** Authorized administrators may edit or deactivate accounts (`delete_user` removes authentication credentials while preserving linked academic/directory records as required for academic traceability).
- **Institutional Data Controller & Privacy Inquiries:** **[REVIEW REQUIRED — Insert official YSAICDS / Shoolini University departmental administrator contact & retention schedule here before formal institutional distribution.]**
- **Technical Maintainer Inquiries:** Source code & issue reports can be tracked via [GitHub (`Saurav-0002/YSAICDS-Vault`)](https://github.com/Saurav-0002/YSAICDS-Vault).
