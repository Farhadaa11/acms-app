package com.example.ui.account

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.account.AccountDashboardResponse
import com.example.account.AccountPatchOutcome
import com.example.account.AccountProfileDto
import com.example.account.AccountRepository
import com.example.account.AddFamilyMemberRequest
import com.example.account.BinaryDownloadPayload
import com.example.account.BinaryUploadGuard
import com.example.account.DocumentSide
import com.example.account.FamilyMemberDto
import com.example.account.FamilyRelationship
import com.example.account.HouseholdType
import com.example.account.IdentityDocDto
import com.example.account.IdentityDocsResponse
import com.example.account.MessengerLinkStatusResponse
import com.example.account.PatchAccountRequest
import com.example.auth.InputValidator
import com.example.core.network.AcmsDomainResult
import com.example.localization.AcmsLanguage
import com.example.registration.FaceDescriptorExtractor
import com.example.registration.FaceExtractionResult
import com.example.registration.PhotoValidationResult
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

enum class AccountTab {
    PROFILE,
    IDENTITY_DOCS,
    SECURITY_RUBIKA,
    FAMILY,
}

data class AccountUiState(
    val language: AcmsLanguage = AcmsLanguage.DARI,
    val selectedTab: AccountTab = AccountTab.PROFILE,
    val isLoading: Boolean = false,
    val isSubmitting: Boolean = false,
    val dashboard: AccountDashboardResponse? = null,
    val profileDraft: AccountProfileDto = AccountProfileDto(),
    val profileVersion: String = "",
    val hasVersionConflict: Boolean = false,
    val identityDocs: IdentityDocsResponse = IdentityDocsResponse(),
    val uploadDocType: String = "TAZKIRA",
    val uploadDocSide: DocumentSide = DocumentSide.FRONT,
    val currentPassword: String = "",
    val newPassword: String = "",
    val confirmNewPassword: String = "",
    val accountPhotoPayload: BinaryDownloadPayload? = null,
    val previewPayload: BinaryDownloadPayload? = null,
    val rubikaStatus: MessengerLinkStatusResponse? = null,
    val rubikaGeneratedCode: String? = null,
    val rubikaCodeExpiresAt: String? = null,
    val householdType: HouseholdType = HouseholdType.SOLO,
    val newMemberName: String = "",
    val newMemberRelationship: FamilyRelationship = FamilyRelationship.SPOUSE,
    val newMemberDocType: String = "TAZKIRA",
    val newMemberDocNumber: String = "",
    val newMemberFatherName: String = "",
    val newMemberDob: String = "",
    val newMemberPhone: String = "",
    val newMemberGender: String = "FEMALE",
    val selectedMemberId: String? = null,
    val familyDocumentsByMember: Map<String, List<IdentityDocDto>> = emptyMap(),
    val familyManualReviewStatus: String? = null,
    val statusMessage: String? = null,
    val errorMessage: String? = null,
    val localErrorKey: String? = null,
    val requestId: String? = null,
    val requiresRelogin: Boolean = false,
)

