package com.example

import com.example.account.AccountApiService
import com.example.account.AccountDashboardResponse
import com.example.account.AccountOkResponse
import com.example.account.AccountProfileDto
import com.example.account.AccountRepository
import com.example.account.AccountUserDto
import com.example.account.AddFamilyMemberRequest
import com.example.account.AddFamilyMemberResponse
import com.example.account.BinaryUploadGuard
import com.example.account.BiometricWithdrawResponse
import com.example.account.ChangePasswordRequest
import com.example.account.DocumentSide
import com.example.account.FamilyDocumentsResponse
import com.example.account.FamilyFaceStepRequest
import com.example.account.FamilyFaceVerifyRequest
import com.example.account.FamilyFaceVerifyResponse
import com.example.account.FamilyMemberDto
import com.example.account.FamilyPhotoUploadRequest
import com.example.account.FamilyPhotoUploadResponse
import com.example.account.HouseholdType
import com.example.account.HouseholdTypeRequest
import com.example.account.HouseholdTypeResponse
import com.example.account.IdentityDocDto
import com.example.account.IdentityDocUploadResponse
import com.example.account.IdentityDocsResponse
import com.example.account.MessengerLinkCodeResponse
import com.example.account.MessengerLinkStatusResponse
import com.example.account.PatchAccountRequest
import com.example.account.PatchAccountResponse
import com.example.core.network.AcmsDomainResult
import com.example.registration.FaceChallengeResponse
import com.example.registration.FaceStepResponse
import com.example.registration.UnconfiguredFaceDescriptorExtractor
import com.example.ui.account.AccountViewModel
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
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import retrofit2.HttpException
import retrofit2.Response

class Phase4AccountUnitTest {

    private fun validPdfBytes(): ByteArray = "%PDF-1.4\n%ACMS".toByteArray()
    private fun validJpegBytes(): ByteArray = byteArrayOf(0xFF.toByte(), 0xD8.toByte(), 0xFF.toByte(), 0xE0.toByte(), 0x00)

    @Test
    fun binaryGuard_validatesMimeAndSize_andDownloadRejectsJsonDisguisedAsBinary() = runTest {
        assertEquals("application/pdf", BinaryUploadGuard.detectDocumentMime(validPdfBytes()))
        assertEquals("image/jpeg", BinaryUploadGuard.detectDocumentMime(validJpegBytes()))
        assertNull(BinaryUploadGuard.detectDocumentMime("<html>not allowed</html>".toByteArray()))
        assertFalse(BinaryUploadGuard.isWithinSizeLimit(ByteArray(BinaryUploadGuard.MAX_DOCUMENT_BYTES + 1)))

        val api = FakeAccountApi(
            onDownloadDoc = { id ->
                if (id == "json-err") {
                    val raw = okhttp3.Response.Builder()
                        .request(Request.Builder().url("https://acms.example/api/account/identity-docs/json-err").build())
                        .protocol(Protocol.HTTP_1_1)
                        .code(200)
                        .message("OK")
                        .header("Content-Type", "application/json")
                        .build()
                    Response.success("""{"error":"FORBIDDEN_DOC","code":"FORBIDDEN"}""".toResponseBody("application/json".toMediaType()), raw)
                } else {
                    Response.success(validPdfBytes().toResponseBody("application/pdf".toMediaType()))
                }
            },
        )
        val repo = AccountRepository(api)

        val blockedJson = repo.downloadIdentityDoc("json-err")
        assertTrue(blockedJson is AcmsDomainResult.ApiError)
        assertEquals("FORBIDDEN", (blockedJson as AcmsDomainResult.ApiError).envelope.normalizedCode)

        val okPdf = repo.downloadIdentityDoc("doc-1")
        assertTrue(okPdf is AcmsDomainResult.Success)
        assertEquals("application/pdf", (okPdf as AcmsDomainResult.Success).data.mimeType)
    }

