package com.example.billing

import com.example.core.network.AcmsAuthHeaderInterceptor
import com.squareup.moshi.Json
import com.squareup.moshi.JsonClass
import okhttp3.MultipartBody
import okhttp3.RequestBody
import okhttp3.ResponseBody
import retrofit2.Response
import retrofit2.http.Body
import retrofit2.http.GET
import retrofit2.http.Headers
import retrofit2.http.Multipart
import retrofit2.http.POST
import retrofit2.http.Part
import retrofit2.http.Path
import retrofit2.http.Query

@JsonClass(generateAdapter = true)
data class OfficialTableColumnDto(
    @Json(name = "key") val key: String = "",
    @Json(name = "label") val label: String? = null,
)

@JsonClass(generateAdapter = true)
data class OfficialTableDefDto(
    @Json(name = "key") val key: String = "",
    @Json(name = "label") val label: String? = null,
    @Json(name = "cols") val cols: List<OfficialTableColumnDto> = emptyList(),
    @Json(name = "rows") val rows: List<Map<String, String>> = emptyList(),
)

@JsonClass(generateAdapter = true)
data class OfficialLangOptionDto(
    @Json(name = "code") val code: String = "",
    @Json(name = "label") val label: String? = null,
)

@JsonClass(generateAdapter = true)
data class OfficialStatusResponse(
    @Json(name = "supported") val supported: Boolean = false,
    @Json(name = "photo") val photo: String? = null,
    @Json(name = "photoDocId") val photoDocId: String? = null,
    @Json(name = "signature") val signature: String? = null,
    @Json(name = "signedAt") val signedAt: String? = null,
    @Json(name = "blocked") val blocked: List<String> = emptyList(),
    @Json(name = "tables") val tables: List<OfficialTableDefDto> = emptyList(),
    @Json(name = "langs") val langs: List<String> = emptyList(),
    @Json(name = "formDocumentId") val formDocumentId: String? = null,
)

@JsonClass(generateAdapter = true)
data class NormalizedCropRect(
    @Json(name = "x") val x: Float,
    @Json(name = "y") val y: Float,
    @Json(name = "w") val w: Float,
    @Json(name = "h") val h: Float,
)

@JsonClass(generateAdapter = true)
data class OfficialPhotoActionRequest(
    @Json(name = "requestId") val requestId: String,
    @Json(name = "action") val action: String = "photo",
    @Json(name = "documentId") val documentId: String,
    @Json(name = "confirm") val confirm: Boolean = true,
    @Json(name = "crop") val crop: NormalizedCropRect? = null,
)

@JsonClass(generateAdapter = true)
data class OfficialRowsActionRequest(
    @Json(name = "requestId") val requestId: String,
    @Json(name = "action") val action: String = "rows",
    @Json(name = "rows") val rows: Map<String, List<Map<String, String>>>,
)

@JsonClass(generateAdapter = true)
data class OfficialSignActionRequest(
    @Json(name = "requestId") val requestId: String,
    @Json(name = "action") val action: String = "sign",
    @Json(name = "strokes") val strokes: List<List<List<Float>>>,
    @Json(name = "confirm") val confirm: Boolean = true,
)

@JsonClass(generateAdapter = true)
data class OfficialUnsignActionRequest(
    @Json(name = "requestId") val requestId: String,
    @Json(name = "action") val action: String = "unsign",
)

@JsonClass(generateAdapter = true)
data class OfficialGenerateActionRequest(
    @Json(name = "requestId") val requestId: String,
    @Json(name = "action") val action: String = "generate",
    @Json(name = "lang") val lang: String,
)

@JsonClass(generateAdapter = true)
data class OfficialActionResponse(
    @Json(name = "ok") val ok: Boolean = false,
    @Json(name = "signedAt") val signedAt: String? = null,
    @Json(name = "documentId") val documentId: String? = null,
    @Json(name = "language") val language: String? = null,
    @Json(name = "bytes") val bytes: Long? = null,
)

@JsonClass(generateAdapter = true)
data class InvoiceLineItemDto(
    @Json(name = "label") val label: String? = null,
    @Json(name = "title") val title: String? = null,
    @Json(name = "quantity") val quantity: Int? = null,
    @Json(name = "amountRial") val amountRial: Long? = null,
    @Json(name = "amountToman") val amountToman: Long? = null,
)

@JsonClass(generateAdapter = true)
data class InvoiceDto(
    @Json(name = "id") val id: String = "",
    @Json(name = "number") val number: String = "",
    @Json(name = "status") val status: String = "",
    @Json(name = "currency") val currency: String = "IRR",
    @Json(name = "convertedRial") val convertedRial: Long? = null,
    @Json(name = "priceToman") val priceToman: Long? = null,
    @Json(name = "priceUsdCents") val priceUsdCents: Long? = null,
    @Json(name = "copies") val copies: Int? = null,
    @Json(name = "validUntil") val validUntil: String? = null,
    @Json(name = "lineItems") val lineItems: List<InvoiceLineItemDto> = emptyList(),
)

@JsonClass(generateAdapter = true)
data class InvoicesListResponse(
    @Json(name = "invoices") val invoices: List<InvoiceDto> = emptyList(),
)

@JsonClass(generateAdapter = true)
data class CreateInvoiceRequest(
    @Json(name = "trackingCode") val trackingCode: String,
    @Json(name = "copies") val copies: Int? = null,
)

@JsonClass(generateAdapter = true)
data class PayBankInfoDto(
    @Json(name = "bankName") val bankName: String? = null,
    @Json(name = "accountNumber") val accountNumber: String? = null,
    @Json(name = "iban") val iban: String? = null,
)