class AccountViewModel(
    private val repository: AccountRepository,
    private val descriptorExtractor: FaceDescriptorExtractor,
    initialLanguage: AcmsLanguage = AcmsLanguage.DARI,
) : ViewModel() {

    private val _uiState = MutableStateFlow(AccountUiState(language = initialLanguage))
    val uiState: StateFlow<AccountUiState> = _uiState.asStateFlow()

    fun setLanguage(language: AcmsLanguage) {
        _uiState.update { it.copy(language = language) }
    }

    fun selectTab(tab: AccountTab) {
        _uiState.update { it.copy(selectedTab = tab, errorMessage = null, localErrorKey = null, statusMessage = null) }
        when (tab) {
            AccountTab.IDENTITY_DOCS -> if (_uiState.value.identityDocs.documents.isEmpty()) loadIdentityDocs()
            AccountTab.SECURITY_RUBIKA -> loadRubikaStatus()
            else -> Unit
        }
    }

    fun loadAccount(preserveDraftOnConflictReload: Boolean = false) {
        if (_uiState.value.isLoading) return
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, errorMessage = null, localErrorKey = null) }
            when (val res = repository.getAccount()) {
                is AcmsDomainResult.Success -> {
                    val data = res.data
                    val serverProfile = data.profile ?: AccountProfileDto()
                    val resolvedHousehold = HouseholdType.entries.firstOrNull {
                        it.apiValue.equals(serverProfile.householdType, ignoreCase = true)
                    } ?: HouseholdType.SOLO
                    _uiState.update { prev ->
                        prev.copy(
                            isLoading = false,
                            dashboard = data,
                            profileDraft = if (preserveDraftOnConflictReload) prev.profileDraft else serverProfile,
                            profileVersion = data.profileVersion,
                            hasVersionConflict = false,
                            householdType = resolvedHousehold,
                            selectedMemberId = prev.selectedMemberId?.takeIf { id -> data.familyMembers.any { it.id == id } }
                                ?: data.familyMembers.firstOrNull()?.id,
                        )
                    }
                }
                else -> handleDomainFailure(res)
            }
        }
    }

    fun updateProfileDraft(transform: (AccountProfileDto) -> AccountProfileDto) {
        _uiState.update {
            it.copy(profileDraft = transform(it.profileDraft), statusMessage = null, errorMessage = null, localErrorKey = null)
        }
    }

    fun saveProfile() {
        val current = _uiState.value
        if (current.isSubmitting) return
        val draft = current.profileDraft
        if (!InputValidator.validateFullName(draft.fullName) ||
            !InputValidator.validateFullName(draft.fatherName) ||
            !InputValidator.validateProfilePhone(draft.phone) ||
            !InputValidator.validateIsoDate(draft.dateOfBirth) ||
            !InputValidator.validatePostalCode(draft.postalCode) ||
            !InputValidator.validateDocumentNumber(draft.identityDocumentNumber)
        ) {
            _uiState.update { it.copy(localErrorKey = "invalid_profile_fields") }
            return
        }

        viewModelScope.launch {
            _uiState.update { it.copy(isSubmitting = true, errorMessage = null, localErrorKey = null, statusMessage = null) }
            val req = PatchAccountRequest(
                expectedUpdatedAt = current.profileVersion,
                fullName = draft.fullName.trim(),
                fatherName = draft.fatherName.trim(),
                phone = InputValidator.normalizeProfilePhone(draft.phone),
                dateOfBirth = InputValidator.normalizeDigits(draft.dateOfBirth.trim()),
                gender = draft.gender,
                nationality = draft.nationality.trim().uppercase(),
                residenceCountry = draft.residenceCountry.trim(),
                residenceCity = draft.residenceCity.trim(),
                address = draft.address.trim(),
                postalCode = InputValidator.normalizeDigits(draft.postalCode.trim()),
                identityDocumentType = draft.identityDocumentType,
                identityDocumentNumber = InputValidator.normalizeDigits(draft.identityDocumentNumber.trim()),
            )
            when (val res = repository.patchAccount(req)) {
                is AccountPatchOutcome.Updated -> {
                    _uiState.update {
                        it.copy(
                            isSubmitting = false,
                            profileVersion = res.profileVersion,
                            hasVersionConflict = false,
                            localErrorKey = null,
                            statusMessage = "profile_saved",
                        )
                    }
                }
                is AccountPatchOutcome.VersionConflict -> {
                    _uiState.update {
                        it.copy(
                            isSubmitting = false,
                            hasVersionConflict = true,
                            errorMessage = res.envelope.firstDisplayMessage(),
                            requestId = res.envelope.requestId,
                        )
                    }
                }
                is AccountPatchOutcome.ApiError -> applyEnvelopeError(res.envelope)
                AccountPatchOutcome.NetworkUnavailable ->
                    _uiState.update { it.copy(isSubmitting = false, localErrorKey = "network_unavailable") }
                AccountPatchOutcome.ServerUnavailable ->
                    _uiState.update { it.copy(isSubmitting = false, localErrorKey = "server_unavailable") }
            }
        }
    }

    fun onPasswordFieldsChanged(current: String? = null, next: String? = null, confirm: String? = null) {
        _uiState.update { state ->
            state.copy(
                currentPassword = current ?: state.currentPassword,
                newPassword = next ?: state.newPassword,
                confirmNewPassword = confirm ?: state.confirmNewPassword,
                errorMessage = null,
                localErrorKey = null,
            )
        }
    }

    fun submitPasswordChange() {
        val state = _uiState.value
        if (state.isSubmitting) return
        if (state.currentPassword.isBlank() ||
            InputValidator.validateStrongRecoveryPassword(state.newPassword) != null ||
            state.newPassword != state.confirmNewPassword
        ) {
            _uiState.update { it.copy(localErrorKey = "invalid_password_change") }
            return
        }
        viewModelScope.launch {
            _uiState.update { it.copy(isSubmitting = true, errorMessage = null, localErrorKey = null) }
            when (val res = repository.changePassword(state.currentPassword, state.newPassword)) {
                is AcmsDomainResult.Success -> {
                    _uiState.update {
                        it.copy(
                            isSubmitting = false,
                            currentPassword = "",
                            newPassword = "",
                            confirmNewPassword = "",
                            requiresRelogin = true,
                            statusMessage = "password_changed",
                        )
                    }
                }
                else -> handleDomainFailure(res)
            }
        }
    }

    fun acknowledgeReloginHandled() {
        _uiState.update { it.copy(requiresRelogin = false) }
    }

    fun loadIdentityDocs() {
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, errorMessage = null, localErrorKey = null) }
            when (val res = repository.getIdentityDocs()) {
                is AcmsDomainResult.Success -> {
                    val docs = res.data
                    val defaultAllowed = docs.allowed.firstOrNull() ?: _uiState.value.uploadDocType
                    _uiState.update {
                        it.copy(
                            isLoading = false,
                            identityDocs = docs,
                            uploadDocType = defaultAllowed,
                        )
                    }
                }
                else -> handleDomainFailure(res)
            }
        }
    }

    fun setUploadDocOptions(docType: String? = null, side: DocumentSide? = null) {
        _uiState.update {
            it.copy(
                uploadDocType = docType ?: it.uploadDocType,
                uploadDocSide = side ?: it.uploadDocSide,
            )
        }
    }

    fun uploadIdentityDoc(bytes: ByteArray, fileName: String) {
        val state = _uiState.value
        if (state.isSubmitting) return
        if (BinaryUploadGuard.detectDocumentMime(bytes) == null || !BinaryUploadGuard.isWithinSizeLimit(bytes)) {
            _uiState.update { it.copy(localErrorKey = "invalid_upload_file") }
            return
        }
        viewModelScope.launch {
            _uiState.update { it.copy(isSubmitting = true, errorMessage = null, localErrorKey = null) }
            when (val res = repository.uploadIdentityDoc(bytes, fileName, state.uploadDocType, state.uploadDocSide)) {
                is AcmsDomainResult.Success -> {
                    _uiState.update { it.copy(isSubmitting = false, statusMessage = "doc_uploaded") }
                    loadIdentityDocs()
                }
                else -> handleDomainFailure(res)
            }
        }
    }

    fun previewIdentityDoc(identityId: String) {
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, errorMessage = null, localErrorKey = null) }
            when (val res = repository.downloadIdentityDoc(identityId)) {
                is AcmsDomainResult.Success -> _uiState.update { it.copy(isLoading = false, previewPayload = res.data) }
                else -> handleDomainFailure(res)
            }
        }
    }

    fun deleteIdentityDoc(identityId: String) {
        viewModelScope.launch {
            _uiState.update { it.copy(isSubmitting = true, errorMessage = null, localErrorKey = null) }
            when (val res = repository.deleteIdentityDoc(identityId)) {
                is AcmsDomainResult.Success -> {
                    _uiState.update { it.copy(isSubmitting = false) }
                    loadIdentityDocs()
                }
                else -> handleDomainFailure(res)
            }
        }
    }

    fun closePreview() {
        _uiState.update { it.copy(previewPayload = null) }
    }

    fun loadAccountFacePhoto() {
        val userId = _uiState.value.dashboard?.userId?.takeIf { it.isNotBlank() }
            ?: _uiState.value.dashboard?.user?.id?.takeIf { it.isNotBlank() }
            ?: return
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, errorMessage = null, localErrorKey = null) }
            when (val res = repository.getFacePhoto(userId)) {
                is AcmsDomainResult.Success -> _uiState.update { it.copy(isLoading = false, accountPhotoPayload = res.data) }
                else -> handleDomainFailure(res)
            }
        }
    }

    fun withdrawBiometricConsent() {
        viewModelScope.launch {
            _uiState.update { it.copy(isSubmitting = true, errorMessage = null, localErrorKey = null) }
            when (val res = repository.withdrawBiometricConsent()) {
                is AcmsDomainResult.Success -> {
                    _uiState.update {
                        it.copy(
                            isSubmitting = false,
                            statusMessage = res.data.warning?.takeIf { w -> w.isNotBlank() } ?: "biometric_withdrawn",
                        )
                    }
                }
                else -> handleDomainFailure(res)
            }
        }
    }

    fun loadRubikaStatus() {
        viewModelScope.launch {
            when (val res = repository.getMessengerLink()) {
                is AcmsDomainResult.Success -> _uiState.update { it.copy(rubikaStatus = res.data) }
                is AcmsDomainResult.ApiError -> applyEnvelopeError(res.envelope)
                else -> Unit
            }
        }
    }

    fun generateRubikaCode() {
        viewModelScope.launch {
            _uiState.update { it.copy(isSubmitting = true, errorMessage = null, localErrorKey = null) }
            when (val res = repository.createMessengerLinkCode()) {
                is AcmsDomainResult.Success -> {
                    _uiState.update {
                        it.copy(
                            isSubmitting = false,
                            rubikaGeneratedCode = res.data.code,
                            rubikaCodeExpiresAt = res.data.expiresAt,
                            rubikaStatus = it.rubikaStatus?.copy(
                                botUsername = res.data.botUsername ?: it.rubikaStatus.botUsername,
                            ) ?: MessengerLinkStatusResponse(enabled = true, linked = false, botUsername = res.data.botUsername),
                        )
                    }
                }
                else -> handleDomainFailure(res)
            }
        }
    }

    fun unlinkRubika() {
        viewModelScope.launch {
            _uiState.update { it.copy(isSubmitting = true, errorMessage = null, localErrorKey = null) }
            when (val res = repository.unlinkMessenger()) {
                is AcmsDomainResult.Success -> {
                    _uiState.update {
                        it.copy(
                            isSubmitting = false,
                            rubikaGeneratedCode = null,
                            rubikaStatus = it.rubikaStatus?.copy(linked = false),
                        )
                    }
                }
                else -> handleDomainFailure(res)
            }
        }
    }

    fun updateHouseholdType(type: HouseholdType) {
        viewModelScope.launch {
            _uiState.update { it.copy(isSubmitting = true, errorMessage = null, localErrorKey = null) }
            when (val res = repository.updateHouseholdType(type)) {
                is AcmsDomainResult.Success -> {
                    val actual = HouseholdType.entries.firstOrNull {
                        it.apiValue.equals(res.data.householdType, ignoreCase = true)
                    } ?: type
                    _uiState.update { it.copy(isSubmitting = false, householdType = actual) }
                }
                else -> handleDomainFailure(res)
            }
        }
    }

    fun updateNewMemberForm(transform: (AccountUiState) -> AccountUiState) {
        _uiState.update { transform(it).copy(errorMessage = null, localErrorKey = null) }
    }

    fun selectFamilyMember(memberId: String) {
        _uiState.update { it.copy(selectedMemberId = memberId, errorMessage = null, localErrorKey = null) }
        loadFamilyMemberDocs(memberId)
    }

    fun addFamilyMember() {
        val s = _uiState.value
        if (s.isSubmitting) return
        if (!InputValidator.validateFullName(s.newMemberName) ||
            !InputValidator.validateDocumentNumber(s.newMemberDocNumber)
        ) {
            _uiState.update { it.copy(localErrorKey = "invalid_family_fields") }
            return
        }
        viewModelScope.launch {
            _uiState.update { it.copy(isSubmitting = true, errorMessage = null, localErrorKey = null) }
            val req = AddFamilyMemberRequest(
                fullName = s.newMemberName.trim(),
                relationship = s.newMemberRelationship.apiValue,
                identityDocumentType = s.newMemberDocType,
                identityDocumentNumber = InputValidator.normalizeDigits(s.newMemberDocNumber.trim()),
                fatherName = s.newMemberFatherName.trim().ifBlank { null },
                dateOfBirth = s.newMemberDob.trim().ifBlank { null },
                phone = s.newMemberPhone.trim().ifBlank { null },
                gender = s.newMemberGender.ifBlank { null },
            )
            when (val res = repository.addFamilyMember(req)) {
                is AcmsDomainResult.Success -> {
                    _uiState.update {
                        it.copy(
                            isSubmitting = false,
                            newMemberName = "",
                            newMemberDocNumber = "",
                            newMemberFatherName = "",
                            newMemberDob = "",
                            newMemberPhone = "",
                            selectedMemberId = res.data.id,
                        )
                    }
                    loadAccount()
                }
                else -> handleDomainFailure(res)
            }
        }
    }

    fun deleteFamilyMember(memberId: String) {
        viewModelScope.launch {
            _uiState.update { it.copy(isSubmitting = true, errorMessage = null, localErrorKey = null) }
            when (val res = repository.deleteFamilyMember(memberId)) {
                is AcmsDomainResult.Success -> {
                    _uiState.update { it.copy(isSubmitting = false) }
                    loadAccount()
                }
                else -> handleDomainFailure(res)
            }
        }
    }

    fun loadFamilyMemberDocs(memberId: String) {
        viewModelScope.launch {
            when (val res = repository.getFamilyMemberDocuments(memberId)) {
                is AcmsDomainResult.Success -> {
                    _uiState.update {
                        it.copy(familyDocumentsByMember = it.familyDocumentsByMember + (memberId to res.data))
                    }
                }
                is AcmsDomainResult.ApiError -> applyEnvelopeError(res.envelope)
                else -> Unit
            }
        }
    }

    fun uploadFamilyMemberDoc(memberId: String, bytes: ByteArray, fileName: String, docType: String, side: DocumentSide) {
        if (BinaryUploadGuard.detectDocumentMime(bytes) == null || !BinaryUploadGuard.isWithinSizeLimit(bytes)) {
            _uiState.update { it.copy(localErrorKey = "invalid_upload_file") }
            return
        }
        viewModelScope.launch {
            _uiState.update { it.copy(isSubmitting = true, errorMessage = null, localErrorKey = null) }
            when (val res = repository.uploadFamilyMemberDocument(memberId, bytes, fileName, docType, side)) {
                is AcmsDomainResult.Success -> {
                    _uiState.update { it.copy(isSubmitting = false) }
                    loadFamilyMemberDocs(memberId)
                }
                else -> handleDomainFailure(res)
            }
        }
    }

    fun uploadFamilyMemberPhoto(
        memberId: String,
        photoResult: PhotoValidationResult,
        consent: Boolean,
        photoFeeConsent: Boolean,
    ) {
        if (photoResult !is PhotoValidationResult.Valid) {
            _uiState.update { it.copy(localErrorKey = "invalid_upload_file") }
            return
        }
        viewModelScope.launch {
            _uiState.update { it.copy(isSubmitting = true, errorMessage = null, localErrorKey = null) }
            when (val extracted = descriptorExtractor.extractPhotoDescriptor(photoResult.rawBytes)) {
                is FaceExtractionResult.BlockedByExternalProvider -> {
                    _uiState.update { it.copy(isSubmitting = false, localErrorKey = extracted.reasonCode) }
                }
                is FaceExtractionResult.PhotoDescriptorReady -> {
                    when (val res = repository.uploadFamilyMemberPhoto(memberId, photoResult, extracted.descriptor, consent, photoFeeConsent)) {
                        is AcmsDomainResult.Success -> {
                            _uiState.update { it.copy(isSubmitting = false, statusMessage = res.data.status ?: "photo_uploaded") }
                            loadAccount()
                        }
                        else -> handleDomainFailure(res)
                    }
                }
                is FaceExtractionResult.Ready -> _uiState.update { it.copy(isSubmitting = false) }
            }
        }
    }

    fun runFamilyMemberBiometricVerify(memberId: String) {
        viewModelScope.launch {
            _uiState.update { it.copy(isSubmitting = true, errorMessage = null, localErrorKey = null) }
            when (val challenge = repository.createFamilyFaceChallenge(memberId)) {
                is AcmsDomainResult.Success -> {
                    when (val stageCheck = descriptorExtractor.extractLiveStage(
                        com.example.registration.FaceStage.FACE,
                        "Android Front Camera",
                        emptyList(),
                        emptyList(),
                    )) {
                        is FaceExtractionResult.BlockedByExternalProvider -> {
                            _uiState.update { it.copy(isSubmitting = false, localErrorKey = stageCheck.reasonCode) }
                        }
                        is FaceExtractionResult.Ready -> {
                            when (val verify = repository.verifyFamilyFace(memberId, challenge.data.challengeId)) {
                                is AcmsDomainResult.Success -> {
                                    _uiState.update {
                                        it.copy(
                                            isSubmitting = false,
                                            familyManualReviewStatus = if (verify.data.manualReviewRequired) {
                                                "${verify.data.status} (MANUAL_REVIEW_REQUIRED)"
                                            } else {
                                                verify.data.status
                                            },
                                        )
                                    }
                                    loadAccount()
                                }
                                else -> handleDomainFailure(verify)
                            }
                        }
                        is FaceExtractionResult.PhotoDescriptorReady -> {
                            _uiState.update { it.copy(isSubmitting = false) }
                        }
                    }
                }
                else -> handleDomainFailure(challenge)
            }
        }
    }

    fun withdrawFamilyBiometric(memberId: String) {
        viewModelScope.launch {
            _uiState.update { it.copy(isSubmitting = true, errorMessage = null, localErrorKey = null) }
            when (val res = repository.withdrawFamilyBiometric(memberId)) {
                is AcmsDomainResult.Success -> {
                    _uiState.update { it.copy(isSubmitting = false, statusMessage = "biometric_withdrawn") }
                    loadAccount()
                }
                else -> handleDomainFailure(res)
            }
        }
    }

    private fun handleDomainFailure(result: AcmsDomainResult<*>) {
        when (result) {
            is AcmsDomainResult.ApiError -> applyEnvelopeError(result.envelope)
            AcmsDomainResult.NetworkUnavailable,
            AcmsDomainResult.Timeout ->
                _uiState.update { it.copy(isLoading = false, isSubmitting = false, localErrorKey = "network_unavailable") }
            AcmsDomainResult.Unconfigured,
            AcmsDomainResult.UnknownError ->
                _uiState.update { it.copy(isLoading = false, isSubmitting = false, localErrorKey = "server_unavailable") }
            is AcmsDomainResult.Success -> Unit
        }
    }

    private fun applyEnvelopeError(envelope: com.example.core.network.ApiErrorEnvelope) {
        _uiState.update {
            it.copy(
                isLoading = false,
                isSubmitting = false,
                errorMessage = envelope.firstDisplayMessage(),
                requestId = envelope.requestId,
            )
        }
    }

    class Factory(
        private val repository: AccountRepository,
        private val descriptorExtractor: FaceDescriptorExtractor,
        private val initialLanguage: AcmsLanguage = AcmsLanguage.DARI,
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T =
            AccountViewModel(repository, descriptorExtractor, initialLanguage) as T
    }
}
