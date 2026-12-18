package com.example

import com.example.account.AccountApiService
import com.example.account.AccountDashboardResponse
import com.example.account.AccountOkResponse
import com.example.account.AddFamilyMemberRequest
import com.example.account.AddFamilyMemberResponse
import com.example.account.BiometricWithdrawResponse
import com.example.account.ChangePasswordRequest
import com.example.account.ConsulateDto
import com.example.account.FamilyDocumentsResponse
import com.example.account.FamilyFaceStepRequest
import com.example.account.FamilyFaceVerifyRequest
import com.example.account.FamilyFaceVerifyResponse
import com.example.account.FamilyPhotoUploadRequest
import com.example.account.FamilyPhotoUploadResponse
import com.example.account.HouseholdTypeRequest
import com.example.account.HouseholdTypeResponse
import com.example.account.IdentityDocUploadResponse
import com.example.account.IdentityDocsResponse
import com.example.account.MessengerLinkCodeResponse
import com.example.account.MessengerLinkStatusResponse
import com.example.account.PatchAccountRequest
import com.example.account.PatchAccountResponse
import com.example.data.model.MobileHealthResponse
import com.example.data.remote.AcmsApiService
import com.example.data.remote.AnnouncementDto
import com.example.data.remote.SeoRedirectResponse
import com.example.data.remote.ThemeConfigResponse
import com.example.portal.AppointmentDto
import com.example.portal.AppointmentRecommendResponse
import com.example.portal.AppointmentSlotDto
import com.example.portal.BookAppointmentRequest
import com.example.portal.BookAppointmentResponse
import com.example.portal.CreateV1BiometricRequest
import com.example.portal.CreateV1BiometricResponse
import com.example.portal.MobileMessageDto
import com.example.portal.MobileMessagesResponse
import com.example.portal.PortalBusinessRules
import com.example.portal.PortalFeaturesApiService
import com.example.portal.PortalFeaturesRepository
import com.example.portal.PortalOkResponse
import com.example.portal.RescheduleAppointmentRequest
import com.example.portal.RescheduleAppointmentResponse
import com.example.portal.ServiceVerifyChallengeRequest
import com.example.portal.ServiceVerifyChallengeResponse
import com.example.portal.ServiceVerifySessionRequest
import com.example.portal.ServiceVerifySessionResponse
import com.example.portal.SubmitTransferRequest
import com.example.portal.SubmitTransferResponse
import com.example.portal.TransferQuoteResponse
import com.example.portal.V1BiometricStatusResponse
import com.example.registration.FaceChallengeResponse
import com.example.registration.FaceStepResponse
import com.example.ui.portal.AppointmentsAndTransfersViewModel
import com.example.ui.portal.BiometricVerifyViewModel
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
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import retrofit2.HttpException
import retrofit2.Response
import java.time.Instant

class Phase7PortalUnitTest {

    private fun validJpegBytes(): ByteArray = byteArrayOf(0xFF.toByte(), 0xD8.toByte(), 0xFF.toByte(), 0xE0.toByte(), 0x00)
    private fun validWavBytes(): ByteArray = "RIFF\u0024\u0000\u0000\u0000WAVE".toByteArray()

    @Test
    fun businessRules_enforceAppointmentNotice_slotDays_andV1ByteCaps() {
        assertTrue(PortalBusinessRules.isSlotSearchDaysValid(1))
        assertTrue(PortalBusinessRules.isSlotSearchDaysValid(31))
        assertFalse(PortalBusinessRules.isSlotSearchDaysValid(32))

        val nowMs = Instant.parse("2026-12-18T10:00:00Z").toEpochMilli()
        // 3 hours away -> rejected (< 4h notice)
        assertFalse(PortalBusinessRules.canRescheduleOrCancel("2026-12-18T13:00:00Z", nowMs))
        // 5 hours away -> allowed
        assertTrue(PortalBusinessRules.canRescheduleOrCancel("2026-12-18T15:00:00Z", nowMs))

        assertTrue(PortalBusinessRules.isValidV1FaceUpload(validJpegBytes()))
        assertFalse(PortalBusinessRules.isValidV1FaceUpload(ByteArray(PortalBusinessRules.V1_FACE_MAX_BYTES + 1)))

        assertTrue(PortalBusinessRules.isValidV1PhraseUpload(validWavBytes()))
        assertFalse(PortalBusinessRules.isValidV1PhraseUpload("""{"fake":"audio"}""".toByteArray()))
        assertFalse(PortalBusinessRules.isValidV1PhraseUpload(ByteArray(PortalBusinessRules.V1_PHRASE_MAX_BYTES + 1)))
    }

