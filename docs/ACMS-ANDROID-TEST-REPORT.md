# ACMS Android Test & Build Report (Phase 5 — Verified Mobile Authentication)

## Executed Commands & Observed Outcomes
| Check | Command | Status | Details |
|---|---|---|---|
| **Gradle Debug BuildConfig** | `./gradlew :app:generateDebugBuildConfig` | **PASS** | Generated `BuildConfig.ACMS_BASE_URL = "https://sandwich-the-air-seconds.trycloudflare.com/api/mobile/"`. |
| **Pure JVM Unit Tests (`ExampleUnitTest`)** | `./gradlew :app:testDebugUnitTest --tests com.example.ExampleUnitTest --rerun-tasks` | **PASS (23/23)** | 23 tests executed, 0 failed, 0 skipped (`app/build/test-results/testDebugUnitTest/TEST-com.example.ExampleUnitTest.xml`): covers all 11 Phase 5 auth cases (login request fields & `CITIZEN` persistence, `INVALID_CREDENTIALS`/`ACCOUNT_LOCKED`/`RATE_LIMITED`+`Retry-After`/`MFA_SETUP_REQUIRED`/`FACE_ENROLL_REQUIRED`, `mfaRequired` & `verifyMfa`, `faceRequired` & `completeFaceChallenge`, rotating `auth/refresh`, `401`/`INVALID_TOKEN` session wipe, `auth/logout` & `auth/logout-all`, `auth/me` `CITIZEN` vs non-`CITIZEN`/inactive, `AcmsTokenAuthenticator` 401 retry & `auth/*` loop guard, `IOException` safe mapping, concurrent single-flight refresh), fail-closed registration (`SimpleApiOutcome.ContractUnavailable` + `AuthUiError.REGISTRATION_CONTRACT_PENDING`), plus Phase 4 health/config/catalog/validation tests. |
| **Debug APK Build** | `./gradlew :app:assembleDebug` + `compile_applet` | **PASS** | `app/build/outputs/apk/debug/app-debug.apk` built cleanly. |
| **Debug App Bundle (AAB)** | `./gradlew :app:bundleDebug` | **PASS** | `app/build/outputs/bundle/debug/app-debug.aab` built cleanly. |
| **Android Lint** | `./gradlew :app:lintDebug` | **PASS** | 0 errors (`app/build/reports/lint-results-debug.html`). |
| **Release Kotlin Compilation** | `./gradlew :app:compileReleaseKotlin` | **PASS** | Release Kotlin + Moshi KSP compilation succeeded cleanly. |
| **Full Debug Unit Test Suite (`Robolectric`)** | `./gradlew :app:testDebugUnitTest --rerun-tasks` | **FAILED / BLOCKED AT RUNTIME (Offline Container)** | Kotlin test sources (`AcmsLoginScreenRobolectricTest`, `AcmsSecurityAndAssetTest`, `ExampleRobolectricTest`) compiled cleanly, then failed at runtime in `MavenArtifactFetcher.java:129` (`IOException` at `HttpURLConnection.java:2034`) because outbound network access to download Robolectric Android SDK 36 runtime jars is blocked in this container. |
| **Live VPS Integration Test** | — | **NOT PERFORMED** | Container lacks outbound HTTPS network access to reach `https://sandwich-the-air-seconds.trycloudflare.com/api/mobile/`. |
| **Physical Device / Emulator Test** | — | **NOT TESTED** | No physical Android device, emulator, or ADB access exists in this container. |
| **Release APK / AAB Signing (`assembleRelease` / `bundleRelease`)** | — | **NOT TESTED** | Release upload keystore (`my-upload-key.jks`), `STORE_PASSWORD`, and `KEY_PASSWORD` are intentionally excluded from this workspace. |
