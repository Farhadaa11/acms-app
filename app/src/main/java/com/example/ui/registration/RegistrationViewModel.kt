package com.example.ui.registration

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.auth.InputValidator
import com.example.auth.PasswordValidationError
import com.example.core.network.ApiErrorEnvelope
import com.example.localization.AcmsLanguage
import com.example.registration.AcmsRegistrationRepository
import com.example.registration.CameraTelemetrySample
import com.example.registration.CitizenGender
import com.example.registration.EmailResendOutcome
import com.example.registration.EmailVerifyOutcome
import com.example.registration.FaceCameraMetaDto
import com.example.registration.FaceDescriptorExtractor
import com.example.registration.FaceExtractionResult
import com.example.registration.FaceStage
import com.example.registration.FaceStepOutcome
import com.example.registration.FaceStepRequest
import com.example.registration.IdentityDocType
import com.example.registration.PhotoValidationError
import com.example.registration.PhotoValidationResult
import com.example.registration.RegisterRequest
import com.example.registration.RegisterSubmitOutcome
import com.example.registration.RegistrationChallengeOutcome
import com.example.registration.RegistrationTrack
import com.example.registration.UnconfiguredFaceDescriptorExtractor
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

enum class RegistrationStage(val stepNumber: Int) {
    CONSENT_AND_CHALLENGE(1),
    FACE_NEUTRAL(2),
    YAW(3),
    PITCH(4),
    IDENTITY_FORM(5),
    EMAIL_OTP(6),
    COMPLETED(6),
}

enum class BiometricBannerKind {
    NONE,
    EXTERNAL_PROVIDER_BLOCKED,
    SOFT_RETRY,
    STEPS_RESET,
    INVALID_OR_BUSY,
    LOCKED,
}

internal fun registrationPage(field: String): Int = when (field) {
    "username", "password", "confirmPassword", "email" -> 1
    "photo", "photoDescriptor", "documentPhoto", "docDescriptor", "consent", "photoFeeConsent" -> 2
    else -> 0
}

data class RegistrationFormFields(
    val track: RegistrationTrack = RegistrationTrack.AFGHAN,
    val fullName: String = "",
    val fatherName: String = "",
    val phone: String = "",
    val dateOfBirth: String = "",
    val gender: CitizenGender = CitizenGender.MALE,
    val nationality: String = "AF",
    val residenceCountry: String = "IR",
    val residenceCity: String = "",
    val address: String = "",
    val postalCode: String = "",
    val identityDocumentType: IdentityDocType = IdentityDocType.TAZKIRA,
    val identityDocumentNumber: String = "",
    val username: String = "",
    val password: String = "",
    val confirmPassword: String = "",
    val email: String = "",
)

data class RegistrationUiState(
    val language: AcmsLanguage = AcmsLanguage.DARI,
    val stage: RegistrationStage = RegistrationStage.CONSENT_AND_CHALLENGE,
    val biometricConsent: Boolean = false,
    val photoFeeConsent: Boolean = false,
    val challengeId: String = "",
    val assignedSteps: List<String> = emptyList(),
    val cameraLabel: String = "Android Front Camera",
    val latestTelemetry: CameraTelemetrySample? = null,
    val telemetrySamples: List<CameraTelemetrySample> = emptyList(),
    val biometricBannerKind: BiometricBannerKind = BiometricBannerKind.NONE,
    val form: RegistrationFormFields = RegistrationFormFields(),
    val portraitPhoto: PhotoValidationResult.Valid? = null,
    val portraitPhotoError: PhotoValidationError? = null,
    val photoDescriptor: List<Double>? = null,
    val docDescriptor: List<Double>? = null,
    val hasDocumentImage: Boolean = false,
    val documentPhoto: String? = null,
    val reviewStatus: String? = null,
    val reviewNote: String? = null,
    val fieldErrors: Map<String, String> = emptyMap(),
    val emailOtpCode: String = "",
    val registeredEmail: String = "",
    val resendCooldownSeconds: Int = 0,
    val isSubmitting: Boolean = false,
    val statusMessage: String? = null,
    val requestId: String? = null,
    val localErrorKey: String? = null,
    val serverErrorMessage: String? = null,
) {
    val activeFaceStage: FaceStage?
        get() =
            when (stage) {
                RegistrationStage.FACE_NEUTRAL -> FaceStage.FACE
                RegistrationStage.YAW -> FaceStage.YAW
                RegistrationStage.PITCH -> FaceStage.PITCH
                else -> null
            }

    val currentStagePrompts: List<String>
        get() =
            when (stage) {
                RegistrationStage.YAW -> assignedSteps.take(2)
                RegistrationStage.PITCH -> assignedSteps.drop(2).take(2)
                else -> emptyList()
            }
}

