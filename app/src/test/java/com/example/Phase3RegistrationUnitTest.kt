package com.example

import com.example.registration.CameraTelemetrySample
import com.example.registration.CitizenGender
import com.example.registration.EmailResendRequest
import com.example.registration.EmailResendResponse
import com.example.registration.EmailVerifyRequest
import com.example.registration.EmailVerifyResponse
import com.example.registration.FaceCameraMetaDto
import com.example.registration.FaceChallengeResponse
import com.example.registration.FaceDescriptorExtractor
import com.example.registration.FaceExtractionResult
import com.example.registration.FacePromptDto
import com.example.registration.FaceStage
import com.example.registration.FaceStepOutcome
import com.example.registration.FaceStepRequest
import com.example.registration.FaceStepResponse
import com.example.registration.IdentityDocType
import com.example.registration.PhotoValidationError
import com.example.registration.PhotoValidationResult
import com.example.registration.RegisterRequest
import com.example.registration.RegisterResponse
import com.example.registration.RegisterSubmitOutcome
import com.example.registration.RegistrationApiService
import com.example.registration.RegistrationPhotoValidator
import com.example.registration.RegistrationRepository
import com.example.registration.RegistrationTrack
import com.example.registration.UnconfiguredFaceDescriptorExtractor
import com.example.ui.registration.BiometricBannerKind
import com.example.ui.registration.RegistrationStage
import com.example.ui.registration.RegistrationViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.ResponseBody.Companion.toResponseBody
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import retrofit2.HttpException
import retrofit2.Response

class Phase3RegistrationUnitTest {

    private fun validJpegBytes(size: Int = 1024): ByteArray = ByteArray(size).apply {
        this[0] = 0xFF.toByte()
        this[1] = 0xD8.toByte()
        this[2] = 0xFF.toByte()
    }

    private fun vector128(seed: Double = 0.25): List<Double> = List(128) { seed }

    private fun monotonicFrames(count: Int = 8): List<List<Double>> =
        (0 until count).map { idx ->
            listOf((idx + 1) * 150.0, 0.0, 0.0, 0.0, 0.35, 0.1, 140.0, 22.0, 2.0, 110.0, 1.0)
        }

    @Test
    fun photoValidator_enforcesMagicBytes_sizeLimit_minDimensions_and3x4Ratio() {
        val fakeGif = byteArrayOf(0x47, 0x49, 0x46, 0x38, 0x39, 0x61)
        assertEquals(
            PhotoValidationResult.Invalid(PhotoValidationError.UNSUPPORTED_FORMAT),
            RegistrationPhotoValidator.validateBytesWithDimensions(fakeGif, 600, 800),
        )

        val oversized = validJpegBytes(RegistrationPhotoValidator.MAX_BINARY_BYTES + 1)
        assertEquals(
            PhotoValidationResult.Invalid(PhotoValidationError.FILE_TOO_LARGE),
            RegistrationPhotoValidator.validateBytesWithDimensions(oversized, 600, 800),
        )

        val small = validJpegBytes()
        assertEquals(
            PhotoValidationResult.Invalid(PhotoValidationError.DIMENSIONS_TOO_SMALL),
            RegistrationPhotoValidator.validateBytesWithDimensions(small, 300, 400),
        )
        assertEquals(
            PhotoValidationResult.Invalid(PhotoValidationError.INVALID_ASPECT_RATIO_3_4),
            RegistrationPhotoValidator.validateBytesWithDimensions(small, 600, 600),
        )

        val ok = RegistrationPhotoValidator.validateBytesWithDimensions(small, 600, 800)
        assertTrue(ok is PhotoValidationResult.Valid)
        assertTrue((ok as PhotoValidationResult.Valid).dataUrl.startsWith("data:image/jpeg;base64,"))
    }

    @Test
    fun unconfiguredFaceExtractor_failsClosedWithoutSynthesizingVectors() = runTest {
        val extractor = UnconfiguredFaceDescriptorExtractor()
        assertTrue(
            extractor.extractLiveStage(FaceStage.FACE, "Front", emptyList(), emptyList())
                is FaceExtractionResult.BlockedByExternalProvider,
        )
        assertTrue(
            extractor.extractPhotoDescriptor(validJpegBytes())
                is FaceExtractionResult.BlockedByExternalProvider,
        )
        assertTrue(
            extractor.extractDocumentDescriptor(validJpegBytes())
                is FaceExtractionResult.BlockedByExternalProvider,
        )
    }