@JsonClass(generateAdapter = true)
data class PayCapabilitiesResponse(
    @Json(name = "mode") val mode: String = "OFF",
    @Json(name = "bank") val bank: PayBankInfoDto? = null,
    @Json(name = "gatewayAvailable") val gatewayAvailable: Boolean = false,
)

@JsonClass(generateAdapter = true)
data class ManualPayAccountResponse(
    @Json(name = "enabled") val enabled: Boolean = false,
    @Json(name = "bankName") val bankName: String? = null,
    @Json(name = "accountNumber") val accountNumber: String? = null,
    @Json(name = "iban") val iban: String? = null,
)

@JsonClass(generateAdapter = true)
data class ManualPaySubmitResponse(
    @Json(name = "reference") val reference: String = "",
    @Json(name = "status") val status: String = "",
    @Json(name = "amountRial") val amountRial: Long? = null,
)

@JsonClass(generateAdapter = true)
data class GatewayPayRequest(
    @Json(name = "trackingCode") val trackingCode: String,
    @Json(name = "paymentMethod") val paymentMethod: String = "GATEWAY",
)

@JsonClass(generateAdapter = true)
data class GatewayPayResponse(
    @Json(name = "reference") val reference: String = "",
    @Json(name = "redirectUrl") val redirectUrl: String? = null,
)

@JsonClass(generateAdapter = true)
data class PaymentRecordDto(
    @Json(name = "id") val id: String? = null,
    @Json(name = "reference") val reference: String? = null,
    @Json(name = "status") val status: String = "",
    @Json(name = "method") val method: String? = null,
    @Json(name = "amount") val amount: Long? = null,
    @Json(name = "currency") val currency: String? = null,
    @Json(name = "documentId") val documentId: String? = null,
    @Json(name = "createdAt") val createdAt: String? = null,
)

@JsonClass(generateAdapter = true)
data class LatestPaymentResponse(
    @Json(name = "payment") val payment: PaymentRecordDto? = null,
)

@JsonClass(generateAdapter = true)
data class ReceiptMetaDto(
    @Json(name = "documentId") val documentId: String? = null,
    @Json(name = "reference") val reference: String? = null,
    @Json(name = "status") val status: String? = null,
    @Json(name = "issuedAt") val issuedAt: String? = null,
)

@JsonClass(generateAdapter = true)
data class ReceiptDetailsResponse(
    @Json(name = "receipt") val receipt: ReceiptMetaDto? = null,
    @Json(name = "payment") val payment: PaymentRecordDto? = null,
    @Json(name = "invoice") val invoice: InvoiceDto? = null,
)

interface OfficialAndBillingApiService {
    @GET("requests/official")
    suspend fun getOfficialStatus(
        @Query("id") requestId: String,
        @Query("status") status: Int = 1,
    ): OfficialStatusResponse

    @GET("requests/official")
    suspend fun getOfficialPreviewHtml(
        @Query("id") requestId: String,
        @Query("lang") lang: String,
    ): Response<ResponseBody>

    @POST("requests/official")
    suspend fun postOfficialPhoto(@Body request: OfficialPhotoActionRequest): OfficialActionResponse

    @POST("requests/official")
    suspend fun postOfficialRows(@Body request: OfficialRowsActionRequest): OfficialActionResponse

    @POST("requests/official")
    suspend fun postOfficialSign(@Body request: OfficialSignActionRequest): OfficialActionResponse

    @POST("requests/official")
    suspend fun postOfficialUnsign(@Body request: OfficialUnsignActionRequest): OfficialActionResponse

    @POST("requests/official")
    suspend fun postOfficialGenerate(@Body request: OfficialGenerateActionRequest): OfficialActionResponse

    @GET("documents/{documentId}")
    suspend fun downloadDocument(
        @Path("documentId") documentId: String,
        @Query("view") view: Int? = null,
    ): Response<ResponseBody>

    @Headers("${AcmsAuthHeaderInterceptor.HEADER_INTERNAL_NO_AUTH}: true")
    @GET("invoices")
    suspend fun getInvoices(@Query("trackingCode") trackingCode: String): InvoicesListResponse

    @POST("invoices")
    suspend fun createOrReuseInvoice(@Body request: CreateInvoiceRequest): InvoiceDto

    @Headers("${AcmsAuthHeaderInterceptor.HEADER_INTERNAL_NO_AUTH}: true")
    @GET("pay")
    suspend fun getPaymentCapabilities(): PayCapabilitiesResponse

    @GET("pay/manual")
    suspend fun getManualPayAccount(): ManualPayAccountResponse

    @Multipart
    @POST("pay/manual")
    suspend fun submitManualPayment(
        @Part receipt: MultipartBody.Part,
        @Part("trackingCode") trackingCode: RequestBody,
        @Part("receiptRef") receiptRef: RequestBody,
        @Part("paidAt") paidAt: RequestBody,
        @Part("bankName") bankName: RequestBody,
        @Part("note") note: RequestBody?,
    ): ManualPaySubmitResponse

    @POST("pay")
    suspend fun startGatewayPayment(@Body request: GatewayPayRequest): GatewayPayResponse

    @Headers("${AcmsAuthHeaderInterceptor.HEADER_INTERNAL_NO_AUTH}: true")
    @GET("pay")
    suspend fun getLatestPaymentStatus(@Query("trackingCode") trackingCode: String): LatestPaymentResponse

    @Headers("${AcmsAuthHeaderInterceptor.HEADER_INTERNAL_NO_AUTH}: true")
    @GET("receipt")
    suspend fun getReceiptDetails(@Query("trackingCode") trackingCode: String): ReceiptDetailsResponse
}
