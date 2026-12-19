package com.example.ui.cases

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.account.BinaryDownloadPayload
import com.example.account.BinaryUploadGuard
import com.example.cases.CaseDocumentsResponse
import com.example.cases.CasesRepository
import com.example.cases.ComplaintResponse
import com.example.cases.CreateCaseOutcome
import com.example.cases.CreateRequestResponse
import com.example.cases.DocumentVerifyResponse
import com.example.cases.DynamicFormField
import com.example.cases.ExchangeRateResponse
import com.example.cases.FormSchemaParser
import com.example.cases.MyApplicationItemDto
import com.example.cases.PassportApplicationResponse
import com.example.cases.PassportPathDto
import com.example.cases.PublicTrackResponse
import com.example.cases.RequestProgressResponse
import com.example.cases.ServiceCatalogItemDto
import com.example.cases.TariffsResponse
import com.example.core.network.AcmsDomainResult
import com.example.localization.AcmsLanguage
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

enum class CasesTab {
    CATALOG,
    MY_CASES,
    PASSPORT,
    PUBLIC_TOOLS,
}

data class CasesUiState(
    val language: AcmsLanguage = AcmsLanguage.DARI,
    val selectedTab: CasesTab = CasesTab.CATALOG,
    val isAuthenticated: Boolean = false,
    val isLoading: Boolean = false,
    val isSubmitting: Boolean = false,
    val services: List<ServiceCatalogItemDto> = emptyList(),
    val selectedService: ServiceCatalogItemDto? = null,
    val parsedFields: List<DynamicFormField> = emptyList(),
    val formValues: Map<String, String> = emptyMap(),
    val formErrors: Set<String> = emptySet(),
    val requestNotes: String = "",
    val activeSubmissionKey: String = "",
    val idempotencyConflict: Boolean = false,
    val lastCreatedCase: CreateRequestResponse? = null,
    val applications: List<MyApplicationItemDto> = emptyList(),
    val currentPage: Int = 1,
    val totalPages: Int = 1,
    val totalApplications: Int = 0,
    val searchQuery: String = "",
    val sortOldFirst: Boolean = false,
    val selectedCase: MyApplicationItemDto? = null,
    val caseProgress: RequestProgressResponse? = null,
    val caseDocuments: CaseDocumentsResponse? = null,
    val uploadCategory: String = "PHOTO",
    val previewPayload: BinaryDownloadPayload? = null,
    val formHtmlPreview: String? = null,
    val passportPaths: List<PassportPathDto> = emptyList(),
    val selectedPassportPath: String = "",
    val passportDraftId: String? = null,
    val passportFormValues: Map<String, String> = emptyMap(),
    val passportFamilyMembers: List<Map<String, String>> = emptyList(),
    val passportResult: PassportApplicationResponse? = null,
    val tariffs: TariffsResponse? = null,
    val exchangeRate: ExchangeRateResponse? = null,
    val publicTrackCode: String = "",
    val publicTrackResult: PublicTrackResponse? = null,
    val verifyToken: String = "",
    val verifyResult: DocumentVerifyResponse? = null,
    val complaintSubject: String = "",
    val complaintMessage: String = "",
    val complaintResult: ComplaintResponse? = null,
    val errorMessage: String? = null,
    val localErrorKey: String? = null,
    val requestId: String? = null,
)

