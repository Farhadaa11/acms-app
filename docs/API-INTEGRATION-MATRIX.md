# ACMS Citizen Android — API Integration Matrix

**Authoritative Backend Contract:** `public/assets/aistudio/mobile-fa_b081f591.md` (Laravel `/api` base URL).
**Status Legend:** `COMPLETE` | `PARTIAL` | `NOT_IMPLEMENTED` | `BLOCKED_BY_BACKEND` | `BLOCKED_BY_EXTERNAL_PROVIDER`

---

## 1. Mobile Session, Devices & Messages (`/mobile/*`)

| Endpoint | Method | Auth | Request DTO | Response DTO | Repository | ViewModel | UI Screen | Tests | Status (Phase 1) |
| --- | --- | --- | --- | --- | --- | --- | --- | --- | --- |
| `/mobile/health` | `GET` | Public | — | `MobileHealthResponse` | `SystemHealthRepository` | `LoginViewModel` | `AcmsWelcomeScreen` | `ExampleUnitTest` | `PARTIAL` (path needs `mobile/health` under `/api` baseUrl) |
| `/mobile/auth/login` | `POST` | Public | `MobileLoginRequest` | `MobileAuthResponse` | `AuthRepository` | `LoginViewModel` | `AcmsLoginScreen` | `ExampleUnitTest` | `PARTIAL` (path needs `mobile/auth/login`) |
| `/mobile/auth/mfa/verify` | `POST` | Public | `MfaVerifyRequest` | `MobileAuthResponse` | `AuthRepository` | `LoginViewModel` | `AcmsLoginScreen` | `ExampleUnitTest` | `PARTIAL` (path needs `mobile/auth/mfa/verify`) |
| `/mobile/auth/refresh` | `POST` | Public | `RefreshTokenRequest` | `RefreshTokenResponse` | `AuthRepository` / `AcmsAppContainer` | `LoginViewModel` | Background Authenticator | `ExampleUnitTest` | `PARTIAL` (path needs `mobile/auth/refresh`) |
| `/mobile/auth/logout` | `POST` | Public | `LogoutRequest` | `LogoutResponse` | `AuthRepository` | `LoginViewModel` | `PortalHomeScreen` | `ExampleUnitTest` | `PARTIAL` (path needs `mobile/auth/logout`) |
| `/mobile/auth/logout-all` | `POST` | Bearer | `{}` | `LogoutResponse` | `AuthRepository` | `LoginViewModel` | `PortalHomeScreen` | `ExampleUnitTest` | `PARTIAL` (path needs `mobile/auth/logout-all`) |
| `/mobile/auth/me` | `GET` | Bearer | — | `AuthMeResponse` | `AuthRepository` | `LoginViewModel` | `PortalHomeScreen` | `ExampleUnitTest` | `PARTIAL` (path needs `mobile/auth/me`) |
| `/mobile/devices` | `GET` | Bearer | — | Pending (`MobileDevicesResponse`) | — | — | — | — | `NOT_IMPLEMENTED` |
| `/mobile/devices` | `DELETE` | Bearer | Query `deviceId` | Pending (`DeviceRevokeResponse`) | — | — | — | — | `NOT_IMPLEMENTED` |
| `/mobile/messages` | `GET` | Bearer | — | Pending (`MobileMessagesResponse`) | — | — | — | — | `NOT_IMPLEMENTED` |

---

## 2. Registration, Face Challenge, Email OTP & Recovery (`/auth/*`)

