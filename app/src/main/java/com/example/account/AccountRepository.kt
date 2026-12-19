package com.example.account

import com.example.localization.FormText
import com.example.localization.RequestLocale
import com.example.auth.InputValidator
import com.example.core.network.AcmsDomainResult
import com.example.core.network.AcmsErrorParser
import com.example.core.network.ApiErrorEnvelope
import com.example.registration.FaceChallengeResponse
import com.example.registration.FaceStage
import com.example.registration.FaceStepOutcome
import com.example.registration.PhotoValidationResult
import com.example.registration.RegistrationPhotoValidator
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.MultipartBody
import okhttp3.RequestBody.Companion.toRequestBody
import okhttp3.ResponseBody
import retrofit2.HttpException
import retrofit2.Response
import java.io.IOException
import java.net.SocketTimeoutException

enum class DocumentSide(val apiValue: String) {
    FRONT("FRONT"),
    BACK("BACK"),
    VISA_PAGE("VISA_PAGE"),
}

enum class HouseholdType(val apiValue: String) {
    SOLO("SOLO"),
    FAMILY("FAMILY"),
}

enum class FamilyRelationship(val apiValue: String) {
    SPOUSE("SPOUSE"),
    CHILD("CHILD"),
    FATHER("FATHER"),
    MOTHER("MOTHER"),
    SIBLING("SIBLING"),
    OTHER("OTHER"),
}

data class BinaryDownloadPayload(
    val mimeType: String,
    val bytes: ByteArray,
)

sealed interface AccountPatchOutcome {
    data class Updated(val profileVersion: String) : AccountPatchOutcome
    data class VersionConflict(val envelope: ApiErrorEnvelope) : AccountPatchOutcome
    data class ApiError(val envelope: ApiErrorEnvelope) : AccountPatchOutcome
    data object NetworkUnavailable : AccountPatchOutcome
    data object ServerUnavailable : AccountPatchOutcome
}

object BinaryUploadGuard {
    const val MAX_DOCUMENT_BYTES = 5 * 1024 * 1024 // 5 MiB binary limit

    fun detectDocumentMime(bytes: ByteArray): String? {
        RegistrationPhotoValidator.detectImageMime(bytes)?.let { return it }
        if (bytes.size >= 4 &&
            bytes[0] == 0x25.toByte() && // %
            bytes[1] == 0x50.toByte() && // P
            bytes[2] == 0x44.toByte() && // D
            bytes[3] == 0x46.toByte()    // F
        ) {
            return "application/pdf"
        }
        return null
    }

    fun isWithinSizeLimit(bytes: ByteArray): Boolean =
        bytes.isNotEmpty() && bytes.size <= MAX_DOCUMENT_BYTES

    fun buildFilePart(
        fieldName: String,
        fileName: String,
        mimeType: String,
        bytes: ByteArray,
    ): MultipartBody.Part {
        val body = bytes.toRequestBody(mimeType.toMediaType())
        return MultipartBody.Part.createFormData(fieldName, fileName, body)
    }

    fun textPart(value: String) = value.toRequestBody("text/plain".toMediaType())
}