class CasesViewModel(
    private val repository: CasesRepository,
    initialLanguage: AcmsLanguage = AcmsLanguage.DARI,
) : ViewModel() {

    private val _uiState = MutableStateFlow(
        CasesUiState(
            language = initialLanguage,
            activeSubmissionKey = repository.generateSubmissionKey(),
        ),
    )
    val uiState: StateFlow<CasesUiState> = _uiState.asStateFlow()

    fun setLanguage(language: AcmsLanguage) {
        val previous = _uiState.value
        if (previous.language == language) return
        _uiState.update { it.copy(language = language) }
        if (previous.services.isNotEmpty() || previous.isLoading) loadServices()
    }

    fun setAuthenticated(authenticated: Boolean) {
        val changed = _uiState.value.isAuthenticated != authenticated
        _uiState.update { it.copy(isAuthenticated = authenticated) }
        if (changed) loadServices()
    }

    fun selectTab(tab: CasesTab) {
        _uiState.update { it.copy(selectedTab = tab, errorMessage = null, localErrorKey = null) }
        when (tab) {
            CasesTab.CATALOG -> if (_uiState.value.services.isEmpty()) loadServices()
            CasesTab.MY_CASES -> if (_uiState.value.isAuthenticated) loadMyApplications(1)
            CasesTab.PASSPORT -> if (_uiState.value.isAuthenticated && _uiState.value.passportPaths.isEmpty()) loadPassportPaths()
            CasesTab.PUBLIC_TOOLS -> if (_uiState.value.tariffs == null) loadPublicTariffsAndRate()
        }
    }

    fun loadServices() {
        val requestedLanguage = _uiState.value.language
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, errorMessage = null, localErrorKey = null) }
            when (val res = repository.loadServices(_uiState.value.isAuthenticated)) {
                is AcmsDomainResult.Success -> {
                    if (requestedLanguage != _uiState.value.language) return@launch
                    val list = res.data
                    val first = _uiState.value.selectedService?.let { prev -> list.firstOrNull { it.id == prev.id } } ?: list.firstOrNull()
                    _uiState.update {
                        it.copy(
                            isLoading = false,
                            services = list,
                            selectedService = first,
                            parsedFields = FormSchemaParser.parse(first?.formSchema),
                        )
                    }
                }
                else -> handleFailure(res)
            }
        }
    }

    fun selectService(service: ServiceCatalogItemDto) {
        _uiState.update {
            it.copy(
                selectedService = service,
                parsedFields = FormSchemaParser.parse(service.formSchema),
                formValues = emptyMap(),
                formErrors = emptySet(),
                activeSubmissionKey = repository.generateSubmissionKey(),
                idempotencyConflict = false,
                lastCreatedCase = null,
                errorMessage = null,
                localErrorKey = null,
            )
        }
    }

    fun onFormFieldChanged(key: String, value: String) {
        _uiState.update { state ->
            state.copy(
                formValues = state.formValues + (key to value),
                formErrors = state.formErrors - key,
                idempotencyConflict = false,
            )
        }
    }

    fun onNotesChanged(notes: String) {
        _uiState.update { it.copy(requestNotes = notes) }
    }

    fun refreshSubmissionKey() {
        _uiState.update {
            it.copy(
                activeSubmissionKey = repository.generateSubmissionKey(),
                idempotencyConflict = false,
                errorMessage = null,
            )
        }
    }

    fun submitDynamicRequest() {
        val state = _uiState.value
        val service = state.selectedService ?: return
        if (state.isSubmitting) return

        val missing = mutableSetOf<String>()
        for (field in state.parsedFields) {
            val (visible, required) = FormSchemaParser.isFieldVisibleAndRequired(field, state.formValues)
            if (visible && required && state.formValues[field.key].isNullOrBlank()) {
                missing.add(field.key)
            }
        }
        if (missing.isNotEmpty()) {
            _uiState.update { it.copy(formErrors = missing) }
            return
        }

        viewModelScope.launch {
            _uiState.update { it.copy(isSubmitting = true, errorMessage = null, localErrorKey = null) }
            when (
                val res = repository.createCaseRequest(
                    serviceId = service.id,
                    notes = state.requestNotes,
                    rawFormData = state.formValues,
                    idempotencyKey = state.activeSubmissionKey,
                )
            ) {
                is CreateCaseOutcome.Created -> {
                    _uiState.update {
                        it.copy(
                            isSubmitting = false,
                            lastCreatedCase = res.response,
                            idempotencyConflict = false,
                            activeSubmissionKey = repository.generateSubmissionKey(),
                        )
                    }
                    if (state.isAuthenticated) loadMyApplications(1)
                }
                is CreateCaseOutcome.IdempotencyConflict -> {
                    _uiState.update {
                        it.copy(
                            isSubmitting = false,
                            idempotencyConflict = true,
                            errorMessage = res.envelope.firstDisplayMessage(),
                            requestId = res.envelope.requestId,
                        )
                    }
                }
                is CreateCaseOutcome.ApiError -> {
                    _uiState.update {
                        it.copy(
                            isSubmitting = false,
                            errorMessage = res.envelope.firstDisplayMessage(),
                            requestId = res.envelope.requestId,
                        )
                    }
                }
                CreateCaseOutcome.NetworkUnavailable ->
                    // Preserves activeSubmissionKey intentionally so retry uses the same key
                    _uiState.update { it.copy(isSubmitting = false, localErrorKey = "network_unavailable") }
                CreateCaseOutcome.ServerUnavailable ->
                    _uiState.update { it.copy(isSubmitting = false, localErrorKey = "server_unavailable") }
            }
        }
    }

    fun onSearchQueryChanged(q: String) {
        _uiState.update { it.copy(searchQuery = q) }
    }

    fun toggleSortOld() {
        _uiState.update { it.copy(sortOldFirst = !it.sortOldFirst) }
        loadMyApplications(1)
    }

    fun loadMyApplications(page: Int = _uiState.value.currentPage) {
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, errorMessage = null, localErrorKey = null) }
            val s = _uiState.value
            when (
                val res = repository.getMyApplications(
                    page = page,
                    pageSize = 10,
                    query = s.searchQuery,
                    sort = if (s.sortOldFirst) "old" else null,
                )
            ) {
                is AcmsDomainResult.Success -> {
                    _uiState.update {
                        it.copy(
                            isLoading = false,
                            applications = res.data.items,
                            currentPage = res.data.page,
                            totalPages = res.data.pages.coerceAtLeast(1),
                            totalApplications = res.data.total,
                        )
                    }
                }
                else -> handleFailure(res)
            }
        }
    }

    fun openCaseProgress(item: MyApplicationItemDto) {
        _uiState.update { it.copy(selectedCase = item, caseDocuments = null) }
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, errorMessage = null) }
            when (val res = repository.getRequestProgress(item.id)) {
                is AcmsDomainResult.Success -> _uiState.update { it.copy(isLoading = false, caseProgress = res.data) }
                else -> handleFailure(res)
            }
        }
    }

    fun openCaseDocuments(item: MyApplicationItemDto) {
        _uiState.update { it.copy(selectedCase = item, caseProgress = null) }
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, errorMessage = null) }
            when (val res = repository.getCaseDocuments(item.id)) {
                is AcmsDomainResult.Success -> {
                    val defaultCat = res.data.checklist.firstOrNull()?.category ?: _uiState.value.uploadCategory
                    _uiState.update {
                        it.copy(isLoading = false, caseDocuments = res.data, uploadCategory = defaultCat)
                    }
                }
                else -> handleFailure(res)
            }
        }
    }

    fun setUploadCategory(category: String) {
        _uiState.update { it.copy(uploadCategory = category) }
    }

    fun uploadCaseDocument(bytes: ByteArray, fileName: String, categoryOverride: String? = null) {
        val caseItem = _uiState.value.selectedCase ?: return
        val cat = categoryOverride ?: _uiState.value.uploadCategory
        if (BinaryUploadGuard.detectDocumentMime(bytes) == null || !BinaryUploadGuard.isWithinSizeLimit(bytes)) {
            _uiState.update { it.copy(localErrorKey = "invalid_upload_file") }
            return
        }
        viewModelScope.launch {
            _uiState.update { it.copy(isSubmitting = true, errorMessage = null, localErrorKey = null) }
            when (val res = repository.uploadCaseDocument(caseItem.id, cat, bytes, fileName)) {
                is AcmsDomainResult.Success -> {
                    _uiState.update { it.copy(isSubmitting = false) }
                    openCaseDocuments(caseItem)
                }
                else -> handleFailure(res)
            }
        }
    }

    fun previewCaseDocument(documentId: String) {
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, errorMessage = null) }
            when (val res = repository.downloadCaseDocument(documentId, view = true)) {
                is AcmsDomainResult.Success -> _uiState.update { it.copy(isLoading = false, previewPayload = res.data) }
                else -> handleFailure(res)
            }
        }
    }

    fun openRequestFormHtml(requestId: String, part: String? = null) {
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, errorMessage = null) }
            when (val res = repository.fetchRequestFormHtml(requestId, part)) {
                is AcmsDomainResult.Success -> _uiState.update { it.copy(isLoading = false, formHtmlPreview = res.data) }
                else -> handleFailure(res)
            }
        }
    }

    fun closeOverlays() {
        _uiState.update { it.copy(previewPayload = null, formHtmlPreview = null) }
    }

    fun loadPassportPaths() {
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, errorMessage = null) }
            when (val res = repository.getPassportPaths()) {
                is AcmsDomainResult.Success -> {
                    val paths = res.data
                    _uiState.update {
                        it.copy(
                            isLoading = false,
                            passportPaths = paths,
                            selectedPassportPath = it.selectedPassportPath.ifBlank { paths.firstOrNull()?.path.orEmpty() },
                        )
                    }
                }
                else -> handleFailure(res)
            }
        }
    }

    fun selectPassportPath(path: String) {
        _uiState.update { it.copy(selectedPassportPath = path) }
    }

    fun onPassportFieldChanged(key: String, value: String) {
        _uiState.update { it.copy(passportFormValues = it.passportFormValues + (key to value)) }
    }

    fun addPassportFamilyEntry(fullName: String, relationship: String, docNumber: String) {
        if (fullName.isBlank()) return
        val entry = mapOf(
            "fullName" to fullName.trim(),
            "relationship" to relationship.trim(),
            "identityDocumentNumber" to docNumber.trim(),
        )
        _uiState.update { it.copy(passportFamilyMembers = it.passportFamilyMembers + entry) }
    }

    fun createPassportDraft() {
        val state = _uiState.value
        if (state.isSubmitting || state.selectedPassportPath.isBlank()) return
        viewModelScope.launch {
            _uiState.update { it.copy(isSubmitting = true, errorMessage = null) }
            val merged = buildPassportMergedFormData(state)
            when (val res = repository.createPassportDraft(state.selectedPassportPath, merged)) {
                is AcmsDomainResult.Success -> {
                    _uiState.update {
                        it.copy(
                            isSubmitting = false,
                            passportDraftId = res.data.id.takeIf { id -> id.isNotBlank() },
                            passportResult = res.data,
                        )
                    }
                }
                else -> handleFailure(res)
            }
        }
    }

    fun saveOrSubmitPassport(submit: Boolean) {
        val state = _uiState.value
        val draftId = state.passportDraftId ?: return
        if (state.isSubmitting) return
        viewModelScope.launch {
            _uiState.update { it.copy(isSubmitting = true, errorMessage = null) }
            when (val res = repository.patchPassportApplication(draftId, buildPassportMergedFormData(state), submit)) {
                is AcmsDomainResult.Success -> {
                    _uiState.update { it.copy(isSubmitting = false, passportResult = res.data) }
                    if (submit) loadMyApplications(1)
                }
                else -> handleFailure(res)
            }
        }
    }

    private fun buildPassportMergedFormData(state: CasesUiState): Map<String, String> =
        if (state.passportFamilyMembers.isEmpty()) {
            state.passportFormValues
        } else {
            state.passportFormValues + ("familyMembersJson" to FormSchemaParser.serializeFamilyMembersJson(state.passportFamilyMembers))
        }

    fun loadPublicTariffsAndRate() {
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, errorMessage = null) }
            when (val tRes = repository.getTariffs()) {
                is AcmsDomainResult.Success -> _uiState.update { it.copy(isLoading = false, tariffs = tRes.data) }
                else -> handleFailure(tRes)
            }
            when (val rRes = repository.getExchangeRate()) {
                is AcmsDomainResult.Success -> _uiState.update { it.copy(exchangeRate = rRes.data) }
                else -> Unit
            }
        }
    }

    fun onPublicTrackCodeChanged(code: String) {
        _uiState.update { it.copy(publicTrackCode = code) }
    }

    fun trackPublicCase() {
        val code = _uiState.value.publicTrackCode.trim()
        if (code.length < 4) return
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, errorMessage = null) }
            when (val res = repository.trackPublic(code)) {
                is AcmsDomainResult.Success -> _uiState.update { it.copy(isLoading = false, publicTrackResult = res.data) }
                else -> handleFailure(res)
            }
        }
    }

    fun onVerifyTokenChanged(token: String) {
        _uiState.update { it.copy(verifyToken = token) }
    }

    fun verifySignedDocument() {
        val token = _uiState.value.verifyToken.trim()
        if (token.isEmpty()) return
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, errorMessage = null) }
            when (val res = repository.verifySignedDocument(token)) {
                is AcmsDomainResult.Success -> _uiState.update { it.copy(isLoading = false, verifyResult = res.data) }
                else -> handleFailure(res)
            }
        }
    }

    fun onComplaintChanged(subject: String? = null, message: String? = null) {
        _uiState.update {
            it.copy(
                complaintSubject = subject ?: it.complaintSubject,
                complaintMessage = message ?: it.complaintMessage,
            )
        }
    }

    fun submitComplaint() {
        val s = _uiState.value
        if (s.complaintSubject.isBlank() || s.complaintMessage.isBlank() || s.isSubmitting) return
        viewModelScope.launch {
            _uiState.update { it.copy(isSubmitting = true, errorMessage = null) }
            when (val res = repository.submitComplaint(s.complaintSubject, s.complaintMessage)) {
                is AcmsDomainResult.Success -> {
                    _uiState.update {
                        it.copy(
                            isSubmitting = false,
                            complaintSubject = "",
                            complaintMessage = "",
                            complaintResult = res.data,
                        )
                    }
                }
                else -> handleFailure(res)
            }
        }
    }

    private fun handleFailure(result: AcmsDomainResult<*>) {
        when (result) {
            is AcmsDomainResult.ApiError -> _uiState.update {
                it.copy(
                    isLoading = false,
                    isSubmitting = false,
                    errorMessage = result.envelope.firstDisplayMessage(),
                    requestId = result.envelope.requestId,
                )
            }
            AcmsDomainResult.NetworkUnavailable,
            AcmsDomainResult.Timeout -> _uiState.update {
                it.copy(isLoading = false, isSubmitting = false, localErrorKey = "network_unavailable")
            }
            AcmsDomainResult.Unconfigured,
            AcmsDomainResult.UnknownError -> _uiState.update {
                it.copy(isLoading = false, isSubmitting = false, localErrorKey = "server_unavailable")
            }
            is AcmsDomainResult.Success -> Unit
        }
    }

    class Factory(
        private val repository: CasesRepository,
        private val initialLanguage: AcmsLanguage = AcmsLanguage.DARI,
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T =
            CasesViewModel(repository, initialLanguage) as T
    }
}