class RegistrationViewModel(
    private val repository: AcmsRegistrationRepository,
    private val descriptorExtractor: FaceDescriptorExtractor,
    initialLanguage: AcmsLanguage = AcmsLanguage.DARI,
    private val encodeDocument: suspend (ByteArray) -> String = ::documentImage,
) : ViewModel() {

    private val _uiState =
        MutableStateFlow(
            RegistrationUiState(
                language = initialLanguage,
                biometricBannerKind =
                    if (descriptorExtractor is UnconfiguredFaceDescriptorExtractor)
                        BiometricBannerKind.EXTERNAL_PROVIDER_BLOCKED
                    else BiometricBannerKind.NONE,
            )
        )
    val uiState: StateFlow<RegistrationUiState> = _uiState.asStateFlow()

    private var cooldownJob: Job? = null

    fun setLanguage(language: AcmsLanguage) {
        _uiState.update { it.copy(language = language) }
    }

    fun onBiometricConsentChanged(checked: Boolean) {
        _uiState.update {
            it.copy(biometricConsent = checked, localErrorKey = null, serverErrorMessage = null)
        }
    }

    fun onPhotoFeeConsentChanged(checked: Boolean) {
        _uiState.update {
            it.copy(photoFeeConsent = checked, localErrorKey = null, serverErrorMessage = null)
        }
    }

    fun onCameraLabelResolved(label: String) {
        if (label.isNotBlank()) {
            _uiState.update { it.copy(cameraLabel = label) }
        }
    }

    fun onTelemetrySample(sample: CameraTelemetrySample) {
        _uiState.update { state ->
            val updated = (state.telemetrySamples + sample).takeLast(60)
            state.copy(latestTelemetry = sample, telemetrySamples = updated)
        }
    }

    fun startBiometricChallenge() {
        val current = _uiState.value
        if (current.isSubmitting) return
        if (!current.biometricConsent) {
            _uiState.update { it.copy(localErrorKey = "consent_required") }
            return
        }
        viewModelScope.launch {
            _uiState.update {
                it.copy(
                    isSubmitting = true,
                    localErrorKey = null,
                    serverErrorMessage = null,
                    biometricBannerKind = BiometricBannerKind.NONE,
                )
            }
            when (val res = repository.startFaceChallenge()) {
                is RegistrationChallengeOutcome.Started -> {
                    _uiState.update {
                        it.copy(
                            isSubmitting = false,
                            challengeId = res.challengeId,
                            assignedSteps = res.steps,
                            stage = RegistrationStage.FACE_NEUTRAL,
                            telemetrySamples = emptyList(),
                            biometricBannerKind = BiometricBannerKind.NONE,
                        )
                    }
                }
                is RegistrationChallengeOutcome.ApiError -> applyApiError(res.envelope)
                RegistrationChallengeOutcome.NetworkUnavailable ->
                    _uiState.update {
                        it.copy(isSubmitting = false, localErrorKey = "network_unavailable")
                    }
                RegistrationChallengeOutcome.ServerUnavailable ->
                    _uiState.update {
                        it.copy(isSubmitting = false, localErrorKey = "server_unavailable")
                    }
                RegistrationChallengeOutcome.DuplicateIgnored ->
                    _uiState.update { it.copy(isSubmitting = false) }
            }
        }
    }

    fun editProfile() {
        if (!_uiState.value.isSubmitting)
            _uiState.update {
                it.copy(
                    stage = RegistrationStage.CONSENT_AND_CHALLENGE,
                    challengeId = "",
                    assignedSteps = emptyList(),
                    biometricBannerKind = BiometricBannerKind.NONE,
                    serverErrorMessage = null,
                    localErrorKey = null,
                )
            }
    }

    fun validatePage(page: Int): Boolean {
        // Check the entire draft before opening the camera, including restored pages.
        val errors = validateFormLocally(_uiState.value).filterKeys { registrationPage(it) <= page }
        _uiState.update { it.copy(fieldErrors = errors) }
        return errors.isEmpty()
    }

    fun retryCapture() {
        val state = _uiState.value
        if (
            state.biometricBannerKind in
                listOf(BiometricBannerKind.SOFT_RETRY, BiometricBannerKind.STEPS_RESET)
        ) {
            _uiState.update {
                it.copy(
                    biometricBannerKind = BiometricBannerKind.NONE,
                    serverErrorMessage = null,
                    localErrorKey = null,
                )
            }
        } else restartChallenge()
    }

    fun restartChallenge() {
        _uiState.update {
            it.copy(
                stage = RegistrationStage.CONSENT_AND_CHALLENGE,
                challengeId = "",
                assignedSteps = emptyList(),
                telemetrySamples = emptyList(),
                biometricBannerKind = BiometricBannerKind.NONE,
                serverErrorMessage = null,
                localErrorKey = null,
            )
        }
        if (_uiState.value.biometricConsent) {
            startBiometricChallenge()
        }
    }

    fun captureAndSubmitFaceStage(captured: FaceExtractionResult.Ready? = null) {
        val current = _uiState.value
        val activeStage = current.activeFaceStage ?: return
        if (current.isSubmitting) return

        viewModelScope.launch {
            _uiState.update {
                it.copy(
                    isSubmitting = true,
                    localErrorKey = null,
                    serverErrorMessage = null,
                    biometricBannerKind = BiometricBannerKind.NONE,
                )
            }

            val extraction =
                captured
                    ?: descriptorExtractor.extractLiveStage(
                        stage = activeStage,
                        cameraLabel = current.cameraLabel,
                        samples = current.telemetrySamples,
                        assignedPrompts = current.currentStagePrompts,
                    )

            when (extraction) {
                is FaceExtractionResult.BlockedByExternalProvider -> {
                    _uiState.update {
                        it.copy(
                            isSubmitting = false,
                            biometricBannerKind = BiometricBannerKind.EXTERNAL_PROVIDER_BLOCKED,
                            localErrorKey = extraction.reasonCode,
                        )
                    }
                }

                is FaceExtractionResult.PhotoDescriptorReady -> {
                    _uiState.update {
                        it.copy(isSubmitting = false, localErrorKey = "server_unavailable")
                    }
                }

                is FaceExtractionResult.Ready -> {
                    val req =
                        FaceStepRequest(
                            challengeId = current.challengeId,
                            stage = activeStage.apiValue,
                            clientMs = extraction.clientMs,
                            frames = extraction.frames,
                            descriptors = extraction.descriptors,
                            camera =
                                FaceCameraMetaDto(label = current.cameraLabel, webdriver = false),
                            consent = current.biometricConsent,
                            multiFace = extraction.multiFaceCount,
                            prompts =
                                if (activeStage == FaceStage.FACE) null else extraction.prompts,
                        )

                    when (val res = repository.submitFaceStep(req)) {
                        is FaceStepOutcome.Accepted -> {
                            val nextStage =
                                when {
                                    res.done ||
                                        res.next.equals("DONE", ignoreCase = true) ||
                                        activeStage == FaceStage.PITCH ->
                                        RegistrationStage.IDENTITY_FORM
                                    res.next.equals("YAW", ignoreCase = true) ->
                                        RegistrationStage.YAW
                                    res.next.equals("PITCH", ignoreCase = true) ->
                                        RegistrationStage.PITCH
                                    activeStage == FaceStage.FACE -> RegistrationStage.YAW
                                    activeStage == FaceStage.YAW -> RegistrationStage.PITCH
                                    else -> RegistrationStage.IDENTITY_FORM
                                }
                            _uiState.update {
                                it.copy(
                                    isSubmitting = false,
                                    stage = nextStage,
                                    telemetrySamples = emptyList(),
                                    biometricBannerKind = BiometricBannerKind.NONE,
                                )
                            }
                        }

                        is FaceStepOutcome.SoftRetryRequired -> {
                            _uiState.update {
                                it.copy(
                                    isSubmitting = false,
                                    biometricBannerKind = BiometricBannerKind.SOFT_RETRY,
                                    serverErrorMessage = res.envelope.firstDisplayMessage(),
                                    requestId = res.envelope.requestId,
                                )
                            }
                        }

                        is FaceStepOutcome.ResetChallengeSteps -> {
                            _uiState.update {
                                it.copy(
                                    isSubmitting = false,
                                    stage = RegistrationStage.FACE_NEUTRAL,
                                    assignedSteps = res.newSteps,
                                    telemetrySamples = emptyList(),
                                    biometricBannerKind = BiometricBannerKind.STEPS_RESET,
                                    serverErrorMessage = res.envelope.firstDisplayMessage(),
                                    requestId = res.envelope.requestId,
                                )
                            }
                        }

                        is FaceStepOutcome.InvalidOrBusy -> {
                            _uiState.update {
                                it.copy(
                                    isSubmitting = false,
                                    biometricBannerKind = BiometricBannerKind.INVALID_OR_BUSY,
                                    serverErrorMessage = res.envelope.firstDisplayMessage(),
                                    requestId = res.envelope.requestId,
                                )
                            }
                        }

                        is FaceStepOutcome.Locked -> {
                            _uiState.update {
                                it.copy(
                                    isSubmitting = false,
                                    biometricBannerKind = BiometricBannerKind.LOCKED,
                                    serverErrorMessage = res.envelope.firstDisplayMessage(),
                                    requestId = res.envelope.requestId,
                                )
                            }
                        }

                        is FaceStepOutcome.ApiError -> applyApiError(res.envelope)
                        FaceStepOutcome.InvalidLocalPayload ->
                            _uiState.update {
                                it.copy(
                                    isSubmitting = false,
                                    localErrorKey = "invalid_face_payload",
                                )
                            }
                        FaceStepOutcome.NetworkUnavailable ->
                            _uiState.update {
                                it.copy(isSubmitting = false, localErrorKey = "network_unavailable")
                            }
                        FaceStepOutcome.ServerUnavailable ->
                            _uiState.update {
                                it.copy(isSubmitting = false, localErrorKey = "server_unavailable")
                            }
                        FaceStepOutcome.DuplicateIgnored ->
                            _uiState.update { it.copy(isSubmitting = false) }
                    }
                }
            }
        }
    }

    fun onTrackChanged(track: RegistrationTrack) {
        _uiState.update { state ->
            val updatedNationality =
                when (track) {
                    RegistrationTrack.AFGHAN -> "AF"
                    RegistrationTrack.NON_AFGHAN ->
                        if (state.form.nationality.equals("AF", ignoreCase = true)) ""
                        else state.form.nationality
                }
            state.copy(
                form =
                    state.form.copy(
                        track = track,
                        nationality = updatedNationality,
                        identityDocumentType =
                            if (track == RegistrationTrack.AFGHAN) IdentityDocType.TAZKIRA
                            else IdentityDocType.PASSPORT,
                    ),
                fieldErrors = state.fieldErrors - "track" - "nationality",
            )
        }
    }

    fun updateForm(
        transform: (RegistrationFormFields) -> RegistrationFormFields,
        clearedFieldKey: String? = null,
    ) {
        _uiState.update { state ->
            state.copy(
                form = transform(state.form),
                fieldErrors =
                    if (clearedFieldKey != null) state.fieldErrors - clearedFieldKey
                    else state.fieldErrors,
                localErrorKey = null,
                serverErrorMessage = null,
            )
        }
    }

    fun onPortraitValidated(result: PhotoValidationResult) {
        when (result) {
            is PhotoValidationResult.Invalid -> {
                _uiState.update {
                    it.copy(
                        portraitPhoto = null,
                        portraitPhotoError = result.error,
                        photoDescriptor = null,
                        fieldErrors = it.fieldErrors - "photo" - "photoDescriptor",
                    )
                }
            }

            is PhotoValidationResult.Valid -> {
                viewModelScope.launch {
                    _uiState.update {
                        it.copy(
                            isSubmitting = true,
                            localErrorKey = null,
                            portraitPhoto = result,
                            portraitPhotoError = null,
                            photoDescriptor = null,
                            biometricBannerKind = BiometricBannerKind.NONE,
                            fieldErrors = it.fieldErrors - "photo" - "photoDescriptor",
                        )
                    }
                    when (
                        val extracted = descriptorExtractor.extractPhotoDescriptor(result.rawBytes)
                    ) {
                        is FaceExtractionResult.PhotoDescriptorReady -> {
                            _uiState.update {
                                it.copy(
                                    isSubmitting = false,
                                    photoDescriptor = extracted.descriptor,
                                )
                            }
                        }
                        is FaceExtractionResult.BlockedByExternalProvider -> {
                            _uiState.update {
                                it.copy(
                                    biometricBannerKind =
                                        BiometricBannerKind.EXTERNAL_PROVIDER_BLOCKED,
                                    isSubmitting = false,
                                    localErrorKey = extracted.reasonCode,
                                )
                            }
                        }
                        is FaceExtractionResult.Ready -> {
                            _uiState.update {
                                it.copy(
                                    isSubmitting = false,
                                    photoDescriptor = extracted.descriptors.firstOrNull(),
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    fun onDocumentImageSelected(bytes: ByteArray) {
        if (_uiState.value.isSubmitting) return
        viewModelScope.launch {
            _uiState.update { it.copy(isSubmitting = true, localErrorKey = null, hasDocumentImage = false,
                documentPhoto = null, docDescriptor = null, fieldErrors = it.fieldErrors - "docDescriptor") }
            val image = try { encodeDocument(bytes) } catch (e: Exception) {
                if (e is kotlinx.coroutines.CancellationException) throw e
                _uiState.update { it.copy(isSubmitting = false, localErrorKey = "photo_error") }
                return@launch
            }
            val vector = when (val result = descriptorExtractor.extractDocumentDescriptor(bytes)) {
                is FaceExtractionResult.PhotoDescriptorReady -> result.descriptor
                is FaceExtractionResult.Ready -> result.descriptors.firstOrNull()
                else -> null
            }
            _uiState.update { it.copy(isSubmitting = false, hasDocumentImage = true, documentPhoto = image,
                docDescriptor = vector?.takeIf { v -> v.size == 128 && v.all(Double::isFinite) }) }
        }
    }

    fun submitRegistrationForm() {
        val current = _uiState.value
        if (current.stage != RegistrationStage.IDENTITY_FORM) return
        if (current.isSubmitting) return

        val errors = validateFormLocally(current)
        if (errors.isNotEmpty()) {
            _uiState.update { it.copy(fieldErrors = errors) }
            return
        }

        val portrait = current.portraitPhoto ?: return
        val photoDesc = current.photoDescriptor ?: return

        val cleanNationality =
            if (current.form.track == RegistrationTrack.AFGHAN) {
                "AF"
            } else {
                current.form.nationality.trim().uppercase()
            }

        val request =
            RegisterRequest(
                fullName = current.form.fullName.trim(),
                fatherName = current.form.fatherName.trim(),
                phone = InputValidator.normalizeProfilePhone(current.form.phone),
                dateOfBirth = InputValidator.normalizeDigits(current.form.dateOfBirth.trim()),
                gender = current.form.gender.apiValue,
                nationality = cleanNationality,
                residenceCountry = current.form.residenceCountry.trim().uppercase(),
                residenceCity = current.form.residenceCity.trim(),
                address = current.form.address.trim(),
                postalCode = InputValidator.normalizeDigits(current.form.postalCode.trim()),
                identityDocumentType = current.form.identityDocumentType.apiValue,
                identityDocumentNumber =
                    InputValidator.normalizeDigits(current.form.identityDocumentNumber.trim()),
                track = current.form.track.apiValue,
                username = current.form.username.trim(),
                password = current.form.password,
                confirmPassword = current.form.confirmPassword,
                email = current.form.email.trim(),
                photo = portrait.dataUrl,
                photoDescriptor = photoDesc,
                documentPhoto = current.documentPhoto,
                docDescriptor = current.docDescriptor,
                consent = current.biometricConsent,
                photoFeeConsent = current.photoFeeConsent,
                challengeId = current.challengeId,
            )

        viewModelScope.launch {
            _uiState.update {
                it.copy(isSubmitting = true, localErrorKey = null, serverErrorMessage = null)
            }
            when (val res = repository.submitRegistration(request)) {
                is RegisterSubmitOutcome.PendingEmailVerification -> {
                    _uiState.update {
                        it.copy(
                            isSubmitting = false,
                            stage = RegistrationStage.EMAIL_OTP,
                            form = RegistrationFormFields(),
                            portraitPhoto = null,
                            photoDescriptor = null,
                            docDescriptor = null,
                            hasDocumentImage = false,
                            documentPhoto = null,
                            challengeId = res.challengeId,
                            registeredEmail = res.email,
                            statusMessage = res.message,
                            fieldErrors = emptyMap(),
                        )
                    }
                    if (res.challengeId.isNotBlank()) startResendCooldown()
                }
                is RegisterSubmitOutcome.LocalValidationError -> {
                    _uiState.update {
                        it.copy(
                            isSubmitting = false,
                            fieldErrors = it.fieldErrors + (res.fieldKey to res.fieldKey),
                        )
                    }
                }
                is RegisterSubmitOutcome.ApiError -> applyApiError(res.envelope)
                RegisterSubmitOutcome.NetworkUnavailable ->
                    _uiState.update {
                        it.copy(isSubmitting = false, localErrorKey = "network_unavailable")
                    }
                RegisterSubmitOutcome.ServerUnavailable ->
                    _uiState.update {
                        it.copy(isSubmitting = false, localErrorKey = "server_unavailable")
                    }
                RegisterSubmitOutcome.DuplicateIgnored ->
                    _uiState.update { it.copy(isSubmitting = false) }
            }
        }
    }

    fun onEmailOtpChanged(code: String) {
        val clean = InputValidator.normalizeDigits(code).filter { it.isDigit() }.take(6)
        _uiState.update {
            it.copy(emailOtpCode = clean, localErrorKey = null, serverErrorMessage = null)
        }
    }

    fun verifyEmailCode() {
        val current = _uiState.value
        if (current.stage != RegistrationStage.EMAIL_OTP || current.challengeId.isBlank()) return
        if (current.isSubmitting) return
        if (!InputValidator.isValidSixDigitOtp(current.emailOtpCode)) {
            _uiState.update { it.copy(localErrorKey = "invalid_otp") }
            return
        }
        viewModelScope.launch {
            _uiState.update {
                it.copy(isSubmitting = true, localErrorKey = null, serverErrorMessage = null)
            }
            val targetEmail = current.registeredEmail.ifBlank { current.form.email.trim() }
            when (
                val res =
                    repository.verifyEmail(targetEmail, current.challengeId, current.emailOtpCode)
            ) {
                is EmailVerifyOutcome.Verified -> {
                    cooldownJob?.cancel()
                    _uiState.update {
                        it.copy(
                            isSubmitting = false,
                            stage = RegistrationStage.COMPLETED,
                            reviewStatus = res.status,
                            statusMessage = res.message,
                        )
                    }
                    val token = res.token ?: return@launch
                    repeat(230) {
                        delay(15000)
                        val currentReview = _uiState.value
                        if (currentReview.stage != RegistrationStage.COMPLETED || currentReview.reviewStatus !in setOf("PENDING", "UNDER_REVIEW")) return@launch
                        try {
                            val latest = repository.identityStatus(token)
                            val status = latest["status"] ?: return@launch
                            _uiState.update { it.copy(reviewStatus=status, reviewNote=latest["note"]) }
                        } catch (e: Exception) {
                            if (e is kotlinx.coroutines.CancellationException) throw e
                            if (e is retrofit2.HttpException && e.code() == 410) return@launch
                        }
                    }
                }
                is EmailVerifyOutcome.ApiError -> applyApiError(res.envelope)
                EmailVerifyOutcome.NetworkUnavailable ->
                    _uiState.update {
                        it.copy(isSubmitting = false, localErrorKey = "network_unavailable")
                    }
                EmailVerifyOutcome.ServerUnavailable ->
                    _uiState.update {
                        it.copy(isSubmitting = false, localErrorKey = "server_unavailable")
                    }
                EmailVerifyOutcome.DuplicateIgnored ->
                    _uiState.update { it.copy(isSubmitting = false) }
            }
        }
    }

    fun resumeVerification(email: String) {
        if (_uiState.value.isSubmitting || !InputValidator.validateEmail(email.trim())) return
        _uiState.update {
            RegistrationUiState(
                language = it.language,
                stage = RegistrationStage.EMAIL_OTP,
                registeredEmail = email.trim(),
            )
        }
        resendEmailOtp()
    }

    fun resendEmailOtp() {
        val current = _uiState.value
        if (current.isSubmitting || current.resendCooldownSeconds > 0) return
        val targetEmail = current.registeredEmail.ifBlank { current.form.email.trim() }
        viewModelScope.launch {
            _uiState.update {
                it.copy(isSubmitting = true, localErrorKey = null, serverErrorMessage = null)
            }
            when (val res = repository.resendEmailVerification(targetEmail)) {
                is EmailResendOutcome.Sent -> {
                    _uiState.update {
                        it.copy(
                            isSubmitting = false,
                            challengeId = res.challengeId,
                            emailOtpCode = "",
                            statusMessage = res.message,
                        )
                    }
                    startResendCooldown()
                }
                is EmailResendOutcome.ApiError -> applyApiError(res.envelope)
                EmailResendOutcome.NetworkUnavailable ->
                    _uiState.update {
                        it.copy(isSubmitting = false, localErrorKey = "network_unavailable")
                    }
                EmailResendOutcome.ServerUnavailable ->
                    _uiState.update {
                        it.copy(isSubmitting = false, localErrorKey = "server_unavailable")
                    }
                EmailResendOutcome.DuplicateIgnored ->
                    _uiState.update { it.copy(isSubmitting = false) }
            }
        }
    }

    private fun startResendCooldown(seconds: Int = 60) {
        cooldownJob?.cancel()
        cooldownJob =
            viewModelScope.launch {
                for (remaining in seconds downTo 1) {
                    _uiState.update { it.copy(resendCooldownSeconds = remaining) }
                    delay(1000L)
                }
                _uiState.update { it.copy(resendCooldownSeconds = 0) }
            }
    }

    private fun validateFormLocally(state: RegistrationUiState): Map<String, String> {
        val f = state.form
        val errors = mutableMapOf<String, String>()
        if (!state.biometricConsent) errors["consent"] = "consent"
        if (!state.photoFeeConsent) errors["photoFeeConsent"] = "photoFeeConsent"
        if (f.fullName.trim().length !in 3..120) errors["fullName"] = "fullName"
        if (f.fatherName.trim().length !in 2..80) errors["fatherName"] = "fatherName"
        if (!InputValidator.validateProfilePhone(f.phone)) errors["phone"] = "phone"
        if (!InputValidator.validateBirthDate(f.dateOfBirth)) errors["dateOfBirth"] = "dateOfBirth"
        if (f.track == RegistrationTrack.AFGHAN && !f.nationality.equals("AF", ignoreCase = true)) {
            errors["nationality"] = "afghan_track"
        } else if (
            f.nationality.trim().length !in 2..60 ||
                (f.track == RegistrationTrack.NON_AFGHAN && f.nationality.trim().equals("AF", true))
        ) {
            errors["nationality"] = "nationality"
        }
        if (f.residenceCountry.trim().length !in 2..60)
            errors["residenceCountry"] = "residenceCountry"
        if (f.residenceCity.trim().length !in 2..60) errors["residenceCity"] = "residenceCity"
        if (f.address.trim().length !in 5..300) errors["address"] = "address"
        if (!InputValidator.normalizeDigits(f.postalCode.trim()).matches(Regex("[0-9]{4,12}")))
            errors["postalCode"] = "postalCode"
        if (!InputValidator.validateDocumentNumber(f.identityDocumentNumber))
            errors["identityDocumentNumber"] = "identityDocumentNumber"
        if (!InputValidator.validateRegistrationUsername(f.username))
            errors["username"] = "username"
        when (InputValidator.validateRegistrationPassword(f.password)) {
            PasswordValidationError.EMPTY,
            PasswordValidationError.TOO_SHORT,
            PasswordValidationError.TOO_LONG_BYTES,
            PasswordValidationError.MISSING_LETTER_OR_DIGIT,
            PasswordValidationError.MISSING_STRONG_POLICY,
            PasswordValidationError.MISMATCH -> errors["password"] = "password"
            null -> Unit
        }
        if (f.confirmPassword != f.password || f.confirmPassword.isEmpty()) {
            errors["confirmPassword"] = "password_mismatch"
        }
        if (f.email.trim().length > 191 || !InputValidator.validateEmail(f.email))
            errors["email"] = "email"
        if (state.portraitPhoto == null || state.photoDescriptor?.size != 128 ||
            !state.photoDescriptor.all(Double::isFinite)) errors["photo"] = "photo"
        if (state.documentPhoto == null) {
            errors["docDescriptor"] = "docDescriptor"
        }
        return errors
    }

    private fun applyApiError(envelope: ApiErrorEnvelope) {
        val mappedFields = envelope.errors.mapValues { (_, msgs) -> msgs.firstOrNull().orEmpty() }
        _uiState.update {
            it.copy(
                isSubmitting = false,
                serverErrorMessage = envelope.firstDisplayMessage(),
                requestId = envelope.requestId,
                fieldErrors = mappedFields,
            )
        }
    }

    class Factory(
        private val repository: AcmsRegistrationRepository,
        private val descriptorExtractor: FaceDescriptorExtractor,
        private val initialLanguage: AcmsLanguage = AcmsLanguage.DARI,
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T =
            RegistrationViewModel(
                repository = repository,
                descriptorExtractor = descriptorExtractor,
                initialLanguage = initialLanguage,
            )
                as T
    }
}
