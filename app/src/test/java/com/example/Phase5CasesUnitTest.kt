package com.example

import com.example.account.BinaryUploadGuard
import com.example.cases.CaseChecklistItemDto
import com.example.cases.CaseDocumentDto
import com.example.cases.CaseDocumentUploadResponse
import com.example.cases.CaseDocumentsResponse
import com.example.cases.CaseEventDto
import com.example.cases.CaseStageDto
import com.example.cases.CasesApiService
import com.example.cases.CasesRepository
import com.example.cases.ComplaintRequest
import com.example.cases.ComplaintResponse
import com.example.cases.CreateCaseOutcome
import com.example.cases.CreatePassportDraftRequest
import com.example.cases.CreateRequestPayload
import com.example.cases.CreateRequestResponse
import com.example.cases.DocumentVerifyResponse
import com.example.cases.DocumentsReadyDto
import com.example.cases.DynamicFieldType
import com.example.cases.ExchangeRateResponse
import com.example.cases.FormSchemaParser
import com.example.cases.MyApplicationItemDto
import com.example.cases.MyApplicationsPageResponse
import com.example.cases.PassportApplicationResponse
import com.example.cases.PassportPathDto
import com.example.cases.PassportPathsResponse
import com.example.cases.PatchPassportRequest
import com.example.cases.PublicTrackResponse
import com.example.cases.RequestProgressResponse
import com.example.cases.ServiceCatalogItemDto
import com.example.cases.TariffItemDto
import com.example.cases.TariffsResponse
import com.example.core.network.AcmsDomainResult
import com.example.ui.cases.CasesViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.MultipartBody
import okhttp3.Protocol
import okhttp3.Request
import okhttp3.RequestBody
import okhttp3.ResponseBody
import okhttp3.ResponseBody.Companion.toResponseBody
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import retrofit2.HttpException
import retrofit2.Response
import java.io.IOException

class Phase5CasesUnitTest {

    private fun validPdfBytes(): ByteArray = "%PDF-1.4\n%ACMS-CASE".toByteArray()

    @Test
    fun formSchemaParser_handlesConditionalRequiredWhen_andStripsInternalAndPassportKeys() {
        val schema = """
            [
              {"key":"__internalMeta","label":"Ignored","type":"text"},
              {"key":"applicantType","label":"Applicant Type","type":"select","required":true,"options":[{"value":"ADULT","label":"Adult"},{"value":"CHILD","label":"Child"}]},
              {"key":"guardianName","label":"Guardian Name","type":"text","required":true,"requiredWhen":{"key":"applicantType","in":["CHILD"]}},
              {"key":"birthYear","label":"Birth Year","type":"number","required":false}
            ]
        """.trimIndent()

        val fields = FormSchemaParser.parse(schema)
        assertEquals(3, fields.size)
        assertFalse(fields.any { it.key == "__internalMeta" })
        assertEquals(DynamicFieldType.SELECT, fields[0].type)

        val guardian = fields[1]
        // When applicantType = ADULT, guardianName is hidden and not required
        assertEquals(false to false, FormSchemaParser.isFieldVisibleAndRequired(guardian, mapOf("applicantType" to "ADULT")))
        // When applicantType = CHILD, guardianName is visible and required
        assertEquals(true to true, FormSchemaParser.isFieldVisibleAndRequired(guardian, mapOf("applicantType" to "CHILD")))

        val sanitizedRequest = FormSchemaParser.sanitizeFormDataForRequest(
            mapOf("__temp" to "x", "applicantType" to " CHILD ", "passportPath" to "NEW"),
        )
        assertFalse(sanitizedRequest.containsKey("__temp"))
        assertEquals("CHILD", sanitizedRequest["applicantType"])
        assertEquals("NEW", sanitizedRequest["passportPath"])

        val sanitizedPassport = FormSchemaParser.sanitizePassportFormData(
            mapOf(
                "__draft" to "1",
                "passportPath" to "BAD",
                "passportDraft" to "BAD",
                "passportPathCode" to "BAD",
                "passportWorkflow" to "BAD",
                "fatherName" to " Ahmad ",
            ),
        )
        assertEquals(mapOf("fatherName" to "Ahmad"), sanitizedPassport)

        val famJson = FormSchemaParser.serializeFamilyMembersJson(
            listOf(mapOf("fullName" to "Sara", "relationship" to "SPOUSE")),
        )
        assertTrue(famJson.contains("Sara"))
        assertTrue(famJson.contains("SPOUSE"))
    }