    @Test
    fun repository_handlesBiometricSoftRetry_resetSteps_invalidOrBusy_locked_andRegister() = runTest {
        var stepAttempt = 0
        var capturedRegister: RegisterRequest? = null
        val api = object : RegistrationApiService {
            override suspend fun createFaceChallenge(body: Map<String, String>) =
                FaceChallengeResponse(
                    challengeId = "ch_reg_1",
                    steps = listOf("LOOK_LEFT", "LOOK_RIGHT", "NOD_UP", "NOD_DOWN"),
                )

            override suspend fun submitFaceStep(request: FaceStepRequest): FaceStepResponse {
                stepAttempt++
                return when (stepAttempt) {
                    1 -> throw HttpException(
                        Response.error<FaceStepResponse>(
                            422,
                            """{"error":"Low light","soft":true}""".toResponseBody("application/json".toMediaType()),
                        ),
                    )
                    2 -> throw HttpException(
                        Response.error<FaceStepResponse>(
                            401,
                            """{"code":"STEP_RESET","session":{"steps":["LOOK_RIGHT","LOOK_LEFT","NOD_DOWN","NOD_UP"]}}""".toResponseBody("application/json".toMediaType()),
                        ),
                    )
                    3 -> throw HttpException(
                        Response.error<FaceStepResponse>(
                            409,
                            """{"code":"INVALID_OR_BUSY"}""".toResponseBody("application/json".toMediaType()),
                        ),
                    )
                    4 -> throw HttpException(
                        Response.error<FaceStepResponse>(
                            423,
                            """{"code":"LOCKED","locked":true}""".toResponseBody("application/json".toMediaType()),
                        ),
                    )
                    else -> FaceStepResponse(ok = true, next = "YAW", done = false)
                }
            }

            override suspend fun register(request: RegisterRequest): RegisterResponse {
                capturedRegister = request
                return RegisterResponse(status = "pending_email", challengeId = "ch_email_2", email = request.email)
            }

            override suspend fun resendEmailVerification(request: EmailResendRequest) =
                EmailResendResponse(challengeId = "ch_email_3")

            override suspend fun identityStatus(body: Map<String, String>): Map<String, String?> = error("No identity service")
            override suspend fun verifyEmail(request: EmailVerifyRequest) =
                EmailVerifyResponse(emailVerified = true, next = "biometric_enrollment")
        }

        val repo = RegistrationRepository(api)
        val invalidLocal = repo.submitFaceStep(
            FaceStepRequest(
                challengeId = "ch_reg_1",
                stage = "FACE",
                clientMs = 500L, // < 1200ms
                frames = monotonicFrames(),
                descriptors = listOf(vector128(), vector128(), vector128()),
                camera = FaceCameraMetaDto("Front", false),
                consent = true,
                multiFace = 0,
            ),
        )
        assertEquals(FaceStepOutcome.InvalidLocalPayload, invalidLocal)

        val validFaceReq = FaceStepRequest(
            challengeId = "ch_reg_1",
            stage = "FACE",
            clientMs = 1500L,
            frames = monotonicFrames(),
            descriptors = listOf(vector128(), vector128(), vector128()),
            camera = FaceCameraMetaDto("Front", false),
            consent = true,
            multiFace = 0,
        )
        assertTrue(repo.submitFaceStep(validFaceReq) is FaceStepOutcome.SoftRetryRequired)
        val reset = repo.submitFaceStep(validFaceReq)
        assertTrue(reset is FaceStepOutcome.ResetChallengeSteps)
        assertEquals(4, (reset as FaceStepOutcome.ResetChallengeSteps).newSteps.size)
        assertTrue(repo.submitFaceStep(validFaceReq) is FaceStepOutcome.InvalidOrBusy)
        assertTrue(repo.submitFaceStep(validFaceReq) is FaceStepOutcome.Locked)
        val accepted = repo.submitFaceStep(validFaceReq)
        assertTrue(accepted is FaceStepOutcome.Accepted)

        // Unchecked consent or missing document photo rejected locally
        val validPhoto = (RegistrationPhotoValidator.validateBytesWithDimensions(validJpegBytes(), 600, 800) as PhotoValidationResult.Valid)
        val missingDocRes = repo.submitRegistration(
            RegisterRequest(
                fullName = "Ahmad Ahmadi",
                fatherName = "Karim",
                phone = "+989123456789",
                dateOfBirth = "1995-04-12",
                gender = "MALE",
                nationality = "AF",
                residenceCountry = "IR",
                residenceCity = "Tehran",
                address = "Azadi Ave 12",
                postalCode = "1234567890",
                identityDocumentType = "TAZKIRA",
                identityDocumentNumber = "TZ-12345",
                track = "AFGHAN",
                username = "ahmad.1995",
                password = "Password123",
                confirmPassword = "Password123",
                email = "ahmad@example.com",
                photo = validPhoto.dataUrl,
                photoDescriptor = vector128(),
                docDescriptor = null,
                consent = true,
                photoFeeConsent = true,
                challengeId = "ch_reg_1",
            ),
        )
        assertEquals(RegisterSubmitOutcome.LocalValidationError("docDescriptor"), missingDocRes)

        val okReg = repo.submitRegistration(
            RegisterRequest(
                fullName = "Ahmad Ahmadi",
                fatherName = "Karim",
                phone = "+989123456789",
                dateOfBirth = "1995-04-12",
                gender = "MALE",
                nationality = "AF",
                residenceCountry = "IR",
                residenceCity = "Tehran",
                address = "Azadi Ave 12",
                postalCode = "1234567890",
                identityDocumentType = "TAZKIRA",
                identityDocumentNumber = "TZ-12345",
                track = "AFGHAN",
                username = "ahmad.1995",
                password = "Password123",
                confirmPassword = "Password123",
                email = "ahmad@example.com",
                photo = validPhoto.dataUrl,
                photoDescriptor = vector128(),
                documentPhoto = "data:image/jpeg;base64,ZmFrZQ==",
                docDescriptor = null,
                consent = true,
                photoFeeConsent = true,
                challengeId = "ch_reg_1",
            ),
        )
        assertTrue(okReg is RegisterSubmitOutcome.PendingEmailVerification)
        assertEquals("ch_email_2", (okReg as RegisterSubmitOutcome.PendingEmailVerification).challengeId)
        assertEquals("AFGHAN", capturedRegister?.track)
    }

