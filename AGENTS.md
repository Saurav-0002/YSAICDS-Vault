---
description: Permanent update, testing, GitHub, and Vercel deployment workflow rules for YSAICDS Vault.
---

# YSAICDS Vault – Update & Deployment Rules

Follow these mandatory rules for every future change to **YSAICDS Vault** (`c:\Users\hp\Downloads\ysaicds-vault`):

1. **Preserve Core System & Modules:** Preserve all existing working features, database schema, Supabase integration (project `xtgoexpjjsgdxksmqwzs`), RLS policies, Storage bucket (`ysaicds-vault-documents`), PhD Module requirements (14 categories and existing module structure), and Excel import/export formats unless explicitly instructed otherwise.
2. **Implement Locally First:** Make requested changes in the local project (`ysaicds-vault/`).
3. **Test Locally Before Pushing:** Thoroughly test changes locally (syntax checks, unit/regression verification, and browser UI checks where applicable) and fix all errors before committing or pushing.
4. **Never Push Untested Work:** Never push incomplete, failing, or untested changes.
5. **Commit & Push to `main`:** Only after local tests pass, commit and push changes to the existing GitHub repository `Saurav-0002/YSAICDS-Vault` on the `main` branch (`ysaicds-vault/` source files only; exclude temporary local scripts/logs).
6. **Verify GitHub Push:** Confirm the `git push origin main` succeeds and verify the pushed commit SHA.
7. **Automatic Vercel Production Deployment:** Vercel project `ysaicds-vault` (`https://ysaicds-vault.vercel.app/`) is connected to `Saurav-0002/YSAICDS-Vault` (`main`) and automatically deploys pushes to `main`.
8. **Verify Vercel `READY` Status:** Before reporting completion, verify that the corresponding Vercel deployment for the pushed commit reaches `READY` status (and check the live production endpoint).
9. **Protect Production Data:** Never modify, seed, or delete Supabase production data unnecessarily (never delete `auth.users` or Super Admin `saurabhsharma7707@gmail.com`).
10. **Strict Secret Hygiene:** Never expose credentials, `service_role` keys, `sb_secret_*` keys, or database passwords in frontend code, commits, or responses; use only the Supabase publishable/anon key in client code.
11. **Honest Failure Reporting:** If a GitHub push or Vercel deployment fails, report the exact error and state instead of claiming success.
12. **Distinguish Deployment Stages:** In every response, clearly separate and label **local changes**, **GitHub-pushed changes**, and **successfully deployed production changes**.