    @Test
    fun repository_idempotencyKeyRetryPreservation_409Conflict_andDocumentGuards() = runTest {
        val seenKeys = mutableListOf<String>()
        var attempts = 0
        val api = FakeCasesApi(
            onCreateRequest = { key, payload ->
                seenKeys.add(key)
                attempts++
                assertFalse(payload.formData.containsKey("__secret"))
                when (attempts) {
                    1 -> throw IOException("Transient drop")
                    2 -> CreateRequestResponse(requestId = "req-10", trackingCode = "ACMS-1001", fee = 500000L)
                    else -> throw HttpException(
                        Response.error<CreateRequestResponse>(
                            409,
                            """{"error":"Duplicate key","code":"IDEMPOTENCY_KEY_REUSED"}""".toResponseBody("application/json".toMediaType()),
                        ),
                    )
                }
            },
            onDownloadDocument = { id, _ ->
                if (id == "json-err") {
                    val raw = okhttp3.Response.Builder()
                        .request(Request.Builder().url("https://acms.example/api/documents/json-err").build())
                        .protocol(Protocol.HTTP_1_1)
                        .code(200)
                        .message("OK")
                        .header("Content-Type", "application/json")
                        .build()
                    Response.success("""{"error":"Not ready","code":"DOCUMENT_NOT_FOUND"}""".toResponseBody("application/json".toMediaType()), raw)
                } else {
                    Response.success(validPdfBytes().toResponseBody("application/pdf".toMediaType()))
                }
            },
        )
        val repo = CasesRepository(api)
        val key = repo.generateSubmissionKey()

        val first = repo.createCaseRequest("svc-1", "urgent", mapOf("__secret" to "1", "city" to "Tehran"), key)
        assertTrue(first is CreateCaseOutcome.NetworkUnavailable)

        val retrySameKey = repo.createCaseRequest("svc-1", "urgent", mapOf("city" to "Tehran"), key)
        assertTrue(retrySameKey is CreateCaseOutcome.Created)
        assertEquals("ACMS-1001", (retrySameKey as CreateCaseOutcome.Created).response.trackingCode)
        assertEquals(listOf(key, key), seenKeys)

        val conflict = repo.createCaseRequest("svc-2", null, mapOf("city" to "Shiraz"), key)
        assertTrue(conflict is CreateCaseOutcome.IdempotencyConflict)

        val oversized = repo.uploadCaseDocument("req-10", "PHOTO", ByteArray(BinaryUploadGuard.MAX_DOCUMENT_BYTES + 1), "big.pdf")
        assertTrue(oversized is AcmsDomainResult.ApiError)

        val blockedJson = repo.downloadCaseDocument("json-err", view = true)
        assertTrue(blockedJson is AcmsDomainResult.ApiError)
        assertEquals("DOCUMENT_NOT_FOUND", (blockedJson as AcmsDomainResult.ApiError).envelope.normalizedCode)

        val okPdf = repo.downloadCaseDocument("doc-ok", view = true)
        assertTrue(okPdf is AcmsDomainResult.Success)
        assertEquals("application/pdf", (okPdf as AcmsDomainResult.Success).data.mimeType)
    }

