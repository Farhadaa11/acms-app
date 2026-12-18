package com.example.portal

import com.example.core.network.AcmsAuthHeaderInterceptor
import com.squareup.moshi.Json
import com.squareup.moshi.JsonClass
import okhttp3.MultipartBody
import okhttp3.ResponseBody
import retrofit2.Response
import retrofit2.http.Body
import retrofit2.http.DELETE
import retrofit2.http.GET
import retrofit2.http.Headers
import retrofit2.http.Multipart
import retrofit2.http.PATCH
import retrofit2.http.POST
import retrofit2.http.PUT
import retrofit2.http.Part
import retrofit2.http.Path
import retrofit2.http.Query

@JsonClass(generateAdapter = true)
data class AppointmentDto(
    @Json(name = "id") val id: String = "",
    @Json(name = "reference") val reference: String = "",
    @Json(name = "consulateId") val consulateId: String? = null,
    @Json(name = "serviceId") val serviceId: String? = null,
    @Json(name = "requestId") val requestId: String? = null,
    @Json(name = "startsAt") val startsAt: String = "",
    @Json(name = "endsAt") val endsAt: String = "",
    @Json(name = "status") val status: String = "",
)

@JsonClass(generateAdapter = true)
data class AppointmentSlotDto(
    @Json(name = "id") val id: String = "",
    @Json(name = "remaining") val remaining: Int = 0,
    @Json(name = "startsAt") val startsAt: String = "",
    @Json(name = "endsAt") val endsAt: String = "",
    @Json(name = "score") val score: Double? = null,
)

@JsonClass(generateAdapter = true)
data class AppointmentRecommendResponse(
    @Json(name = "recommendations") val recommendations: List<AppointmentSlotDto> = emptyList(),
)

@JsonClass(generateAdapter = true)
data class BookAppointmentRequest(
    @Json(name = "slotId") val slotId: String,
    @Json(name = "requestId") val requestId: String? = null,
)

@JsonClass(generateAdapter = true)
data class BookAppointmentResponse(
    @Json(name = "id") val id: String? = null,
    @Json(name = "reference") val reference: String = "",
    @Json(name = "startsAt") val startsAt: String = "",
    @Json(name = "endsAt") val endsAt: String = "",
)

@JsonClass(generateAdapter = true)
data class RescheduleAppointmentRequest(
    @Json(name = "slotId") val slotId: String,
)

@JsonClass(generateAdapter = true)
data class RescheduleAppointmentResponse(
    @Json(name = "ok") val ok: Boolean = false,
    @Json(name = "startsAt") val startsAt: String? = null,
    @Json(name = "endsAt") val endsAt: String? = null,
)

@JsonClass(generateAdapter = true)
data class PortalOkResponse(
    @Json(name = "ok") val ok: Boolean = false,
)

@JsonClass(generateAdapter = true)
data class MobileMessageDto(
    @Json(name = "id") val id: String = "",
    @Json(name = "requestId") val requestId: String? = null,
    @Json(name = "trackingCode") val trackingCode: String? = null,
    @Json(name = "body") val body: String = "",
    @Json(name = "createdAt") val createdAt: String? = null,
)

@JsonClass(generateAdapter = true)
data class MobileMessagesResponse(
    @Json(name = "items") val items: List<MobileMessageDto> = emptyList(),
)

@JsonClass(generateAdapter = true)
data class ServiceVerifySessionRequest(
    @Json(name = "serviceId") val serviceId: String,
    @Json(name = "consent") val consent: Boolean = true,
)

@JsonClass(generateAdapter = true)
data class ServiceVerifySessionResponse(
    @Json(name = "sessionId") val sessionId: String = "",
    @Json(name = "expiresAt") val expiresAt: String = "",
)

@JsonClass(generateAdapter = true)
data class ServiceVerifyChallengeRequest(
    @Json(name = "sessionId") val sessionId: String,
    @Json(name = "kind") val kind: String,
)

@JsonClass(generateAdapter = true)
data class ServiceVerifyChallengeResponse(
    @Json(name = "checkId") val checkId: String = "",
    @Json(name = "challengeToken") val challengeToken: String = "",
    @Json(name = "prompt") val prompt: String? = null,
    @Json(name = "kind") val kind: String? = null,
)

@JsonClass(generateAdapter = true)
data class CreateV1BiometricRequest(
    @Json(name = "purpose") val purpose: String,
    @Json(name = "consent") val consent: Boolean = true,
    @Json(name = "requestId") val requestId: String? = null,
)