| Endpoint | Method | Auth | Request DTO | Response DTO | Repository | ViewModel | UI Screen | Tests | Status (Phase 1) |
| --- | --- | --- | --- | --- | --- | --- | --- | --- | --- |
| `/auth/face/challenge` | `POST` | Public | `{}` | Pending | — | — | — | — | `NOT_IMPLEMENTED` |
| `/auth/face/step` | `POST` | Public | Pending | Pending | — | — | — | — | `NOT_IMPLEMENTED` (`BLOCKED_BY_EXTERNAL_PROVIDER` for 128-d face embeddings) |
| `/auth/register` | `POST` | Public | Pending | Pending | `AuthRepository` (stub) | `LoginViewModel` | `AcmsLoginScreen` (disabled) | `ExampleUnitTest` | `NOT_IMPLEMENTED` (`BLOCKED_BY_EXTERNAL_PROVIDER` for 128-d `photoDescriptor` / `docDescriptor`) |
| `/auth/email/resend` | `POST` | Public | Pending | Pending | — | — | — | — | `NOT_IMPLEMENTED` |
| `/auth/email/verify` | `POST` | Public | Pending | Pending | — | — | — | — | `NOT_IMPLEMENTED` |
| `/auth/password-recovery/start` | `POST` | Public | Legacy `ForgotPasswordRequest` | Legacy `ApiStatusResponse` | Legacy `auth/forgot-password` | `LoginViewModel` | `ForgotPasswordScreen` | — | `NOT_IMPLEMENTED` |
| `/auth/password-recovery/verify` | `POST` | Public | Pending | Pending | — | — | — | — | `NOT_IMPLEMENTED` |
| `/auth/password-recovery/reset` | `POST` | Public | Pending | Pending | — | — | — | — | `NOT_IMPLEMENTED` |
| `/auth/phone-verification/start` | `POST` | Bearer | `{}` | Pending | — | — | — | — | `NOT_IMPLEMENTED` |
| `/auth/phone-verification/verify` | `POST` | Bearer | Pending | Pending | — | — | — | — | `NOT_IMPLEMENTED` |

---

## 3. Profile, Identity Documents, Rubika & Biometric Consent

| Endpoint | Method | Auth | Request DTO | Response DTO | Repository | ViewModel | UI Screen | Tests | Status (Phase 1) |
| --- | --- | --- | --- | --- | --- | --- | --- | --- | --- |
| `/account` | `GET` | Bearer | — | Pending | — | — | — | — | `NOT_IMPLEMENTED` |
| `/account` | `PATCH` | Bearer | Pending | Pending | — | — | — | — | `NOT_IMPLEMENTED` |
| `/account/password` | `POST` | Bearer | Pending | Pending | — | — | — | — | `NOT_IMPLEMENTED` |
| `/account/identity-docs` | `GET` | Bearer | — | Pending | — | — | — | — | `NOT_IMPLEMENTED` |
| `/account/identity-docs` | `POST` | Bearer | Multipart (`file`, `documentType`, `side`) | Pending | — | — | — | — | `NOT_IMPLEMENTED` |
| `/account/identity-docs/{identityId}` | `GET` | Bearer | — | Binary Stream | — | — | — | — | `NOT_IMPLEMENTED` |
| `/account/identity-docs/{identityId}` | `DELETE` | Bearer | — | Pending | — | — | — | — | `NOT_IMPLEMENTED` |
| `/face/photo/{userId}` | `GET` | Bearer | — | Image Stream | — | — | — | — | `NOT_IMPLEMENTED` |
| `/account/biometric` | `DELETE` | Bearer | — | Pending | — | — | — | — | `NOT_IMPLEMENTED` |
| `/messenger/link` | `GET` / `POST` / `DELETE` | Bearer | `{}` on `POST` | Pending | — | — | — | — | `NOT_IMPLEMENTED` |

---

## 4. Family Management (`/account/household`, `/account/family*`)

| Endpoint | Method | Auth | Request DTO | Response DTO | Repository | ViewModel | UI Screen | Tests | Status (Phase 1) |
| --- | --- | --- | --- | --- | --- | --- | --- | --- | --- |
| `/account/household` | `PATCH` | Bearer | Pending (`householdType`) | Pending | — | — | — | — | `NOT_IMPLEMENTED` |
| `/account/family` | `POST` / `DELETE` | Bearer | Pending | Pending | — | — | — | — | `NOT_IMPLEMENTED` |
| `/account/family/{memberId}/documents` | `GET` / `POST` | Bearer | Multipart (`file`, `documentType`, `side`) | Pending | — | — | — | — | `NOT_IMPLEMENTED` |
| `/account/family/{memberId}/documents/{familyDocId}` | `GET` | Bearer | — | Binary Stream | — | — | — | — | `NOT_IMPLEMENTED` |
| `/account/family/{memberId}/photo` | `POST` / `GET` | Bearer | Pending | Pending / Image | — | — | — | — | `NOT_IMPLEMENTED` (`BLOCKED_BY_EXTERNAL_PROVIDER` for 128-d `descriptor`) |
| `/account/family/{memberId}/face/challenge` | `POST` | Bearer | `{}` | Pending | — | — | — | — | `NOT_IMPLEMENTED` |
| `/account/family/{memberId}/face/step` | `POST` | Bearer | Pending | Pending | — | — | — | — | `NOT_IMPLEMENTED` (`BLOCKED_BY_EXTERNAL_PROVIDER` for 128-d `descriptors`) |
| `/account/family/{memberId}/face/verify` | `POST` | Bearer | Pending (`challengeId`) | Pending | — | — | — | — | `NOT_IMPLEMENTED` |
| `/account/family/{memberId}/biometric` | `DELETE` | Bearer | — | Pending | — | — | — | — | `NOT_IMPLEMENTED` |