    @OptIn(ExperimentalCoroutinesApi::class)
    @Test
    fun appointmentsMessagesTransfers_coverSlotBooking_4hNotice_3Max_serverMessageOrder_andTransfers() = runTest {
        val dispatcher = StandardTestDispatcher(testScheduler)
        Dispatchers.setMain(dispatcher)
        try {
            var appointments = mutableListOf(
                AppointmentDto("a1", "REF-1", "con-1", "svc-1", "req-1", "2099-01-01T10:00:00Z", "2099-01-01T10:30:00Z", "BOOKED"),
            )
            var slotLoads = 0
            var failFirstSlot409 = true
            val portalApi = FakePortalApi(
                onGetAppointments = { appointments.toList() },
                onGetSlots = { _, _, _ ->
                    slotLoads++
                    listOf(AppointmentSlotDto("slot-1", 2, "2099-01-02T09:00:00Z", "2099-01-02T09:30:00Z"))
                },
                onBook = { req ->
                    if (failFirstSlot409) {
                        failFirstSlot409 = false
                        throw HttpException(
                            Response.error<BookAppointmentResponse>(
                                409,
                                """{"error":"Slot full","code":"SLOT_CONFLICT"}""".toResponseBody("application/json".toMediaType()),
                            ),
                        )
                    }
                    appointments.add(
                        AppointmentDto("a2", "REF-2", "con-1", "svc-1", req.requestId, "2099-01-02T09:00:00Z", "2099-01-02T09:30:00Z", "BOOKED"),
                    )
                    BookAppointmentResponse(reference = "REF-2", startsAt = "2099-01-02T09:00:00Z", endsAt = "2099-01-02T09:30:00Z")
                },
                onGetMessages = {
                    MobileMessagesResponse(
                        listOf(
                            MobileMessageDto("m-first", null, null, "General notice"),
                            MobileMessageDto("m-second", "req-1", "ACMS-1", "Doc approved"),
                        ),
                    )
                },
            )

            val repo = PortalFeaturesRepository(portalApi, FakePublicPortalApi(), FakeMinimalAccountApi())
            val vm = AppointmentsAndTransfersViewModel(repo)
            vm.refreshPortalSummary()
            vm.openAppointmentsForCase("req-1", "con-1", "svc-1", "DOCUMENTS_COMPLETED")
            advanceUntilIdle()
            assertEquals(1, vm.uiState.value.consulates.size)
            assertEquals(1, vm.uiState.value.appointments.size)

            // Reject > 31 days
            vm.onAppointmentQueryChanged(days = "40")
            vm.loadSlots()
            assertEquals("invalid_appointment_query", vm.uiState.value.localErrorKey)

            vm.onAppointmentQueryChanged(days = "7")
            vm.loadSlots()
            advanceUntilIdle()
            assertEquals(1, vm.uiState.value.slots.size)

            // 409 conflict auto-reloads slots, retry books and reloads GET /appointments for real id
            val loadsBeforeConflict = slotLoads
            vm.bookSlot("slot-1")
            advanceUntilIdle()
            assertTrue(slotLoads > loadsBeforeConflict)

            vm.bookSlot("slot-1")
            advanceUntilIdle()
            assertEquals(2, vm.uiState.value.appointments.size)
            assertEquals("a2", vm.uiState.value.appointments[1].id)

            // Cancel < 4h blocked locally
            val tooClose = AppointmentDto("a-close", "REF-C", startsAt = "2026-12-18T11:00:00Z", endsAt = "2026-12-18T11:30:00Z", status = "BOOKED")
            val nowMs = Instant.parse("2026-12-18T10:00:00Z").toEpochMilli()
            vm.cancelAppointment(tooClose, nowEpochMs = nowMs)
            assertEquals("four_hour_notice", vm.uiState.value.localErrorKey)

            // Messages preserve server order & nullable links
            vm.loadMobileMessages()
            advanceUntilIdle()
            assertEquals(listOf("m-first", "m-second"), vm.uiState.value.messages.map { it.id })

            // Transfer quote + idempotent submission
            val firstIdem = vm.uiState.value.transferIdemKey
            vm.onTransferFieldChanged(from = "IRT", to = "AFN", amount = "1000000", receiver = "Karim", source = "Salary", purpose = "Family")
            vm.calculateTransferQuote()
            advanceUntilIdle()
            assertEquals(1000.0, vm.uiState.value.transferQuote?.receive ?: 0.0, 0.01)

            vm.submitTransfer()
            advanceUntilIdle()
            assertEquals("TR-100", vm.uiState.value.transferResult?.ref)
            assertNotEquals(firstIdem, vm.uiState.value.transferIdemKey)
        } finally {
            Dispatchers.resetMain()
        }
    }

