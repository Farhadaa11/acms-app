# ACMS Citizen Android — Phase 1 Technical Audit

**Audit Baseline:** Native Android Kotlin + Jetpack Compose (`namespace = "com.example"`, `applicationId = "com.aistudio.applet.kyluqn"`, `minSdk = 24`, `targetSdk = 36`, `compileSdk = 36.1`).
**Authoritative Backend Specification:** `public/assets/aistudio/mobile-fa_b081f591.md` (Laravel `/api` Backend).

---

## 1. Repository Architecture & Tech Stack
- **Language & UI:** 100% Kotlin + Jetpack Compose + Material 3 (`AcmsCitizenTheme`), `enableEdgeToEdge()`, RTL/LTR switching via `CompositionLocalProvider(LocalLayoutDirection)` for Dari (`fa-AF`), Pashto (`ps-AF`), and English (`en`).
- **State & Architecture:** MVVM (`LoginViewModel`, `ConsularServicesViewModel`) with `StateFlow` + `collectAsStateWithLifecycle()`, Constructor Injection (`AcmsAppContainer`), and Jetpack Navigation Compose (`MainActivity.kt` `NavHost`).
- **Networking & Serialization:** Retrofit `2.12.0`, OkHttp `4.10.0`, Moshi `1.15.2` (reflection + KSP codegen), Secrets Gradle Plugin (`ACMS_BASE_URL` in `.env` / `.env.example` -> `BuildConfig.ACMS_BASE_URL`).
- **Security & Storage:** `EncryptedSessionStore` (AndroidKeyStore `AES/GCM/NoPadding` over SharedPreferences for tokens, roles, and `deviceId`) + DataStore Preferences (`language`, `rememberMe`, `rememberedIdentifier`). `usesCleartextTraffic="false"` and `allowBackup="false"` in `AndroidManifest.xml`.
- **Testing:** Pure JVM JUnit 4 + Coroutines Test (`ExampleUnitTest.kt`, `AcmsSecurityAndAssetTest.kt`), plus Robolectric test files (blocked from running offline due to Maven artifact download restriction in container).

---

## 2. Completed Baseline Features
1. **Mobile Health Check (`GET /mobile/health`):** Working DTO, `SystemHealthRepository`, welcome screen live indicator.
2. **Core Mobile Login & Single-Flight Refresh (`POST /mobile/auth/login`, `POST /mobile/auth/mfa/verify`, `POST /mobile/auth/refresh`, `POST /mobile/auth/logout`, `POST /mobile/auth/logout-all`, `GET /mobile/auth/me`):** Working DTOs, mutex-protected single-flight token rotation, automatic `401` OkHttp `Authenticator` retry, strict active `CITIZEN` role check, and Keystore-encrypted token storage.
3. **Trilingual Localization & Branding:** Complete Dari (`fa-AF`), Pashto (`ps-AF`), English (`en`) auth/welcome UI with waving Afghan flag, official emblem, historical photography gallery, and attribution modal.
4. **Role-Based Access Guard (`AcmsRolePolicy`):** Domain guard isolating `CITIZEN` vs `FINANCE` / `STAFF` / `ADMIN` routes.

---

## 3. Conflicts & Breaking Divergences vs `mobile-fa.md`
1. **CRITICAL — Base URL Convention Conflict:**
   - **Existing Code:** `AcmsApiConfig.normalizeMobileBaseUrl()` and `.env.example` enforce trailing `/api/mobile/`, and `AuthApiService` / `AcmsApiService` declare paths like `health`, `auth/login`, `auth/me`.
   - **Authoritative Laravel Spec (`mobile-fa.md` Section 2):** `baseUrl` ends at `/api` (stored without trailing slash in config, e.g., `http://10.0.2.2:8000/api` for emulator dev, `https://.../api` for production). Mobile-channel routes are `mobile/health`, `mobile/auth/...`, `mobile/devices`, `mobile/messages`, while standard citizen routes sit directly under `/api/...` (`auth/...`, `account`, `services`, `requests`, `documents`, `invoices`, `pay`, `appointments`, `announcements`, `theme`, `v1/biometric/...`, `transfers`).
   - **Resolution:** Migrate `AcmsApiConfig` to normalize base URLs to `.../api` (and provide `.../api/` for Retrofit without ever duplicating `/api`), add `resolveServerUrl(relativePath)` for `/api/...` paths returned by backend responses, allow debug-only local dev URLs (`10.0.2.2`, `localhost`, `127.0.0.1`) via `debug/res/xml/network_security_config.xml` while strictly rejecting cleartext HTTP in release builds, and update `AuthApiService` / `AcmsApiService` paths to `mobile/...`.
2. **Legacy Unverified Auth Routes:**
   - `AuthApiService.forgotPassword` targets unverified `POST auth/forgot-password` instead of Laravel's 3-step `POST /auth/password-recovery/start`, `POST /auth/password-recovery/verify`, and `POST /auth/password-recovery/reset`.
   - `AuthApiService.completeFaceChallenge` (`auth/face-complete`) and `faceRequired` on `MobileAuthResponse` came from an earlier Next.js spec; `mobile-fa.md` documents `mfaRequired` on `/mobile/auth/login`. Retain backward-compatible optional fields carefully while aligning primary MFA flow to `mobile-fa.md`.
