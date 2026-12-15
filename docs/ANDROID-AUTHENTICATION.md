# ACMS Android Authentication & Session Security Architecture

## 1. Current Implementation (`app/src/main/java/com/example/auth/`)
- **Session Persistence (`EncryptedSessionStore.kt`):**
  - Stores `UserSession` (`accessToken`, `expiresAtEpochSec`, `displayName`, `refreshToken`, `refreshExpiresAtEpochSec`, `roles`) encrypted at rest using **AndroidKeyStore AES-256-GCM** (`AES/GCM/NoPadding`, 256-bit key `acms_citizen_session_aes_key_v1`, 128-bit GCM tag).
  - Generates and encrypts a per-install UUID (`X-Device-Id`) in the same AES-GCM protected `SharedPreferences` (`acms_encrypted_session_store`).
  - **Fail-closed plaintext rule:** If `AndroidKeyStore` encryption fails or is unavailable (e.g., unit tests), tokens are **never** written in plaintext to disk (`securePrefs.edit().remove(...)`); only an in-memory reference is held for the process lifetime.
  - **Passwords are NEVER persisted.** On login/registration success, `LoginViewModel` immediately clears `password` and `passwordVisible` from `LoginUiState`.
  - Non-sensitive UI state (`language`, `rememberMe`, `rememberedIdentifier`) is stored separately in Jetpack `DataStore` (`acms_ui_preferences`).
- **Concurrency & Replay Protection (`AuthRepository.kt`):**
  - Uses `kotlinx.coroutines.sync.Mutex` (`authMutex.tryLock()`) to drop duplicate concurrent login/register/password-reset taps (`AuthOutcome.DuplicateIgnored` / `SimpleApiOutcome.DuplicateIgnored`).
- **Channel & Auth Headers (`AcmsNetworkClient.kt`):**
  - Every request carries `Accept: application/json`, `Cache-Control: no-store`, and `x-acms-channel: mobile` (set via `AcmsAppContainer`).
  - Authenticated requests automatically receive `Authorization: Bearer <accessToken>` and `X-Device-Id: <uuid>` unless tagged internally with `X-Acms-No-Auth: true` (which is stripped prior to network dispatch).
- **401 Token Refresh Boundary (`AcmsTokenAuthenticator`):**
  - Thread-safe (`Mutex`) double-checked token refresh on HTTP `401`, capped at `MAX_AUTH_RETRIES = 2`.
  - Invokes `SessionInvalidationListener.onRefreshFailed()` -> `sessionStore.clearSession()` if refresh fails.
  - Currently `TokenRefreshDelegate` is `null` in `AcmsAppContainer` so no fictional refresh endpoint is called.
- **Role-Based Navigation Guard (`AcmsRoleAccess.kt`):**
  - `AcmsRolePolicy.isDestinationPermitted` mirrors backend RBAC rules, blocking `FINANCE`-only accounts from `CITIZEN_PROFILE`, `APPLICATION_DRAFTS`, `IDENTITY_DOCUMENTS_OCR`, `FACE_VERIFICATION`, `VIDEO_LIVENESS`, and `STAFF_REVIEW`.

## 2. Auth Gaps & Blockers Pending Backend Integration
1. **Unverified `/api/mobile/auth/*` Endpoints:** `AuthApiService.kt` currently targets legacy relative paths (`auth/login`, `auth/register`, `auth/forgot-password`). These must be mapped to the exact Next.js `/api/mobile/auth/*` routes and DTOs from `ACMS-STAGE64.28`.
2. **Server Logout Revocation (`SessionRevocationDelegate`):** `AuthRepository.logout()` clears local encrypted storage cleanly, and has a `SessionRevocationDelegate` hook, but does not hit a backend revocation endpoint until verified.
3. **MFA & Registration Verification Flows:** Backend MFA challenge/OTP verification DTOs and registration verification responses are not yet defined in this repository.
4. **Refresh Token Lifecycle & Error Codes (`G3`):** `LoginResponse` currently parses `access_token`, `expires_in`, `citizen_name`; once backend `/api/mobile/auth/*` contract is verified, `LoginResponse` and `UserSession` should bind `refresh_token`, `refresh_expires_in`, and `roles`, and `NetworkOutcome.kt` should parse canonical machine-readable error codes (`TOKEN_EXPIRED`, `TOKEN_REVOKED`, `SESSION_INVALIDATED`, `MFA_REQUIRED`, `CHANNEL_MISMATCH`).
5. **Runtime Reactive Auth Invalidation:** Wire `SessionInvalidationListener.onRefreshFailed()` to notify `LoginViewModel` / app-level auth state flow immediately when background API calls encounter unrecoverable `401` responses.