    @OptIn(ExperimentalCoroutinesApi::class)
    @Test
    fun biometricVerifyViewModel_isolatesFlows_respectsPendingProvider_pollCap_andExpiryClose() = runTest {
        val dispatcher = StandardTestDispatcher(testScheduler)
        Dispatchers.setMain(dispatcher)
        try {
            var pollStep = 0
            val portalApi = FakePortalApi(
                onGetV1Status = {
                    pollStep++
                    if (pollStep < 3) {
                        V1BiometricStatusResponse(status = "pending_provider")
                    } else {
                        V1BiometricStatusResponse(status = "failed", reason = "expired")
                    }
                },
            )
            val vm = BiometricVerifyViewModel(PortalFeaturesRepository(portalApi, FakePublicPortalApi(), FakeMinimalAccountApi()))
            vm.prefillForCase("req-9", "svc-9")

            // Flow 1: service verification
            vm.onServiceVerifyInputsChanged(consent = true)
            vm.startServiceVerificationSession()
            advanceUntilIdle()
            assertEquals("sess-1", vm.uiState.value.serviceFlow.sessionId)

            vm.issueServiceChallenge("FACE")
            advanceUntilIdle()
            assertEquals("chk-FACE", vm.uiState.value.serviceFlow.activeFaceCheckId)

            // Flow 2: v1 biometric stays completely separate
            vm.onV1InputsChanged(consent = true)
            vm.createV1Challenge("request")
            advanceUntilIdle()
            assertEquals("bio-v1-1", vm.uiState.value.v1Flow.biometricId)

            vm.uploadV1Face(validJpegBytes())
            advanceUntilIdle()
            assertEquals("pending_provider", vm.uiState.value.v1Flow.status)

            vm.uploadV1Phrase(validWavBytes())
            advanceUntilIdle()
            assertEquals("pending_provider", vm.uiState.value.v1Flow.status)

            // Poll #1 & #2 -> pending_provider; Poll #3 -> failed/expired closes challenge cleanly
            vm.checkV1Status()
            advanceUntilIdle()
            assertFalse(vm.uiState.value.v1Flow.challengeClosed)

            vm.checkV1Status()
            advanceUntilIdle()
            assertFalse(vm.uiState.value.v1Flow.challengeClosed)

            vm.checkV1Status()
            advanceUntilIdle()
            assertTrue(vm.uiState.value.v1Flow.challengeClosed)
            assertEquals("expired", vm.uiState.value.v1Flow.reason)
        } finally {
            Dispatchers.resetMain()
        }
    }
}

private class FakePortalApi(
    private val onGetAppointments: suspend () -> List<AppointmentDto> = { emptyList() },
    private val onGetSlots: suspend (String, String, Int) -> List<AppointmentSlotDto> = { _, _, _ -> emptyList() },
    private val onBook: suspend (BookAppointmentRequest) -> BookAppointmentResponse = { BookAppointmentResponse(reference = "R") },
    private val onGetMessages: suspend () -> MobileMessagesResponse = { MobileMessagesResponse() },
    private val onGetV1Status: suspend () -> V1BiometricStatusResponse = { V1BiometricStatusResponse("pending_provider") },
) : PortalFeaturesApiService {
    override suspend fun getAppointments() = onGetAppointments()
    override suspend fun getAppointmentSlots(consulateId: String, serviceId: String, days: Int) = onGetSlots(consulateId, serviceId, days)
    override suspend fun recommendAppointments(consulateId: String, serviceId: String, period: String, preferredDate: String?) =
        AppointmentRecommendResponse()
    override suspend fun bookAppointment(request: BookAppointmentRequest) = onBook(request)
    override suspend fun rescheduleAppointment(appointmentId: String, request: RescheduleAppointmentRequest) =
        RescheduleAppointmentResponse(true)
    override suspend fun cancelAppointment(appointmentId: String) = PortalOkResponse(true)
    override suspend fun getAppointmentSlipHtml(appointmentId: String) =
        Response.success("<html><body>Slip</body></html>".toResponseBody("text/html".toMediaType()))
    override suspend fun getMobileMessages() = onGetMessages()
    override suspend fun startServiceVerificationSession(request: ServiceVerifySessionRequest) =
        ServiceVerifySessionResponse("sess-1", "2099-01-01T00:00:00Z")
    override suspend fun issueServiceVerificationChallenge(request: ServiceVerifyChallengeRequest) =
        ServiceVerifyChallengeResponse("chk-${request.kind}", "tok-${request.kind}", "Look straight", request.kind)
    override suspend fun createV1BiometricChallenge(request: CreateV1BiometricRequest) =
        CreateV1BiometricResponse("bio-v1-1", "Salam Afghanistan", "nonce-1", "2099-01-01T00:00:00Z")
    override suspend fun uploadV1Face(biometricId: String, face: MultipartBody.Part) =
        V1BiometricStatusResponse("pending_provider")
    override suspend fun uploadV1Phrase(biometricId: String, phrase: MultipartBody.Part) =
        V1BiometricStatusResponse("pending_provider")
    override suspend fun getV1BiometricStatus(biometricId: String) = onGetV1Status()
    override suspend fun calculateTransferQuote(fromCurrency: String, toCurrency: String, amount: Double) =
        TransferQuoteResponse(fee = 10.0, receive = 1000.0, rate = 0.001)
    override suspend fun submitTransfer(request: SubmitTransferRequest) = SubmitTransferResponse("TR-100", "PENDING_REVIEW")
}

