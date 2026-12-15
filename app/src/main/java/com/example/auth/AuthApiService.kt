package com.example.auth

import com.example.BuildConfig
import com.example.core.network.AcmsAuthHeaderInterceptor
import com.example.core.network.AcmsNetworkClientFactory
import com.squareup.moshi.Json
import com.squareup.moshi.JsonClass
import retrofit2.http.Body
import retrofit2.http.GET
import retrofit2.http.Header
import retrofit2.http.Headers
import retrofit2.http.POST

@JsonClass(generateAdapter = true)
data class MobileLoginRequest(
    @Json(name = "username") val username: String,
    @Json(name = "password") val password: String,
    @Json(name = "deviceId") val deviceId: String,
    @Json(name = "deviceLabel") val deviceLabel: String,
    @Json(name = "platform") val platform: String = "android",
    @Json(name = "appVersion") val appVersion: String = BuildConfig.VERSION_NAME.take(20),
)

@JsonClass(generateAdapter = true)
data class MobileAuthResponse(
    @Json(name = "accessToken") val accessToken: String? = null,
    @Json(name = "refreshToken") val refreshToken: String? = null,
    @Json(name = "expiresIn") val expiresIn: Long? = null,
    @Json(name = "requestId") val requestId: String? = null,
    @Json(name = "mfaRequired") val mfaRequired: Boolean = false,
    @Json(name = "faceRequired") val faceRequired: Boolean = false,
    @Json(name = "challengeId") val challengeId: String? = null,
    @Json(name = "steps") val steps: List<String>? = null,
    @Json(name = "voiceCode") val voiceCode: String? = null,
    @Json(name = "expiresAt") val expiresAt: String? = null,
)

@JsonClass(generateAdapter = true)
data class MfaVerifyRequest(
    @Json(name = "challengeId") val challengeId: String,
    @Json(name = "code") val code: String,
)

@JsonClass(generateAdapter = true)
data class FaceCompleteRequest(
    @Json(name = "challengeId") val challengeId: String,
)

@JsonClass(generateAdapter = true)
data class RefreshTokenRequest(
    @Json(name = "refreshToken") val refreshToken: String,
)

@JsonClass(generateAdapter = true)
data class RefreshTokenResponse(
    @Json(name = "accessToken") val accessToken: String = "",
    @Json(name = "refreshToken") val refreshToken: String = "",
    @Json(name = "expiresIn") val expiresIn: Long = 0L,
    @Json(name = "requestId") val requestId: String? = null,
)

@JsonClass(generateAdapter = true)
data class LogoutRequest(
    @Json(name = "refreshToken") val refreshToken: String,
)

@JsonClass(generateAdapter = true)
data class LogoutResponse(
    @Json(name = "ok") val ok: Boolean = false,
    @Json(name = "requestId") val requestId: String? = null,
)

@JsonClass(generateAdapter = true)
data class AuthMeResponse(
    @Json(name = "user") val user: AuthMeUser? = null,
    @Json(name = "requestId") val requestId: String? = null,
)

@JsonClass(generateAdapter = true)
data class AuthMeUser(
    @Json(name = "id") val id: String = "",
    @Json(name = "username") val username: String = "",
    @Json(name = "fullName") val fullName: String = "",
    @Json(name = "role") val role: String = "",
    @Json(name = "active") val active: Boolean = false,
)

@JsonClass(generateAdapter = true)
data class AcmsBackendErrorBody(
    @Json(name = "error") val error: String? = null,
    @Json(name = "code") val code: String? = null,
    @Json(name = "requestId") val requestId: String? = null,
)

// Legacy DTOs retained only for unverified registration / password-recovery routes pending backend contracts.
@JsonClass(generateAdapter = true)
data class ForgotPasswordRequest(
    @Json(name = "identifier") val identifier: String,
)

@JsonClass(generateAdapter = true)
data class RegisterRequest(
    @Json(name = "full_name") val fullName: String,
    @Json(name = "document_number") val documentNumber: String,
    @Json(name = "identifier") val identifier: String,
    @Json(name = "password") val password: String,
)

@JsonClass(generateAdapter = true)
data class ApiStatusResponse(
    @Json(name = "status") val status: String = "",
    @Json(name = "message") val message: String = "",
)

interface AuthApiService {
    @Headers("${AcmsAuthHeaderInterceptor.HEADER_INTERNAL_NO_AUTH}: true")
    @POST("auth/login")
    suspend fun login(@Body request: MobileLoginRequest): MobileAuthResponse

    @Headers("${AcmsAuthHeaderInterceptor.HEADER_INTERNAL_NO_AUTH}: true")
    @POST("auth/mfa/verify")
    suspend fun verifyMfa(@Body request: MfaVerifyRequest): MobileAuthResponse

    @Headers("${AcmsAuthHeaderInterceptor.HEADER_INTERNAL_NO_AUTH}: true")
    @POST("auth/face-complete")
    suspend fun completeFaceChallenge(@Body request: FaceCompleteRequest): MobileAuthResponse

    @Headers("${AcmsAuthHeaderInterceptor.HEADER_INTERNAL_NO_AUTH}: true")
    @POST("auth/refresh")
    suspend fun refreshToken(@Body request: RefreshTokenRequest): RefreshTokenResponse

    @Headers("${AcmsAuthHeaderInterceptor.HEADER_INTERNAL_NO_AUTH}: true")
    @POST("auth/logout")
    suspend fun logout(@Body request: LogoutRequest): LogoutResponse

    @POST("auth/logout-all")
    suspend fun logoutAll(): LogoutResponse

    @GET("auth/me")
    suspend fun getMe(): AuthMeResponse

    @GET("auth/me")
    suspend fun getMeWithToken(
        @Header(AcmsAuthHeaderInterceptor.HEADER_AUTHORIZATION) bearerAuthorization: String,
    ): AuthMeResponse

    // Unverified legacy routes pending backend confirmation.
    @Headers("${AcmsAuthHeaderInterceptor.HEADER_INTERNAL_NO_AUTH}: true")
    @POST("auth/forgot-password")
    suspend fun forgotPassword(@Body request: ForgotPasswordRequest): ApiStatusResponse

    @Headers("${AcmsAuthHeaderInterceptor.HEADER_INTERNAL_NO_AUTH}: true")
    @POST("auth/register")
    suspend fun register(@Body request: RegisterRequest): ApiStatusResponse
}

/**
 * Delegates to the shared [AcmsNetworkClientFactory] so all ACMS endpoints share one
 * TLS-hardened OkHttp/Moshi/Retrofit configuration.
 */
object NetworkClientFactory {
    fun createAuthApiService(
        baseUrl: String,
        allowLocalhostHttpForTest: Boolean = false,
        networkFactory: AcmsNetworkClientFactory = AcmsNetworkClientFactory(),
    ): AuthApiService {
        return networkFactory
            .createRetrofit(
                baseUrl = baseUrl,
                allowLocalhostHttpForTest = allowLocalhostHttpForTest,
            )
            .create(AuthApiService::class.java)
    }
}
