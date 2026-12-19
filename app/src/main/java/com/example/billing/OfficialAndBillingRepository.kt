package com.example.billing

import com.example.localization.FormText
import com.example.localization.RequestLocale
import com.example.account.BinaryDownloadPayload
import com.example.account.BinaryUploadGuard
import com.example.auth.InputValidator
import com.example.core.network.AcmsDomainResult
import com.example.core.network.AcmsErrorParser
import com.example.core.network.ApiErrorEnvelope
import retrofit2.HttpException
import retrofit2.Response
import okhttp3.ResponseBody
import java.io.IOException
import java.net.SocketTimeoutException
import kotlin.math.abs

object OfficialFormConstraints {
    const val SIGNATURE_WIDTH = 400f
    const val SIGNATURE_HEIGHT = 160f
    const val MAX_STROKES = 40
    const val MAX_POINTS_PER_STROKE = 600
    const val MIN_TOTAL_POINTS = 12
    const val MAX_TOTAL_POINTS = 4000
    const val MAX_TABLE_ROWS = 50
    const val MAX_TABLE_CELL_CHARS = 200
    const val MIN_PHOTO_WIDTH = 300
    const val MIN_PHOTO_HEIGHT = 375
    const val MIN_CROP_WIDTH = 240
    const val MIN_CROP_HEIGHT = 300

    private val ISO_TZ_REGEX = Regex(
        "^\\d{4}-\\d{2}-\\d{2}T\\d{2}:\\d{2}(:\\d{2}(\\.\\d{1,3})?)?(Z|[+-]\\d{2}:\\d{2})$",
    )

    fun isValidCropRect(crop: NormalizedCropRect): Boolean =
        crop.x in 0f..1f &&
            crop.y in 0f..1f &&
            crop.w > 0f &&
            crop.h > 0f &&
            (crop.x + crop.w) <= 1.0001f &&
            (crop.y + crop.h) <= 1.0001f

    fun isValidCroppedPixelAspect(imageWidth: Int, imageHeight: Int, crop: NormalizedCropRect): Boolean {
        if (imageWidth < MIN_PHOTO_WIDTH || imageHeight < MIN_PHOTO_HEIGHT) return false
        if (!isValidCropRect(crop)) return false
        val cw = imageWidth * crop.w
        val ch = imageHeight * crop.h
        if (cw < MIN_CROP_WIDTH || ch < MIN_CROP_HEIGHT) return false
        val ratio = cw / ch
        return abs(ratio - 0.8f) <= 0.08f
    }

    fun validateTableRows(rowsByTable: Map<String, List<Map<String, String>>>): Boolean {
        for ((_, rows) in rowsByTable) {
            if (rows.size > MAX_TABLE_ROWS) return false
            for (row in rows) {
                for ((_, value) in row) {
                    if (value.length > MAX_TABLE_CELL_CHARS) return false
                }
            }
        }
        return true
    }

    /**
     * Scales canvas points to the server's required `400x160` coordinate space and validates
     * `<= 40` strokes, `<= 600` points/stroke, and `12..4000` total points (`mobile-fa.md` Section 7).
     */
    fun normalizeAndValidateStrokes(
        rawStrokes: List<List<Pair<Float, Float>>>,
        canvasWidth: Float,
        canvasHeight: Float,
    ): List<List<List<Float>>>? {
        if (canvasWidth <= 0f || canvasHeight <= 0f) return null
        val nonEmpty = rawStrokes.filter { it.isNotEmpty() }
        if (nonEmpty.isEmpty() || nonEmpty.size > MAX_STROKES) return null
        var totalPoints = 0
        val scaled = nonEmpty.map { stroke ->
            if (stroke.size > MAX_POINTS_PER_STROKE) return null
            totalPoints += stroke.size
            stroke.map { (x, y) ->
                val sx = ((x / canvasWidth) * SIGNATURE_WIDTH).coerceIn(0f, SIGNATURE_WIDTH)
                val sy = ((y / canvasHeight) * SIGNATURE_HEIGHT).coerceIn(0f, SIGNATURE_HEIGHT)
                listOf(sx, sy)
            }
        }
        if (totalPoints !in MIN_TOTAL_POINTS..MAX_TOTAL_POINTS) return null
        return scaled
    }

