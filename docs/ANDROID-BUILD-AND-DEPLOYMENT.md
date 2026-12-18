# ACMS Citizen Android — Build, Verification & Deployment Guide

## Environment & Configuration
- **Namespace:** `com.example` (`app/build.gradle.kts`)
- **Application ID:** `com.aistudio.applet.kyluqn`
- **SDK Levels:** `minSdk = 24`, `targetSdk = 36`, `compileSdk = 36.1`
- **API Base URL:** Configured via Secrets Gradle Plugin (`.env` / AI Studio Secrets panel) using `ACMS_BASE_URL` pointing to the Laravel `/api` root (e.g., `https://<host>/api/`). Do not hardcode credentials or create `local.properties`.

## Verification Commands
- **Debug Compilation & IDE Build:** `compile_applet`
- **Release Kotlin Compilation:** `./gradlew :app:compileReleaseKotlin`
- **Pure-JVM Unit Test Suite:**
  ```bash
  ./gradlew :app:testDebugUnitTest \
    --tests com.example.ExampleUnitTest \
    --tests com.example.Phase3RegistrationUnitTest \
    --tests com.example.Phase4AccountUnitTest \
    --tests com.example.Phase5CasesUnitTest \
    --tests com.example.Phase6BillingUnitTest \
    --tests com.example.Phase7PortalUnitTest
  ```

## Pre-Release Checklist Before Play / VPS Rollout
1. Bundle and wire a verified 128-d face descriptor TFLite/native extractor implementing `FaceDescriptorExtractor` to replace `UnconfiguredFaceDescriptorExtractor` (`BLOCKED_BY_EXTERNAL_PROVIDER`).
2. Supply production `ACMS_BASE_URL` pointing to the TLS-terminated ACMS Laravel `/api` endpoint.
3. Verify live E2E flows on a physical Android device or connected test environment (camera preview capture, manual receipt upload, payment gateway round-trip, and live `v1` biometric provider status).
4. Configure release upload keystore environment variables (`KEYSTORE_PATH`, `STORE_PASSWORD`, `KEY_PASSWORD`) in CI/release environment without modifying `signingConfigs`.
