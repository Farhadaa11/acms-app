# ACMS Android Release & CI/CD Guide

## 1. Build Configuration Summary
- **Application ID:** `com.aistudio.applet.kyluqn`
- **Version:** `versionCode = 1`, `versionName = "1.0"` (`app/build.gradle.kts`)
- **Min / Target / Compile SDK:** `24` / `36` / `36.1`
- **Signing Configurations (`app/build.gradle.kts`):**
  - `debug`: Uses `${rootDir}/debug.keystore` (`debug.keystore.base64` decoded automatically if absent).
  - `release`: Reads `KEYSTORE_PATH` (default `${rootDir}/my-upload-key.jks`), `STORE_PASSWORD`, `KEY_PASSWORD`, and `keyAlias = "upload"`.
  - **Constraint:** Never modify `signingConfigs` in `app/build.gradle.kts` or alter `debug.keystore` / `debug.keystore.base64`.

## 2. Backend URL & Secrets Configuration
- `BuildConfig.ACMS_API_BASE_URL` is provided by the **Secrets Gradle Plugin** reading `.env` (fallback `.env.example`, where `ACMS_API_BASE_URL=UNCONFIGURED`).
- Do **not** hardcode API URLs in `app/build.gradle.kts` or Kotlin source files, and do **not** use `local.properties` for secrets.
- In AI Studio, configure `ACMS_API_BASE_URL` (for example `https://<verified-acms-host>/`) in the **Secrets** panel.
- In GitHub Actions, configure repository/environment Secrets:
  - `ACMS_API_BASE_URL` (must start with `https://`)
  - `ACMS_UPLOAD_KEYSTORE_BASE64` (base64-encoded PKCS12/JKS upload keystore with alias `upload`)
  - `ACMS_STORE_PASSWORD`
  - `ACMS_KEY_PASSWORD`

## 3. Hardened GitHub Actions Workflow (`.github/workflows/build-apk.yml`)
1. **`ci-verify` (automatic on `push`/`pull_request` to `main`/`master` and `workflow_dispatch`):**
   - Runs `./gradlew :app:testDebugUnitTest :app:lintDebug :app:assembleDebug`.
   - Uploads `app-debug.apk`, test HTML/XML reports, and Android Lint reports strictly as temporary workflow artifacts (`retention-days: 14`).
   - Never publishes a debug-signed APK to GitHub Releases.
2. **`release-apk` (strictly gated `workflow_dispatch`):**
   - Requires `needs: ci-verify` and manual input `confirm_release == 'APPROVE'`.
   - Fails fast if any signing secret is missing or `ACMS_API_BASE_URL` is not `https://`.
   - Writes `.env` and `my-upload-key.jks` with `chmod 600`, executes `./gradlew :app:assembleRelease`, stages `ACMS-Citizen-<tag>.apk` + `.sha256` checksum, and deletes temporary `.env` and keystore files in an `if: always()` step.
   - Creates a **draft** GitHub Release (`draft: true`, `prerelease: true`) so an engineer must inspect and publish manually.

## 4. Pre-Release Checklist (Currently Pending Production Readiness)
- [ ] Verify all `/api/mobile/*` endpoints and DTO contracts against `ACMS-STAGE64.28`.
- [ ] Configure real HTTPS `ACMS_API_BASE_URL` and verify live integration tests.
- [ ] Run `./gradlew :app:assembleRelease` with real upload keystore and verify ProGuard/R8 rules (`app/proguard-rules.pro`); consider enabling `isMinifyEnabled = true` after verification.
- [ ] Remove or replace legacy debug-signed `assets/ACMS-Citizen.apk` before public distribution so users never mistake a debug build for a production release.
- [ ] Confirm Play Policy compliance when CameraX / Photo Picker permissions are added in future milestones (use `ActivityResultContracts.PickVisualMedia` instead of `READ_MEDIA_*` permissions).
