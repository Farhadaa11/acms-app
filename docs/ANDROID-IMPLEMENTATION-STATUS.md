# ACMS Citizen Android — Implementation Status

**Scope:** Native Android Kotlin + Jetpack Compose client aligned with the authoritative Laravel `/api` backend specification (`mobile-fa.md`).

## Completed Phases & Modules

1. **Core, Networking & Authentication (`core/`, `auth/`, `data/`)**
   - `AcmsApiConfig` / `AcmsNetworkClientFactory` / `AcmsRetrofitClient`: Strict origin-scoped `Bearer` token injection, single-flight token rotation via `POST mobile/auth/refresh`, `Accept: application/json`, TLS 1.2+ hardened OkHttp client, `X-Request-Id` extraction, `Retry-After` handling on HTTP `429`.
   - `EncryptedSessionStore` & `KeystoreTokenStorageAdapter`: Android Keystore hardware-backed encryption (`AES-256-GCM`) for access/refresh tokens (`allowBackup="false"`).
   - `LoginViewModel` & screens: `POST mobile/auth/login`, `POST mobile/auth/mfa/verify`, `POST mobile/auth/logout`, `POST mobile/auth/logout-all`, `GET mobile/auth/me`, `GET/DELETE mobile/devices`, 3-step password recovery (`/auth/password-recovery/*`), phone verification (`/auth/phone-verification/*`), and `GET mobile/health`.

2. **Native citizen registration**
   - Compose collects profile, account and consent information. Android ICU converts Solar Hijri dates to ISO dates. The system photo picker provides the portrait and Afghan identity document.
   - CameraX sends unmirrored front camera frames to local ONNX sessions. The registration API receives descriptors, motion measurements and prompt times for FACE, YAW and PITCH. Only the portrait is submitted as an image at registration.
   - Regenerate the bundled weights by running `python scripts/export_face.py` with NumPy and ONNX installed and the sibling Next-Admin-Laravel repository present.
   - Verify camera rotation, both prompt orders, retries, rejection of multiple faces and email delivery on a physical device before rollout. Laravel needs a working mail transport. A pending account without an email challenge can request a new code.

3. **Account, Profile, Documents, Rubika & Family (`account/`, `ui/account/`)**
   - `AccountRepository`, `AccountViewModel`, `AccountManagementScreen`, `FamilyMemberPanel`:
     - `GET /account`, `PATCH /account` with `expectedUpdatedAt` optimistic concurrency & `409`/`428` draft preservation.
     - `POST /account/password` forcing immediate session logout and re-login.
     - `GET/POST/GET{id}/DELETE /account/identity-docs`, `GET /face/photo/{userId}`, `DELETE /account/biometric`, JSON-vs-binary download guard.
     - Rubika manual linking (`GET/POST/DELETE /messenger/link`), Household `SOLO`/`FAMILY` (`PATCH /account/household`), Family CRUD, docs, photos, and biometrics (`manualReviewRequired` preserved).

4. **Service Catalog, Dynamic Forms, Cases, Passport & Public Tools (`cases/`, `ui/cases/`)**
   - `FormSchemaParser`, `CasesRepository`, `CasesViewModel`, `CasesAndServicesScreen`, `PassportAndPublicPanels`:
     - `GET /services` (public & authenticated), dynamic `formSchema` rendering with `requiredWhen.key` / `requiredWhen.in`, `__`-key stripping, `priceAvailable == false` non-free notice.
     - `POST /requests` with UUID `Idempotency-Key` preserved across network drops and `409 IDEMPOTENCY_KEY_REUSED` recovery.
     - `GET /my/applications` (search, `sort=old`, pagination, `nextAction` routing), `GET /requests/progress`, `GET /requests/form` HTML viewer.
     - Dedicated passport flow (`GET/POST/PATCH /passport/applications*`, disallowed key stripping, `familyMembersJson` serialization).
     - Case documents (`GET/POST /documents`, `GET /documents/{id}?view=1`) & public tools (`GET /tariffs`, `GET /rate`, `GET /track`, `GET /verify`, `POST /complaints`).

5. **Official Forms, Signature Canvas, PDF, Invoices & Payments (`billing/`, `ui/billing/`)**
   - `OfficialFormConstraints`, `OfficialAndBillingRepository`, `OfficialFormViewModel`, `BillingViewModel`, `SignatureCanvas`, `OfficialFormScreen`, `BillingScreen`:
     - `GET /requests/official` (`status=1` & `lang=` HTML preview), photo confirmation with optional normalized `4:5` crop (`0..1`), table editor (max `50` rows / `200` chars/cell), interactive `400x160` signature canvas (`<= 40` strokes, `<= 600` pts/stroke, `12..4000` total points, explicit confirm dialog), `STALE` re-sign gate, PDF generation & authenticated download.
     - `GET/POST /invoices` (`copies` `0..100`, `IRT`/`IRR`, `validUntil`), `GET /pay` capability gating (`OFF`/`MANUAL`/`GATEWAY`/`BOTH`/`DEMO`), `GET/POST /pay/manual` (`receiptRef`, ISO-8601 w/ TZ `paidAt`, `<= 5 MiB` receipt -> `PENDING_APPROVAL`), `POST /pay` HTTPS-only browser handoff with post-return `GET /pay?trackingCode=...` verification, `GET /receipt`.

6. **Appointments, Messages, Biometrics, Announcements & Transfers (`portal/`, `ui/portal/`)**
   - `PortalBusinessRules`, `PortalFeaturesRepository`, `AppointmentsAndTransfersViewModel`, `BiometricVerifyViewModel`, `AppointmentsScreen`, `MessagesAndTransfersScreen`, `BiometricChallengesScreen`, `PortalHomeScreen`:
     - Live dashboard summary (`GET /account`, `GET /announcements`, `GET /theme`, `GET /media/{id}`, `GET /seo/redirect`).
     - Appointments (`GET/POST/PATCH/DELETE /appointments*`, `1..31` day slots, UTC morning/afternoon recommendations, max 3 active, >= 4h change/cancel guard, 409 slot reload, signed HTML slip).
     - `GET /mobile/messages` preserving server order; `GET/POST /transfers` quote & idempotent submission.
     - Strictly separated `/requests/verification/*` vs `/v1/biometric/challenges/*` (max 5 MiB face / 2 MiB audio, capped 5 status checks, `pending_provider` honest UI, clean expiry closure).

## External Provider Blockers (`BLOCKED_BY_EXTERNAL_PROVIDER`)
- On-device **128-d neural face descriptor model** (TFLite/native embedder): `UnconfiguredFaceDescriptorExtractor` blocks real biometric descriptor submission with `BLOCKED_BY_EXTERNAL_PROVIDER` until a verified model asset is integrated.
- **External v1 biometric provider** and **live VPS tunnel runtime E2E**: offline build environment has no emulator/ADB or live tunnel network access; verified via pure-JVM unit tests against exact Moshi/Retrofit contracts.
