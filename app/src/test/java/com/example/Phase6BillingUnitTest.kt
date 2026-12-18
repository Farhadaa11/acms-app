package com.example

import com.example.billing.CreateInvoiceRequest
import com.example.billing.GatewayPayRequest
import com.example.billing.GatewayPayResponse
import com.example.billing.InvoiceDto
import com.example.billing.InvoicesListResponse
import com.example.billing.LatestPaymentResponse
import com.example.billing.ManualPayAccountResponse
import com.example.billing.ManualPaySubmitResponse
import com.example.billing.NormalizedCropRect
import com.example.billing.OfficialActionResponse
import com.example.billing.OfficialAndBillingApiService
import com.example.billing.OfficialAndBillingRepository
import com.example.billing.OfficialFormConstraints
import com.example.billing.OfficialGenerateActionRequest
import com.example.billing.OfficialPhotoActionRequest
import com.example.billing.OfficialRowsActionRequest
import com.example.billing.OfficialSignActionRequest
import com.example.billing.OfficialStatusResponse
import com.example.billing.OfficialTableColumnDto
import com.example.billing.OfficialTableDefDto
import com.example.billing.OfficialUnsignActionRequest
import com.example.billing.PayBankInfoDto
import com.example.billing.PayCapabilitiesResponse
import com.example.billing.PaymentRecordDto
import com.example.billing.ReceiptDetailsResponse
import com.example.billing.ReceiptMetaDto
import com.example.ui.billing.BillingViewModel
import com.example.ui.billing.OfficialFormViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.MultipartBody
import okhttp3.RequestBody
import okhttp3.ResponseBody
import okhttp3.ResponseBody.Companion.toResponseBody
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import retrofit2.Response

class Phase6BillingUnitTest {

    private fun validPdfBytes(): ByteArray = "%PDF-1.4\n%ACMS-OFFICIAL".toByteArray()
    private fun validJpegBytes(): ByteArray = byteArrayOf(0xFF.toByte(), 0xD8.toByte(), 0xFF.toByte(), 0xE0.toByte(), 0x00)

    @Test
    fun constraints_validateStrokesScaling_cropAspect_tableLimits_andUrls() {
        // Too few points (< 12)
        val tiny = listOf(List(6) { i -> (i * 10f) to (i * 5f) })
        assertNull(OfficialFormConstraints.normalizeAndValidateStrokes(tiny, 800f, 320f))

        // Valid 14 points on 800x320 canvas -> scaled 0.5x into 400x160
        val valid = listOf(List(14) { i -> (i * 40f) to (i * 20f) })
        val scaled = OfficialFormConstraints.normalizeAndValidateStrokes(valid, 800f, 320f)
        assertNotNull(scaled)
        assertEquals(20f, scaled!![0][1][0], 0.01f)
        assertEquals(10f, scaled[0][1][1], 0.01f)

        // > 40 strokes rejected
        val tooManyStrokes = List(41) { listOf(10f to 10f, 20f to 20f) }
        assertNull(OfficialFormConstraints.normalizeAndValidateStrokes(tooManyStrokes, 400f, 160f))

        // 4:5 crop validation
        assertTrue(
            OfficialFormConstraints.isValidCroppedPixelAspect(
                600,
                750,
                NormalizedCropRect(0.1f, 0.1f, 0.8f, 0.8f),
            ),
        )
        assertFalse(
            OfficialFormConstraints.isValidCroppedPixelAspect(
                200,
                250,
                NormalizedCropRect(0f, 0f, 1f, 1f),
            ),
        )

        // Table limits
        assertFalse(OfficialFormConstraints.validateTableRows(mapOf("family" to List(51) { emptyMap() })))
        assertFalse(OfficialFormConstraints.validateTableRows(mapOf("family" to listOf(mapOf("name" to "a".repeat(201))))))
        assertTrue(OfficialFormConstraints.validateTableRows(mapOf("family" to listOf(mapOf("name" to "Ali")))))

        // STALE vs VALID + FORM_NOT_GENERATED gate
        assertFalse(
            OfficialFormConstraints.canGeneratePdf(
                OfficialStatusResponse(supported = true, signature = "STALE", blocked = listOf("FORM_NOT_GENERATED")),
            ),
        )
        assertFalse(
            OfficialFormConstraints.canGeneratePdf(
                OfficialStatusResponse(supported = true, signature = "VALID", blocked = listOf("PHOTO_REQUIRED")),
            ),
        )
        assertTrue(
            OfficialFormConstraints.canGeneratePdf(
                OfficialStatusResponse(supported = true, signature = "VALID", blocked = listOf("FORM_NOT_GENERATED")),
            ),
        )

        // PaidAt ISO TZ & HTTPS check
        assertTrue(OfficialFormConstraints.isValidIsoDateTimeWithTimezone("2026-12-18T10:30:00+03:30"))
        assertFalse(OfficialFormConstraints.isValidIsoDateTimeWithTimezone("2026-12-18 10:30"))
        assertTrue(OfficialFormConstraints.isSafeHttpsRedirectUrl("https://pay.example/session/1"))
        assertFalse(OfficialFormConstraints.isSafeHttpsRedirectUrl("http://insecure.example/pay"))
    }

