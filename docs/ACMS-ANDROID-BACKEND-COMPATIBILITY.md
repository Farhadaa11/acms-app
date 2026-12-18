# ACMS Android–Backend Compatibility Report

## Execution Phase Status
- **Phase 1 (Android Inspection):** Completed.
- **Phase 2 (Backend Contract Inspection):** Verified for `/api/mobile/health` and all 7 `/api/mobile/auth/*` endpoints from provided VPS contracts; `devices`, `messages`, face-capture upload stages, registration, password reset, and consular service schemas remain unverified.
- **Phase 3 (Centralized `ACMS_BASE_URL`):** Implemented (`AcmsApiConfig`, `.env.example`, `AcmsRetrofitClient`, `AcmsAppContainer`).
- **Phase 4 (`GET /api/mobile/health`):** Implemented (`AcmsApiService.getMobileHealth`, `MobileHealthResponse`, `SystemHealthRepository`, `AcmsWelcomeScreen` health badge) and verified with unit tests.
- **Phase 5 (Verified Mobile Authentication):** Implemented (`auth/login`, `auth/mfa/verify`, `auth/face-complete`, `auth/refresh`, `auth/logout`, `auth/logout-all`, `auth/me`) with `X-ACMS-Channel: mobile`, AndroidKeyStore encrypted session persistence, single-flight token rotation, `CITIZEN` active-user verification, and structured `{error, code, requestId}` + `Retry-After` error mapping.
- **Phase 6+ (`devices`, `messages`, face capture upload, consular application APIs):** Blocked until backend DTO schemas are provided.

## Compatibility Summary

| Area | Android Implementation | Compatibility Status |
|---|---|---|
| Base URL (`ACMS_BASE_URL`) | Single source via `BuildConfig.ACMS_BASE_URL` -> `AcmsApiConfig.normalizeMobileBaseUrl()` | **COMPATIBLE** |
| Channel Header | `X-ACMS-Channel: mobile` attached by `AcmsAuthHeaderInterceptor` | **COMPATIBLE** |
| `GET /api/mobile/health` | `AcmsApiService.getMobileHealth()` expecting `{"ok":true}` | **COMPATIBLE (Unit Tested; Live VPS Reachability Unverified Offline)** |
| `POST /api/mobile/auth/login` | `MobileLoginRequest` (`username`, `password`, `deviceId`, `deviceLabel`, `platform`, `appVersion`) -> tokens, `mfaRequired`, or `faceRequired` | **COMPATIBLE (Unit Tested)** |
| `POST /api/mobile/auth/mfa/verify` | `MfaVerifyRequest(challengeId, code)` -> tokens or `faceRequired` | **COMPATIBLE (Unit Tested)** |
| `POST /api/mobile/auth/face-complete` | `FaceCompleteRequest(challengeId)` -> authoritative server check | **PARTIAL** (Server completion endpoint wired; in-app CameraX face/voice capture upload endpoints not yet specified) |
| `POST /api/mobile/auth/refresh` | Single-flight rotating `RefreshTokenRequest(refreshToken)` updating both tokens and `expiresIn` | **COMPATIBLE (Unit Tested)** |
| `POST /api/mobile/auth/logout` & `auth/logout-all` | Sends `refreshToken` on `logout`; authenticated `logout-all`; clears encrypted session safely | **COMPATIBLE (Unit Tested)** |
| `GET /api/mobile/auth/me` | Verifies `user.role == "CITIZEN"` and `user.active == true`; rejects non-citizen accounts | **COMPATIBLE (Unit Tested)** |
| `GET/DELETE /api/mobile/devices`, `GET /api/mobile/messages` | Not called without verified schemas | **UNIMPLEMENTED (`SCHEMA_REQUIRED`)** |
| Citizen Registration | Prepared preview UI (`AuthTab.REGISTER`, Dari/Pashto/English + AF/IR region selector); guessed `POST auth/register` removed; fail-closed `SimpleApiOutcome.ContractUnavailable` | **CONTRACT MISSING (Ready Non-Submittable Form)** |
| `auth/forgot-password`, Consular APIs | Legacy client stubs retained pending verified mobile schemas | **LEGACY / UNVERIFIED** |