---

## 5. Public Catalog, Info, Tracking & Complaints

| Endpoint | Method | Auth | Request DTO | Response DTO | Repository | ViewModel | UI Screen | Tests | Status (Phase 1) |
| --- | --- | --- | --- | --- | --- | --- | --- | --- | --- |
| `/announcements` | `GET` | Public | — | Pending | — | — | — | — | `NOT_IMPLEMENTED` |
| `/theme` | `GET` | Public | — | Pending | — | — | — | — | `NOT_IMPLEMENTED` |
| `/media/{mediaId}` | `GET` | Public | — | Image Stream | — | — | — | — | `NOT_IMPLEMENTED` |
| `/seo/redirect` | `GET` | Public | Query `path` | Pending | — | — | — | — | `NOT_IMPLEMENTED` |
| `/services` | `GET` | Public / Optional Bearer | — | Pending | Legacy static `ConsularServiceCatalog` | — | — | — | `NOT_IMPLEMENTED` |
| `/tariffs` | `GET` | Public | — | Pending | — | — | — | — | `NOT_IMPLEMENTED` |
| `/rate` | `GET` | Public | — | Pending | — | — | — | — | `NOT_IMPLEMENTED` |
| `/complaints` | `POST` | Public | Pending (`subject`, `message`) | Pending | — | — | — | — | `NOT_IMPLEMENTED` |
| `/track` | `GET` | Public | Query `code` | Pending | Legacy `services/status/{trackingCode}` | — | — | — | `NOT_IMPLEMENTED` |
| `/verify` | `GET` | Public | Query `t` | Pending | — | — | — | — | `NOT_IMPLEMENTED` |

---

## 6. Consular Applications, Passport & Case Documents

| Endpoint | Method | Auth | Request DTO | Response DTO | Repository | ViewModel | UI Screen | Tests | Status (Phase 1) |
| --- | --- | --- | --- | --- | --- | --- | --- | --- | --- |
| `/requests` | `POST` | Bearer + `Idempotency-Key` | Pending | Pending | Legacy `services/applications` | — | — | — | `NOT_IMPLEMENTED` |
| `/my/applications` | `GET` | Bearer | Query (`page`, `pageSize`, filters) | Pending | — | — | — | — | `NOT_IMPLEMENTED` |
| `/requests/progress` | `GET` | Bearer | Query `id` | Pending | — | — | — | — | `NOT_IMPLEMENTED` |
| `/requests/form` | `GET` | Bearer | Query `id`, optional `part` | HTML Stream | — | — | — | — | `NOT_IMPLEMENTED` |
| `/passport/applications` | `GET` / `POST` | Bearer | Pending | Pending | — | — | — | — | `NOT_IMPLEMENTED` |
| `/passport/applications/{requestId}` | `PATCH` | Bearer | Pending | Pending | — | — | — | — | `NOT_IMPLEMENTED` |
| `/documents` | `GET` | Bearer | Query `requestId` | Pending | — | — | — | — | `NOT_IMPLEMENTED` |
| `/documents` | `POST` | Bearer | Multipart (`file`, `requestId`, `category`) | Pending | — | — | — | — | `NOT_IMPLEMENTED` |
| `/documents/{documentId}` | `GET` | Bearer | Optional query `view=1` | Binary Stream | — | — | — | — | `NOT_IMPLEMENTED` |

---

## 7. Official Forms, Signature & PDF (`/requests/official*`)

| Endpoint | Method | Auth | Request DTO | Response DTO | Repository | ViewModel | UI Screen | Tests | Status (Phase 1) |
| --- | --- | --- | --- | --- | --- | --- | --- | --- | --- |
| `/requests/official` | `GET` | Bearer | Query `id`, `status=1` or `lang` | JSON status or HTML preview | — | — | — | — | `NOT_IMPLEMENTED` |
| `/requests/official` | `POST` | Bearer | Action (`photo`, `rows`, `sign`, `unsign`, `generate`) | Pending | — | — | — | — | `NOT_IMPLEMENTED` |

---

## 8. Invoices & Payments (`/invoices*`, `/pay*`, `/receipt`)

