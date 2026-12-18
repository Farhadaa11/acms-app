package com.example.cases

import com.example.core.network.AcmsAuthHeaderInterceptor
import com.squareup.moshi.Json
import com.squareup.moshi.JsonClass
import okhttp3.MultipartBody
import okhttp3.RequestBody
import okhttp3.ResponseBody
import retrofit2.Response
import retrofit2.http.Body
import retrofit2.http.GET
import retrofit2.http.Header
import retrofit2.http.Headers
import retrofit2.http.Multipart
import retrofit2.http.PATCH
import retrofit2.http.POST
import retrofit2.http.Part
import retrofit2.http.Path
import retrofit2.http.Query

@JsonClass(generateAdapter = true)
data class ServiceCatalogItemDto(
    @Json(name = "id") val id: String = "",
    @Json(name = "code") val code: String = "",
    @Json(name = "name") val name: String = "",
    @Json(name = "title") val title: String? = null,
    @Json(name = "description") val description: String? = null,
    @Json(name = "formSchema") val formSchema: String? = null,
    @Json(name = "priceToman") val priceToman: Long? = null,
    @Json(name = "priceUsdCents") val priceUsdCents: Long? = null,
    @Json(name = "priceAvailable") val priceAvailable: Boolean = true,
) {
    val displayName: String get() = title?.takeIf { it.isNotBlank() } ?: name.ifBlank { code }
}

@JsonClass(generateAdapter = true)
data class CreateRequestPayload(
    @Json(name = "serviceId") val serviceId: String,
    @Json(name = "notes") val notes: String? = null,
    @Json(name = "formData") val formData: Map<String, String> = emptyMap(),
)

@JsonClass(generateAdapter = true)
data class CreateRequestResponse(
    @Json(name = "requestId") val requestId: String = "",
    @Json(name = "trackingCode") val trackingCode: String = "",
    @Json(name = "consulateId") val consulateId: String? = null,
    @Json(name = "identityReview") val identityReview: String? = null,
    @Json(name = "fee") val fee: Long? = null,
)

@JsonClass(generateAdapter = true)
data class MyApplicationItemDto(
    @Json(name = "id") val id: String = "",
    @Json(name = "trackingCode") val trackingCode: String = "",
    @Json(name = "serviceId") val serviceId: String? = null,
    @Json(name = "serviceCode") val serviceCode: String? = null,
    @Json(name = "serviceName") val serviceName: String? = null,
    @Json(name = "consulateId") val consulateId: String? = null,
    @Json(name = "status") val status: String = "",
    @Json(name = "paymentStatus") val paymentStatus: String? = null,
    @Json(name = "nextAction") val nextAction: String? = null,
    @Json(name = "createdAt") val createdAt: String? = null,
    @Json(name = "updatedAt") val updatedAt: String? = null,
)

@JsonClass(generateAdapter = true)
data class MyApplicationsPageResponse(
    @Json(name = "items") val items: List<MyApplicationItemDto> = emptyList(),
    @Json(name = "page") val page: Int = 1,
    @Json(name = "pageSize") val pageSize: Int = 10,
    @Json(name = "pages") val pages: Int = 1,
    @Json(name = "total") val total: Int = 0,
)

@JsonClass(generateAdapter = true)
data class CaseStageDto(
    @Json(name = "key") val key: String = "",
    @Json(name = "label") val label: String = "",
    @Json(name = "completed") val completed: Boolean = false,
    @Json(name = "current") val current: Boolean = false,
)

@JsonClass(generateAdapter = true)
data class CaseEventDto(
    @Json(name = "id") val id: String? = null,
    @Json(name = "type") val type: String? = null,
    @Json(name = "message") val message: String? = null,
    @Json(name = "note") val note: String? = null,
    @Json(name = "createdAt") val createdAt: String? = null,
)

@JsonClass(generateAdapter = true)
data class CasePdfDto(
    @Json(name = "id") val id: String = "",
    @Json(name = "documentId") val documentId: String? = null,
    @Json(name = "label") val label: String? = null,
    @Json(name = "language") val language: String? = null,
)

