# ACMS Android–Web Feature Parity Report

**Baseline Note:** Because ACMS Web (`ACMS-STAGE64.28`) and `docs/ACMS-WEB-KOTLIN-UNIFIED-BACKEND-COMPATIBILITY-AUDIT.md` are not present in this container, Web status below reflects **declared platform modules pending audit verification**, while Android status reflects **verified source inspection of `/app`**.

| Feature Module | Android Status | Android Code Evidence | Integration / Parity Gap |
|---|---|---|---|
| **Multilingual UI (Dari / Pashto / English + RTL/LTR)** | **IMPLEMENTED** | `localization/AcmsLocalization.kt`, `MainActivity.kt` | Needs alignment with backend/Web locale codes if server localized strings are returned |
| **Authentication (Login / Register / Forgot Password UI + Local Encrypted Store)** | **PARTIAL** | `auth/*`, `ui/login/*` | Uses legacy relative paths (`auth/login`, `auth/register`, `auth/forgot-password`), not yet verified against `/api/mobile/auth/*`; no live backend test run |
| **MFA (Challenge / Verify)** | **NOT IMPLEMENTED** | — | Blocked on `/api/mobile/auth/*` MFA DTOs |
| **Token Refresh & Server Logout** | **PREPARED BOUNDARY** | `AcmsTokenAuthenticator`, `TokenRefreshDelegate`, `SessionRevocationDelegate` | Delegates are `null`; blocked on verified backend refresh/logout endpoints (`G3`) |
| **RBAC Navigation Guard (`CITIZEN`, `STAFF`, `FINANCE`, `ADMIN`)** | **PREPARED BOUNDARY** | `core/navigation/AcmsRoleAccess.kt` | Policy unit-tested, but `LoginResponse` does not yet decode server `roles` |
| **Consular Services Catalog (7 Services + Requirements + Result Lookup UI)** | **IMPLEMENTED (UI/Catalog); UNVERIFIED API** | `consular/ConsularServiceCatalog.kt`, `ConsularRepository.kt`, `ui/services/*` | Legacy endpoints (`services/applications`, `services/status/{trackingCode}`) unverified; no cross-client draft/resume (`G2`) |
| **Citizen Profile & Full Postal Address** | **NOT IMPLEMENTED** | `AcmsFeatureDestination.CITIZEN_PROFILE`, `POSTAL_ADDRESS` | Blocked on backend profile/address DTOs |
| **Shared Server-Side Drafts & Dynamic Forms (`G2`)** | **NOT IMPLEMENTED** | `AcmsFeatureDestination.APPLICATION_DRAFTS` | Blocked on backend draft & dynamic-form APIs |
| **Identity Document Upload, Passport Scanning & OCR + Manual Correction** | **PREPARED BOUNDARY** | `IdentityDocumentProcessingState`, `ResumableMediaUploadGateway` | No CameraX UI, WorkManager worker, or verified OCR/correction endpoints |
| **Passport Portrait Extraction & Face Verification** | **PREPARED BOUNDARY** | `FaceVerificationState` | Blocked on backend portrait/face verification endpoints |
| **Video Recording (10–25s) & Liveness** | **PREPARED BOUNDARY** | `VideoRecordingPolicy`, `LivenessVerificationState`, `MediaCaptureGateway` | Client 10–25s policy constants tested; CameraX video capture UI & backend `G1` validation/upload unimplemented |
| **Invoices & Payments** | **NOT IMPLEMENTED** | `AcmsFeatureDestination.INVOICES`, `PAYMENTS` | Blocked on backend invoice/payment endpoints |
| **Postal Delivery Tracking** | **NOT IMPLEMENTED** | `AcmsFeatureDestination.POSTAL_TRACKING` | Blocked on backend shipment tracking endpoint |
| **Notifications & Application History** | **NOT IMPLEMENTED** | `AcmsFeatureDestination.NOTIFICATIONS` | Blocked on backend notification/history endpoints |
| **Staff Review** | **NOT IMPLEMENTED (Role Guarded Only)** | `AcmsRolePolicy` | Blocked on backend staff mobile contract / scope decision |

## Summary
- **Production Integration Readiness:** **BLOCKED** pending access to `ACMS-STAGE64.28` and `docs/ACMS-WEB-KOTLIN-UNIFIED-BACKEND-COMPATIBILITY-AUDIT.md`.
- **What Is Solid Today:** Security architecture (TLS-only Retrofit/OkHttp, AES-256-GCM AndroidKeyStore session/device-ID encryption, fail-closed blank `ACMS_API_BASE_URL`, hardened CI/release workflow, Dari/Pashto/English RTL/LTR UI, IR/AF phone normalization, 7-service catalog UI, and clean DI/network/upload/media/RBAC boundaries).