    @OptIn(ExperimentalCoroutinesApi::class)
    @Test
    fun officialFormViewModel_handlesPhotoRowsSignatureStaleAndPdfDownload() = runTest {
        val dispatcher = StandardTestDispatcher(testScheduler)
        Dispatchers.setMain(dispatcher)
        try {
            var currentSig = "NONE"
            var currentBlocked = listOf("PHOTO_REQUIRED", "SIGNATURE_REQUIRED", "FORM_NOT_GENERATED")
            var capturedScaledStrokeCount = 0
            val api = FakeOfficialBillingApi(
                onGetOfficialStatus = {
                    OfficialStatusResponse(
                        supported = true,
                        photo = "REQUIRED",
                        photoDocId = "doc-photo-1",
                        signature = currentSig,
                        blocked = currentBlocked,
                        tables = listOf(
                            OfficialTableDefDto(
                                key = "family",
                                label = "Family",
                                cols = listOf(OfficialTableColumnDto("name", "Name")),
                                rows = emptyList(),
                            ),
                        ),
                        langs = listOf("dari", "en"),
                    )
                },
                onPostPhoto = { req ->
                    assertTrue(req.confirm)
                    assertEquals("doc-photo-1", req.documentId)
                    currentBlocked = listOf("SIGNATURE_REQUIRED", "FORM_NOT_GENERATED")
                    OfficialActionResponse(ok = true)
                },
                onPostRows = { _ ->
                    if (currentSig == "VALID") currentSig = "STALE"
                    OfficialActionResponse(ok = true)
                },
                onPostSign = { req ->
                    assertTrue(req.confirm)
                    capturedScaledStrokeCount = req.strokes.size
                    currentSig = "VALID"
                    currentBlocked = listOf("FORM_NOT_GENERATED")
                    OfficialActionResponse(ok = true, signedAt = "2026-12-18T10:00:00Z")
                },
                onPostGenerate = { req ->
                    assertEquals("en", req.lang)
                    currentBlocked = emptyList()
                    OfficialActionResponse(ok = true, documentId = "pdf-doc-9", language = "en", bytes = 4096)
                },
                onDownloadDoc = { _ ->
                    Response.success(validPdfBytes().toResponseBody("application/pdf".toMediaType()))
                },
            )

            val vm = OfficialFormViewModel(OfficialAndBillingRepository(api))
            vm.openForCase("req-55", "ACMS-55")
            advanceUntilIdle()
            assertEquals(true, vm.uiState.value.status?.supported)

            vm.confirmPhoto(confirm = true)
            advanceUntilIdle()
            assertFalse(vm.uiState.value.status?.blocked?.contains("PHOTO_REQUIRED") == true)

            vm.selectPreviewLang("en")
            vm.onSignatureStrokesChanged(
                listOf(List(14) { i -> (i * 20f) to (i * 5f) }),
                400f,
                160f,
            )
            vm.requestSignatureConfirmation()
            assertTrue(vm.uiState.value.showSignConfirmDialog)
            vm.submitConfirmedSignature()
            advanceUntilIdle()
            assertEquals(1, capturedScaledStrokeCount)
            assertEquals("VALID", vm.uiState.value.status?.signature)

            // Saving rows turns signature STALE -> PDF generation blocked until re-signed
            vm.addTableRow("family", listOf("name"))
            vm.updateTableCell("family", 0, "name", "Ahmad")
            vm.saveTableRows()
            advanceUntilIdle()
            assertEquals("STALE", vm.uiState.value.status?.signature)
            assertFalse(OfficialFormConstraints.canGeneratePdf(vm.uiState.value.status!!))

            // Re-sign -> generate PDF -> download bytes
            vm.submitConfirmedSignature()
            advanceUntilIdle()
            vm.generatePdf()
            advanceUntilIdle()
            assertEquals("pdf-doc-9", vm.uiState.value.generatedDocId)
            assertEquals(4096L, vm.uiState.value.generatedBytes)

            vm.downloadGeneratedPdf()
            advanceUntilIdle()
            assertEquals("application/pdf", vm.uiState.value.downloadedPdf?.mimeType)
        } finally {
            Dispatchers.resetMain()
        }
    }

