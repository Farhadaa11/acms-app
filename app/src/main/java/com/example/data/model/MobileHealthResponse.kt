package com.example.data.model

import com.squareup.moshi.Json
import com.squareup.moshi.JsonClass

/**
 * Verified response from `GET /api/mobile/health`:
 * `{"ok":true}`
 */
@JsonClass(generateAdapter = true)
data class MobileHealthResponse(
    @Json(name = "ok") val ok: Boolean = false,
)

/**
 * Verified response from `GET /api/health`:
 * `{"status":"ok","service":"ACMS"}`
 */
@JsonClass(generateAdapter = true)
data class RootHealthResponse(
    @Json(name = "status") val status: String = "",
    @Json(name = "service") val service: String = "",
)
