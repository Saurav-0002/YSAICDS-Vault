# Technical Documentation — YSAICDS Vault

## 1. Architecture Summary

YSAICDS Vault uses a single multi-tenant-style Supabase backend shared identically by:
1. **Web Client (`ysaicds-vault/`):** Static ES-module SPA hosted on Vercel (`https://ysaicds-vault.vercel.app/`).
2. **Native Android Client (`android/`):** Kotlin `2.2.0` + Jetpack Compose MVVM + Repository application using `supabase-kt` (`3.2.2`) and direct Edge Function HTTP calls (`EdgeFunctionClient`).

All client applications possess only `SUPABASE_URL` and `SUPABASE_PUBLISHABLE_KEY`. Privileged auth operations execute strictly inside Supabase Edge Functions using `SUPABASE_SERVICE_ROLE_KEY` injected at runtime.

---

## 2. Database Schema (`public`)

### Enum `public.app_role`
Values: `'super_admin'`, `'dept_admin'`, `'faculty'`, `'staff'`, `'read_only'`, `'student'`.

### Tables Overview
- **`public.profiles`**: `id` (UUID PK matching `auth.users.id`), `email`, `full_name`, `role` (`app_role`), `status` (`active`/`inactive`), `username`, `employee_id`, `linked_faculty_id` (FK → `faculty.faculty_id`), `linked_staff_id` (FK → `staff.staff_id`), `linked_student_reg_no` (FK → `students.reg_no`), `department`, `designation`, `mobile`, `qualification`, `faculty_type`, `specialization`, `invited_at`, `last_password_reset_at`, `created_by`, `created_at`, `updated_at`.
  - Unique partial indexes enforce case-insensitive uniqueness on non-empty `username`, `employee_id`, and 1-to-1 binding for `linked_faculty_id`, `linked_staff_id`, `linked_student_reg_no`.
- **`public.students`**: `reg_no` (PK), `roll_no`, `name`, `student_type` (`UG`/`PG`/`PhD`), `programme`, `semester`, `batch`, `mobile`, `email`, `admission_date`, `status`, `profile_data` (`jsonb`), `created_at`, `updated_at`.
- **`public.faculty`**: `faculty_id` (PK), `name`, `email`, `designation`, `department`, `status`, `profile_data` (`jsonb`), `created_at`, `updated_at`.
- **`public.staff`**: `staff_id` (PK), `name`, `email`, `designation`, `department`, `status`, `profile_data` (`jsonb`), `created_at`, `updated_at`.
- **`public.faculty_student_assignments`**: `id` (UUID PK), `student_reg_no`, `faculty_id`, `faculty_user_id`, `faculty_email`, `assignment_type` (`research_supervisor` | `co_supervisor` | `academic_assignment`), `notes`, `assigned_by`, `created_at`, `updated_at`.
- **`public.documents`**: `doc_id` (PK), `student_reg_no`, `faculty_id`, `staff_id`, `file_name`, `storage_path`, `bucket_name`, `category`, `mime_type`, `file_size`, `uploaded_by`, `metadata` (`jsonb`), `created_at`.
- **`public.templates`**: `template_id` (PK), `name`, `category`, `storage_path`, `content` (`jsonb`), `is_active`, `created_at`, `updated_at`.
- **`public.app_settings`**: Key-value store (`notices`, `tasks`, `deadlines`, `excel_template_*`).
- **`public.activity_logs`**: `id`, `user_id`, `username`, `user_name`, `action`, `details`, `created_at`.

---

## 3. SQL Security Helpers & Row-Level Security (RLS)

- `public.current_app_role()` returns the caller's `role` ONLY when `profiles.id = auth.uid()` and `profiles.status = 'active'`, otherwise `NULL`.
- `public.current_student_reg_no()` returns `linked_student_reg_no` ONLY for active `'student'` users.
- `public.current_faculty_id()` returns `linked_faculty_id` ONLY for active `'faculty'` users.
- `public.resolve_auth_profile(p_identifier text)` is `SECURITY DEFINER`, with `EXECUTE` revoked from `PUBLIC`, `anon`, and `authenticated`, and granted exclusively to `service_role`.
- **`students`, `documents`, `faculty_student_assignments`, `storage.objects` (`ysaicds-vault-documents`):**
  - `super_admin`, `dept_admin`, `staff`, `read_only`: full authorized read access (`super_admin` / `dept_admin` write access; `faculty`/`staff` upload capability where permitted).
  - `faculty`: scoped strictly to rows/files linked via `faculty_student_assignments` (`faculty_user_id = auth.uid()`, `faculty_id = current_faculty_id()`, or email match).
  - `student`: scoped strictly to `reg_no = current_student_reg_no()`, `student_reg_no = current_student_reg_no()`, storage objects under `students/<reg_no>/...`, and `app_settings` key `'notices'`. Denied access to `faculty`, `staff`, `templates`, `activity_logs`, and other students.

---

## 4. Supabase Edge Functions

### `auth-username-login`
- **`POST` `{ action: "login", identifier, password }`:** Resolves `identifier` against `username`, `email`, `employee_id`, `linked_student_reg_no`, `linked_faculty_id`, or `linked_staff_id` via `resolve_auth_profile`; authenticates password using Supabase Auth; verifies `status === 'active'`; returns Auth session tokens + profile. Invalid username or password identically returns `HTTP 401`.
- **`POST` `{ action: "request_password_reset", identifier, redirectTo }`:** Dispatches `resetPasswordForEmail` when an active matching profile exists and always returns a neutral `HTTP 200` confirmation.

### `admin-user-management`
Authenticates caller Bearer JWT via `adminClient.auth.getUser(jwt)` and verifies active `super_admin` or `dept_admin` profile before executing:
- `list_users` (filters out `super_admin` rows for `dept_admin`)
- `create_user` (role validation, duplicate checks, directory auto-sync, `auth.admin.createUser` / `inviteUserByEmail`, rollback on profile failure, audit log)
- `update_user` (protects primary Super Admin and prevents privilege escalation or self-lockout)
- `toggle_status` (`ban_duration: '876000h'` / `'none'` synced with `profiles.status`)
- `send_invite` / `send_password_reset` / `set_password`
- `delete_user` (`super_admin` only; removes `auth.users` + `profiles` while preserving directory records)

---

## 5. Android Architecture (`edu.shoolini.ysaicds.vault`)

- **UI Layer:** Jetpack Compose Material 3 (`LoginScreen`, `VaultMainShell`, `DashboardScreen`, `StudentManagementScreen`, `StudentPortalScreen`, `PhdManagementScreen`, `FacultyManagementScreen`, `StaffManagementScreen`, `DocumentRepositoryScreen`, `UserManagementScreen`, `SettingsScreen`, `OperationsScreens`).
- **State Layer:** Unidirectional `StateFlow` ViewModels (`LoginViewModel`, `DashboardViewModel`, `StudentManagementViewModel`, `StudentPortalViewModel`, `PhdManagementViewModel`, `FacultyManagementViewModel`, `StaffManagementViewModel`, `DocumentRepositoryViewModel`, `OperationsViewModel`, `UserManagementViewModel`).
- **Data Layer:** Repositories (`SupabaseAuthRepository`, `SupabaseUserManagementRepository`, `StudentRepository`, `PhdRepository`, `FacultyStaffRepository`, `DocumentVaultRepository`, `DashboardRepository`, `OperationsRepository`) + `SupabaseClientProvider` + `EdgeFunctionClient`.
- **RBAC Enforcement:** `AppRole` + `RoleNavigationPolicy` (`VaultDestination.kt`) align client navigation and button controls with PostgreSQL RLS.
