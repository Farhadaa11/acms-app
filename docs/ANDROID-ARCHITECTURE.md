# ACMS Android Architecture

## 1. Module & Runtime Summary
- **Application Name:** `ACMS Citizen` (`res/values/strings.xml`, `settings.gradle.kts`)
- **Application ID / Namespace:** `com.aistudio.applet.kyluqn` / `com.example` (`app/build.gradle.kts`)
- **Platform Targets:** `compileSdk = 36` (`minorApiLevel = 1`), `targetSdk = 36`, `minSdk = 24`, Java `VERSION_11`
- **Build Toolchain:** AGP `9.1.1`, Kotlin `2.4.21`, KSP `2.3.14`, Secrets Gradle Plugin `2.0.1`
- **UI & Architecture:** Jetpack Compose + Material 3 + MVVM (`ViewModel` + `StateFlow` + `collectAsStateWithLifecycle`) + Navigation Compose (`MainActivity.kt`)

## 2. Authoritative Single-Source-of-Truth Principle
- The **ACMS Next.js Backend + PostgreSQL Database** (`C:\Users\PC\Desktop\New folder\ACMS-STAGE64.28`, inaccessible from this isolated Android workspace) is the sole authoritative source of truth.
- Android never implements local authoritative workflow transitions, biometric decisions, OCR authenticity checks, fee calculations, or offline mock approvals.
- Backend origin is injected solely via `BuildConfig.ACMS_API_BASE_URL` (Secrets Gradle Plugin reading `.env` / `.env.example`, default `"UNCONFIGURED"`). When unconfigured, `AcmsAppContainer` fails closed cleanly using `UnconfiguredAuthApiService` and `UnconfiguredConsularApiService` without crashing on startup.

## 3. Package & Layer Structure (`app/src/main/java/com/example/`)

| Layer | Package / File | Responsibility | Status |
|---|---|---|---|
| **Entry & Routing** | `MainActivity.kt` (`AcmsRoutes`, `AcmsCitizenApp`) | Edge-to-edge setup, `NavHost` routing (`welcome`, `login`, `forgot_password`, `portal`, `consular_services`), RTL/LTR `LocalLayoutDirection` | Implemented (Auth + Consular Catalog/Lookup) |
| **DI Container** | `core/di/AcmsAppContainer.kt` | Lightweight constructor-injection graph unifying `EncryptedSessionStore`, `AcmsNetworkClientFactory`, `AuthRepository`, and `ConsularRepository`; fail-closed `isBackendConfigured` guard | Implemented |
| **Networking Core** | `core/network/AcmsNetworkClient.kt` | Shared `OkHttpClient`, `Moshi` + `KotlinJsonAdapterFactory`, `Retrofit`, `AcmsAuthHeaderInterceptor` (`Authorization`, `X-Device-Id`, `x-acms-channel: mobile`), `AcmsTokenAuthenticator` boundary | Implemented (`TokenRefreshDelegate` unimplemented pending backend contract) |
| **Error Mapping** | `core/network/NetworkOutcome.kt` | `AcmsApiError`, `ApiCallResult<T>`, `safeApiCall`, `Throwable.toAcmsApiError()` | Implemented |
| **Media & Biometric Contracts** | `core/media/BiometricAndDocumentContracts.kt` | Server-authoritative enums (`IdentityDocumentProcessingState`, `FaceVerificationState`, `LivenessVerificationState`), `VideoRecordingPolicy` (10–25s client bounds), `MediaCaptureGateway` cleanup | Prepared Boundary (CameraX/UI pending) |
| **Upload Contracts** | `core/upload/MediaUploadContracts.kt` | `MediaUploadState`, `MediaUploadDescriptor`, `ResumableMediaUploadGateway` WorkManager boundary | Prepared Boundary |
| **RBAC Guard** | `core/navigation/AcmsRoleAccess.kt` | `AcmsRole` (`CITIZEN`, `STAFF`, `FINANCE`, `ADMIN`), `AcmsFeatureDestination`, `AcmsRolePolicy` mirroring backend RBAC restrictions (including `FINANCE` isolation from identity/biometrics/forms) | Prepared Boundary |
| **Authentication** | `auth/AuthApiService.kt`, `AuthRepository.kt`, `EncryptedSessionStore.kt`, `InputValidator.kt` | Legacy auth Retrofit interface, `Mutex` duplicate-submission protection, AES-256-GCM AndroidKeyStore session/device-ID storage, DataStore UI preferences, Dari/Pashto/Persian digit normalization & IR/AF phone validation | Implemented (Legacy endpoints require verification against `/api/mobile/auth/*`) |
| **Consular Services** | `consular/ConsularServiceCatalog.kt`, `ConsularRepository.kt` | 7 official consular services trilingual catalog (Passport, Tazkira, Power of Attorney, Document Legalization, Civil Registration, Laissez-Passer, Visa) + legacy submission/tracking Retrofit boundary | Implemented (Legacy paths require backend parity verification) |
| **Localization** | `localization/AcmsLocalization.kt` | `AcmsLanguage` (`DARI`, `PASHTO`, `ENGLISH`), `AcmsStringCatalog` | Implemented |
| **UI Screens** | `ui/login/*`, `ui/services/*`, `ui/components/*`, `ui/assets/*`, `ui/theme/*` | Welcome, Login/Register/Forgot Password, Portal Home, Consular Services & Tracking, waving flag mesh, historical photo slideshow, safe bitmap decoder | Implemented for Phase 1–2 screens; Citizen Profile, Drafts, OCR, Face, Video, Invoices, Payments, Postal, Notifications not yet built |

## 4. Workspace & Integration Boundary
This repository workspace contains **only** the standalone Android Kotlin project. Backend source (`ACMS-STAGE64.28`), `docs/ACMS-WEB-KOTLIN-UNIFIED-BACKEND-COMPATIBILITY-AUDIT.md`, Web Next.js code, Prisma schema, and Expo code are **not present** here. All unverified backend routes and payloads are isolated behind explicit repository/delegate boundaries and documented in `ANDROID-BACKEND-API-MATRIX.md` and `ANDROID-BACKEND-REQUIREMENTS.md`.
