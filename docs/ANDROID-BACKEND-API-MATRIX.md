# ACMS Android–Backend API Compatibility Matrix

## 1. Environment & Contract Boundary Notice
- **Authoritative Backend Source (`C:\Users\PC\Desktop\New folder\ACMS-STAGE64.28` & `docs/ACMS-WEB-KOTLIN-UNIFIED-BACKEND-COMPATIBILITY-AUDIT.md`)** is **not present** in this container.
- Consequently, exact backend route paths, HTTP methods, request/response JSON schemas, and MFA/refresh/upload contracts **cannot be verified directly** and must **never** be guessed or fabricated.
- Fictional `/v1/` URLs (`https://acms-api.mfa.gov.af/v1/`) have been removed from `app/build.gradle.kts` and tests. Backend base URL is configured via `ACMS_API_BASE_URL` (Secrets / `.env`).

## 2. Implemented / Legacy Android Endpoints (Require Verification)

| Feature | Current Android Path / Interface | Method | Headers Sent | Auth / Refresh / Error Contract | Status |
|---|---|---|---|---|---|
| **Login** | `AuthApiService.login` (`POST auth/login`) | `POST` | `Accept: application/json`, `Cache-Control: no-store`, `x-acms-channel: mobile`; `X-Acms-No-Auth` stripped | Expects `access_token`, `expires_in`, `citizen_name` | **UNVERIFIED LEGACY** — Backend uses `/api/mobile/auth/*`; exact path, MFA step, refresh token fields, and `roles` claim unverified (`BLOCKED`) |
| **Register** | `AuthApiService.register` (`POST auth/register`) | `POST` | Same as above (no auth) | Sends `full_name`, `document_number`, `identifier`, `password` | **UNVERIFIED LEGACY** — Requires backend contract (`BLOCKED`) |
| **Forgot Password** | `AuthApiService.forgotPassword` (`POST auth/forgot-password`) | `POST` | Same as above (no auth) | Sends `identifier` | **UNVERIFIED LEGACY** — Requires backend contract (`BLOCKED`) |
| **Consular Application Submit** | `ConsularApiService.submitApplication` (`POST services/applications`) | `POST` | `Authorization: Bearer <token>`, `X-Device-Id`, `x-acms-channel: mobile` | Legacy path; not verified against unified backend application/draft endpoints | **UNVERIFIED LEGACY** — `BLOCKED` |
| **Consular Status Lookup** | `ConsularApiService.fetchServiceStatus` (`GET services/status/{trackingCode}`) | `GET` | Same as above | Legacy path; not verified against backend status endpoint | **UNVERIFIED LEGACY** — `BLOCKED` |

## 3. Required Platform Modules & Integration Boundaries

| Module | Android Boundary / File | Required Backend Dependency | Current Status |
|---|---|---|---|
| **Token Refresh** | `AcmsTokenAuthenticator` + `TokenRefreshDelegate` (`core/network/AcmsNetworkClient.kt`) | Verified refresh endpoint, rotation policy, `refreshToken` lifetime, error codes (`G3`) | **BLOCKED** (boundary ready, `refreshDelegate = null`) |
| **Server Logout / Revocation** | `AuthRepository.logout()` + `SessionRevocationDelegate` (`auth/AuthRepository.kt`) | Verified `/api/mobile/auth/logout` or revocation endpoint | **BLOCKED** (local keystore clear runs; server call omitted until verified) |
| **MFA Verification** | Not yet wired in `AuthApiService` | Challenge/verify DTOs, TOTP/OTP channel rules | **NOT IMPLEMENTED / BLOCKED** |
| **Citizen Profile & Full Postal Address** | `AcmsFeatureDestination.CITIZEN_PROFILE`, `POSTAL_ADDRESS` | Profile GET/PATCH, normalized postal address schema & validation | **NOT IMPLEMENTED / BLOCKED** |
| **General Consular & Passport Drafts / Resume** | `AcmsFeatureDestination.APPLICATION_DRAFTS` | Shared server-side draft create/save/resume endpoints (`G2`) | **NOT IMPLEMENTED / BLOCKED** |
| **Identity Document Upload & OCR + Manual Correction** | `IdentityDocumentProcessingState`, `ResumableMediaUploadGateway` | Multipart/presigned upload endpoint, OCR job status, manual correction submit contract | **NOT IMPLEMENTED / BLOCKED** |
| **Passport Portrait Extraction & Face Verification** | `FaceVerificationState` (`core/media/BiometricAndDocumentContracts.kt`) | Portrait extraction & 3x4 comparison endpoints, authoritative state enum | **NOT IMPLEMENTED / BLOCKED** |
| **Video Recording (10–25s) & Liveness** | `VideoRecordingPolicy`, `LivenessVerificationState` | Presigned/multipart video upload, server-side 10–25s duration enforcement (`G1`), liveness polling/webhook state | **NOT IMPLEMENTED / BLOCKED** |
| **Invoices & Payments** | `AcmsFeatureDestination.INVOICES`, `PAYMENTS` | Invoice list/detail, payment intent/redirect/verification endpoints | **NOT IMPLEMENTED / BLOCKED** |
| **Postal Delivery Tracking** | `AcmsFeatureDestination.POSTAL_TRACKING` | Shipment/courier tracking endpoint | **NOT IMPLEMENTED / BLOCKED** |
| **Notifications & Application History** | `AcmsFeatureDestination.NOTIFICATIONS` | Notification inbox/ack APIs, citizen history endpoint | **NOT IMPLEMENTED / BLOCKED** |
| **Staff Review** | `AcmsFeatureDestination.STAFF_REVIEW` (`AcmsRole.STAFF`/`ADMIN`) | Role-gated staff queue/decision APIs | **NOT IMPLEMENTED / BLOCKED** |
