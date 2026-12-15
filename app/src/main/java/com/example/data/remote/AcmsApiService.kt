package com.example.data.remote

import com.example.core.network.AcmsAuthHeaderInterceptor
import com.example.data.model.MobileHealthResponse
import retrofit2.http.GET
import retrofit2.http.Headers

/**
 * Verified ACMS Mobile API contract surface.
 * Relative paths resolve under centralized `ACMS_BASE_URL` (e.g., `https://.../api/mobile/`).
 * Additional endpoints (`/api/mobile/auth/me`, `/api/mobile/devices`, `/api/mobile/messages`,
 * `/api/account*`, etc.) will be added only after inspecting their exact backend route contracts.
 */
interface AcmsApiService {
    @Headers("${AcmsAuthHeaderInterceptor.HEADER_INTERNAL_NO_AUTH}: true")
    @GET("health")
    suspend fun getMobileHealth(): MobileHealthResponse
}
