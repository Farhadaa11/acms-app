package com.example.cases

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
import java.util.UUID

sealed interface CreateCaseOutcome {
    data class Created(val response: CreateRequestResponse) : CreateCaseOutcome
    data class IdempotencyConflict(val envelope: ApiErrorEnvelope) : CreateCaseOutcome
    data class ApiError(val envelope: ApiErrorEnvelope) : CreateCaseOutcome
    data object NetworkUnavailable : CreateCaseOutcome
    data object ServerUnavailable : CreateCaseOutcome
}

class CasesRepository(
    private val apiService: CasesApiService,
) {
    fun generateSubmissionKey(): String = UUID.randomUUID().toString()

    suspend fun loadServices(authenticated: Boolean): AcmsDomainResult<List<ServiceCatalogItemDto>> =
        execute {
            if (authenticated) apiService.getServices() else apiService.getPublicServices()
        }

    suspend fun createCaseRequest(
        serviceId: String,
        notes: String?,
        rawFormData: Map<String, String>,
        idempotencyKey: String,
    ): CreateCaseOutcome {
        if (serviceId.isBlank() || !InputValidator.isValidIdempotencyKey(idempotencyKey)) {
            return CreateCaseOutcome.ApiError(ApiErrorEnvelope(httpStatus = 422, message = FormText.service.inLanguage(RequestLocale.current)))
        }
        val cleanForm = FormSchemaParser.sanitizeFormDataForRequest(rawFormData)
        return try {
            val res = apiService.createRequest(
                idempotencyKey = idempotencyKey,
                payload = CreateRequestPayload(
                    serviceId = serviceId,
                    notes = notes?.trim()?.ifBlank { null },
                    formData = cleanForm,
                ),
            )
            CreateCaseOutcome.Created(res)
        } catch (http: HttpException) {
            val env = AcmsErrorParser.parseHttpException(http)
            if (env.httpStatus == 409 && env.normalizedCode == "IDEMPOTENCY_KEY_REUSED") {
                CreateCaseOutcome.IdempotencyConflict(env)
            } else {
                CreateCaseOutcome.ApiError(env)
            }
        } catch (_: SocketTimeoutException) {
            CreateCaseOutcome.NetworkUnavailable
        } catch (_: IOException) {
            CreateCaseOutcome.NetworkUnavailable
        } catch (_: Exception) {
            CreateCaseOutcome.ServerUnavailable
        }
    }

    suspend fun getMyApplications(
        page: Int = 1,
        pageSize: Int = 10,
        query: String? = null,
        serviceCode: String? = null,
        status: String? = null,
        pay: String? = null,
        sort: String? = null,
    ): AcmsDomainResult<MyApplicationsPageResponse> =
        execute {
            apiService.getMyApplications(
                page = page.coerceAtLeast(1),
                pageSize = pageSize.coerceIn(1, 50),
                query = query?.trim()?.ifBlank { null },
                serviceCode = serviceCode?.trim()?.ifBlank { null },
                status = status?.trim()?.ifBlank { null },
                pay = pay?.trim()?.ifBlank { null },
                sort = sort?.trim()?.ifBlank { null },
            )
        }

    suspend fun getRequestProgress(requestId: String): AcmsDomainResult<RequestProgressResponse> =
        execute { apiService.getRequestProgress(requestId) }

    suspend fun fetchRequestFormHtml(requestId: String, part: String? = null): AcmsDomainResult<String> =
        executeHtml { apiService.getRequestFormHtml(requestId, part) }

    suspend fun getPassportPaths(): AcmsDomainResult<List<PassportPathDto>> =
        execute { apiService.getPassportPaths().paths }

    suspend fun createPassportDraft(
        path: String,
        rawFormData: Map<String, String>,
    ): AcmsDomainResult<PassportApplicationResponse> =
        execute {
            apiService.createPassportDraft(
                CreatePassportDraftRequest(
                    path = path,
                    formData = FormSchemaParser.sanitizePassportFormData(rawFormData),
                ),
            )
        }

    suspend fun patchPassportApplication(
        requestId: String,
        rawFormData: Map<String, String>,
        submit: Boolean,
    ): AcmsDomainResult<PassportApplicationResponse> =
        execute {
            apiService.updatePassportApplication(
                requestId = requestId,
                request = PatchPassportRequest(
                    formData = FormSchemaParser.sanitizePassportFormData(rawFormData),
                    submit = submit,
                ),
            )
        }

    suspend fun getCaseDocuments(requestId: String): AcmsDomainResult<CaseDocumentsResponse> =
        execute { apiService.getCaseDocuments(requestId) }

    suspend fun uploadCaseDocument(
        requestId: String,
        category: String,
        fileBytes: ByteArray,
        fileName: String,
    ): AcmsDomainResult<CaseDocumentUploadResponse> {
        val mime = BinaryUploadGuard.detectDocumentMime(fileBytes)
        if (mime == null || !BinaryUploadGuard.isWithinSizeLimit(fileBytes)) {
            return AcmsDomainResult.ApiError(ApiErrorEnvelope(httpStatus = 415, message = FormText.file.inLanguage(RequestLocale.current)))
        }
        val cleanName = fileName.ifBlank {
            if (mime == "application/pdf") "case_doc.pdf" else "case_doc.jpg"
        }
        return execute {
            apiService.uploadCaseDocument(
                file = BinaryUploadGuard.buildFilePart("file", cleanName, mime, fileBytes),
                requestId = BinaryUploadGuard.textPart(requestId),
                category = BinaryUploadGuard.textPart(category),
            )
        }
    }

    suspend fun downloadCaseDocument(documentId: String, view: Boolean): AcmsDomainResult<BinaryDownloadPayload> {
        return try {
            val resp = apiService.getCaseDocumentBytes(documentId, if (view) 1 else null)
            if (!resp.isSuccessful) {
                val rawErr = runCatching { resp.errorBody()?.string() }.getOrNull()
                return AcmsDomainResult.ApiError(
                    AcmsErrorParser.parseJsonBody(rawErr, resp.code(), resp.headers()["X-Request-Id"]),
                )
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

    suspend fun getTariffs(): AcmsDomainResult<TariffsResponse> = execute { apiService.getTariffs() }
    suspend fun getExchangeRate(): AcmsDomainResult<ExchangeRateResponse> = execute { apiService.getRate() }
    suspend fun trackPublic(trackingCode: String): AcmsDomainResult<PublicTrackResponse> =
        execute { apiService.trackPublic(trackingCode.trim()) }
    suspend fun verifySignedDocument(token: String): AcmsDomainResult<DocumentVerifyResponse> =
        execute { apiService.verifySignedDocument(token.trim()) }
    suspend fun submitComplaint(subject: String, message: String): AcmsDomainResult<ComplaintResponse> =
        execute { apiService.submitComplaint(ComplaintRequest(subject.trim(), message.trim())) }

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
}
