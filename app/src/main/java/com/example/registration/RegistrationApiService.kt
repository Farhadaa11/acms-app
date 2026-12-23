package com.example.registration

import com.example.core.network.AcmsAuthHeaderInterceptor
import com.squareup.moshi.Json
import com.squareup.moshi.JsonClass
import retrofit2.http.Body
import retrofit2.http.Headers
import retrofit2.http.POST

@JsonClass(generateAdapter = true)
data class FaceChallengeResponse(
    @Json(name = "challengeId") val challengeId: String = "",
    @Json(name = "steps") val steps: List<String> = emptyList(),
    @Json(name = "expiresAt") val expiresAt: String? = null,
    @Json(name = "requestId") val requestId: String? = null,
)

@JsonClass(generateAdapter = true)
data class FaceCameraMetaDto(
    @Json(name = "label") val label: String,
    @Json(name = "webdriver") val webdriver: Boolean = false,
)

@JsonClass(generateAdapter = true)
data class FacePromptDto(
    @Json(name = "step") val step: String,
    @Json(name = "t") val t: Long,
)

@JsonClass(generateAdapter = true)
data class FaceStepRequest(
    @Json(name = "challengeId") val challengeId: String,
    @Json(name = "stage") val stage: String,
    @Json(name = "clientMs") val clientMs: Long,
    @Json(name = "frames") val frames: List<List<Double>>,
    @Json(name = "descriptors") val descriptors: List<List<Double>>,
    @Json(name = "camera") val camera: FaceCameraMetaDto,
    @Json(name = "consent") val consent: Boolean,
    @Json(name = "multiFace") val multiFace: Int,
    @Json(name = "prompts") val prompts: List<FacePromptDto>? = null,
)

@JsonClass(generateAdapter = true)
data class FaceStepResponse(
    @Json(name = "ok") val ok: Boolean = false,
    @Json(name = "next") val next: String? = null,
    @Json(name = "done") val done: Boolean = false,
    @Json(name = "stage") val stage: String? = null,
    @Json(name = "requestId") val requestId: String? = null,
)

@JsonClass(generateAdapter = true)
data class RegisterRequest(
    @Json(name = "fullName") val fullName: String,
    @Json(name = "fatherName") val fatherName: String,
    @Json(name = "phone") val phone: String,
    @Json(name = "dateOfBirth") val dateOfBirth: String,
    @Json(name = "gender") val gender: String,
    @Json(name = "nationality") val nationality: String,
    @Json(name = "residenceCountry") val residenceCountry: String,
    @Json(name = "residenceCity") val residenceCity: String,
    @Json(name = "address") val address: String,
    @Json(name = "postalCode") val postalCode: String,
    @Json(name = "identityDocumentType") val identityDocumentType: String,
    @Json(name = "identityDocumentNumber") val identityDocumentNumber: String,
    @Json(name = "track") val track: String,
    @Json(name = "username") val username: String,
    @Json(name = "password") val password: String,
    @Json(name = "confirmPassword") val confirmPassword: String,
    @Json(name = "email") val email: String,
    @Json(name = "photo") val photo: String,
    @Json(name = "photoDescriptor") val photoDescriptor: List<Double>,
    @Json(name = "docDescriptor") val docDescriptor: List<Double>? = null,
    @Json(name = "consent") val consent: Boolean,
    @Json(name = "photoFeeConsent") val photoFeeConsent: Boolean,
    @Json(name = "challengeId") val challengeId: String,
    @Json(name = "documentPhoto") val documentPhoto: String? = null,
)

@JsonClass(generateAdapter = true)
data class RegisterResponse(
    @Json(name = "status") val status: String = "",
    @Json(name = "challengeId") val challengeId: String? = null,
    @Json(name = "email") val email: String? = null,
    @Json(name = "message") val message: String? = null,
    @Json(name = "requestId") val requestId: String? = null,
)

@JsonClass(generateAdapter = true)
data class EmailResendRequest(
    @Json(name = "email") val email: String,
)

@JsonClass(generateAdapter = true)
data class EmailResendResponse(
    @Json(name = "challengeId") val challengeId: String = "",
    @Json(name = "message") val message: String? = null,
    @Json(name = "requestId") val requestId: String? = null,
)

@JsonClass(generateAdapter = true)
data class EmailVerifyRequest(
    @Json(name = "email") val email: String,
    @Json(name = "challengeId") val challengeId: String,
    @Json(name = "code") val code: String,
)

@JsonClass(generateAdapter = true)
data class EmailVerifyResponse(
    @Json(name = "emailVerified") val emailVerified: Boolean = false,
    @Json(name = "next") val next: String? = null,
    @Json(name = "message") val message: String? = null,
    @Json(name = "requestId") val requestId: String? = null,
    @Json(name = "reviewToken") val reviewToken: String? = null,
    @Json(name = "identityVerificationStatus") val identityVerificationStatus: String? = null,
)

/**
 * Laravel `/api` 6-stage citizen registration and email verification APIs (`mobile-fa.md` Sections 4 & 11).
 */
interface RegistrationApiService {
    @Headers("${AcmsAuthHeaderInterceptor.HEADER_INTERNAL_NO_AUTH}: true")
    @POST("auth/face/challenge")
    suspend fun createFaceChallenge(@Body body: Map<String, String> = emptyMap()): FaceChallengeResponse

    @Headers("${AcmsAuthHeaderInterceptor.HEADER_INTERNAL_NO_AUTH}: true")
    @POST("auth/face/step")
    suspend fun submitFaceStep(@Body request: FaceStepRequest): FaceStepResponse

    @Headers("${AcmsAuthHeaderInterceptor.HEADER_INTERNAL_NO_AUTH}: true")
    @POST("auth/register")
    suspend fun register(@Body request: RegisterRequest): RegisterResponse

    @Headers("${AcmsAuthHeaderInterceptor.HEADER_INTERNAL_NO_AUTH}: true")
    @POST("auth/email/resend")
    suspend fun resendEmailVerification(@Body request: EmailResendRequest): EmailResendResponse

    @Headers("${AcmsAuthHeaderInterceptor.HEADER_INTERNAL_NO_AUTH}: true")
    @POST("auth/email/status")
    suspend fun identityStatus(@Body body: Map<String, String>): Map<String, String?>

    @Headers("${AcmsAuthHeaderInterceptor.HEADER_INTERNAL_NO_AUTH}: true")
    @POST("auth/email/verify")
    suspend fun verifyEmail(@Body request: EmailVerifyRequest): EmailVerifyResponse
}