    @OptIn(ExperimentalCoroutinesApi::class)
    @Test
    fun casesViewModel_coversCatalogSubmitRetry_paginationSort_passport_andPublicTools() = runTest {
        val dispatcher = StandardTestDispatcher(testScheduler)
        Dispatchers.setMain(dispatcher)
        try {
            val capturedSort = mutableListOf<String?>()
            val capturedCreateKeys = mutableListOf<String>()
            var failNextSubmitWithIo = true
            val api = FakeCasesApi(
                onGetServices = {
                    listOf(
                        ServiceCatalogItemDto(
                            id = "svc-birth",
                            code = "BIRTH_CERT",
                            title = "Birth Certificate",
                            formSchema = """[
                                {"key":"type","label":"Type","type":"select","required":true,"options":["NEW","COPY"]},
                                {"key":"oldNumber","label":"Old Number","type":"text","required":true,"requiredWhen":{"key":"type","in":["COPY"]}}
                            ]""",
                            priceAvailable = false,
                        ),
                    )
                },
                onCreateRequest = { key, _ ->
                    capturedCreateKeys.add(key)
                    if (failNextSubmitWithIo) {
                        failNextSubmitWithIo = false
                        throw IOException("Offline")
                    }
                    CreateRequestResponse(requestId = "req-22", trackingCode = "ACMS-2022")
                },
                onGetMyApplications = { page, _, query, sort ->
                    capturedSort.add(sort)
                    MyApplicationsPageResponse(
                        items = listOf(
                            MyApplicationItemDto(
                                id = "req-22",
                                trackingCode = "ACMS-2022",
                                serviceName = "Birth Certificate",
                                status = "DRAFT",
                                paymentStatus = "UNPAID",
                            ),
                        ),
                        page = page,
                        pageSize = 10,
                        pages = 2,
                        total = 15,
                    )
                },
                onGetPassportPaths = {
                    PassportPathsResponse(paths = listOf(PassportPathDto(path = "RENEWAL", label = "Renewal")))
                },
                onCreatePassportDraft = { req ->
                    assertEquals("RENEWAL", req.path)
                    assertFalse(req.formData.containsKey("passportPath"))
                    PassportApplicationResponse(id = "pp-1", trackingCode = "PP-100", status = "DRAFT")
                },
                onPatchPassport = { id, req ->
                    assertEquals("pp-1", id)
                    assertTrue(req.submit)
                    assertTrue(req.formData["familyMembersJson"]?.contains("Omid") == true)
                    PassportApplicationResponse(id = id, trackingCode = "PP-100", status = "SUBMITTED")
                },
            )

            val vm = CasesViewModel(CasesRepository(api))
            vm.setAuthenticated(true)
            advanceUntilIdle()
            assertEquals(1, vm.uiState.value.services.size)
            assertFalse(vm.uiState.value.services.first().priceAvailable)

            // Validation fails when required COPY field is missing
            vm.onFormFieldChanged("type", "COPY")
            vm.submitDynamicRequest()
            assertTrue(vm.uiState.value.formErrors.contains("oldNumber"))

            // Fill conditional required field, fail first on IO -> key preserved -> retry succeeds -> new key rotated
            val initialKey = vm.uiState.value.activeSubmissionKey
            vm.onFormFieldChanged("oldNumber", "9988")
            vm.submitDynamicRequest()
            advanceUntilIdle()
            assertEquals("network_unavailable", vm.uiState.value.localErrorKey)
            assertEquals(initialKey, vm.uiState.value.activeSubmissionKey)

            vm.submitDynamicRequest()
            advanceUntilIdle()
            assertEquals("ACMS-2022", vm.uiState.value.lastCreatedCase?.trackingCode)
            assertEquals(listOf(initialKey, initialKey), capturedCreateKeys)
            assertNotEquals(initialKey, vm.uiState.value.activeSubmissionKey)

            // Pagination and sort=old
            vm.toggleSortOld()
            advanceUntilIdle()
            assertTrue(capturedSort.contains("old"))
            assertEquals(15, vm.uiState.value.totalApplications)

            // Passport draft -> add family member -> submit
            vm.loadPassportPaths()
            advanceUntilIdle()
            vm.onPassportFieldChanged("passportPath", "SHOULD_BE_STRIPPED")
            vm.onPassportFieldChanged("fatherName", "Karim")
            vm.createPassportDraft()
            advanceUntilIdle()
            assertEquals("pp-1", vm.uiState.value.passportDraftId)

            vm.addPassportFamilyEntry("Omid", "SON", "TZ-1")
            vm.saveOrSubmitPassport(submit = true)
            advanceUntilIdle()
            assertEquals("SUBMITTED", vm.uiState.value.passportResult?.status)

            // Public tools
            vm.loadPublicTariffsAndRate()
            advanceUntilIdle()
            assertNotNull(vm.uiState.value.tariffs)
            assertEquals(true, vm.uiState.value.exchangeRate?.available)

            vm.onPublicTrackCodeChanged("ACMS-2022")
            vm.trackPublicCase()
            advanceUntilIdle()
            assertEquals("SUBMITTED", vm.uiState.value.publicTrackResult?.status)

            vm.onVerifyTokenChanged("signed-tok-1")
            vm.verifySignedDocument()
            advanceUntilIdle()
            assertEquals(true, vm.uiState.value.verifyResult?.valid)

            vm.onComplaintChanged("Delay", "Please review my case")
            vm.submitComplaint()
            advanceUntilIdle()
            assertEquals("CMP-77", vm.uiState.value.complaintResult?.trackingCode)
        } finally {
            Dispatchers.resetMain()
        }
    }
}

