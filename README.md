<p align="center">
  <img src="ysaicds-vault/images/ysaicds-logo.jpg" alt="YSAICDS Vault Logo" width="110" />
</p>

<h1 align="center">YSAICDS Vault</h1>

<p align="center">
  <strong>Department Information &amp; Document Management System</strong><br />
  Built for the <strong>Yogananda School of AI, Computer and Data Sciences (YSAICDS)</strong>, Shoolini University<br />
  Independently maintained by <strong>Saurav Sharma</strong>
</p>

<p align="center">
  <img src="https://img.shields.io/badge/Version-v2.0.0-0f766e?style=flat-square" alt="Version v2.0.0" />
  <img src="https://img.shields.io/badge/Android-Kotlin%20%2B%20Jetpack%20Compose-1e3a8a?style=flat-square" alt="Android Kotlin Jetpack Compose" />
  <img src="https://img.shields.io/badge/Web-HTML%20%2F%20CSS%20%2F%20JS%20ES%20Modules-0369a1?style=flat-square" alt="Web App" />
  <img src="https://img.shields.io/badge/Backend-Supabase%20PostgreSQL%20%2B%20RLS-3ecf8e?style=flat-square" alt="Supabase Backend" />
  <img src="https://img.shields.io/badge/Hosting-Vercel-111827?style=flat-square" alt="Vercel Hosting" />
</p>

---

## Table of Contents

