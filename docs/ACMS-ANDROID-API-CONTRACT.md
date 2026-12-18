# ACMS Android API Contract (Observed & Verified State)

- **Centralized Base URL Config:** `ACMS_BASE_URL` (`.env` / `.env.example`, currently `https://sandwich-the-air-seconds.trycloudflare.com/api/mobile/`, read via `AcmsApiConfig`).
- **Channel Header:** `X-ACMS-Channel: mobile` attached by `AcmsAuthHeaderInterceptor`.
- **Authenticated Header:** `Authorization: Bearer <accessToken>` attached automatically on protected requests (`X-Acms-No-Auth` stripped before dispatch on unauthenticated endpoints).

---

## 1. Verified Backend Contracts (Implemented in Android)

| Endpoint | Method | Auth | Request Schema | Verified Response | Android Implementation | Status |
|---|---|---|---|---|---|---|
| `/api/mobile/health` | `GET` | None (`X-Acms-No-Auth`) | None | `{"ok":true}` (`200 OK`) | `AcmsApiService.getMobileHealth()` (`MobileHealthResponse`) + `SystemHealthRepository` | **IMPLEMENTED & UNIT TESTED** (Live VPS reachability unverified offline) |
| `/api/mobile/auth/login` | `POST` | None (`X-Acms-No-Auth`) | `MobileLoginRequest(username, password, deviceId, deviceLabel, platform, appVersion)` | `MobileAuthResponse` (`accessToken`, `refreshToken`, `expiresIn`, `mfaRequired`, `faceRequired`, `challengeId`, `steps`, `voiceCode`, `expiresAt`, `requestId`) or `{error, code, requestId}` + `Retry-After` | `AuthApiService.login()` + `AuthRepository.login()` | **IMPLEMENTED & UNIT TESTED** |
| `/api/mobile/auth/mfa/verify` | `POST` | None (`X-Acms-No-Auth`) | `MfaVerifyRequest(challengeId, code)` | `MobileAuthResponse` (tokens or `faceRequired`) or `{error, code, requestId}` | `AuthApiService.verifyMfa()` + `AuthRepository.verifyMfa()` | **IMPLEMENTED & UNIT TESTED** |
| `/api/mobile/auth/face-complete` | `POST` | None (`X-Acms-No-Auth`) | `FaceCompleteRequest(challengeId)` | `MobileAuthResponse` or `{error, code, requestId}` | `AuthApiService.completeFaceChallenge()` + `AuthRepository.completeFaceChallenge()` | **IMPLEMENTED (Server check only; interactive camera/voice capture upload endpoints not yet specified)** |
| `/api/mobile/auth/refresh` | `POST` | None (`X-Acms-No-Auth`) | `RefreshTokenRequest(refreshToken)` | `RefreshTokenResponse(accessToken, refreshToken, expiresIn, requestId)` | `AuthApiService.refreshToken()` + `AuthRepository.refreshSession()` + `AcmsTokenAuthenticator` | **IMPLEMENTED & UNIT TESTED** (Single-flight rotating refresh) |
| `/api/mobile/auth/logout` | `POST` | None (`X-Acms-No-Auth`) | `LogoutRequest(refreshToken)` | `LogoutResponse(ok, requestId)` | `AuthApiService.logout()` + `AuthRepository.logout()` | **IMPLEMENTED & UNIT TESTED** |
| `/api/mobile/auth/logout-all` | `POST` | Bearer + `X-ACMS-Channel: mobile` | Empty body | `LogoutResponse(ok, requestId)` | `AuthApiService.logoutAll()` + `AuthRepository.logoutAll()` | **IMPLEMENTED & UNIT TESTED** |
| `/api/mobile/auth/me` | `GET` | Bearer + `X-ACMS-Channel: mobile` | None | `AuthMeResponse(user: {id, username, fullName, role, active}, requestId)` | `AuthApiService.getMe()` / `getMeWithToken()` + `AuthRepository.fetchCurrentUser()` | **IMPLEMENTED & UNIT TESTED** (Enforces `role == "CITIZEN"` and `active == true`) |

---

## 2. Unimplemented Endpoints Pending Verified Schemas (`BACKEND_CONTRACT_REQUIRED`)

> Request bodies, response DTO fields, pagination/query rules, and upload schemas are **not** fabricated while backend DTO definitions are unavailable.

| Route | Method | Reason Not Implemented Yet | Status |
|---|---|---|---|
| `/api/mobile/devices` | `GET`, `DELETE` | Endpoint paths confirmed in route table, but response/request DTO schemas and deletion parameters (`deviceId` query vs body) are not yet provided | **UNIMPLEMENTED (`SCHEMA_REQUIRED`)** |
| `/api/mobile/messages` | `GET` | Endpoint path confirmed in route table, but message DTO fields, pagination parameters, and filtering rules are not yet provided | **UNIMPLEMENTED (`SCHEMA_REQUIRED`)** |
| `/api/mobile/auth/register` (or verified registration route) | Unknown | **No backend registration contract available in workspace or verified `/api/mobile/*` list.** Guessed `POST auth/register` DTO removed; Android shows a prepared, non-submittable registration form (`isRegistrationBackendVerified = false`) and requires exact backend source (`app/api/.../register/route.ts`, Zod schemas, Web signup component) specifying: route path & HTTP method, required vs optional identity/personal/contact/address/document/attachment fields, multi-step/OTP/verification flow, validation limits, and `{error, code}` error codes | **UNIMPLEMENTED (`CONTRACT_MISSING` — Non-Submittable Preview Form)** |
| `/api/mobile/auth/forgot-password` | `POST` | Legacy unverified stub retained in `AuthApiService.forgotPassword`; exact mobile backend recovery contract not yet verified | **LEGACY / UNVERIFIED** |
| Face Challenge Capture / Upload Routes | — | Preceding capture/upload API for `faceRequired` challenges (`steps`, `voiceCode`) is not yet provided | **UNSUPPORTED IN CLIENT** |
| `/api/services`, `/api/my/applications`, `/api/tariffs`, `/api/appointments*`, `/api/documents`, `/api/invoices` | Mixed | Pending backend request/response schemas & mobile Bearer auth verification | **BACKEND_CONTRACT_REQUIRED** |
