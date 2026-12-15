# ACMS Android Authentication Flow (Verified `/api/mobile/auth/` Integration)

## 1. Endpoints & Headers
- **Centralized Base URL:** `BuildConfig.ACMS_BASE_URL` normalized by `AcmsApiConfig.normalizeMobileBaseUrl()` (default in `.env.example`: `https://sandwich-the-air-seconds.trycloudflare.com/api/mobile/`).
- **Mandatory Headers (`AcmsAuthHeaderInterceptor`):**
  - `X-ACMS-Channel: mobile` on mobile requests.
  - `Authorization: Bearer <accessToken>` on authenticated requests (`auth/me`, `auth/logout-all`, etc.).
  - `X-Acms-No-Auth: true` (internal marker stripped prior to network dispatch) on `auth/login`, `auth/mfa/verify`, `auth/face-complete`, `auth/refresh`, `auth/logout`.

## 2. Authentication Sequence
1. **Password Login (`POST auth/login`):**
   - Sends `MobileLoginRequest(username, password, deviceId, deviceLabel, platform="android", appVersion)`.
   - Validates `username` (3–64 chars), `password` (8–128 chars), and `deviceId` (22–64 chars matching `[A-Za-z0-9_-]+`, generated and stored encrypted via AndroidKeyStore in `EncryptedSessionStore`).
   - Three authoritative server outcomes:
     - **Direct tokens** (`accessToken`, `refreshToken`, `expiresIn`) -> proceeds to Step 4 (`GET auth/me`).
     - **`mfaRequired = true`** (`challengeId`) -> transitions UI to `mfa_challenge_card` (Step 2).
     - **`faceRequired = true`** (`challengeId`, `steps`, `voiceCode`, `expiresAt`) -> transitions UI to `face_challenge_card` (Step 3).
2. **MFA Verification (`POST auth/mfa/verify`):**
   - Sends `MfaVerifyRequest(challengeId, code)` (`code` 4–16 chars).
   - Server returns tokens (proceeds to Step 4), `faceRequired` (Step 3), or error (`MFA_INVALID`, `MFA_CHALLENGE_EXPIRED`, etc.).
3. **Face Verification Completion (`POST auth/face-complete`):**
   - Sends `FaceCompleteRequest(challengeId)`.
   - **Important limitation:** Interactive Android CameraX video/frame/voice-capture upload routes preceding `auth/face-complete` are not yet documented/implemented (`camera-*` dependencies remain commented out in `app/build.gradle.kts`). The client displays the server-issued `steps` and `voiceCode` honestly and delegates solely to authoritative server verification; no local tokens or fake verification results are ever fabricated.
4. **Citizen Role & Active Account Enforcement (`GET auth/me`):**
   - Immediately verifies the access token against `GET auth/me` (`AuthMeResponse -> user: { id, username, fullName, role, active }`).
   - Only `role == "CITIZEN"` (case-insensitive) and `active == true` accounts are accepted. Non-citizen or inactive accounts trigger best-effort `POST auth/logout`, wipe local state, and surface `ROLE_NOT_ALLOWED`.
5. **Single-Flight Rotating Refresh (`POST auth/refresh`):**
   - Handled in `AuthRepository.refreshSession()` (`refreshMutex` + `tokenAtEntry` coalescing) and `AcmsTokenAuthenticator` (`refreshMutex` + `MAX_AUTH_RETRIES = 2` + `NON_REFRESHABLE_AUTH_PATHS` loop guard).
   - Replaces **both** `accessToken` and `refreshToken` and recalculates `expiresAtEpochSec = now + expiresIn`.
   - Clears local session on `401` / `403` (`INVALID_TOKEN`) or invalid/incomplete refresh payload.
6. **Logout (`POST auth/logout`) & Logout All (`POST auth/logout-all`):**
   - `logout()` sends `LogoutRequest(refreshToken)` to the backend before clearing encrypted local storage, ensuring local cleanup even if offline (`IOException`).
   - `logoutAll()` sends authenticated `POST auth/logout-all` and wipes local session storage.

## 3. Secure Storage & Privacy Rules
- `EncryptedSessionStore` encrypts session blobs (`accessToken`, `expiresAtEpochSec`, `displayName`, `refreshToken`, `roles`, `userId`, `username`, `active`) and `deviceId` using AndroidKeyStore AES-256-GCM (`AES/GCM/NoPadding`).
- Expired access tokens do **not** discard the stored `refreshToken` in `readStoredSessionUnexpiredCheck()`, allowing startup session restoration and 401 token refresh to rotate tokens cleanly.
- Passwords and OTP codes are never persisted or logged; OkHttp logging runs only in `DEBUG` at `BASIC` level with `Authorization`, `Cookie`, `Set-Cookie`, and `X-Api-Key` redacted.
