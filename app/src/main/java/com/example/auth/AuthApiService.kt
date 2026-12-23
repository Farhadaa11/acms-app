package com.example.auth

import com.example.BuildConfig
import com.example.core.network.AcmsAuthHeaderInterceptor
import com.example.core.network.AcmsNetworkClientFactory
import com.squareup.moshi.Json
import com.squareup.moshi.JsonClass
import retrofit2.http.Body
import retrofit2.http.DELETE
import retrofit2.http.GET
import retrofit2.http.Header
import retrofit2.http.Headers
import retrofit2.http.POST
import retrofit2.http.Query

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
    @Json(name = "identityVerificationStatus") val identityVerificationStatus: String? = null,
    @Json(name = "identityVerificationNote") val identityVerificationNote: String? = null,
)

@JsonClass(generateAdapter = true)
data class MobileDeviceDto(
    @Json(name = "deviceId") val deviceId: String = "",
    @Json(name = "deviceLabel") val deviceLabel: String? = null,
    @Json(name = "platform") val platform: String? = null,
    @Json(name = "appVersion") val appVersion: String? = null,
    @Json(name = "lastSeenAt") val lastSeenAt: String? = null,
    @Json(name = "revokedAt") val revokedAt: String? = null,
    @Json(name = "current") val current: Boolean = false,
)

@JsonClass(generateAdapter = true)
data class MobileDevicesResponse(
    @Json(name = "devices") val devices: List<MobileDeviceDto> = emptyList(),
    @Json(name = "requestId") val requestId: String? = null,
)

@JsonClass(generateAdapter = true)
data class DeviceRevokeResponse(
    @Json(name = "ok") val ok: Boolean = false,
    @Json(name = "revoked") val revoked: Boolean = false,
    @Json(name = "requestId") val requestId: String? = null,
)

@JsonClass(generateAdapter = true)
data class PasswordRecoveryStartRequest(
    @Json(name = "identifier") val identifier: String,
    @Json(name = "channel") val channel: String,
)

@JsonClass(generateAdapter = true)
data class PasswordRecoveryStartResponse(
    @Json(name = "challengeId") val challengeId: String? = null,
    @Json(name = "channel") val channel: String? = null,
    @Json(name = "message") val message: String? = null,
    @Json(name = "requestId") val requestId: String? = null,
)

@JsonClass(generateAdapter = true)
data class PasswordRecoveryVerifyRequest(
    @Json(name = "challengeId") val challengeId: String,
    @Json(name = "code") val code: String,
)

@JsonClass(generateAdapter = true)
data class PasswordRecoveryVerifyResponse(
    @Json(name = "resetToken") val resetToken: String = "",
    @Json(name = "expiresInSeconds") val expiresInSeconds: Long? = null,
    @Json(name = "requestId") val requestId: String? = null,
)

@JsonClass(generateAdapter = true)
data class PasswordRecoveryResetRequest(
    @Json(name = "resetToken") val resetToken: String,
    @Json(name = "password") val password: String,
    @Json(name = "confirmPassword") val confirmPassword: String,
)

@JsonClass(generateAdapter = true)
data class OkResponse(
    @Json(name = "ok") val ok: Boolean = false,
    @Json(name = "message") val message: String? = null,
    @Json(name = "requestId") val requestId: String? = null,
)

@JsonClass(generateAdapter = true)
data class PhoneVerificationStartResponse(
    @Json(name = "challengeId") val challengeId: String? = null,
    @Json(name = "alreadyVerified") val alreadyVerified: Boolean = false,
    @Json(name = "requestId") val requestId: String? = null,
)

@JsonClass(generateAdapter = true)
data class PhoneVerificationVerifyRequest(
    @Json(name = "challengeId") val challengeId: String,
    @Json(name = "code") val code: String,
)

@JsonClass(generateAdapter = true)
data class AcmsBackendErrorBody(
    @Json(name = "error") val error: String? = null,
    @Json(name = "code") val code: String? = null,
    @Json(name = "requestId") val requestId: String? = null,
)

/**
 * Laravel `/api` Mobile Auth, Device Management, Password Recovery, and Phone Verification APIs
 * per `mobile-fa.md` Sections 3, 4, and 11.
 */
interface AuthApiService {
    @Headers("${AcmsAuthHeaderInterceptor.HEADER_INTERNAL_NO_AUTH}: true")
    @POST("mobile/auth/login")
    suspend fun login(@Body request: MobileLoginRequest): MobileAuthResponse

    @Headers("${AcmsAuthHeaderInterceptor.HEADER_INTERNAL_NO_AUTH}: true")
    @POST("mobile/auth/mfa/verify")
    suspend fun verifyMfa(@Body request: MfaVerifyRequest): MobileAuthResponse

    @Headers("${AcmsAuthHeaderInterceptor.HEADER_INTERNAL_NO_AUTH}: true")
    @POST("mobile/auth/refresh")
    suspend fun refreshToken(@Body request: RefreshTokenRequest): RefreshTokenResponse

    @Headers("${AcmsAuthHeaderInterceptor.HEADER_INTERNAL_NO_AUTH}: true")
    @POST("mobile/auth/logout")
    suspend fun logout(@Body request: LogoutRequest): LogoutResponse

    @POST("mobile/auth/logout-all")
    suspend fun logoutAll(@Body body: Map<String, String> = emptyMap()): LogoutResponse

    @GET("mobile/auth/me")
    suspend fun getMe(): AuthMeResponse

    @GET("mobile/auth/me")
    suspend fun getMeWithToken(
        @Header(AcmsAuthHeaderInterceptor.HEADER_AUTHORIZATION) bearerAuthorization: String,
    ): AuthMeResponse

    @GET("mobile/devices")
    suspend fun listDevices(): MobileDevicesResponse

    @DELETE("mobile/devices")
    suspend fun revokeDevice(@Query("deviceId") deviceId: String): DeviceRevokeResponse

    @Headers("${AcmsAuthHeaderInterceptor.HEADER_INTERNAL_NO_AUTH}: true")
    @POST("auth/password-recovery/start")
    suspend fun startPasswordRecovery(
        @Body request: PasswordRecoveryStartRequest,
    ): PasswordRecoveryStartResponse

    @Headers("${AcmsAuthHeaderInterceptor.HEADER_INTERNAL_NO_AUTH}: true")
    @POST("auth/password-recovery/verify")
    suspend fun verifyPasswordRecovery(
        @Body request: PasswordRecoveryVerifyRequest,
    ): PasswordRecoveryVerifyResponse

    @Headers("${AcmsAuthHeaderInterceptor.HEADER_INTERNAL_NO_AUTH}: true")
    @POST("auth/password-recovery/reset")
    suspend fun resetPasswordRecovery(
        @Body request: PasswordRecoveryResetRequest,
    ): OkResponse

    @POST("auth/phone-verification/start")
    suspend fun startPhoneVerification(
        @Body body: Map<String, String> = emptyMap(),
    ): PhoneVerificationStartResponse

    @POST("auth/phone-verification/verify")
    suspend fun verifyPhone(
        @Body request: PhoneVerificationVerifyRequest,
    ): OkResponse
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