1. [Project Overview & Objectives](#project-overview--objectives)
2. [Key Features & Modules](#key-features--modules)
3. [PhD Scholar Management & 15-Category Vault](#phd-scholar-management--15-category-vault)
4. [Authentication, Username Login & Role-Based Access](#authentication-username-login--role-based-access)
5. [System Architecture](#system-architecture)
6. [Technology Stack](#technology-stack)
7. [Repository Structure](#repository-structure)
8. [Installation & Setup](#installation--setup)
9. [Android APK Build & Signing](#android-apk-build--signing)
10. [Web Deployment (Vercel)](#web-deployment-vercel)
11. [Security & Data Protection](#security--data-protection)
12. [Screenshots](#screenshots)
13. [Version, Maintainer & Support](#version-maintainer--support)
14. [Documentation Index](#documentation-index)

---

## Project Overview & Objectives

**YSAICDS Vault** is a dual-platform (Native Android + Web) academic records and document vault system designed for the departmental workflows of the **Yogananda School of AI, Computer and Data Sciences (YSAICDS)** at **Shoolini University**.

Both the Web application (`https://ysaicds-vault.vercel.app/`) and the Native Android application share a **single unified Supabase backend** (PostgreSQL with Row-Level Security, Supabase Authentication, Edge Functions, and private Cloud Storage), ensuring real-time data and credential synchronization across desktop browsers and mobile devices.

### Core Objectives
- Centralize UG students, PG students, PhD research scholars, faculty members, and administrative staff directories.
- Maintain a structured, role-scoped document repository backed by private cloud object storage.
- Support PhD research lifecycle tracking, RGC/RAC committee records, seniority sorting by Registration Number, semester-wise progress reports, and semester-wise marks.
- Enforce server-authoritative access control via PostgreSQL Row-Level Security (RLS) and server-side Edge Functions.
- Enable **username-based cross-platform login** (Employee ID for Faculty/Staff and Registration Number for Students) alongside centralized user management.

---

## Key Features & Modules

| Module | Capabilities | Platforms |
| :--- | :--- | :--- |
| **Live Dashboard** | Live PostgreSQL metrics (UG, PG, PhD, Faculty, Staff, Documents), student distribution analytics, department notices, recent activity, global search | Web & Android |
| **UG & PG Student Management** | Paginated directory, search & programme/semester/batch/status filters, add/edit/view student profiles, status updates, Excel import/export, student document vault | Web & Android |
| **PhD Scholar Management** | Registration Number seniority sorting, supervisor/co-supervisor breakdown, faculty-wise scholar counts, active & past scholars, 15-category vault, marks & progress reports, Excel import/export | Web & Android |
| **Faculty Directory & Mapping** | Faculty directory, search & designation/department/type filters, profile photos, `faculty_student_assignments` mapping (`research_supervisor`, `co_supervisor`, `academic_assignment`), PhD counts | Web & Android |
| **Staff Directory** | Searchable administrative/technical staff records, profiles, document attachments, status management | Web & Android |
| **Document Repository & Storage** | Private `ysaicds-vault-documents` bucket uploads (PDF, DOC, DOCX, XLS, XLSX, JPG, JPEG, PNG), signed URLs, in-app preview, download, print, authorized deletion | Web & Android |
| **Templates, Notices & Activity Logs** | Department certificate/notice templates (preserving logos/formatting), Excel templates, notices & announcements, unread indicators, audit trail (`activity_logs`) | Web & Android |
| **User Account Management** | Server-side creation/management of Faculty, Staff, Student, Department Admin, Read-Only & Super Admin accounts, directory auto-linking, role edits, activation/deactivation, invites & resets | Web & Android |
| **Student Vault Portal** | Scoped self-service portal where logged-in students view only their own academic profile, supervision metadata, notices, and downloadable documents | Web & Android |
| **Excel Engine & Printing** | Schema-aligned `.xlsx` / `.xls` import/export workflows and printable official templates/documents | Web & Android |

---

## PhD Scholar Management & 15-Category Vault

The PhD Scholar Management module preserves the complete departmental structure, Registration Number seniority ordering, active/past scholar tracking, supervisor/co-supervisor linkage, and **all 15 document categories**:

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

## Authentication, Username Login & Role-Based Access

### Username-Based Login Matrix

Users created on either the Web app or the Android app can sign in on both platforms with identical credentials:

| User Type | Login Identifier | Directory Link |
| :--- | :--- | :--- |
| **Super Admin** | Existing Super Admin email or assigned username | `public.profiles` |
| **Department Admin** | Assigned **Employee ID** | Optional `faculty` / `staff` link |
| **Faculty** | **Faculty ID / Employee ID** (e.g., `SU5147`) | Linked to `public.faculty` |
| **Staff** | **Staff ID / Employee ID** (e.g., `SU6201`) | Linked to `public.staff` |
| **Read Only** | Assigned username | `public.profiles` |
| **Student** | **Registration Number** (e.g., `24BCA001`) | Linked to existing `public.students` |

### Application Roles & Permissions

YSAICDS Vault enforces permissions across five core operational roles plus Student self-service access:

| Role | Wire Value | Access Scope |
| :--- | :--- | :--- |
| **Super Admin** | `super_admin` | Full system administration, all User Management (including creating/managing admins), Audit Logs, Backups, all directories, documents, and settings |
| **Department Admin** | `dept_admin` | Departmental student/faculty/staff/document management, notices/templates, and scoped account management (cannot create, edit, or promote `super_admin`) |
| **Faculty** | `faculty` | Faculty & Staff directory listing, own profile, and **only assigned students & assigned PhD scholars/documents** (`faculty_student_assignments` + RLS) |
| **Staff** | `staff` | Authorized administrative records, student/faculty/staff directories, notices, templates, and authorized document uploads |
| **Read Only** | `read_only` | View and download authorized directories and documents only; no create, edit, delete, or upload permissions |
| **Student** *(Account Login)* | `student` | Scoped exclusively to their own `student_portal` (`reg_no` match), viewing/downloading their own profile, supervision details, documents, and notices |

---

## System Architecture

```text
+-----------------------------------+      +------------------------------------+
|       Web Application (SPA)       |      |     Native Android App (Kotlin)    |
|  HTML5 / CSS3 / Vanilla JS (ESM)  |      |   Jetpack Compose / Material 3     |
|    Hosted on Vercel (Static)      |      |    MVVM + Repository Pattern       |
+-----------------+-----------------+      +-----------------+------------------+
                  |                                          |
                  +--------------------+---------------------+
                                       | HTTPS (Publishable Key + User JWT)
                                       v
+-------------------------------------------------------------------------------+
|                          Supabase Cloud Backend                               |
|                                                                               |
|  +----------------------------------+  +-----------------------------------+  |
|  | Edge Function:                   |  | Edge Function:                    |  |
|  | `auth-username-login`            |  | `admin-user-management`           |  |
|  | - Server-side ID -> Email lookup |  | - JWT & Super/Dept Admin check    |  |
|  | - Anti-enumeration 401/200       |  | - Auth Admin user CRUD / invites  |  |
|  +----------------+-----------------+  +-----------------+-----------------+  |
|                   |                                      |                    |
|                   v                                      v                    |
|  +-------------------------------------------------------------------------+  |
|  | Supabase Auth + PostgreSQL Database (Row-Level Security Enforced)       |  |
|  | `profiles` | `students` | `faculty` | `staff` | `documents`             |  |
|  | `faculty_student_assignments` | `templates` | `activity_logs`           |  |
|  +-------------------------------------------------------------------------+  |
|                                       |                                       |
|                                       v                                       |
|  +-------------------------------------------------------------------------+  |
|  | Private Supabase Storage Bucket: `ysaicds-vault-documents`              |  |
|  | Signed URL downloads & RLS-scoped object access                         |  |
|  +-------------------------------------------------------------------------+  |
+-------------------------------------------------------------------------------+
```

---

## Technology Stack

- **Android App:** Kotlin `2.2.0`, Jetpack Compose (BOM `2025.05.00`), Material 3, Navigation Compose, Coroutines & StateFlow, `supabase-kt` (`3.2.2`: `auth-kt`, `postgrest-kt`, `storage-kt`), Ktor Android engine, Android Gradle Plugin `8.13.2`, Min SDK `26` (Android 8.0), Target/Compile SDK `35`, JDK `17`.
- **Web App:** Semantic HTML5, custom CSS3 with light/dark theming, Modular Vanilla JavaScript (ES Modules), `@supabase/supabase-js` v2, PDF.js, Font Awesome.
- **Backend:** Supabase PostgreSQL, Row-Level Security (RLS), Supabase Authentication, Private Storage (`ysaicds-vault-documents`), Deno TypeScript Edge Functions (`auth-username-login`, `admin-user-management`).
- **Web Hosting & CI/CD:** GitHub (`Saurav-0002/YSAICDS-Vault`, `main`) → Automatic Vercel production deployments (`https://ysaicds-vault.vercel.app/`).

---

## Repository Structure

```text
YSAICDS-Vault/
├── README.md
├── CHANGELOG.md
├── AGENTS.md
├── docs/
│   ├── INSTALLATION.md
│   ├── USER_GUIDE.md
│   ├── TECHNICAL_DOCUMENTATION.md
│   └── PRIVACY_POLICY.md
├── ysaicds-vault/                    # Web Single-Page Application (Vercel root)
│   ├── index.html
│   ├── css/
│   ├── images/
│   └── js/
│       ├── app.js                    # Router & session lifecycle controller
│       ├── auth.js                   # Supabase Auth, RBAC & username login client
│       ├── db.js                     # PostgreSQL CRUD & Edge Function wrappers
│       ├── excel.js                  # Excel import/export engine
│       ├── phd-classifier.js         # PhD document classification & slot mapping
│       ├── storage.js                # Private Supabase Storage operations
│       ├── supabase.js               # Public Supabase client & Edge Function caller
│       ├── ui.js                     # Page renderers & modal system
│       └── user-management.js        # User Account Management & Student Portal UI
├── android/                          # Native Kotlin + Jetpack Compose Android App
│   ├── app/
│   │   ├── build.gradle.kts
│   │   ├── src/main/java/edu/shoolini/ysaicds/vault/
│   │   │   ├── core/                 # Models, Supabase provider, Excel & file utils
│   │   │   ├── data/repository/      # Repositories (Auth, Students, PhD, Faculty/Staff, Users)
│   │   │   ├── feature/              # Feature UI & ViewModels
│   │   │   └── ui/                   # Navigation shell, routes, settings, theme
│   │   └── src/test/                 # JVM unit tests (52 tests across 15 suites)
│   ├── local.properties.example
│   └── keystore.properties.example
└── supabase/                         # Backend migrations & Edge Functions
    ├── migrations/
    └── functions/
        ├── auth-username-login/
        └── admin-user-management/
```

---

## Installation & Setup

Detailed setup instructions are available in [docs/INSTALLATION.md](docs/INSTALLATION.md). Quick overview:

1. **Clone the repository:**
   ```bash
   git clone https://github.com/Saurav-0002/YSAICDS-Vault.git
   cd YSAICDS-Vault
   ```
2. **Run Web App locally:**
   Serve `ysaicds-vault/` over any static HTTP server (for example `python -m http.server 8080 -d ysaicds-vault` or `npx serve ysaicds-vault`) and open `http://localhost:8080/`.
3. **Configure Supabase Backend:**
   Ensure migrations in `supabase/migrations/` and Edge Functions in `supabase/functions/` are deployed to the linked Supabase project (already live on `xtgoexpjjsgdxksmqwzs` for production).

---

## Android APK Build & Signing

From the `android/` directory (requires **JDK 17** and **Android SDK 35**):

1. Copy `android/local.properties.example` to `android/local.properties` and set `sdk.dir` to your local Android SDK path (already gitignored).
2. Run unit tests and build the Debug APK:
   ```bash
   cd android
   ./gradlew :app:testDebugUnitTest :app:assembleDebug
   ```
   Output: `android/app/build/outputs/apk/debug/app-debug.apk`.
3. For a signed Release APK, copy `android/keystore.properties.example` to `android/keystore.properties` (never commit `.jks` or `keystore.properties`) or pass `YSAICDS_KEYSTORE_*` environment variables, then run:
   ```bash
   ./gradlew :app:assembleRelease
   ```
   Output: `android/app/build/outputs/apk/release/app-release.apk`.

---

## Web Deployment (Vercel)

- Production Web Hosting: **Vercel** (`https://ysaicds-vault.vercel.app/`)
- Connected Repository: `Saurav-0002/YSAICDS-Vault` (`main` branch)
- Every verified push to `main` triggers an automatic Vercel production build and deployment.
- Web client code uses only the public Supabase URL and publishable client key (`ysaicds-vault/js/supabase.js`).

---

## Security & Data Protection

- **Server-Authoritative RLS:** Every table in `public` and private Storage bucket `ysaicds-vault-documents` enforces PostgreSQL Row-Level Security based on `auth.uid()` and active profile status (`current_app_role()`).
- **Deactivated Accounts Blocked Immediately:** Inactive accounts (`status <> 'active'`) are banned via Supabase Auth Admin (`ban_duration`) during deactivation and blocked by `current_app_role()` returning `NULL` across all database/storage policies.
- **Anti-Enumeration Login:** `auth-username-login` returns identical `HTTP 401` errors for invalid usernames or wrong passwords and neutral `HTTP 200` responses for password reset requests without disclosing account emails.
- **Zero Client Secrets:** `service_role` keys, database passwords, and release signing keystores are never stored in client code or committed to Git.
- **Inactivity Session Guard:** Both Web and Android enforce a 15-minute inactivity session timeout alongside Supabase Auth token lifecycle validation.

For complete details, see [docs/PRIVACY_POLICY.md](docs/PRIVACY_POLICY.md).

---

## Screenshots

| View | Preview / Status |
| :--- | :--- |
| **Web Login UI (Desktop)** | Verified in browser (`Username / Employee ID / Registration Number`, password visibility toggle, Forgot Password modal) |
| **Web Admin Dashboard & User Management** | `[Screenshot placeholder: capture authenticated desktop dashboard & admin_users modal after sign-in]` |
| **Web PhD 15-Category Vault** | `[Screenshot placeholder: capture PhD Scholar Profile & 15 document categories]` |
| **Android Login & Navigation Shell** | `[Screenshot placeholder: capture Android LoginScreen & VaultMainShell from physical device]` |
| **Android User Management & Student Portal** | `[Screenshot placeholder: capture Android UserManagementScreen & StudentPortalScreen]` |

---

## Version, Maintainer & Support

- **Current Unified Version:** `v2.0.0` (Android `versionName = "2.0.0"`, `versionCode = 2`; Web `v2.0.0`)
- **Project Maintainer:** Saurav Sharma
- **Departmental Context:** Built for the Yogananda School of AI, Computer and Data Sciences (YSAICDS), Shoolini University
- **Disclaimer:** This software is maintained independently by **Saurav Sharma** for departmental document and academic record workflows; it does not imply formal institutional ownership, legal warranty, or official institutional endorsement outside authorized departmental deployment.
- **Repository & Issue Tracking:** [https://github.com/Saurav-0002/YSAICDS-Vault](https://github.com/Saurav-0002/YSAICDS-Vault)

---

## Documentation Index

- [CHANGELOG.md](CHANGELOG.md) — Version history and release notes
- [docs/INSTALLATION.md](docs/INSTALLATION.md) — Local development, Supabase, Android SDK, and Vercel deployment guide
- [docs/USER_GUIDE.md](docs/USER_GUIDE.md) — Role-based operational manual for Web and Android users
- [docs/TECHNICAL_DOCUMENTATION.md](docs/TECHNICAL_DOCUMENTATION.md) — Database schema, RLS policies, Edge Function contracts, and mobile/web architecture
- [docs/PRIVACY_POLICY.md](docs/PRIVACY_POLICY.md) — Data handling, authentication, storage security, and review items
