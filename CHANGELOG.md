# Changelog

All notable changes to **YSAICDS Vault** (Web, Native Android, and Supabase Backend) are documented in this file.

## [2.0.0] - 2026-12-15

### Added
- **Cross-Platform User Management System:** Added full User Account Management on both Web (`ysaicds-vault/js/user-management.js`) and Android (`feature/users/*`), backed by the server-side `admin-user-management` Supabase Edge Function.
- **Username-Based Authentication:** Added `auth-username-login` Supabase Edge Function supporting login and password reset requests via **Employee ID / Faculty ID / Staff ID** (`SU5147`, `SU6201`, etc.), **Student Registration Number** (`24BCA001`), assigned username, or Super Admin email.
- **Student Login & Scoped Student Vault Portal:** Added `'student'` to `public.app_role`, updated RLS policies (`students`, `documents`, `faculty_student_assignments`, `app_settings` notices, and `storage.objects`), and added read-only `student_portal` (Web) and `StudentPortalScreen` (Android).
- **Native Android App Parity:** Complete Jetpack Compose Material 3 implementation covering Dashboard, UG/PG Students, PhD Scholars (15-category document vault, marks, progress reports, seniority ordering), Faculty Directory & `faculty_student_assignments` mapping, Staff Directory, Document Repository (`ysaicds-vault-documents`), Templates, Notices, Activity Logs, Global Search, Settings, Change Password, and User Management.
- **Android Branding & Adaptive Launcher Assets:** Added Android adaptive launcher icons (`mipmap-anydpi-v26`), branded `splash_background`, Compose session-restoration splash screen, and full About & Privacy dialog with maintainer/institutional context.
- **Documentation Suite:** Added `README.md`, `CHANGELOG.md`, `docs/INSTALLATION.md`, `docs/USER_GUIDE.md`, `docs/TECHNICAL_DOCUMENTATION.md`, and `docs/PRIVACY_POLICY.md`.

### Changed
- **Unified Versioning:** Aligned Web and Android application versions to `v2.0.0` (Android `versionCode = 2`, `versionName = "2.0.0"`).
- **Web Metadata & Branding:** Updated `ysaicds-vault/index.html` page title, favicon (`ysaicds-logo.jpg`), author/theme metadata, login footer, shell footer, and **About & Privacy** modal.
- **Web URL Recovery Support:** Enabled `detectSessionInUrl: true` in `ysaicds-vault/js/supabase.js` and added invite/recovery landing detection so invitation and password-reset email links prompt password setup directly.

### Security
- Enforced server-only login identifier resolution (`public.resolve_auth_profile` restricted to `service_role`).
- Enforced identical `HTTP 401` errors on invalid username or password and neutral `HTTP 200` messages on password reset requests to prevent enumeration.
- Enforced immediate deactivation blocking via Supabase Auth Admin ban duration alongside RLS `current_app_role()` checks.

## [1.0.0] - 2026-12-10

### Added
- **Supabase Cloud Migration:** Migrated Web data storage from browser IndexedDB/LocalStorage to Supabase PostgreSQL, Supabase Auth (`signInWithPassword`), private Supabase Storage (`ysaicds-vault-documents`), Row-Level Security policies, and `faculty_student_assignments`.
- **PhD Module Finalization:** Finalized 15-category PhD Document Vault, accurate Excel column mapping, semester marks/progress tracking, and Registration Number seniority sorting.
- **Login Password Visibility Toggle:** Added desktop & mobile Show/Hide Password toggle on the login screen.
- **Initial Android Release Baseline:** Created initial native Kotlin/Compose Android project structure under `android/` (`versionCode = 1`, `versionName = "1.0.0"`).