    @OptIn(ExperimentalCoroutinesApi::class)
    @Test
    fun billingViewModel_enforcesInvoiceCopies_manualValidation_andGatewayNonFinality() = runTest {
        val dispatcher = StandardTestDispatcher(testScheduler)
        Dispatchers.setMain(dispatcher)
        try {
            var latestStatus: PaymentRecordDto? = null
            val api = FakeOfficialBillingApi(
                onGetLatestPayment = { latestStatus },
                onSubmitManual = {
                    latestStatus = PaymentRecordDto(reference = "MAN-1", status = "PENDING_APPROVAL", documentId = "rcpt-doc-1")
                    ManualPaySubmitResponse(reference = "MAN-1", status = "PENDING_APPROVAL", amountRial = 14000000)
                },
                onStartGateway = {
                    GatewayPayResponse(reference = "GW-9", redirectUrl = "https://gateway.example/pay/GW-9")
                },
            )
            val vm = BillingViewModel(OfficialAndBillingRepository(api))
            vm.openForTrackingCode("ACMS-88")
            advanceUntilIdle()
            assertEquals("BOTH", vm.uiState.value.capabilities?.mode)

            // Reject copies > 100
            vm.onCopiesChanged("101")
            vm.issueOrReuseInvoice()
            assertEquals("invalid_input", vm.uiState.value.localErrorKey)

            vm.onCopiesChanged("2")
            vm.issueOrReuseInvoice()
            advanceUntilIdle()
            assertEquals(1, vm.uiState.value.invoices.size)

            // Gateway launch sets pendingExternalUrl & awaitingGatewayReturnVerification without claiming PAID
            vm.startGatewayPayment()
            advanceUntilIdle()
            assertEquals("https://gateway.example/pay/GW-9", vm.uiState.value.pendingExternalUrl)
            assertTrue(vm.uiState.value.awaitingGatewayReturnVerification)
            vm.consumePendingExternalUrl()
            assertNull(vm.uiState.value.pendingExternalUrl)

            // Manual receipt submission validates receiptRef & TZ timestamp
            vm.onReceiptFileSelected(validJpegBytes(), "bank.jpg")
            vm.onManualFormChanged(receiptRef = "REF-9988", paidAtIso = "2026-12-18T11:00:00Z", bankName = "Melli", note = "Transfer")
            vm.submitManualPayment()
            advanceUntilIdle()
            assertEquals("PENDING_APPROVAL", vm.uiState.value.latestPayment?.status)

            vm.loadReceipt()
            advanceUntilIdle()
            assertEquals("MAN-1", vm.uiState.value.receiptDetails?.receipt?.reference)
        } finally {
            Dispatchers.resetMain()
        }
    }
}