| Endpoint | Method | Auth | Request DTO | Response DTO | Repository | ViewModel | UI Screen | Tests | Status (Phase 1) |
| --- | --- | --- | --- | --- | --- | --- | --- | --- | --- |
| `/invoices` | `GET` | Public | Query `trackingCode` | Pending | — | — | — | — | `NOT_IMPLEMENTED` |
| `/invoices` | `POST` | Bearer | Pending (`trackingCode`, optional `copies`) | Pending | — | — | — | — | `NOT_IMPLEMENTED` |
| `/pay` | `GET` | Public | Optional query `trackingCode` | Pending | — | — | — | — | `NOT_IMPLEMENTED` |
| `/pay/manual` | `GET` | Public | — | Pending | — | — | — | — | `NOT_IMPLEMENTED` |
| `/pay/manual` | `POST` | Bearer | Multipart (`receipt`, `trackingCode`, `receiptRef`, `paidAt`, `bankName`, `note`) | Pending | — | — | — | — | `NOT_IMPLEMENTED` |
| `/pay` | `POST` | Bearer | Pending (`trackingCode`, `paymentMethod`) | Pending | — | — | — | — | `NOT_IMPLEMENTED` |
| `/receipt` | `GET` | Public | Query `trackingCode` | Pending | — | — | — | — | `NOT_IMPLEMENTED` |

---

## 9. Appointments (`/appointments*`)

| Endpoint | Method | Auth | Request DTO | Response DTO | Repository | ViewModel | UI Screen | Tests | Status (Phase 1) |
| --- | --- | --- | --- | --- | --- | --- | --- | --- | --- |
| `/appointments` | `GET` | Bearer | — | Pending | — | — | — | — | `NOT_IMPLEMENTED` |
| `/appointments/slots` | `GET` | Bearer | Query (`consulateId`, `serviceId`, `days`) | Pending | — | — | — | — | `NOT_IMPLEMENTED` |
| `/appointments/recommend` | `GET` | Bearer | Query (`consulateId`, `serviceId`, `period`, `preferredDate`) | Pending | — | — | — | — | `NOT_IMPLEMENTED` |
| `/appointments` | `POST` | Bearer | Pending (`slotId`, `requestId`) | Pending | — | — | — | — | `NOT_IMPLEMENTED` |
| `/appointments/{appointmentId}` | `PATCH` / `DELETE` | Bearer | Pending (`slotId`) / — | Pending | — | — | — | — | `NOT_IMPLEMENTED` |
| `/appointments/{appointmentId}/slip` | `GET` | Bearer | — | HTML Stream | — | — | — | — | `NOT_IMPLEMENTED` |

---

## 10. Biometric v1, Service Verification & Transfers

| Endpoint | Method | Auth | Request DTO | Response DTO | Repository | ViewModel | UI Screen | Tests | Status (Phase 1) |
| --- | --- | --- | --- | --- | --- | --- | --- | --- | --- |
| `/requests/verification/session` | `POST` | Bearer | Pending (`serviceId`, `consent`) | Pending | — | — | — | — | `NOT_IMPLEMENTED` |
| `/requests/verification/challenge` | `POST` | Bearer | Pending (`sessionId`, `kind`) | Pending | — | — | — | — | `NOT_IMPLEMENTED` |
| `/v1/biometric/challenges` | `POST` | Bearer | Pending (`purpose`, `consent`, optional `requestId`) | Pending | — | — | — | — | `NOT_IMPLEMENTED` |
| `/v1/biometric/challenges/{biometricId}/face` | `PUT` | Bearer | Multipart (`face` <= 5,000,000 bytes) | Pending (`202` + `status`) | — | — | — | — | `NOT_IMPLEMENTED` |
| `/v1/biometric/challenges/{biometricId}/phrase` | `PUT` | Bearer | Multipart (`phrase` <= 2,000,000 bytes) | Pending (`202` + `status`) | — | — | — | — | `NOT_IMPLEMENTED` |
| `/v1/biometric/challenges/{biometricId}` | `GET` | Bearer | — | Pending (`status`, `reason`) | — | — | — | — | `NOT_IMPLEMENTED` (`pending_provider` until backend provider configured) |
| `/transfers` | `GET` | Public | Query (`from`, `to`, `amount`) | Pending | — | — | — | — | `NOT_IMPLEMENTED` |
| `/transfers` | `POST` | Bearer | Pending (`sendCur`, `receiveCur`, `amount`, `direction`, `idemKey`, `receiver`, `source`, `purpose`) | Pending | — | — | — | — | `NOT_IMPLEMENTED` |