@JsonClass(generateAdapter = true)
data class RequestProgressResponse(
    @Json(name = "stages") val stages: List<CaseStageDto> = emptyList(),
    @Json(name = "percent") val percent: Int = 0,
    @Json(name = "currentKey") val currentKey: String? = null,
    @Json(name = "events") val events: List<CaseEventDto> = emptyList(),
    @Json(name = "missingDocs") val missingDocs: List<String> = emptyList(),
    @Json(name = "pdfs") val pdfs: List<CasePdfDto> = emptyList(),
    @Json(name = "canProceedToPayment") val canProceedToPayment: Boolean = false,
)

@JsonClass(generateAdapter = true)
data class PassportPathDto(
    @Json(name = "path") val path: String = "",
    @Json(name = "pathCode") val pathCode: String? = null,
    @Json(name = "label") val label: String? = null,
    @Json(name = "description") val description: String? = null,
)

@JsonClass(generateAdapter = true)
data class PassportPathsResponse(
    @Json(name = "paths") val paths: List<PassportPathDto> = emptyList(),
)

@JsonClass(generateAdapter = true)
data class CreatePassportDraftRequest(
    @Json(name = "path") val path: String,
    @Json(name = "formData") val formData: Map<String, String> = emptyMap(),
)

@JsonClass(generateAdapter = true)
data class PatchPassportRequest(
    @Json(name = "formData") val formData: Map<String, String> = emptyMap(),
    @Json(name = "submit") val submit: Boolean = false,
)

@JsonClass(generateAdapter = true)
data class PassportApplicationResponse(
    @Json(name = "id") val id: String = "",
    @Json(name = "trackingCode") val trackingCode: String? = null,
    @Json(name = "status") val status: String? = null,
    @Json(name = "missingDocuments") val missingDocuments: List<String> = emptyList(),
    @Json(name = "errors") val errors: Map<String, List<String>> = emptyMap(),
)

@JsonClass(generateAdapter = true)
data class CaseDocumentDto(
    @Json(name = "id") val id: String = "",
    @Json(name = "category") val category: String = "",
    @Json(name = "version") val version: Int = 1,
    @Json(name = "status") val status: String = "",
    @Json(name = "reviewNote") val reviewNote: String? = null,
    @Json(name = "fileName") val fileName: String? = null,
    @Json(name = "mimeType") val mimeType: String? = null,
    @Json(name = "createdAt") val createdAt: String? = null,
)

@JsonClass(generateAdapter = true)
data class CaseChecklistItemDto(
    @Json(name = "category") val category: String = "",
    @Json(name = "label") val label: String? = null,
    @Json(name = "required") val required: Boolean = true,
    @Json(name = "status") val status: String? = null,
    @Json(name = "reviewNote") val reviewNote: String? = null,
)

@JsonClass(generateAdapter = true)
data class DocumentsReadyDto(
    @Json(name = "finance") val finance: Boolean = false,
    @Json(name = "staff") val staff: Boolean = false,
)

@JsonClass(generateAdapter = true)
data class CaseDocumentsResponse(
    @Json(name = "docs") val docs: List<CaseDocumentDto> = emptyList(),
    @Json(name = "checklist") val checklist: List<CaseChecklistItemDto> = emptyList(),
    @Json(name = "ready") val ready: DocumentsReadyDto? = null,
)

@JsonClass(generateAdapter = true)
data class CaseDocumentUploadResponse(
    @Json(name = "id") val id: String = "",
    @Json(name = "version") val version: Int = 1,
    @Json(name = "status") val status: String? = null,
)

@JsonClass(generateAdapter = true)
data class TariffItemDto(
    @Json(name = "code") val code: String = "",
    @Json(name = "name") val name: String = "",
    @Json(name = "priceToman") val priceToman: Long? = null,
    @Json(name = "priceUsdCents") val priceUsdCents: Long? = null,
    @Json(name = "priceRial") val priceRial: Long? = null,
    @Json(name = "priceAvailable") val priceAvailable: Boolean = true,
)

@JsonClass(generateAdapter = true)
data class TariffsResponse(
    @Json(name = "rate") val rate: Double? = null,
    @Json(name = "rateReason") val rateReason: String? = null,
    @Json(name = "items") val items: List<TariffItemDto> = emptyList(),
)

@JsonClass(generateAdapter = true)
data class ExchangeRateResponse(
    @Json(name = "available") val available: Boolean = false,
    @Json(name = "rate") val rate: Double? = null,
    @Json(name = "stale") val stale: Boolean = false,
)

