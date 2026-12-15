# ACMS Android Error Handling

## 1. Centralized Error Mapping (`NetworkResult` & `ApiErrorHandler`)
Located in `com.example.core.network.NetworkResult.kt`:
- `NetworkResult.Success<T>(data)`
- `NetworkResult.Failure.HttpError(code, apiError)` — delegates HTTP status mapping to `Throwable.toAcmsApiError()` (`400 BadRequest`, `401 Unauthorized`, `403 Forbidden`, `404 NotFound`, `409 Conflict`, `422 ValidationFailed`, `429 RateLimited`, `5xx ServerError`).
- `NetworkResult.Failure.TimeoutError` (`SocketTimeoutException`)
- `NetworkResult.Failure.NetworkError` (`IOException`)
- `NetworkResult.Failure.UnconfiguredError` (`IllegalStateException` when `ACMS_BASE_URL` is missing/invalid)
- `NetworkResult.Failure.UnknownError`

## 2. Security & Hygiene Rules
- Raw exception strings, internal hostnames, stack traces, tokens, and user passwords are never surfaced to Compose UI or logged in Logcat.
- `HttpLoggingInterceptor` runs only when `BuildConfig.DEBUG` is true at `Level.BASIC` and redacts `Authorization`, `Cookie`, `Set-Cookie`, and `X-Api-Key`.
- Backend error envelope schema (`code` / `message` / `details` for `/api/mobile/*`) remains to be aligned once the backend handler source is inspected.