@JsonClass(generateAdapter = true)
data class CreateV1BiometricResponse(
    @Json(name = "challengeId") val challengeId: String = "",
    @Json(name = "phrase") val phrase: String? = null,
    @Json(name = "nonce") val nonce: String? = null,
    @Json(name = "expiresAt") val expiresAt: String? = null,
)

@JsonClass(generateAdapter = true)
data class V1BiometricStatusResponse(
    @Json(name = "status") val status: String = "",
    @Json(name = "reason") val reason: String? = null,
)

@JsonClass(generateAdapter = true)
data class TransferQuoteResponse(
    @Json(name = "fee") val fee: Double = 0.0,
    @Json(name = "receive") val receive: Double = 0.0,
    @Json(name = "rate") val rate: Double = 0.0,
)

@JsonClass(generateAdapter = true)
data class SubmitTransferRequest(
    @Json(name = "sendCur") val sendCur: String,
    @Json(name = "receiveCur") val receiveCur: String,
    @Json(name = "amount") val amount: Double,
    @Json(name = "direction") val direction: String = "SEND",
    @Json(name = "idemKey") val idemKey: String,
    @Json(name = "receiver") val receiver: String,
    @Json(name = "source") val source: String,
    @Json(name = "purpose") val purpose: String,
)

@JsonClass(generateAdapter = true)
data class SubmitTransferResponse(
    @Json(name = "ref") val ref: String = "",
    @Json(name = "status") val status: String = "",
)

interface PortalFeaturesApiService {
    @GET("appointments")
    suspend fun getAppointments(): List<AppointmentDto>

    @GET("appointments/slots")
    suspend fun getAppointmentSlots(
        @Query("consulateId") consulateId: String,
        @Query("serviceId") serviceId: String,
        @Query("days") days: Int = 7,
    ): List<AppointmentSlotDto>

    @GET("appointments/recommend")
    suspend fun recommendAppointments(
        @Query("consulateId") consulateId: String,
        @Query("serviceId") serviceId: String,
        @Query("period") period: String = "ANY",
        @Query("preferredDate") preferredDate: String? = null,
    ): AppointmentRecommendResponse

    @POST("appointments")
    suspend fun bookAppointment(@Body request: BookAppointmentRequest): BookAppointmentResponse

    @PATCH("appointments/{appointmentId}")
    suspend fun rescheduleAppointment(
        @Path("appointmentId") appointmentId: String,
        @Body request: RescheduleAppointmentRequest,
    ): RescheduleAppointmentResponse

    @DELETE("appointments/{appointmentId}")
    suspend fun cancelAppointment(@Path("appointmentId") appointmentId: String): PortalOkResponse

    @GET("appointments/{appointmentId}/slip")
    suspend fun getAppointmentSlipHtml(@Path("appointmentId") appointmentId: String): Response<ResponseBody>

    @GET("mobile/messages")
    suspend fun getMobileMessages(): MobileMessagesResponse

    @POST("requests/verification/session")
    suspend fun startServiceVerificationSession(@Body request: ServiceVerifySessionRequest): ServiceVerifySessionResponse

    @POST("requests/verification/challenge")
    suspend fun issueServiceVerificationChallenge(@Body request: ServiceVerifyChallengeRequest): ServiceVerifyChallengeResponse

    @POST("v1/biometric/challenges")
    suspend fun createV1BiometricChallenge(@Body request: CreateV1BiometricRequest): CreateV1BiometricResponse

    @Multipart
    @PUT("v1/biometric/challenges/{biometricId}/face")
    suspend fun uploadV1Face(
        @Path("biometricId") biometricId: String,
        @Part face: MultipartBody.Part,
    ): V1BiometricStatusResponse

    @Multipart
    @PUT("v1/biometric/challenges/{biometricId}/phrase")
    suspend fun uploadV1Phrase(
        @Path("biometricId") biometricId: String,
        @Part phrase: MultipartBody.Part,
    ): V1BiometricStatusResponse

    @GET("v1/biometric/challenges/{biometricId}")
    suspend fun getV1BiometricStatus(@Path("biometricId") biometricId: String): V1BiometricStatusResponse

    @Headers("${AcmsAuthHeaderInterceptor.HEADER_INTERNAL_NO_AUTH}: true")
    @GET("transfers")
    suspend fun calculateTransferQuote(
        @Query("from") fromCurrency: String,
        @Query("to") toCurrency: String,
        @Query("amount") amount: Double,
    ): TransferQuoteResponse

    @POST("transfers")
    suspend fun submitTransfer(@Body request: SubmitTransferRequest): SubmitTransferResponse
}