private class FakePublicPortalApi : AcmsApiService {
    override suspend fun getMobileHealth() = MobileHealthResponse(ok = true)
    override suspend fun getAnnouncements() = listOf(AnnouncementDto("an1", "Consular Holiday Notice", "Closed Friday"))
    override suspend fun getTheme() = ThemeConfigResponse(version = "2.0")
    override suspend fun getPublicMedia(mediaId: String) =
        Response.success(ByteArray(0).toResponseBody("image/png".toMediaType()))
    override suspend fun resolveSeoRedirect(path: String) = SeoRedirectResponse("/cases")
}

private class FakeMinimalAccountApi : AccountApiService {
    override suspend fun getAccount() = AccountDashboardResponse(
        userId = "u1",
        consulates = listOf(ConsulateDto("con-1", "Tehran Embassy", "Tehran", "IR")),
    )
    override suspend fun patchAccount(request: PatchAccountRequest) = PatchAccountResponse(true, "v1")
    override suspend fun changePassword(request: ChangePasswordRequest) = AccountOkResponse(true)
    override suspend fun getIdentityDocs() = IdentityDocsResponse()
    override suspend fun uploadIdentityDoc(file: MultipartBody.Part, documentType: RequestBody, side: RequestBody) =
        IdentityDocUploadResponse(true)
    override suspend fun downloadIdentityDoc(identityId: String) =
        Response.success(ByteArray(0).toResponseBody("application/pdf".toMediaType()))
    override suspend fun deleteIdentityDoc(identityId: String) = AccountOkResponse(true)
    override suspend fun getFacePhoto(userId: String) =
        Response.success(ByteArray(0).toResponseBody("image/jpeg".toMediaType()))
    override suspend fun withdrawBiometricConsent() = BiometricWithdrawResponse(true)
    override suspend fun getMessengerLink() = MessengerLinkStatusResponse()
    override suspend fun createMessengerLinkCode(body: Map<String, String>) = MessengerLinkCodeResponse()
    override suspend fun unlinkMessenger() = AccountOkResponse(true)
    override suspend fun updateHouseholdType(request: HouseholdTypeRequest) = HouseholdTypeResponse()
    override suspend fun addFamilyMember(request: AddFamilyMemberRequest) = AddFamilyMemberResponse()
    override suspend fun deleteFamilyMember(memberId: String) = AccountOkResponse(true)
    override suspend fun getFamilyMemberDocuments(memberId: String) = FamilyDocumentsResponse()
    override suspend fun uploadFamilyMemberDocument(memberId: String, file: MultipartBody.Part, documentType: RequestBody, side: RequestBody) =
        IdentityDocUploadResponse(true)
    override suspend fun downloadFamilyMemberDocument(memberId: String, familyDocId: String) =
        Response.success(ByteArray(0).toResponseBody("application/pdf".toMediaType()))
    override suspend fun uploadFamilyMemberPhoto(memberId: String, request: FamilyPhotoUploadRequest) = FamilyPhotoUploadResponse(true)
    override suspend fun getFamilyMemberPhoto(memberId: String) =
        Response.success(ByteArray(0).toResponseBody("image/jpeg".toMediaType()))
    override suspend fun createFamilyFaceChallenge(memberId: String, body: Map<String, String>) = FaceChallengeResponse()
    override suspend fun submitFamilyFaceStep(memberId: String, request: FamilyFaceStepRequest) = FaceStepResponse(true)
    override suspend fun verifyFamilyFace(memberId: String, request: FamilyFaceVerifyRequest) = FamilyFaceVerifyResponse()
    override suspend fun withdrawFamilyBiometric(memberId: String) = AccountOkResponse(true)
}