    @OptIn(ExperimentalCoroutinesApi::class)
    @Test
    fun registrationViewModel_runs6Stages_fromUncheckedConsents_throughReset_toVerifiedEmail() = runTest {
        val dispatcher = StandardTestDispatcher(testScheduler)
        Dispatchers.setMain(dispatcher)
        try {
            var yawResetOnce = false
            val api = object : RegistrationApiService {
                override suspend fun createFaceChallenge(body: Map<String, String>) =
                    FaceChallengeResponse(
                        challengeId = "ch_vm_1",
                        steps = listOf("LOOK_LEFT", "LOOK_RIGHT", "NOD_UP", "NOD_DOWN"),
                    )

                override suspend fun submitFaceStep(request: FaceStepRequest): FaceStepResponse {
                    return when (request.stage) {
                        "FACE" -> FaceStepResponse(ok = true, next = "YAW", done = false)
                        "YAW" -> {
                            if (!yawResetOnce) {
                                yawResetOnce = true
                                throw HttpException(
                                    Response.error<FaceStepResponse>(
                                        401,
                                        """{"session":{"steps":["LOOK_RIGHT","LOOK_LEFT","NOD_DOWN","NOD_UP"]}}"""
                                            .toResponseBody("application/json".toMediaType()),
                                    ),
                                )
                            }
                            FaceStepResponse(ok = true, next = "PITCH", done = false)
                        }
                        "PITCH" -> FaceStepResponse(ok = true, next = "DONE", done = true)
                        else -> error("unexpected stage")
                    }
                }

                override suspend fun register(request: RegisterRequest) =
                    RegisterResponse(status = "pending_email", challengeId = "ch_email_10", email = request.email)

                override suspend fun resendEmailVerification(request: EmailResendRequest) =
                    EmailResendResponse(challengeId = "ch_email_11")

                override suspend fun identityStatus(body: Map<String, String>): Map<String, String?> = mapOf("status" to "APPROVED")
                override suspend fun verifyEmail(request: EmailVerifyRequest): EmailVerifyResponse {
                    assertEquals("ch_email_11", request.challengeId)
                    assertEquals("654321", request.code)
                    return EmailVerifyResponse(emailVerified = true, next = "biometric_enrollment", identityVerificationStatus = "PENDING", reviewToken = "test")
                }
            }

            val extractor = object : FaceDescriptorExtractor {
                override suspend fun extractLiveStage(
                    stage: FaceStage,
                    cameraLabel: String,
                    samples: List<CameraTelemetrySample>,
                    assignedPrompts: List<String>,
                ): FaceExtractionResult = FaceExtractionResult.Ready(
                    descriptors = if (stage == FaceStage.FACE) List(3) { vector128() } else listOf(vector128()),
                    frames = monotonicFrames(),
                    clientMs = stage.minClientMs + 250L,
                    multiFaceCount = 0,
                    prompts = if (stage == FaceStage.FACE) null else assignedPrompts.mapIndexed { i, s -> FacePromptDto(s, (i + 1) * 1000L) },
                )

                override suspend fun extractPhotoDescriptor(photoBytes: ByteArray) =
                    FaceExtractionResult.PhotoDescriptorReady(vector128(0.5))

                override suspend fun extractDocumentDescriptor(documentBytes: ByteArray) =
                    FaceExtractionResult.PhotoDescriptorReady(vector128(0.7))
            }

            val vm = RegistrationViewModel(RegistrationRepository(api), extractor, encodeDocument = { "data:image/jpeg;base64," + java.util.Base64.getEncoder().encodeToString(it) })
            // Consents must NEVER be pre-checked
            assertFalse(vm.uiState.value.biometricConsent)
            assertFalse(vm.uiState.value.photoFeeConsent)

            // Must require consent before starting challenge
            vm.startBiometricChallenge()
            assertEquals("consent_required", vm.uiState.value.localErrorKey)

            vm.updateForm({
                it.copy(
                    fullName = "Farhad Alizai",
                    fatherName = "Mohammad",
                    phone = "+989123456789",
                    dateOfBirth = "1995-04-12",
                    gender = CitizenGender.MALE,
                    residenceCountry = "IR",
                    residenceCity = "Tehran",
                    address = "Street 10, No 4",
                    postalCode = "1234567890",
                    identityDocumentType = IdentityDocType.TAZKIRA,
                    identityDocumentNumber = "TZ-998877",
                    username = "farhad.alizai",
                    password = "Password123",
                    confirmPassword = "Password123",
                    email = "farhad@example.com",
                )
            })
            vm.onPortraitValidated(
                RegistrationPhotoValidator.validateBytesWithDimensions(validJpegBytes(), 600, 800),
            )
            vm.onDocumentImageSelected(validJpegBytes())
            vm.onPhotoFeeConsentChanged(true)
            advanceUntilIdle()
            assertTrue(vm.uiState.value.documentPhoto?.startsWith("data:image/jpeg;base64,") == true)

            vm.onBiometricConsentChanged(true)
            vm.updateForm({ it.copy(dateOfBirth = "2025-02-29") })
            assertFalse(vm.validatePage(2))
            assertEquals(setOf("dateOfBirth"), vm.uiState.value.fieldErrors.keys)
            vm.updateForm({ it.copy(dateOfBirth = "۱۹۹۵-۰۴-۱۲") })
            assertTrue(vm.validatePage(2))
            vm.startBiometricChallenge()
            advanceUntilIdle()
            assertEquals(RegistrationStage.FACE_NEUTRAL, vm.uiState.value.stage)
            assertEquals("ch_vm_1", vm.uiState.value.challengeId)

            // Stage B: FACE -> YAW
            vm.captureAndSubmitFaceStage()
            advanceUntilIdle()
            assertEquals(RegistrationStage.YAW, vm.uiState.value.stage)

            // Stage C: YAW 401 session.steps reset -> back to FACE_NEUTRAL keeping challengeId
            vm.captureAndSubmitFaceStage()
            advanceUntilIdle()
            assertEquals(RegistrationStage.FACE_NEUTRAL, vm.uiState.value.stage)
            assertEquals(BiometricBannerKind.STEPS_RESET, vm.uiState.value.biometricBannerKind)
            assertEquals("ch_vm_1", vm.uiState.value.challengeId)

            // Re-run B -> C -> D -> IDENTITY_FORM
            vm.captureAndSubmitFaceStage(); advanceUntilIdle()
            assertEquals(RegistrationStage.YAW, vm.uiState.value.stage)
            vm.captureAndSubmitFaceStage(); advanceUntilIdle()
            assertEquals(RegistrationStage.PITCH, vm.uiState.value.stage)
            vm.captureAndSubmitFaceStage(); advanceUntilIdle()
            assertEquals(RegistrationStage.IDENTITY_FORM, vm.uiState.value.stage)

            // Fill form
            vm.onTrackChanged(RegistrationTrack.AFGHAN)
            assertEquals("AF", vm.uiState.value.form.nationality)
            assertEquals("Farhad Alizai", vm.uiState.value.form.fullName)
            assertEquals("farhad@example.com", vm.uiState.value.form.email)
            vm.submitRegistrationForm()
            advanceUntilIdle()
            assertEquals(RegistrationStage.EMAIL_OTP, vm.uiState.value.stage)
            assertEquals("ch_email_10", vm.uiState.value.challengeId)

            // Wait out cooldown and resend -> ch_email_11
            advanceUntilIdle()
            assertEquals(0, vm.uiState.value.resendCooldownSeconds)
            vm.resendEmailOtp()
            testScheduler.runCurrent()
            assertEquals("ch_email_11", vm.uiState.value.challengeId)

            vm.onEmailOtpChanged("۶۵۴۳۲۱")
            vm.verifyEmailCode()
            advanceUntilIdle()
            assertEquals(RegistrationStage.COMPLETED, vm.uiState.value.stage)
            assertEquals("APPROVED", vm.uiState.value.reviewStatus)
        } finally {
            Dispatchers.resetMain()
        }
    }
}
