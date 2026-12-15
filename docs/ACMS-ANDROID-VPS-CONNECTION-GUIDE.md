# ACMS Android VPS Connection Guide

## 1. Single Centralized Configuration (`ACMS_BASE_URL`)
- **Configuration File:** `.env` (overrides `.env.example` via Secrets Gradle Plugin; never commit `.env` with production secrets).
- **Variable Name:** `ACMS_BASE_URL`
- **Current Temporary Tunnel Value:**
  `ACMS_BASE_URL=https://sandwich-the-air-seconds.trycloudflare.com/api/mobile/`
- **Runtime Reader:** `com.example.core.config.AcmsApiConfig` (`BuildConfig.ACMS_BASE_URL`).

## 2. Path Normalization Rules
- `AcmsApiConfig.normalizeMobileBaseUrl()` automatically ensures:
  - Trailing `/` is present.
  - Duplicate `/api/mobile/api/mobile/` segments are collapsed to `/api/mobile/`.
  - Blank or `UNCONFIGURED` values fail closed (`isBackendConfigured = false`) without crashing on app launch.
  - Cleartext `http://` URLs are rejected outside explicit loopback unit-test flags (`allowLocalhostHttpForTest = true`).

## 3. Switching From Cloudflare Tunnel to Production Domain
1. Update `ACMS_BASE_URL=https://<verified-acms-domain>/api/mobile/` in `.env` (local), AI Studio **Secrets**, or GitHub Actions **Secrets** (`ACMS_BASE_URL`).
2. Rebuild the app (`./gradlew :app:assembleDebug` or signed release build via gated CI).
3. Verify `GET /api/mobile/health` returns `{"ok":true}` from the Welcome screen badge (`server_health_badge`).
4. Note: `https://sandwich-the-air-seconds.trycloudflare.com` is a temporary Cloudflare Tunnel and must be replaced with the permanent HTTPS production domain before public release.
