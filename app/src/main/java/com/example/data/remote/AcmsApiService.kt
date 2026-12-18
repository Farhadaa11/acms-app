package com.example.data.remote

import com.example.core.network.AcmsAuthHeaderInterceptor
import com.example.data.model.MobileHealthResponse
import com.squareup.moshi.Json
import com.squareup.moshi.JsonClass
import okhttp3.ResponseBody
import retrofit2.Response
import retrofit2.http.GET
import retrofit2.http.Headers
import retrofit2.http.Path
import retrofit2.http.Query

@JsonClass(generateAdapter = true)
data class AnnouncementDto(
    @Json(name = "id") val id: String = "",
    @Json(name = "title") val title: String = "",
    @Json(name = "body") val body: String = "",
    @Json(name = "summary") val summary: String? = null,
    @Json(name = "category") val category: String? = null,
    @Json(name = "mediaId") val mediaId: String? = null,
    @Json(name = "publishedAt") val publishedAt: String? = null,
    @Json(name = "createdAt") val createdAt: String? = null,
)

data class ThemeConfigResponse(
    @Json(name = "theme") val theme: Map<String, Any?>? = null,
    @Json(name = "version") val version: String? = null,
)

@JsonClass(generateAdapter = true)
data class SeoRedirectResponse(
    @Json(name = "to") val to: String = "",
    @Json(name = "code") val code: Int? = null,
)

/**
 * Public system health, announcements, theme, media, and redirect endpoints under Laravel `/api`.
 */
interface AcmsApiService {
    @Headers("${AcmsAuthHeaderInterceptor.HEADER_INTERNAL_NO_AUTH}: true")
    @GET("mobile/health")
    suspend fun getMobileHealth(): MobileHealthResponse

    @Headers("${AcmsAuthHeaderInterceptor.HEADER_INTERNAL_NO_AUTH}: true")
    @GET("announcements")
    suspend fun getAnnouncements(): List<AnnouncementDto>

    @Headers("${AcmsAuthHeaderInterceptor.HEADER_INTERNAL_NO_AUTH}: true")
    @GET("theme")
    suspend fun getTheme(): ThemeConfigResponse

    @Headers(
        "${AcmsAuthHeaderInterceptor.HEADER_INTERNAL_NO_AUTH}: true",
        "Accept: image/*,application/octet-stream,application/json",
    )
    @GET("media/{mediaId}")
    suspend fun getPublicMedia(@Path("mediaId") mediaId: String): Response<ResponseBody>

    @Headers("${AcmsAuthHeaderInterceptor.HEADER_INTERNAL_NO_AUTH}: true")
    @GET("seo/redirect")
    suspend fun resolveSeoRedirect(@Query("path") path: String): SeoRedirectResponse
}