private class FakeOfficialBillingApi(
    private val onGetOfficialStatus: suspend () -> OfficialStatusResponse = { OfficialStatusResponse() },
    private val onPostPhoto: suspend (OfficialPhotoActionRequest) -> OfficialActionResponse = { OfficialActionResponse(true) },
    private val onPostRows: suspend (OfficialRowsActionRequest) -> OfficialActionResponse = { OfficialActionResponse(true) },
    private val onPostSign: suspend (OfficialSignActionRequest) -> OfficialActionResponse = { OfficialActionResponse(true) },
    private val onPostGenerate: suspend (OfficialGenerateActionRequest) -> OfficialActionResponse = { OfficialActionResponse(true) },
    private val onDownloadDoc: suspend (String) -> Response<ResponseBody> = {
        Response.success("%PDF-1.4\n%ACMS".toByteArray().toResponseBody("application/pdf".toMediaType()))
    },
    private val onGetLatestPayment: suspend () -> PaymentRecordDto? = { null },
    private val onSubmitManual: suspend () -> ManualPaySubmitResponse = { ManualPaySubmitResponse("MAN", "PENDING_APPROVAL") },
    private val onStartGateway: suspend () -> GatewayPayResponse = { GatewayPayResponse("GW", "https://pay.example") },
) : OfficialAndBillingApiService {
    override suspend fun getOfficialStatus(requestId: String, status: Int) = onGetOfficialStatus()
    override suspend fun getOfficialPreviewHtml(requestId: String, lang: String) =
        Response.success("<html><body>Official Preview</body></html>".toResponseBody("text/html".toMediaType()))
    override suspend fun postOfficialPhoto(request: OfficialPhotoActionRequest) = onPostPhoto(request)
    override suspend fun postOfficialRows(request: OfficialRowsActionRequest) = onPostRows(request)
    override suspend fun postOfficialSign(request: OfficialSignActionRequest) = onPostSign(request)
    override suspend fun postOfficialUnsign(request: OfficialUnsignActionRequest) = OfficialActionResponse(true)
    override suspend fun postOfficialGenerate(request: OfficialGenerateActionRequest) = onPostGenerate(request)
    override suspend fun downloadDocument(documentId: String, view: Int?) = onDownloadDoc(documentId)
    override suspend fun getInvoices(trackingCode: String) = InvoicesListResponse(
        listOf(InvoiceDto("inv-1", "INV-100", "UNPAID", "IRR", 14000000, 1400000, 2000, 2, "2026-12-25T00:00:00Z")),
    )
    override suspend fun createOrReuseInvoice(request: CreateInvoiceRequest) =
        InvoiceDto("inv-1", "INV-100", "UNPAID", "IRR", 14000000, 1400000, 2000, request.copies ?: 1, "2026-12-25T00:00:00Z")
    override suspend fun getPaymentCapabilities() = PayCapabilitiesResponse(
        mode = "BOTH",
        bank = PayBankInfoDto("Bank Melli", "01020304", "IR1234"),
        gatewayAvailable = true,
    )
    override suspend fun getManualPayAccount() = ManualPayAccountResponse(true, "Bank Melli", "01020304", "IR1234")
    override suspend fun submitManualPayment(
        receipt: MultipartBody.Part,
        trackingCode: RequestBody,
        receiptRef: RequestBody,
        paidAt: RequestBody,
        bankName: RequestBody,
        note: RequestBody?,
    ) = onSubmitManual()
    override suspend fun startGatewayPayment(request: GatewayPayRequest) = onStartGateway()
    override suspend fun getLatestPaymentStatus(trackingCode: String) = LatestPaymentResponse(onGetLatestPayment())
    override suspend fun getReceiptDetails(trackingCode: String) = ReceiptDetailsResponse(
        receipt = ReceiptMetaDto("rcpt-doc-1", "MAN-1", "PENDING_APPROVAL", "2026-12-18T11:01:00Z"),
        payment = onGetLatestPayment(),
    )
}