private class FakeCasesApi(
    private val onGetServices: suspend () -> List<ServiceCatalogItemDto> = { emptyList() },
    private val onCreateRequest: suspend (String, CreateRequestPayload) -> CreateRequestResponse = { _, _ ->
        CreateRequestResponse("req-1", "ACMS-1")
    },
    private val onGetMyApplications: suspend (Int, Int, String?, String?) -> MyApplicationsPageResponse = { p, ps, _, _ ->
        MyApplicationsPageResponse(emptyList(), p, ps, 1, 0)
    },
    private val onGetPassportPaths: suspend () -> PassportPathsResponse = { PassportPathsResponse() },
    private val onCreatePassportDraft: suspend (CreatePassportDraftRequest) -> PassportApplicationResponse = {
        PassportApplicationResponse(id = "pp-1", status = "DRAFT")
    },
    private val onPatchPassport: suspend (String, PatchPassportRequest) -> PassportApplicationResponse = { id, _ ->
        PassportApplicationResponse(id = id, status = "SUBMITTED")
    },
    private val onDownloadDocument: suspend (String, Int?) -> Response<ResponseBody> = { _, _ ->
        Response.success(ByteArray(0).toResponseBody("application/pdf".toMediaType()))
    },
) : CasesApiService {
    override suspend fun getServices() = onGetServices()
    override suspend fun getPublicServices() = onGetServices()
    override suspend fun createRequest(idempotencyKey: String, payload: CreateRequestPayload) =
        onCreateRequest(idempotencyKey, payload)
    override suspend fun getMyApplications(
        page: Int,
        pageSize: Int,
        query: String?,
        serviceCode: String?,
        status: String?,
        pay: String?,
        sort: String?,
    ) = onGetMyApplications(page, pageSize, query, sort)
    override suspend fun getRequestProgress(requestId: String) = RequestProgressResponse(
        stages = listOf(CaseStageDto("DRAFT", "Draft", completed = true, current = true)),
        percent = 40,
        events = listOf(CaseEventDto(type = "CREATED", message = "Created")),
    )
    override suspend fun getRequestFormHtml(requestId: String, part: String?) =
        Response.success("<html><body>Form</body></html>".toResponseBody("text/html".toMediaType()))
    override suspend fun getPassportPaths() = onGetPassportPaths()
    override suspend fun createPassportDraft(request: CreatePassportDraftRequest) = onCreatePassportDraft(request)
    override suspend fun updatePassportApplication(requestId: String, request: PatchPassportRequest) =
        onPatchPassport(requestId, request)
    override suspend fun getCaseDocuments(requestId: String) = CaseDocumentsResponse(
        docs = listOf(CaseDocumentDto("doc-1", "PHOTO", 1, "PENDING")),
        checklist = listOf(CaseChecklistItemDto("PHOTO", "Photo", true, "PENDING")),
        ready = DocumentsReadyDto(finance = true, staff = false),
    )
    override suspend fun uploadCaseDocument(file: MultipartBody.Part, requestId: RequestBody, category: RequestBody) =
        CaseDocumentUploadResponse("doc-2", 1, "PENDING")
    override suspend fun getCaseDocumentBytes(documentId: String, view: Int?) = onDownloadDocument(documentId, view)
    override suspend fun getTariffs() = TariffsResponse(
        rate = 70000.0,
        items = listOf(TariffItemDto("PASSPORT", "Passport", 1400000, 2000, 14000000, true)),
    )
    override suspend fun getRate() = ExchangeRateResponse(available = true, rate = 70000.0, stale = false)
    override suspend fun trackPublic(trackingCode: String) = PublicTrackResponse(trackingCode, "SUBMITTED", "UNPAID")
    override suspend fun verifySignedDocument(signedToken: String) = DocumentVerifyResponse(valid = true, trackingCode = "ACMS-2022")
    override suspend fun submitComplaint(request: ComplaintRequest) = ComplaintResponse(trackingCode = "CMP-77")
}
