# ACMS Backend Requirements & Integration Blockers

Because the authoritative Next.js backend (`C:\Users\PC\Desktop\New folder\ACMS-STAGE64.28`) and `docs/ACMS-WEB-KOTLIN-UNIFIED-BACKEND-COMPATIBILITY-AUDIT.md` are unavailable in this isolated Android workspace, the following backend contracts and parity gaps (**G1**, **G2**, **G3**, plus mobile API specifications) must be confirmed or implemented on the ACMS Next.js backend before Android reaches production parity.

---

## 1. Critical Cross-Platform Gaps Required From Backend

### G1 — Authoritative Server-Side Video Duration & Integrity Validation (10–25s)
- **Requirement:** `VideoRecordingPolicy` on Android enforces client-side bounds of **10–25 seconds**, but client timers/metadata can be bypassed on rooted devices or via modified API calls.
- **Backend Obligation:**
  - Independently inspect uploaded video containers (e.g., `ffprobe` / media worker) on the backend before transitioning liveness status.
  - Reject any video shorter than `10` seconds or longer than `25` seconds with an explicit machine-readable error (e.g., `VIDEO_DURATION_OUT_OF_RANGE`) and record the exact measured duration in audit metadata.
  - Ensure upload completion alone **never** marks liveness as `PASSED`; liveness transitions must remain strictly backend-driven (`UPLOADED` -> `PROCESSING` -> `PASSED` / `FAILED` / `MANUAL_REVIEW` / `PROVIDER_UNAVAILABLE`).

### G2 — Shared Server-Side Drafts & Cross-Client Resume for All Consular Services
- **Requirement:** A citizen must be able to start **any** consular application (not only passport renewals, including general applications across all 7 services: Passport, Tazkira, Power of Attorney, Document Legalization, Civil Registration, Laissez-Passer, Visa) on Android, save progress to PostgreSQL, and resume the exact same draft on ACMS Web (or vice versa).
- **Backend Obligation:**
  - Expose unified server-side draft CRUD & submission endpoints (`POST /api/mobile/.../drafts`, `GET /api/mobile/.../drafts`, `PATCH /api/mobile/.../drafts/{id}`, `POST /api/mobile/.../drafts/{id}/submit`) with optimistic concurrency / version checks (`409 Conflict`) and canonical dynamic-form schema versioning so Android and Web render and validate identical fields.
  - Replace/reconcile Android's legacy `ConsularApiService` paths (`services/applications`, `services/status/{trackingCode}`).

### G3 — Canonical Machine-Readable Auth/Session Error Codes & Channel Rules
- **Requirement:** Android's `AcmsTokenAuthenticator` and `NetworkOutcome.kt` must distinguish expired access tokens, revoked sessions, MFA requirements, and validation errors deterministically without parsing localized human-readable messages.
- **Backend Obligation:**
  - Document and return a stable JSON error envelope across all `/api/mobile/*` routes (e.g., `{ "error": { "code": "<MACHINE_CODE>", "message": "<localized/fallback>", "details": {...} } }`).
  - Include canonical codes for:
    - `TOKEN_EXPIRED` (triggers one-shot refresh via `AcmsTokenAuthenticator`)
    - `REFRESH_TOKEN_EXPIRED` / `TOKEN_REVOKED` / `SESSION_INVALIDATED` (forces immediate local `clearSession()` and re-login)
    - `MFA_REQUIRED` / `MFA_INVALID_CODE`
    - `ACCOUNT_LOCKED` / `RATE_LIMITED`
    - `ROLE_FORBIDDEN` (e.g., `FINANCE` attempting document/OCR/biometric endpoints)
    - `CHANNEL_MISMATCH` (confirm expected behavior of `x-acms-channel: mobile`)

---

## 2. Missing Verified Endpoint Contracts Needed From `ACMS-STAGE64.28`
For each domain below, Android requires verified **URL path, HTTP method, auth header rules, request DTO, response DTO, and error codes**:

1. **Authentication & MFA (`/api/mobile/auth/*`)**
   - Login (with `X-Device-Id`, `x-acms-channel: mobile`, returning `accessToken`, `expiresIn`, `refreshToken`, `refreshExpiresIn`, `roles`, MFA challenge indicator).
   - Registration (supporting `+93` Afghan, `+98` Iranian, international phones, and email) + OTP/verification step.
   - MFA challenge & verification.
   - Token refresh & rotation (`TokenRefreshDelegate` target).
   - Server-side logout / token revocation (`SessionRevocationDelegate` target).
   - Forgot-password / reset flow.
2. **Citizen Profile & Full Postal Address**
   - `GET` / `PATCH` citizen profile, structured postal address fields & server validation rules.
3. **Consular Services Catalog, Dynamic Forms & Shared Drafts (`G2`)**
   - Dynamic service form definitions, fee schedules, mission locations, server-side draft save/resume/submit, and application history/status tracking.
4. **Identity Document Upload, OCR & Manual Correction**
   - Presigned or multipart upload initiation/completion, polling/status endpoint returning `IdentityDocumentProcessingState`, extracted OCR fields payload, and manual correction submission endpoint.
5. **Passport Portrait Extraction & Face Verification**
   - Portrait extraction status + 3x4 portrait upload + server face comparison endpoint returning `FaceVerificationState`.
6. **Video Upload (10–25s) & Liveness (`G1`)**
   - Chunked/presigned upload endpoint compatible with `WorkManager` (`ResumableMediaUploadGateway`), server duration/integrity verification, and status endpoint returning `LivenessVerificationState`.
7. **Invoices & Payments**
   - Invoice list/detail, payment initiation/checkout redirect or native token verification, authoritative payment status endpoint (never mocked locally).
8. **Postal Delivery & Notifications**
   - Shipment/courier tracking endpoint, notification inbox & mark-read endpoint.
9. **Staff Review (`STAFF` / `ADMIN` roles)**
   - Role-gated review queue/action endpoints (or confirmation of whether staff review remains Web-only while Android enforces `AcmsRolePolicy` denial).