    @OptIn(ExperimentalCoroutinesApi::class)
    @Test
    fun accountViewModel_handles409ConflictPreserveDraft_passwordRelogin_rubika_andFamily() = runTest {
        val dispatcher = StandardTestDispatcher(testScheduler)
        Dispatchers.setMain(dispatcher)
        try {
            var serverVersion = "v1-exact-string"
            var patchCount = 0
            val api = FakeAccountApi(
                onGetAccount = {
                    AccountDashboardResponse(
                        userId = "u-1",
                        user = AccountUserDto(id = "u-1", username = "citizen_1"),
                        profile = AccountProfileDto(
                            fullName = "Ali",
                            fatherName = "Ahmad",
                            phone = "+989120000000",
                            dateOfBirth = "1990-01-01",
                            nationality = "AF",
                            residenceCountry = "IR",
                            residenceCity = "Tehran",
                            address = "Azadi",
                            postalCode = "1234567890",
                            identityDocumentType = "PASSPORT",
                            identityDocumentNumber = "P1234567",
                            householdType = "SOLO",
                        ),
                        profileVersion = serverVersion,
                        familyMembers = listOf(
                            FamilyMemberDto(
                                id = "mem-1",
                                fullName = "Sara",
                                relationship = "SPOUSE",
                                identityDocumentType = "TAZKIRA",
                                identityDocumentNumber = "TZ-555",
                                manualReviewRequired = true,
                            ),
                        ),
                    )
                },
                onPatchAccount = { req ->
                    patchCount++
                    assertEquals(serverVersion, req.expectedUpdatedAt)
                    if (patchCount == 1) {
                        serverVersion = "v2-updated"
                        throw HttpException(
                            Response.error<PatchAccountResponse>(
                                409,
                                """{"error":"Profile modified","code":"VERSION_CONFLICT"}""".toResponseBody("application/json".toMediaType()),
                            ),
                        )
                    }
                    PatchAccountResponse(ok = true, profileVersion = "v3-saved")
                },
                onChangePassword = { req ->
                    assertEquals("OldPass!123", req.current)
                    AccountOkResponse(ok = true)
                },
                onCreateRubikaCode = {
                    MessengerLinkCodeResponse(code = "RKM-9911", botUsername = "acms_bot")
                },
                onUpdateHousehold = { req ->
                    HouseholdTypeResponse(householdType = req.householdType)
                },
                onAddFamilyMember = { req ->
                    AddFamilyMemberResponse(
                        member = FamilyMemberDto(
                            id = "mem-2",
                            fullName = req.fullName,
                            relationship = req.relationship,
                            identityDocumentType = req.identityDocumentType,
                            identityDocumentNumber = req.identityDocumentNumber,
                            manualReviewRequired = true,
                        ),
                    )
                },
            )

            val vm = AccountViewModel(AccountRepository(api), UnconfiguredFaceDescriptorExtractor())
            vm.loadAccount()
            advanceUntilIdle()
            assertEquals("v1-exact-string", vm.uiState.value.profileVersion)

            // User edits city, hits 409 conflict, reloads v2 preserving draft, then saves -> v3
            vm.updateProfileDraft { it.copy(residenceCity = "Mashhad") }
            vm.saveProfile()
            advanceUntilIdle()
            assertTrue(vm.uiState.value.hasVersionConflict)

            vm.loadAccount(preserveDraftOnConflictReload = true)
            advanceUntilIdle()
            assertEquals("v2-updated", vm.uiState.value.profileVersion)
            assertEquals("Mashhad", vm.uiState.value.profileDraft.residenceCity)
            assertFalse(vm.uiState.value.hasVersionConflict)

            vm.saveProfile()
            advanceUntilIdle()
            assertEquals("v3-saved", vm.uiState.value.profileVersion)

            // Password change requires re-login
            vm.onPasswordFieldsChanged("OldPass!123", "NewStrong!123", "NewStrong!123")
            vm.submitPasswordChange()
            advanceUntilIdle()
            assertTrue(vm.uiState.value.requiresRelogin)

            // Rubika code generated for user to send manually
            vm.generateRubikaCode()
            advanceUntilIdle()
            assertEquals("RKM-9911", vm.uiState.value.rubikaGeneratedCode)

            // Household + family member
            vm.updateHouseholdType(HouseholdType.FAMILY)
            advanceUntilIdle()
            assertEquals(HouseholdType.FAMILY, vm.uiState.value.householdType)

            vm.runFamilyMemberBiometricVerify("mem-1")
            advanceUntilIdle()
            assertEquals("BLOCKED_BY_EXTERNAL_PROVIDER", vm.uiState.value.localErrorKey)
        } finally {
            Dispatchers.resetMain()
        }
    }
}