class AccountRepository(
    private val apiService: AccountApiService,
) {
    suspend fun getAccount(): AcmsDomainResult<AccountDashboardResponse> =
        execute { apiService.getAccount() }

    suspend fun patchAccount(request: PatchAccountRequest): AccountPatchOutcome {
        return try {
            val res = apiService.patchAccount(request)
            if (res.ok) {
                AccountPatchOutcome.Updated(res.profileVersion)
            } else {
                AccountPatchOutcome.ServerUnavailable
            }
        } catch (http: HttpException) {
            val env = AcmsErrorParser.parseHttpException(http)
            if (env.httpStatus == 409 || env.httpStatus == 428) {
                AccountPatchOutcome.VersionConflict(env)
            } else {
                AccountPatchOutcome.ApiError(env)
            }
        } catch (_: SocketTimeoutException) {
            AccountPatchOutcome.NetworkUnavailable
        } catch (_: IOException) {
            AccountPatchOutcome.NetworkUnavailable
        } catch (_: Exception) {
            AccountPatchOutcome.ServerUnavailable
        }
    }

    suspend fun changePassword(current: String, next: String): AcmsDomainResult<Boolean> {
        if (current.isBlank() || InputValidator.validateStrongRecoveryPassword(next) != null) {
            return AcmsDomainResult.ApiError(
                ApiErrorEnvelope(httpStatus = 422, errors = mapOf("next" to listOf("Password policy mismatch"))),
            )
        }
        return execute { apiService.changePassword(ChangePasswordRequest(current = current, next = next)).ok }
    }

    suspend fun getIdentityDocs(): AcmsDomainResult<IdentityDocsResponse> =
        execute { apiService.getIdentityDocs() }

    suspend fun uploadIdentityDoc(
        fileBytes: ByteArray,
        fileName: String,
        documentType: String,
        side: DocumentSide,
    ): AcmsDomainResult<IdentityDocDto> {
        val mime = BinaryUploadGuard.detectDocumentMime(fileBytes)
        if (mime == null || !BinaryUploadGuard.isWithinSizeLimit(fileBytes)) {
            return AcmsDomainResult.ApiError(
                ApiErrorEnvelope(httpStatus = 415, message = FormText.file.inLanguage(RequestLocale.current)),
            )
        }
        val cleanName = fileName.ifBlank {
            if (mime == "application/pdf") "document.pdf" else "document.jpg"
        }
        return execute {
            val res = apiService.uploadIdentityDoc(
                file = BinaryUploadGuard.buildFilePart("file", cleanName, mime, fileBytes),
                documentType = BinaryUploadGuard.textPart(documentType),
                side = BinaryUploadGuard.textPart(side.apiValue),
            )
            res.document ?: error("Missing document in upload response")
        }
    }

    suspend fun downloadIdentityDoc(identityId: String): AcmsDomainResult<BinaryDownloadPayload> =
        executeBinary { apiService.downloadIdentityDoc(identityId) }

    suspend fun deleteIdentityDoc(identityId: String): AcmsDomainResult<Boolean> =
        execute { apiService.deleteIdentityDoc(identityId).ok }

    suspend fun getFacePhoto(userId: String): AcmsDomainResult<BinaryDownloadPayload> =
        executeBinary { apiService.getFacePhoto(userId) }

    suspend fun withdrawBiometricConsent(): AcmsDomainResult<BiometricWithdrawResponse> =
        execute { apiService.withdrawBiometricConsent() }

    suspend fun getMessengerLink(): AcmsDomainResult<MessengerLinkStatusResponse> =
        execute { apiService.getMessengerLink() }

    suspend fun createMessengerLinkCode(): AcmsDomainResult<MessengerLinkCodeResponse> =
        execute { apiService.createMessengerLinkCode() }

    suspend fun unlinkMessenger(): AcmsDomainResult<Boolean> =
        execute { apiService.unlinkMessenger().ok }

    suspend fun updateHouseholdType(type: HouseholdType): AcmsDomainResult<HouseholdTypeResponse> =
        execute { apiService.updateHouseholdType(HouseholdTypeRequest(type.apiValue)) }

    suspend fun addFamilyMember(request: AddFamilyMemberRequest): AcmsDomainResult<FamilyMemberDto> =
        execute {
            val res = apiService.addFamilyMember(request)
            res.member ?: error("Missing member in response")
        }

    suspend fun deleteFamilyMember(memberId: String): AcmsDomainResult<Boolean> =
        execute { apiService.deleteFamilyMember(memberId).ok }

    suspend fun getFamilyMemberDocuments(memberId: String): AcmsDomainResult<List<IdentityDocDto>> =
        execute { apiService.getFamilyMemberDocuments(memberId).documents }

    suspend fun uploadFamilyMemberDocument(
        memberId: String,
        fileBytes: ByteArray,
        fileName: String,
        documentType: String,
        side: DocumentSide,
    ): AcmsDomainResult<IdentityDocDto> {
        val mime = BinaryUploadGuard.detectDocumentMime(fileBytes)
        if (mime == null || !BinaryUploadGuard.isWithinSizeLimit(fileBytes)) {
            return AcmsDomainResult.ApiError(
                ApiErrorEnvelope(httpStatus = 415, message = FormText.file.inLanguage(RequestLocale.current)),
            )
        }
        val cleanName = fileName.ifBlank {
            if (mime == "application/pdf") "member_doc.pdf" else "member_doc.jpg"
        }
        return execute {
            val res = apiService.uploadFamilyMemberDocument(
                memberId = memberId,
                file = BinaryUploadGuard.buildFilePart("file", cleanName, mime, fileBytes),
                documentType = BinaryUploadGuard.textPart(documentType),
                side = BinaryUploadGuard.textPart(side.apiValue),
            )
            res.document ?: error("Missing document in upload response")
        }
    }

    suspend fun downloadFamilyMemberDocument(
        memberId: String,
        familyDocId: String,
    ): AcmsDomainResult<BinaryDownloadPayload> =
        executeBinary { apiService.downloadFamilyMemberDocument(memberId, familyDocId) }

    suspend fun uploadFamilyMemberPhoto(
        memberId: String,
        photo: PhotoValidationResult.Valid,
        descriptor: List<Double>,
        consent: Boolean,
        photoFeeConsent: Boolean,
    ): AcmsDomainResult<FamilyPhotoUploadResponse> {
        if (!consent || !photoFeeConsent || descriptor.size != 128) {
            return AcmsDomainResult.ApiError(ApiErrorEnvelope(httpStatus = 422, message = FormText.descriptor.inLanguage(RequestLocale.current)))
        }
        return execute {
            apiService.uploadFamilyMemberPhoto(
                memberId = memberId,
                request = FamilyPhotoUploadRequest(
                    photo = photo.dataUrl,
                    descriptor = descriptor,
                    consent = consent,
                    photoFeeConsent = photoFeeConsent,
                ),
            )
        }
    }

    suspend fun getFamilyMemberPhoto(memberId: String): AcmsDomainResult<BinaryDownloadPayload> =
        executeBinary { apiService.getFamilyMemberPhoto(memberId) }

    suspend fun createFamilyFaceChallenge(memberId: String): AcmsDomainResult<FaceChallengeResponse> =
        execute { apiService.createFamilyFaceChallenge(memberId) }

    suspend fun submitFamilyFaceStep(memberId: String, request: FamilyFaceStepRequest): FaceStepOutcome {
        val stage = FaceStage.entries.firstOrNull { it.apiValue == request.stage }
            ?: return FaceStepOutcome.InvalidLocalPayload
        if (request.challengeId.isBlank() ||
            request.clientMs < stage.minClientMs ||
            request.descriptors.size !in stage.minDescriptors..stage.maxDescriptors ||
            request.frames.size !in 6..700
        ) {
            return FaceStepOutcome.InvalidLocalPayload
        }
        return try {
            val res = apiService.submitFamilyFaceStep(memberId, request)
            if (res.ok) FaceStepOutcome.Accepted(res.next, res.done) else FaceStepOutcome.ServerUnavailable
        } catch (http: HttpException) {
            val env = AcmsErrorParser.parseHttpException(http)
            when {
                env.httpStatus == 423 || env.locked -> FaceStepOutcome.Locked(env)
                env.httpStatus == 409 || env.normalizedCode == "INVALID_OR_BUSY" -> FaceStepOutcome.InvalidOrBusy(env)
                env.httpStatus == 401 && env.resetSteps.isNotEmpty() -> FaceStepOutcome.ResetChallengeSteps(env.resetSteps, env)
                env.httpStatus == 422 && env.soft -> FaceStepOutcome.SoftRetryRequired(env)
                else -> FaceStepOutcome.ApiError(env)
            }
        } catch (_: SocketTimeoutException) {
            FaceStepOutcome.NetworkUnavailable
        } catch (_: IOException) {
            FaceStepOutcome.NetworkUnavailable
        } catch (_: Exception) {
            FaceStepOutcome.ServerUnavailable
        }
    }

    suspend fun verifyFamilyFace(memberId: String, challengeId: String): AcmsDomainResult<FamilyFaceVerifyResponse> =
        execute { apiService.verifyFamilyFace(memberId, FamilyFaceVerifyRequest(challengeId)) }

    suspend fun withdrawFamilyBiometric(memberId: String): AcmsDomainResult<Boolean> =
        execute { apiService.withdrawFamilyBiometric(memberId).ok }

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

    /**
     * Guards binary downloads against JSON error bodies disguised inside a response (`mobile-fa.md` Section 7).
     */
    private suspend fun executeBinary(call: suspend () -> Response<ResponseBody>): AcmsDomainResult<BinaryDownloadPayload> {
        return try {
            val resp = call()
            if (!resp.isSuccessful) {
                val rawErr = runCatching { resp.errorBody()?.string() }.getOrNull()
                return AcmsDomainResult.ApiError(
                    AcmsErrorParser.parseJsonBody(
                        rawBody = rawErr,
                        httpStatus = resp.code(),
                        headerRequestId = resp.headers()["X-Request-Id"],
                    ),
                )
            }
            val body = resp.body() ?: return AcmsDomainResult.UnknownError
            val contentType = resp.headers()["Content-Type"].orEmpty().lowercase()
            val bytes = body.bytes()
            if (contentType.contains("application/json") || contentType.contains("text/json")) {
                val jsonText = bytes.toString(Charsets.UTF_8)
                return AcmsDomainResult.ApiError(
                    AcmsErrorParser.parseJsonBody(
                        rawBody = jsonText,
                        httpStatus = resp.code(),
                        headerRequestId = resp.headers()["X-Request-Id"],
                    ),
                )
            }
            val resolvedMime = contentType.substringBefore(';').ifBlank {
                BinaryUploadGuard.detectDocumentMime(bytes) ?: "application/octet-stream"
            }
            AcmsDomainResult.Success(BinaryDownloadPayload(mimeType = resolvedMime, bytes = bytes))
        } catch (_: SocketTimeoutException) {
            AcmsDomainResult.Timeout
        } catch (_: IOException) {
            AcmsDomainResult.NetworkUnavailable
        } catch (_: Exception) {
            AcmsDomainResult.UnknownError
        }
    }
}
