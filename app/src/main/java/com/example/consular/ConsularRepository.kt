package com.example.consular

import com.example.core.network.AcmsNetworkClientFactory
import com.squareup.moshi.Json
import com.squareup.moshi.JsonClass
import retrofit2.HttpException
import retrofit2.http.Body
import retrofit2.http.GET
import retrofit2.http.POST
import retrofit2.http.Path
import java.io.IOException

@JsonClass(generateAdapter = true)
data class ConsularSubmissionRequest(
    @Json(name = "service_type") val serviceType: String,
    @Json(name = "applicant_name") val applicantName: String,
    @Json(name = "father_name") val fatherName: String,
    @Json(name = "document_number") val documentNumber: String,
    @Json(name = "mobile_number") val mobileNumber: String,
    @Json(name = "mission_location") val missionLocation: String,
    @Json(name = "details") val details: Map<String, String>,
)

@JsonClass(generateAdapter = true)
data class ConsularServiceResultResponse(
    @Json(name = "tracking_code") val trackingCode: String = "",
    @Json(name = "status") val status: String = "",
    @Json(name = "result_message") val resultMessage: String = "",
    @Json(name = "updated_at") val updatedAt: String = "",
    @Json(name = "official_portal_url") val officialPortalUrl: String = ConsularServiceCatalog.OFFICIAL_CONSULAR_PORTAL_URL,
)

interface ConsularApiService {
    @POST("services/applications")
    suspend fun submitApplication(@Body request: ConsularSubmissionRequest): ConsularServiceResultResponse

    @GET("services/status/{trackingCode}")
    suspend fun fetchServiceStatus(@Path("trackingCode") trackingCode: String): ConsularServiceResultResponse
}

sealed interface ConsularResultOutcome {
    data class ServerSuccess(val result: ConsularServiceResultResponse) : ConsularResultOutcome
    data class NotFound(val trackingCode: String) : ConsularResultOutcome
    data object RateLimited : ConsularResultOutcome
    data class NetworkOrServerUnavailable(
        val isNetworkError: Boolean,
        val submittedPayloadSummary: Map<String, String> = emptyMap(),
    ) : ConsularResultOutcome
}

class ConsularRepository(
    private val apiService: ConsularApiService,
) {
    suspend fun submitServiceApplication(
        request: ConsularSubmissionRequest,
    ): ConsularResultOutcome {
        return try {
            val response = apiService.submitApplication(request)
            ConsularResultOutcome.ServerSuccess(response)
        } catch (http: HttpException) {
            when (http.code()) {
                404 -> ConsularResultOutcome.NotFound(request.documentNumber)
                429 -> ConsularResultOutcome.RateLimited
                else -> ConsularResultOutcome.NetworkOrServerUnavailable(
                    isNetworkError = false,
                    submittedPayloadSummary = buildPayloadSummary(request),
                )
            }
        } catch (_: IOException) {
            ConsularResultOutcome.NetworkOrServerUnavailable(
                isNetworkError = true,
                submittedPayloadSummary = buildPayloadSummary(request),
            )
        } catch (_: Exception) {
            ConsularResultOutcome.NetworkOrServerUnavailable(
                isNetworkError = false,
                submittedPayloadSummary = buildPayloadSummary(request),
            )
        }
    }

    suspend fun checkTrackingResult(trackingCode: String): ConsularResultOutcome {
        val normalized = trackingCode.trim()
        return try {
            val response = apiService.fetchServiceStatus(normalized)
            ConsularResultOutcome.ServerSuccess(response)
        } catch (http: HttpException) {
            when (http.code()) {
                404 -> ConsularResultOutcome.NotFound(normalized)
                429 -> ConsularResultOutcome.RateLimited
                else -> ConsularResultOutcome.NetworkOrServerUnavailable(isNetworkError = false)
            }
        } catch (_: IOException) {
            ConsularResultOutcome.NetworkOrServerUnavailable(isNetworkError = true)
        } catch (_: Exception) {
            ConsularResultOutcome.NetworkOrServerUnavailable(isNetworkError = false)
        }
    }

    private fun buildPayloadSummary(request: ConsularSubmissionRequest): Map<String, String> =
        buildMap {
            put("service_type", request.serviceType)
            put("applicant_name", request.applicantName)
            put("father_name", request.fatherName)
            put("document_number", request.documentNumber)
            put("mobile_number", request.mobileNumber)
            put("mission_location", request.missionLocation)
            putAll(request.details)
        }

    companion object {
        fun createApiService(
            baseUrl: String,
            allowLocalhostHttpForTest: Boolean = false,
            networkFactory: AcmsNetworkClientFactory = AcmsNetworkClientFactory(),
        ): ConsularApiService {
            return networkFactory
                .createRetrofit(
                    baseUrl = baseUrl,
                    allowLocalhostHttpForTest = allowLocalhostHttpForTest,
                )
                .create(ConsularApiService::class.java)
        }
    }
}
