# ACMS Android Test & Verification Report

## 1. Summary of Executed Verification Commands

| Check | Command / Tool | Result | Details |
|---|---|---|---|
| **Debug Compilation & Packaging** | `compile_applet` | **PASS** | `Build succeeded - the applet is compiled` after final Kotlin/config edits (`BuildConfig.ACMS_API_BASE_URL = "UNCONFIGURED"`). |
| **Release Kotlin Compilation** | `./gradlew :app:compileReleaseKotlin --rerun-tasks` | **PASS** | Compiled release Kotlin sources & Moshi KSP adapters cleanly (`BUILD SUCCESSFUL`). |
| **Android Lint** | `./gradlew :app:lintDebug` | **PASS** | `BUILD SUCCESSFUL` with 0 errors (resolved prior `[ResourceType]` error in `SafeImageAssetLoader.kt`). |
| **Pure JVM Unit Tests (`ExampleUnitTest`)** | `./gradlew :app:testDebugUnitTest --tests com.example.ExampleUnitTest --rerun-tasks` | **PASS (9/9)** | 9 tests executed, 0 skipped, 0 failures, 0 errors (`TEST-com.example.ExampleUnitTest.xml`). |
| **Full Debug Unit Suite (Robolectric)** | `./gradlew :app:testDebugUnitTest` | **BLOCKED (Environment)** | `ExampleUnitTest` (9/9) passes; `AcmsLoginScreenRobolectricTest`, `AcmsSecurityAndAssetTest`, and `ExampleRobolectricTest` fail at `@Before`/`classMethod` in `MavenArtifactFetcher.java:129` (`java.io.IOException`) because this offline build container blocks outbound Maven downloads of the Android SDK 36 Robolectric JAR. Runs with network access in GitHub Actions `ci-verify`. |
| **Release APK Signing (`assembleRelease`)** | — | **NOT TESTED** | Upload keystore (`my-upload-key.jks`), `STORE_PASSWORD`, `KEY_PASSWORD`, and production `ACMS_API_BASE_URL` are intentionally absent in this container. |
| **Live Backend / E2E / Instrumented Tests** | — | **BLOCKED / NOT TESTED** | No Android emulator / ADB in container; ACMS Next.js backend (`ACMS-STAGE64.28`) is unavailable here. |
| **Prohibited URL Scan** | `grep -rnI ... "acms-api\.mfa\.gov\.af|/v1/" .` | **PASS** | Exit code 0 with 0 matches in source, Gradle config, and tests. |

## 2. Covered Pure-JVM Unit Tests (`ExampleUnitTest.kt`, 9/9 PASS)
1. `addition_isCorrect` — sanity check.
2. `iranAndAfghanPhoneValidation_isCorrect` — `+98`/`09`/`0098`/Persian digit normalization (`۰۹۱۲۳۴۵۶۷۸۹`), `+93`/`07` Afghan validation, invalid length rejection.
3. `consularCatalog_providesAllEmbassyServicesRequirementsAndFields` — validates all 7 services have non-empty Dari/Pashto/English titles, requirements, and extra fields.
4. `consularViewModel_validatesFieldsAndDisplaysServiceResult` — verifies client validation errors, submission flow, and tracking lookup using fake `ConsularApiService`.
5. `networkFactory_rejectsBlankOrCleartextAndEnforcesAuthHeaderRules` — verifies blank and `http://` URLs throw `IllegalArgumentException`, authenticated calls attach `Bearer`, `X-Device-Id`, `x-acms-channel: mobile`, and `X-Acms-No-Auth` suppresses auth headers.
6. `tokenAuthenticator_noOpsWithoutDelegateAndRefreshesWithDelegate` — verifies 401 refresh no-ops safely when `refreshDelegate == null` and attaches refreshed Bearer token when configured.
7. `safeApiCall_mapsHttpAndIoErrorsWithoutLeakingDetails` — validates HTTP 401/403/409/429, `SocketTimeoutException`, and `IOException` mapping.
8. `videoRecordingPolicy_andRoleIsolation_enforceConstraints` — validates 10–25s client bounds and `FINANCE`-only RBAC isolation from citizen profile/OCR/face/video destinations.
9. `unconfiguredBackend_failsClosedWithoutCrashing` — verifies unconfigured backend errors map to safe `NetworkOrServerUnavailable` state without uncaught exceptions.