@JsonClass(generateAdapter = true)
data class PublicTrackResponse(
    @Json(name = "trackingCode") val trackingCode: String? = null,
    @Json(name = "status") val status: String = "",
    @Json(name = "paymentStatus") val paymentStatus: String? = null,
    @Json(name = "events") val events: List<CaseEventDto> = emptyList(),
)

@JsonClass(generateAdapter = true)
data class DocumentVerifyResponse(
    @Json(name = "valid") val valid: Boolean = false,
    @Json(name = "reason") val reason: String? = null,
    @Json(name = "trackingCode") val trackingCode: String? = null,
    @Json(name = "documentType") val documentType: String? = null,
    @Json(name = "issuedAt") val issuedAt: String? = null,
    @Json(name = "holderName") val holderName: String? = null,
)

@JsonClass(generateAdapter = true)
data class ComplaintRequest(
    @Json(name = "subject") val subject: String,
    @Json(name = "message") val message: String,
)

@JsonClass(generateAdapter = true)
data class ComplaintResponse(
    @Json(name = "trackingCode") val trackingCode: String = "",
    @Json(name = "message") val message: String? = null,
)

interface CasesApiService {
    @GET("services")
    suspend fun getServices(): List<ServiceCatalogItemDto>

    @Headers("${AcmsAuthHeaderInterceptor.HEADER_INTERNAL_NO_AUTH}: true")
    @GET("services")
    suspend fun getPublicServices(): List<ServiceCatalogItemDto>

    @POST("requests")
    suspend fun createRequest(
        @Header("Idempotency-Key") idempotencyKey: String,
        @Body payload: CreateRequestPayload,
    ): CreateRequestResponse

    @GET("my/applications")
    suspend fun getMyApplications(
        @Query("page") page: Int = 1,
        @Query("pageSize") pageSize: Int = 10,
        @Query("q") query: String? = null,
        @Query("service") serviceCode: String? = null,
        @Query("status") status: String? = null,
        @Query("pay") pay: String? = null,
        @Query("sort") sort: String? = null,
    ): MyApplicationsPageResponse

    @GET("requests/progress")
    suspend fun getRequestProgress(@Query("id") requestId: String): RequestProgressResponse

    @GET("requests/form")
    suspend fun getRequestFormHtml(
        @Query("id") requestId: String,
        @Query("part") part: String? = null,
    ): Response<ResponseBody>

    @GET("passport/applications")
    suspend fun getPassportPaths(): PassportPathsResponse

    @POST("passport/applications")
    suspend fun createPassportDraft(@Body request: CreatePassportDraftRequest): PassportApplicationResponse

    @PATCH("passport/applications/{requestId}")
    suspend fun updatePassportApplication(
        @Path("requestId") requestId: String,
        @Body request: PatchPassportRequest,
    ): PassportApplicationResponse

    @GET("documents")
    suspend fun getCaseDocuments(@Query("requestId") requestId: String): CaseDocumentsResponse

    @Multipart
    @POST("documents")
    suspend fun uploadCaseDocument(
        @Part file: MultipartBody.Part,
        @Part("requestId") requestId: RequestBody,
        @Part("category") category: RequestBody,
    ): CaseDocumentUploadResponse

    @GET("documents/{documentId}")
    suspend fun getCaseDocumentBytes(
        @Path("documentId") documentId: String,
        @Query("view") view: Int? = null,
    ): Response<ResponseBody>

    @Headers("${AcmsAuthHeaderInterceptor.HEADER_INTERNAL_NO_AUTH}: true")
    @GET("tariffs")
    suspend fun getTariffs(): TariffsResponse

    @Headers("${AcmsAuthHeaderInterceptor.HEADER_INTERNAL_NO_AUTH}: true")
    @GET("rate")
    suspend fun getRate(): ExchangeRateResponse

    @Headers("${AcmsAuthHeaderInterceptor.HEADER_INTERNAL_NO_AUTH}: true")
    @GET("track")
    suspend fun trackPublic(@Query("code") trackingCode: String): PublicTrackResponse

    @Headers("${AcmsAuthHeaderInterceptor.HEADER_INTERNAL_NO_AUTH}: true")
    @GET("verify")
    suspend fun verifySignedDocument(@Query("t") signedToken: String): DocumentVerifyResponse

    @Headers("${AcmsAuthHeaderInterceptor.HEADER_INTERNAL_NO_AUTH}: true")
    @POST("complaints")
    suspend fun submitComplaint(@Body request: ComplaintRequest): ComplaintResponse
}
