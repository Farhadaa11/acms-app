# ACMS Android Architecture (Actual Implemented Baseline)

- **Package Root:** `com.example` (`applicationId = com.aistudio.applet.kyluqn`)
- **Stack:** Kotlin, Jetpack Compose + Material 3, MVVM (`ViewModel` + `StateFlow`), Retrofit 2, OkHttp 4, Moshi (KSP codegen + Kotlin reflection fallback), Kotlin Coroutines, AndroidKeyStore AES-256-GCM, DataStore, Navigation Compose.

## Implemented Packages
| Package | Classes | Responsibility |
|---|---|---|
| `core/config/` | `AcmsApiConfig` | Single source of truth for `BuildConfig.ACMS_BASE_URL` (`.env` / `.env.example`), URL trimming, trailing slash & `/api/mobile/` deduplication, HTTPS enforcement, root URL derivation. |
| `core/network/` | `AcmsRetrofitClient`, `AcmsNetworkClientFactory`, `AcmsAuthHeaderInterceptor`, `AcmsTokenAuthenticator`, `NetworkResult`, `ApiErrorHandler`, `NetworkOutcome` | Single TLS-hardened OkHttp/Retrofit client, `x-acms-channel: mobile` + `X-Device-Id` + `Authorization` header management, sanitized error handling, and 401 refresh boundary (`TokenRefreshDelegate`). |
| `core/security/` | `SecureTokenStorage`, `KeystoreTokenStorageAdapter` | Security interface backed by `EncryptedSessionStore` (AndroidKeyStore AES-256-GCM). |
| `core/session/` | `SessionManager` | Reactive `StateFlow<UserSession?>` lifecycle, expiry check, token rotation update, `logout()`, and `logoutAll()` hooks. |
| `core/di/` | `AcmsAppContainer` | Lightweight constructor-injection DI graph with fail-closed unconfigured service fallbacks. |
| `core/media/`, `core/upload/`, `core/navigation/` | `VideoRecordingPolicy`, `IdentityDocumentProcessingState`, `FaceVerificationState`, `LivenessVerificationState`, `ResumableMediaUploadGateway`, `AcmsRolePolicy` | Prepared contracts & RBAC navigation policy pending verified backend endpoints. |
| `data/model/`, `data/remote/`, `data/repository/` | `MobileHealthResponse`, `RootHealthResponse`, `AcmsApiService`, `SystemHealthRepository` | Verified `GET /api/mobile/health` client (`{"ok":true}`). |
| `auth/` | `AuthApiService`, `AuthRepository`, `EncryptedSessionStore`, `InputValidator` | Login/Register/Forgot-Password repositories, `Mutex` deduplication, AF/IR phone & Persian/Arabic numeral normalization, AES-GCM encrypted session/device-ID persistence. |
| `consular/` | `ConsularServiceCatalog`, `ConsularRepository` | Static 7-service catalog and legacy submission/tracking boundary pending backend route verification. |
| `ui/` & `localization/` | `AcmsWelcomeScreen`, `AcmsLoginScreen`, `SecondaryScreens`, `ConsularServicesScreen`, `LoginViewModel`, `ConsularServicesViewModel`, `AcmsLocalization` | Trilingual Dari/Pashto/English RTL/LTR Compose UI, server health badge (`GET /api/mobile/health`), and consular services UI. |