3. **Legacy Unverified Consular Routes:**
   - `ConsularRepository` calls unverified `POST services/applications` and `GET services/status/{trackingCode}` and uses a hardcoded static `ConsularServiceCatalog`.
   - Must be replaced by real Laravel endpoints: `GET /services` (with dynamic `formSchema` parsing + `requiredWhen` evaluation), `POST /requests` (with UUID `Idempotency-Key`), `GET /my/applications`, `GET /requests/progress`, `GET /requests/form`, `GET /passport/applications*`, `GET /documents*`, `POST /documents`, `GET /track`, `GET /tariffs`, `GET /rate`, `GET /verify`, `POST /complaints`.
4. **Registration Flow & Biometric Face Embedding Constraint:**
   - `AuthTab.REGISTER` currently renders a disabled 4-field preview returning `SimpleApiOutcome.ContractUnavailable`.
   - `mobile-fa.md` requires a 6-stage flow (`POST /auth/face/challenge`, 3x `POST /auth/face/step` for `FACE`/`YAW`/`PITCH` with 11-element `frames` and 128-d `descriptors`, `POST /auth/register` with `photo`, `photoDescriptor`, and `docDescriptor`, plus `POST /auth/email/resend` & `POST /auth/email/verify`).
   - **External Provider / Model Constraint:** The repository has no bundled 128-d face-embedding neural model (`FaceNet`/`InsightFace` TFLite) or ML Kit dependency, and the build container is offline. Per strict non-fabrication rules (`Never generate fake face descriptors`), the app must implement a clean `FaceDescriptorExtractor` / `CameraEvidenceCapture` boundary, real CameraX preview/capture (if cached) + Photo Picker gallery selection, and fail closed cleanly as `BLOCKED_BY_EXTERNAL_PROVIDER` with user guidance when no compatible native 128-d descriptor extractor is provisioned.

---

## 4. Missing Modules, Screens & Integrations
- **Phase 2 (Auth & Security):** `GET/DELETE /mobile/devices`, 3-step `/auth/password-recovery/*`, `/auth/phone-verification/*`, centralized Laravel error envelope parser (`message`, `error`, `code`, `errors`, `errorsList`, `blocked`, `requestId`, `Retry-After`).
- **Phase 3 (Registration):** Full Stage A–F UI & state (`face/challenge`, `face/step`, 17-field `/auth/register`, 3:4 photo validator & crop/preview, explicit consents, email OTP + cooldown).
- **Phase 4 (Profile & Family):** `/account` (`GET`, `PATCH` with `profileVersion`/`expectedUpdatedAt`), `/account/password`, `/account/identity-docs*`, `/face/photo/{userId}`, `/account/biometric`, `/messenger/link` (Rubika), `/account/household`, `/account/family*`.
- **Phase 5 (Services & Applications):** Dynamic `GET /services` schema renderer, `POST /requests` (idempotent), `GET /my/applications` (pagination + filters + `nextAction`), `/requests/progress`, `/requests/form`, `/passport/applications*`, `/documents*` (multipart 5 MiB max), `/tariffs`, `/rate`, `/track`, `/verify`, `/complaints`.
- **Phase 6 (Official Forms & Payments):** `/requests/official*` (photo crop 4:5, dynamic rows table, 400x160 strokes signature canvas, PDF generation/viewer), `/invoices*`, `/pay`, `/pay/manual*`, `/receipt`.
- **Phase 7 (Appointments, Communication, Biometrics & Transfers):** `/appointments*` (`slots`, `recommend`, `POST`, `PATCH`, `DELETE`, `slip`), `/mobile/messages`, `/announcements`, `/theme`, `/media/{mediaId}`, `/requests/verification/*`, `/v1/biometric/challenges*` (`face` 5MB / `phrase` 2MB PUT multipart, `202`/`pending_provider`), `/transfers`.

---

## 5. Security & Play Policy Findings
1. **No Host Check on Bearer Interceptor:** `AcmsAuthHeaderInterceptor` should verify the request host/origin matches the configured ACMS backend host before attaching `Authorization: Bearer` so relative/resolved URLs can never leak tokens to external domains.
2. **Error Body Parsing:** `AuthRepository` only parses `code`; must centralize full Laravel error envelope parsing (`message`, `error`, `code`, `errors`, `errorsList`, `blocked`, `requestId`, `Retry-After`) and guard against storing JSON error payloads when downloading binary files/images.
3. **Google Play Storage Compliance:** Media selection must exclusively use `ActivityResultContracts.PickVisualMedia` (zero-permission Photo Picker) and `ActivityResultContracts.GetContent` for PDFs; never declare `READ_EXTERNAL_STORAGE` or `READ_MEDIA_IMAGES` in `AndroidManifest.xml`.
4. **Device ID Isolation:** `mobile-fa.md` Section 2 notes `deviceId` is bound to the owner on the server; multi-account switching on one installation should store/map distinct `deviceId` values per account identifier safely inside `EncryptedSessionStore`.