private class FakeAccountApi(
    private val onGetAccount: suspend () -> AccountDashboardResponse = { AccountDashboardResponse() },
    private val onPatchAccount: suspend (PatchAccountRequest) -> PatchAccountResponse = { PatchAccountResponse(true, "v2") },
    private val onChangePassword: suspend (ChangePasswordRequest) -> AccountOkResponse = { AccountOkResponse(true) },
    private val onDownloadDoc: suspend (String) -> Response<ResponseBody> = {
        Response.success(ByteArray(0).toResponseBody("application/pdf".toMediaType()))
    },
    private val onCreateRubikaCode: suspend () -> MessengerLinkCodeResponse = { MessengerLinkCodeResponse("CODE") },
    private val onUpdateHousehold: suspend (HouseholdTypeRequest) -> HouseholdTypeResponse = { HouseholdTypeResponse(it.householdType) },
    private val onAddFamilyMember: suspend (AddFamilyMemberRequest) -> AddFamilyMemberResponse = { AddFamilyMemberResponse() },
) : AccountApiService {
    override suspend fun getAccount() = onGetAccount()
    override suspend fun patchAccount(request: PatchAccountRequest) = onPatchAccount(request)
    override suspend fun changePassword(request: ChangePasswordRequest) = onChangePassword(request)
    override suspend fun getIdentityDocs() = IdentityDocsResponse()
    override suspend fun uploadIdentityDoc(file: MultipartBody.Part, documentType: RequestBody, side: RequestBody) =
        IdentityDocUploadResponse(true, IdentityDocDto("d1", "TAZKIRA", "FRONT", "PENDING"))
    override suspend fun downloadIdentityDoc(identityId: String) = onDownloadDoc(identityId)
    override suspend fun deleteIdentityDoc(identityId: String) = AccountOkResponse(true)
    override suspend fun getFacePhoto(userId: String) = onDownloadDoc(userId)
    override suspend fun withdrawBiometricConsent() = BiometricWithdrawResponse(true)
    override suspend fun getMessengerLink() = MessengerLinkStatusResponse(enabled = true, linked = false)
    override suspend fun createMessengerLinkCode(body: Map<String, String>) = onCreateRubikaCode()
    override suspend fun unlinkMessenger() = AccountOkResponse(true)
    override suspend fun updateHouseholdType(request: HouseholdTypeRequest) = onUpdateHousehold(request)
    override suspend fun addFamilyMember(request: AddFamilyMemberRequest) = onAddFamilyMember(request)
    override suspend fun deleteFamilyMember(memberId: String) = AccountOkResponse(true)
    override suspend fun getFamilyMemberDocuments(memberId: String) = FamilyDocumentsResponse()
    override suspend fun uploadFamilyMemberDocument(
        memberId: String,
        file: MultipartBody.Part,
        documentType: RequestBody,
        side: RequestBody,
    ) = IdentityDocUploadResponse(true)
    override suspend fun downloadFamilyMemberDocument(memberId: String, familyDocId: String) = onDownloadDoc(familyDocId)
    override suspend fun uploadFamilyMemberPhoto(memberId: String, request: FamilyPhotoUploadRequest) = FamilyPhotoUploadResponse(true, "PENDING")
    override suspend fun getFamilyMemberPhoto(memberId: String) = onDownloadDoc(memberId)
    override suspend fun createFamilyFaceChallenge(memberId: String, body: Map<String, String>) =
        FaceChallengeResponse(challengeId = "ch_fam_1", steps = listOf("LOOK_LEFT", "LOOK_RIGHT", "NOD_UP", "NOD_DOWN"))
    override suspend fun submitFamilyFaceStep(memberId: String, request: FamilyFaceStepRequest) = FaceStepResponse(ok = true, done = true)
    override suspend fun verifyFamilyFace(memberId: String, request: FamilyFaceVerifyRequest) =
        FamilyFaceVerifyResponse(status = "PENDING_REVIEW", manualReviewRequired = true)
    override suspend fun withdrawFamilyBiometric(memberId: String) = AccountOkResponse(true)
}
