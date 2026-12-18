# ACMS Citizen Android — Security & Play Policy Review

## Network & Transport Security
- **HTTPS Enforced:** `android:usesCleartextTraffic="false"` in `AndroidManifest.xml` and `AcmsApiConfig` / `AcmsNetworkClientFactory` enforce HTTPS in release builds (`http://` is permitted solely on loopback test addresses in debug builds).
- **Origin-Scoped Bearer Auth:** `AcmsAuthHeaderInterceptor` attaches `Authorization: Bearer` only to hosts matching the configured `ACMS_BASE_URL` origin, preventing credential leakage on external redirects.
- **Safe Payment Redirects:** `OfficialFormConstraints.isSafeHttpsRedirectUrl` strictly requires `https://` before launching external browser intents from `BillingScreen`.
- **Single-Flight Token Refresh:** `AcmsNetworkClientFactory` performs synchronized token refresh via `POST mobile/auth/refresh` and clears local Keystore session state on refresh failure.

## Storage, Backup & Logging Hygiene
- **Hardware-Backed Token Storage:** Access and refresh tokens are encrypted via Android Keystore (`AES-256-GCM`) in `EncryptedSessionStore` (`android:allowBackup="false"` in manifest).
- **Zero Sensitive Logging:** Codebase audit across `app/src/main/` confirms zero `Log.*` invocations dumping tokens, passwords, OTPs, identity numbers, or citizen photos.
- **Upload & Download Guards:** `BinaryUploadGuard` and `PortalBusinessRules` validate magic bytes (JPEG, PNG, PDF, RIFF/ID3/Ogg/M4A/FLAC/WebM audio) and exact byte caps (`5 MiB` / `5,000,000` bytes / `2,000,000` bytes) prior to multipart upload, and reject `application/json` responses disguised as binary downloads.

## Google Play Policy & Privacy Compliance
- **Zero-Permission Media Selection:** Uses `ActivityResultContracts.PickVisualMedia` and SAF `ActivityResultContracts.OpenDocument` — never requests `READ_EXTERNAL_STORAGE`, `READ_MEDIA_IMAGES`, or `READ_MEDIA_VIDEO`.
- **Least-Privilege Runtime Permissions:** Only `INTERNET` (normal) and `CAMERA` (runtime Compose permission prompt for live 6-stage face capture) are declared.
- **Explicit Citizen Consent:** Registration (`consent`, `photoFeeConsent`), service verification (`/requests/verification/session`), and `v1` biometric challenges require explicit unchecked user opt-in before network calls.
