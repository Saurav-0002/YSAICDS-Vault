# Installation & Deployment Guide

This guide covers setting up **YSAICDS Vault** locally for development, configuring the Supabase backend, building the Native Android APK, and deploying the Web application to Vercel.

---

## 1. Prerequisites

### Web Application
- Modern web browser (Chrome, Edge, Firefox, Safari)
- Any local static HTTP server (e.g., PowerShell script, Python 3 `http.server`, or Node `serve`)
- Git

### Native Android Application
- **JDK 17** (Microsoft OpenJDK 17 recommended)
- **Android SDK 35** with Command-Line Tools (`platform-tools`, `build-tools;35.0.0`, `platforms;android-35`)
- Gradle Wrapper (`android/gradlew` / `android/gradlew.bat`, Gradle `8.13`)
- *(Optional)* Android device with USB Debugging enabled for `adb install`

### Backend & Hosting
- Existing **Supabase** project (`PostgreSQL`, `Auth`, `Storage`, `Edge Functions`)
- **Vercel** project linked to GitHub (`Saurav-0002/YSAICDS-Vault`, `main`)

---

## 2. Clone Repository

```bash
git clone https://github.com/Saurav-0002/YSAICDS-Vault.git
cd YSAICDS-Vault
```

---

## 3. Web Application Local Setup

The Web client is a zero-build ES Module Single-Page Application under `ysaicds-vault/`.

1. Serve `ysaicds-vault/` over HTTP (required for ES Modules):
   ```bash
   python -m http.server 8080 -d ysaicds-vault
   ```
   *(Or use your local static server on port `8080`.)*
2. Open `http://localhost:8080/`.
3. Public Supabase client settings (`SUPABASE_URL` and `SUPABASE_PUBLISHABLE_KEY`) reside in `ysaicds-vault/js/supabase.js`. **Never** place `service_role` keys or database passwords in any file inside `ysaicds-vault/`.

---

## 4. Supabase Backend Setup

Migrations and Edge Functions live in `supabase/`:

1. **Apply Database Migrations (in order):**
   - `supabase/migrations/20261214170000_add_student_app_role.sql` — Adds `'student'` to `public.app_role`.
   - `supabase/migrations/20261214170001_user_management_username_auth.sql` — Extends `public.profiles`, adds uniqueness indexes, creates `current_student_reg_no()`, `current_faculty_id()`, `resolve_auth_profile(text)`, and updates RLS policies.
2. **Deploy Edge Functions:**
   - `supabase/functions/auth-username-login/index.ts` (`verify_jwt: false`)
   - `supabase/functions/admin-user-management/index.ts` (`verify_jwt: false`, verifies JWT & active `super_admin`/`dept_admin` role internally via Supabase Auth Admin API)
3. **Storage Bucket:**
   - Ensure private bucket `ysaicds-vault-documents` exists (remain private, never public) with RLS policies on `storage.objects`.

---

## 5. Android SDK & APK Build Instructions

1. Configure `android/local.properties` (never committed to Git):
   ```bash
   cp android/local.properties.example android/local.properties
   ```
   Set `sdk.dir` inside `android/local.properties`, e.g.:
   ```properties
   sdk.dir=C:\\android-sdk
   ```
   Public Supabase client config defaults to the production project in `android/app/build.gradle.kts` (`SUPABASE_URL`, `SUPABASE_PUBLISHABLE_KEY`), or can be overridden via `local.properties` or environment variables.

2. Set environment variables (Windows PowerShell example):
   ```powershell
   $env:JAVA_HOME = 'C:\tools\jdk-17'
   $env:ANDROID_HOME = 'C:\android-sdk'
   $env:Path = 'C:\tools\jdk-17\bin;C:\android-sdk\platform-tools;' + $env:Path
   ```

3. Run unit tests & build Debug APK:
   ```powershell
   cd android
   .\gradlew.bat :app:testDebugUnitTest :app:assembleDebug
   ```
   Debug APK output:
   `android/app/build/outputs/apk/debug/app-debug.apk`

4. Configure Release Signing (keep private, never commit):
   - Place your `.jks` keystore at `android/ysaicds-release.jks`.
   - Create `android/keystore.properties` from `android/keystore.properties.example`:
     ```properties
     storeFile=ysaicds-release.jks
     storePassword=YOUR_STORE_PASSWORD
     keyAlias=ysaicds-vault-release
     keyPassword=YOUR_KEY_PASSWORD
     ```
   - *(Alternative)* Supply environment variables: `YSAICDS_KEYSTORE_PATH`, `YSAICDS_KEYSTORE_PASSWORD`, `YSAICDS_KEY_ALIAS`, `YSAICDS_KEY_PASSWORD`.

5. Build & verify Signed Release APK:
   ```powershell
   .\gradlew.bat :app:assembleRelease
   C:\android-sdk\build-tools\35.0.0\apksigner.bat verify --verbose --print-certs app\build\outputs\apk\release\app-release.apk
   ```
   Install on a USB-connected Android device:
   ```powershell
   adb install -r app\build\outputs\apk\release\app-release.apk
   ```

---

## 6. Vercel Web Production Deployment

- Vercel project `ysaicds-vault` is connected to `Saurav-0002/YSAICDS-Vault` (`main`).
- Pushing verified changes to `main` automatically deploys the updated `ysaicds-vault/` frontend to `https://ysaicds-vault.vercel.app/`.
- Verify the Vercel deployment state reaches `READY` and confirm HTTP `200` on `https://ysaicds-vault.vercel.app/` before announcing release completion.
