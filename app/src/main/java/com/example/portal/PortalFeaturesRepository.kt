package com.example.portal

import com.example.localization.FormText
import com.example.localization.RequestLocale
import com.example.account.AccountApiService
import com.example.account.AccountDashboardResponse
import com.example.account.BinaryDownloadPayload
import com.example.account.BinaryUploadGuard
import com.example.auth.InputValidator
import com.example.core.network.AcmsDomainResult
import com.example.core.network.AcmsErrorParser
import com.example.core.network.ApiErrorEnvelope
import com.example.data.remote.AcmsApiService
import com.example.data.remote.AnnouncementDto
import com.example.data.remote.SeoRedirectResponse
import com.example.data.remote.ThemeConfigResponse
import com.example.registration.RegistrationPhotoValidator
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.MultipartBody
import okhttp3.RequestBody.Companion.toRequestBody
import okhttp3.ResponseBody
import retrofit2.HttpException
import retrofit2.Response
import java.io.IOException
import java.net.SocketTimeoutException
import java.time.Instant
import java.util.UUID

object PortalBusinessRules {
    const val MAX_ACTIVE_APPOINTMENTS = 3
    const val MIN_SLOT_SEARCH_DAYS = 1
    const val MAX_SLOT_SEARCH_DAYS = 31
    const val MIN_CHANGE_OR_CANCEL_NOTICE_MS = 4L * 60L * 60L * 1000L
    const val V1_FACE_MAX_BYTES = 5_000_000
    const val V1_PHRASE_MAX_BYTES = 2_000_000
    const val MAX_BIOMETRIC_STATUS_CHECKS = 5

    private val ELIGIBLE_CASE_STATUSES = setOf(
        "DOCUMENTS_COMPLETED",
        "EXPERT_APPROVED",
        "MANAGER_APPROVED",
        "IN_PROGRESS",
    )

    fun isCaseEligibleForLinkedAppointment(status: String?): Boolean =
        status?.trim()?.uppercase() in ELIGIBLE_CASE_STATUSES

    fun isSlotSearchDaysValid(days: Int): Boolean = days in MIN_SLOT_SEARCH_DAYS..MAX_SLOT_SEARCH_DAYS

    fun countActiveAppointments(appointments: List<AppointmentDto>): Int =
        appointments.count { !it.status.equals("CANCELLED", true) && !it.status.equals("COMPLETED", true) }

    fun canRescheduleOrCancel(startsAtIso: String, nowEpochMs: Long): Boolean {
        val startMs = runCatching { Instant.parse(startsAtIso.trim()).toEpochMilli() }.getOrNull() ?: return true
        return (startMs - nowEpochMs) >= MIN_CHANGE_OR_CANCEL_NOTICE_MS
    }

    fun isValidV1FaceUpload(bytes: ByteArray): Boolean =
        bytes.isNotEmpty() && bytes.size <= V1_FACE_MAX_BYTES &&
            (RegistrationPhotoValidator.detectImageMime(bytes) != null)

    fun isValidV1PhraseUpload(bytes: ByteArray): Boolean =
        bytes.isNotEmpty() && bytes.size <= V1_PHRASE_MAX_BYTES && isLikelyAudioBytes(bytes)

    /**
     * Checks common audio headers (RIFF/WAV, ID3/MP3, OggS, ftyp/M4A/AAC, FLAC, WebM/EBML)
     * or ADTS AAC sync bytes (`0xFF 0xF1/0xF9`). Rejects disguised HTML/JSON payloads.
     */
    fun isLikelyAudioBytes(bytes: ByteArray): Boolean {
        if (bytes.size < 4) return false
        val b0 = bytes[0].toInt() and 0xFF
        val b1 = bytes[1].toInt() and 0xFF
        val b2 = bytes[2].toInt() and 0xFF
        val b3 = bytes[3].toInt() and 0xFF
        val isRiff = b0 == 'R'.code && b1 == 'I'.code && b2 == 'F'.code && b3 == 'F'.code
        val isId3 = b0 == 'I'.code && b1 == 'D'.code && b2 == '3'.code
        val isOgg = b0 == 'O'.code && b1 == 'g'.code && b2 == 'g'.code && b3 == 'S'.code
        val isFlac = b0 == 'f'.code && b1 == 'L'.code && b2 == 'a'.code && b3 == 'C'.code
        val isEbml = b0 == 0x1A && b1 == 0x45 && b2 == 0xDF && b3 == 0xA3
        val isMp3Sync = b0 == 0xFF && (b1 and 0xE0) == 0xE0
        val isFtyp = bytes.size >= 8 && bytes[4].toInt() == 'f'.code && bytes[5].toInt() == 't'.code &&
            bytes[6].toInt() == 'y'.code && bytes[7].toInt() == 'p'.code
        return isRiff || isId3 || isOgg || isFlac || isEbml || isMp3Sync || isFtyp
    }
}