    fun canGeneratePdf(status: OfficialStatusResponse): Boolean {
        if (!status.supported) return false
        if (!status.signature.equals("VALID", ignoreCase = true)) return false
        return status.blocked.all { it.equals("FORM_NOT_GENERATED", ignoreCase = true) }
    }

    fun isValidIsoDateTimeWithTimezone(raw: String): Boolean =
        ISO_TZ_REGEX.matches(InputValidator.normalizeDigits(raw.trim()))

    fun isSafeHttpsRedirectUrl(rawUrl: String?): Boolean =
        !rawUrl.isNullOrBlank() && rawUrl.trim().startsWith("https://", ignoreCase = true)
}

class OfficialAndBillingRepository(
    private val apiService: OfficialAndBillingApiService,
) {
    suspend fun loadOfficialStatus(requestId: String): AcmsDomainResult<OfficialStatusResponse> =
        execute { apiService.getOfficialStatus(requestId = requestId, status = 1) }

    suspend fun loadOfficialPreviewHtml(requestId: String, lang: String): AcmsDomainResult<String> =
        executeHtml { apiService.getOfficialPreviewHtml(requestId = requestId, lang = lang) }

    suspend fun confirmOfficialPhoto(
        requestId: String,
        documentId: String,
        confirm: Boolean,
        crop: NormalizedCropRect? = null,
    ): AcmsDomainResult<OfficialActionResponse> {
        if (!confirm || documentId.isBlank()) {
            return AcmsDomainResult.ApiError(ApiErrorEnvelope(httpStatus = 422, message = FormText.confirm.inLanguage(RequestLocale.current)))
        }
        if (crop != null && !OfficialFormConstraints.isValidCropRect(crop)) {
            return AcmsDomainResult.ApiError(ApiErrorEnvelope(httpStatus = 422, message = FormText.crop.inLanguage(RequestLocale.current)))
        }
        return execute {
            apiService.postOfficialPhoto(
                OfficialPhotoActionRequest(
                    requestId = requestId,
                    documentId = documentId,
                    confirm = true,
                    crop = crop,
                ),
            )
        }
    }

    suspend fun submitOfficialRows(
        requestId: String,
        rowsByTable: Map<String, List<Map<String, String>>>,
    ): AcmsDomainResult<OfficialActionResponse> {
        if (!OfficialFormConstraints.validateTableRows(rowsByTable)) {
            return AcmsDomainResult.ApiError(ApiErrorEnvelope(httpStatus = 422, message = FormText.table.inLanguage(RequestLocale.current)))
        }
        val trimmed = rowsByTable.mapValues { (_, list) ->
            list.map { row -> row.mapValues { (_, v) -> v.trim() } }
        }
        return execute {
            apiService.postOfficialRows(
                OfficialRowsActionRequest(
                    requestId = requestId,
                    rows = trimmed,
                ),
            )
        }
    }

    suspend fun submitOfficialSignature(
        requestId: String,
        rawStrokes: List<List<Pair<Float, Float>>>,
        canvasWidth: Float,
        canvasHeight: Float,
        confirm: Boolean,
    ): AcmsDomainResult<OfficialActionResponse> {
        if (!confirm) {
            return AcmsDomainResult.ApiError(ApiErrorEnvelope(httpStatus = 422, message = FormText.signatureConfirm.inLanguage(RequestLocale.current)))
        }
        val scaled = OfficialFormConstraints.normalizeAndValidateStrokes(rawStrokes, canvasWidth, canvasHeight)
            ?: return AcmsDomainResult.ApiError(ApiErrorEnvelope(httpStatus = 422, message = FormText.signature.inLanguage(RequestLocale.current)))
        return execute {
            apiService.postOfficialSign(
                OfficialSignActionRequest(
                    requestId = requestId,
                    strokes = scaled,
                    confirm = true,
                ),
            )
        }
    }

    suspend fun unsignOfficialForm(requestId: String): AcmsDomainResult<OfficialActionResponse> =
        execute { apiService.postOfficialUnsign(OfficialUnsignActionRequest(requestId = requestId)) }

    suspend fun generateOfficialPdf(requestId: String, lang: String): AcmsDomainResult<OfficialActionResponse> =
        execute { apiService.postOfficialGenerate(OfficialGenerateActionRequest(requestId = requestId, lang = lang)) }

    suspend fun downloadPrivateDocument(documentId: String): AcmsDomainResult<BinaryDownloadPayload> =
        executeBinary { apiService.downloadDocument(documentId = documentId, view = null) }

    suspend fun getInvoices(trackingCode: String): AcmsDomainResult<List<InvoiceDto>> =
        execute { apiService.getInvoices(trackingCode.trim()).invoices }

    suspend fun createOrReuseInvoice(trackingCode: String, copies: Int?): AcmsDomainResult<InvoiceDto> {
        if (copies != null && copies !in 0..100) {
            return AcmsDomainResult.ApiError(ApiErrorEnvelope(httpStatus = 422, message = FormText.copies.inLanguage(RequestLocale.current)))
        }
        return execute { apiService.createOrReuseInvoice(CreateInvoiceRequest(trackingCode.trim(), copies)) }
    }

    suspend fun getPaymentCapabilities(): AcmsDomainResult<PayCapabilitiesResponse> =
        execute { apiService.getPaymentCapabilities() }

    suspend fun getManualBankAccount(): AcmsDomainResult<ManualPayAccountResponse> =
        execute { apiService.getManualPayAccount() }

    suspend fun submitManualReceipt(
        trackingCode: String,
        receiptRef: String,
        paidAtIsoWithTz: String,
        bankName: String,
        note: String?,
        receiptBytes: ByteArray,
        fileName: String,
    ): AcmsDomainResult<ManualPaySubmitResponse> {
        val cleanRef = InputValidator.normalizeDigits(receiptRef.trim())
        if (!InputValidator.validateReceiptReference(cleanRef)) {
            return AcmsDomainResult.ApiError(ApiErrorEnvelope(httpStatus = 422, message = FormText.receiptRef.inLanguage(RequestLocale.current)))
        }
        if (!OfficialFormConstraints.isValidIsoDateTimeWithTimezone(paidAtIsoWithTz)) {
            return AcmsDomainResult.ApiError(ApiErrorEnvelope(httpStatus = 422, message = FormText.date.inLanguage(RequestLocale.current)))
        }
        if (bankName.isBlank()) {
            return AcmsDomainResult.ApiError(ApiErrorEnvelope(httpStatus = 422, message = FormText.bank.inLanguage(RequestLocale.current)))
        }
        val mime = BinaryUploadGuard.detectDocumentMime(receiptBytes)
        if (mime == null || !BinaryUploadGuard.isWithinSizeLimit(receiptBytes)) {
            return AcmsDomainResult.ApiError(ApiErrorEnvelope(httpStatus = 415, message = FormText.file.inLanguage(RequestLocale.current)))
        }
        val cleanFile = fileName.ifBlank { if (mime == "application/pdf") "receipt.pdf" else "receipt.jpg" }
        return execute {
            apiService.submitManualPayment(
                receipt = BinaryUploadGuard.buildFilePart("receipt", cleanFile, mime, receiptBytes),
                trackingCode = BinaryUploadGuard.textPart(trackingCode.trim()),
                receiptRef = BinaryUploadGuard.textPart(cleanRef),
                paidAt = BinaryUploadGuard.textPart(InputValidator.normalizeDigits(paidAtIsoWithTz.trim())),
                bankName = BinaryUploadGuard.textPart(bankName.trim()),
                note = note?.trim()?.takeIf { it.isNotEmpty() }?.let { BinaryUploadGuard.textPart(it) },
            )
        }
    }

    suspend fun startGatewayPayment(trackingCode: String, paymentMethod: String = "GATEWAY"): AcmsDomainResult<GatewayPayResponse> =
        execute { apiService.startGatewayPayment(GatewayPayRequest(trackingCode.trim(), paymentMethod)) }

    suspend fun getLatestPaymentStatus(trackingCode: String): AcmsDomainResult<PaymentRecordDto?> =
        execute { apiService.getLatestPaymentStatus(trackingCode.trim()).payment }

    suspend fun getReceiptDetails(trackingCode: String): AcmsDomainResult<ReceiptDetailsResponse> =
        execute { apiService.getReceiptDetails(trackingCode.trim()) }

    private suspend fun <T> execute(call: suspend () -> T): AcmsDomainResult<T> {
        return try {
            AcmsDomainResult.Success(call())
        } catch (http: HttpException) {
            AcmsDomainResult.ApiError(AcmsErrorParser.parseHttpException(http))
        } catch (_: SocketTimeoutException) {
            AcmsDomainResult.Timeout
        } catch (_: IOException) {
            AcmsDomainResult.NetworkUnavailable
        } catch (_: Exception) {
            AcmsDomainResult.UnknownError
        }
    }

    private suspend fun executeHtml(call: suspend () -> Response<ResponseBody>): AcmsDomainResult<String> {
        return try {
            val resp = call()
            if (!resp.isSuccessful) {
                val rawErr = runCatching { resp.errorBody()?.string() }.getOrNull()
                return AcmsDomainResult.ApiError(AcmsErrorParser.parseJsonBody(rawErr, resp.code(), resp.headers()["X-Request-Id"]))
            }
            val body = resp.body()?.string().orEmpty()
            val contentType = resp.headers()["Content-Type"].orEmpty().lowercase()
            if (contentType.contains("application/json")) {
                return AcmsDomainResult.ApiError(AcmsErrorParser.parseJsonBody(body, resp.code(), resp.headers()["X-Request-Id"]))
            }
            AcmsDomainResult.Success(body)
        } catch (_: SocketTimeoutException) {
            AcmsDomainResult.Timeout
        } catch (_: IOException) {
            AcmsDomainResult.NetworkUnavailable
        } catch (_: Exception) {
            AcmsDomainResult.UnknownError
        }
    }

    private suspend fun executeBinary(call: suspend () -> Response<ResponseBody>): AcmsDomainResult<BinaryDownloadPayload> {
        return try {
            val resp = call()
            if (!resp.isSuccessful) {
                val rawErr = runCatching { resp.errorBody()?.string() }.getOrNull()
                return AcmsDomainResult.ApiError(AcmsErrorParser.parseJsonBody(rawErr, resp.code(), resp.headers()["X-Request-Id"]))
            }
            val body = resp.body() ?: return AcmsDomainResult.UnknownError
            val contentType = resp.headers()["Content-Type"].orEmpty().lowercase()
            val bytes = body.bytes()
            if (contentType.contains("application/json") || contentType.contains("text/json")) {
                return AcmsDomainResult.ApiError(
                    AcmsErrorParser.parseJsonBody(bytes.toString(Charsets.UTF_8), resp.code(), resp.headers()["X-Request-Id"]),
                )
            }
            val mime = contentType.substringBefore(';').ifBlank {
                BinaryUploadGuard.detectDocumentMime(bytes) ?: "application/octet-stream"
            }
            AcmsDomainResult.Success(BinaryDownloadPayload(mime, bytes))
        } catch (_: SocketTimeoutException) {
            AcmsDomainResult.Timeout
        } catch (_: IOException) {
            AcmsDomainResult.NetworkUnavailable
        } catch (_: Exception) {
            AcmsDomainResult.UnknownError
        }
    }
}