class PortalFeaturesRepository(
    private val portalApi: PortalFeaturesApiService,
    private val publicApi: AcmsApiService,
    private val accountApi: AccountApiService,
) {
    fun generateTransferIdemKey(): String = UUID.randomUUID().toString()

    suspend fun loadAccountDashboard(): AcmsDomainResult<AccountDashboardResponse> =
        execute { accountApi.getAccount() }

    suspend fun loadAnnouncements(): AcmsDomainResult<List<AnnouncementDto>> =
        execute { publicApi.getAnnouncements().take(6) }

    suspend fun loadThemeConfig(): AcmsDomainResult<ThemeConfigResponse> =
        execute { publicApi.getTheme() }

    suspend fun loadPublicMedia(mediaId: String): AcmsDomainResult<BinaryDownloadPayload> =
        executeBinary { publicApi.getPublicMedia(mediaId) }

    suspend fun resolveSeoRedirect(path: String): AcmsDomainResult<SeoRedirectResponse> =
        execute { publicApi.resolveSeoRedirect(path.trim()) }

    suspend fun getAppointments(): AcmsDomainResult<List<AppointmentDto>> =
        execute { portalApi.getAppointments() }

    suspend fun getSlots(consulateId: String, serviceId: String, days: Int): AcmsDomainResult<List<AppointmentSlotDto>> {
        if (consulateId.isBlank() || serviceId.isBlank() || !PortalBusinessRules.isSlotSearchDaysValid(days)) {
            return AcmsDomainResult.ApiError(ApiErrorEnvelope(httpStatus = 422, message = FormText.days.inLanguage(RequestLocale.current)))
        }
        return execute { portalApi.getAppointmentSlots(consulateId, serviceId, days) }
    }

    suspend fun getRecommendations(
        consulateId: String,
        serviceId: String,
        period: String,
        preferredDate: String?,
    ): AcmsDomainResult<List<AppointmentSlotDto>> =
        execute {
            portalApi.recommendAppointments(
                consulateId = consulateId,
                serviceId = serviceId,
                period = period,
                preferredDate = preferredDate?.trim()?.ifBlank { null },
            ).recommendations.take(5)
        }

    suspend fun bookAppointment(slotId: String, requestId: String?): AcmsDomainResult<BookAppointmentResponse> =
        execute {
            portalApi.bookAppointment(
                BookAppointmentRequest(
                    slotId = slotId,
                    requestId = requestId?.trim()?.ifBlank { null },
                ),
            )
        }

    suspend fun rescheduleAppointment(appointmentId: String, newSlotId: String): AcmsDomainResult<RescheduleAppointmentResponse> =
        execute { portalApi.rescheduleAppointment(appointmentId, RescheduleAppointmentRequest(newSlotId)) }

    suspend fun cancelAppointment(appointmentId: String): AcmsDomainResult<PortalOkResponse> =
        execute { portalApi.cancelAppointment(appointmentId) }

    suspend fun loadAppointmentSlipHtml(appointmentId: String): AcmsDomainResult<String> =
        executeHtml { portalApi.getAppointmentSlipHtml(appointmentId) }

    suspend fun loadMobileMessages(): AcmsDomainResult<List<MobileMessageDto>> =
        execute { portalApi.getMobileMessages().items }

    suspend fun startServiceVerificationSession(serviceId: String, consent: Boolean): AcmsDomainResult<ServiceVerifySessionResponse> {
        if (!consent || serviceId.isBlank()) {
            return AcmsDomainResult.ApiError(ApiErrorEnvelope(httpStatus = 422, message = FormText.serviceConsent.inLanguage(RequestLocale.current)))
        }
        return execute { portalApi.startServiceVerificationSession(ServiceVerifySessionRequest(serviceId, consent = true)) }
    }

    suspend fun issueServiceVerificationChallenge(sessionId: String, kind: String): AcmsDomainResult<ServiceVerifyChallengeResponse> =
        execute { portalApi.issueServiceVerificationChallenge(ServiceVerifyChallengeRequest(sessionId, kind)) }

    suspend fun createV1BiometricChallenge(
        purpose: String,
        consent: Boolean,
        requestId: String?,
    ): AcmsDomainResult<CreateV1BiometricResponse> {
        if (!consent) {
            return AcmsDomainResult.ApiError(ApiErrorEnvelope(httpStatus = 422, message = FormText.consent.inLanguage(RequestLocale.current)))
        }
        if (purpose.equals("request", ignoreCase = true) && requestId.isNullOrBlank()) {
            return AcmsDomainResult.ApiError(ApiErrorEnvelope(httpStatus = 422, message = FormText.requestRequired.inLanguage(RequestLocale.current)))
        }
        return execute {
            portalApi.createV1BiometricChallenge(
                CreateV1BiometricRequest(
                    purpose = purpose,
                    consent = true,
                    requestId = requestId?.trim()?.ifBlank { null },
                ),
            )
        }
    }

    suspend fun uploadV1Face(biometricId: String, bytes: ByteArray, fileName: String = "face.jpg"): AcmsDomainResult<V1BiometricStatusResponse> {
        if (!PortalBusinessRules.isValidV1FaceUpload(bytes)) {
            return AcmsDomainResult.ApiError(ApiErrorEnvelope(httpStatus = 415, message = FormText.image.inLanguage(RequestLocale.current)))
        }
        val mime = RegistrationPhotoValidator.detectImageMime(bytes) ?: "image/jpeg"
        val part = MultipartBody.Part.createFormData("face", fileName.ifBlank { "face.jpg" }, bytes.toRequestBody(mime.toMediaType()))
        return execute { portalApi.uploadV1Face(biometricId, part) }
    }

    suspend fun uploadV1Phrase(biometricId: String, bytes: ByteArray, fileName: String = "phrase.m4a"): AcmsDomainResult<V1BiometricStatusResponse> {
        if (!PortalBusinessRules.isValidV1PhraseUpload(bytes)) {
            return AcmsDomainResult.ApiError(ApiErrorEnvelope(httpStatus = 415, message = FormText.audio.inLanguage(RequestLocale.current)))
        }
        val part = MultipartBody.Part.createFormData("phrase", fileName.ifBlank { "phrase.m4a" }, bytes.toRequestBody("audio/mp4".toMediaType()))
        return execute { portalApi.uploadV1Phrase(biometricId, part) }
    }

    suspend fun checkV1BiometricStatus(biometricId: String): AcmsDomainResult<V1BiometricStatusResponse> =
        execute { portalApi.getV1BiometricStatus(biometricId) }

    suspend fun calculateTransferQuote(fromCur: String, toCur: String, amount: Double): AcmsDomainResult<TransferQuoteResponse> {
        if (amount <= 0.0) {
            return AcmsDomainResult.ApiError(ApiErrorEnvelope(httpStatus = 422, message = FormText.amount.inLanguage(RequestLocale.current)))
        }
        return execute { portalApi.calculateTransferQuote(fromCur.trim().uppercase(), toCur.trim().uppercase(), amount) }
    }

    suspend fun submitTransfer(request: SubmitTransferRequest): AcmsDomainResult<SubmitTransferResponse> {
        if (request.amount <= 0.0 ||
            !InputValidator.isValidIdempotencyKey(request.idemKey) ||
            request.receiver.isBlank() ||
            request.source.isBlank() ||
            request.purpose.isBlank()
        ) {
            return AcmsDomainResult.ApiError(ApiErrorEnvelope(httpStatus = 422, message = FormText.transfer.inLanguage(RequestLocale.current)))
        }
        return execute { portalApi.submitTransfer(request) }
    }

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
                RegistrationPhotoValidator.detectImageMime(bytes) ?: "application/octet-stream"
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
