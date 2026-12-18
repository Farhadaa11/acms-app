package com.example.ui.billing

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.account.BinaryDownloadPayload
import com.example.billing.NormalizedCropRect
import com.example.billing.OfficialAndBillingRepository
import com.example.billing.OfficialFormConstraints
import com.example.billing.OfficialStatusResponse
import com.example.core.network.AcmsDomainResult
import com.example.localization.AcmsLanguage
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class OfficialFormUiState(
    val language: AcmsLanguage = AcmsLanguage.DARI,
    val requestId: String = "",
    val trackingCode: String = "",
    val isLoading: Boolean = false,
    val isSubmitting: Boolean = false,
    val status: OfficialStatusResponse? = null,
    val selectedLang: String = "dari",
    val photoDocumentIdInput: String = "",
    val cropEnabled: Boolean = false,
    val cropX: String = "0.0",
    val cropY: String = "0.0",
    val cropW: String = "0.8",
    val cropH: String = "1.0",
    val editableTables: Map<String, List<Map<String, String>>> = emptyMap(),
    val rawStrokes: List<List<Pair<Float, Float>>> = emptyList(),
    val canvasWidth: Float = 400f,
    val canvasHeight: Float = 160f,
    val showSignConfirmDialog: Boolean = false,
    val htmlPreview: String? = null,
    val generatedBytes: Long? = null,
    val generatedDocId: String? = null,
    val downloadedPdf: BinaryDownloadPayload? = null,
    val errorMessage: String? = null,
    val localErrorKey: String? = null,
)

class OfficialFormViewModel(
    private val repository: OfficialAndBillingRepository,
    initialLanguage: AcmsLanguage = AcmsLanguage.DARI,
) : ViewModel() {

    private val _uiState = MutableStateFlow(OfficialFormUiState(language = initialLanguage))
    val uiState: StateFlow<OfficialFormUiState> = _uiState.asStateFlow()

    fun setLanguage(language: AcmsLanguage) {
        _uiState.update { it.copy(language = language) }
    }

    fun openForCase(requestId: String, trackingCode: String) {
        _uiState.update {
            OfficialFormUiState(
                language = it.language,
                requestId = requestId,
                trackingCode = trackingCode,
            )
        }
        loadStatus()
    }

    fun loadStatus() {
        val reqId = _uiState.value.requestId
        if (reqId.isBlank()) return
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, errorMessage = null, localErrorKey = null) }
            when (val res = repository.loadOfficialStatus(reqId)) {
                is AcmsDomainResult.Success -> {
                    val s = res.data
                    val tablesMap = s.tables.associate { t -> t.key to t.rows }
                    _uiState.update {
                        it.copy(
                            isLoading = false,
                            status = s,
                            selectedLang = it.selectedLang.ifBlank { s.langs.firstOrNull() ?: "dari" }.let { cur ->
                                if (s.langs.isEmpty() || cur in s.langs) cur else s.langs.first()
                            },
                            photoDocumentIdInput = it.photoDocumentIdInput.ifBlank { s.photoDocId.orEmpty() },
                            editableTables = tablesMap,
                            generatedDocId = s.formDocumentId ?: it.generatedDocId,
                        )
                    }
                }
                else -> handleFailure(res)
            }
        }
    }

    fun selectPreviewLang(lang: String) {
        _uiState.update { it.copy(selectedLang = lang) }
    }

    fun onPhotoDocIdChanged(docId: String) {
        _uiState.update { it.copy(photoDocumentIdInput = docId) }
    }

    fun onCropConfigChanged(
        enabled: Boolean? = null,
        x: String? = null,
        y: String? = null,
        w: String? = null,
        h: String? = null,
    ) {
        _uiState.update {
            it.copy(
                cropEnabled = enabled ?: it.cropEnabled,
                cropX = x ?: it.cropX,
                cropY = y ?: it.cropY,
                cropW = w ?: it.cropW,
                cropH = h ?: it.cropH,
            )
        }
    }

    fun confirmPhoto(confirm: Boolean = true) {
        val s = _uiState.value
        if (s.requestId.isBlank() || s.isSubmitting) return
        val crop = if (s.cropEnabled) {
            val x = s.cropX.toFloatOrNull()
            val y = s.cropY.toFloatOrNull()
            val w = s.cropW.toFloatOrNull()
            val h = s.cropH.toFloatOrNull()
            if (x == null || y == null || w == null || h == null) {
                _uiState.update { it.copy(localErrorKey = "invalid_input") }
                return
            }
            NormalizedCropRect(x, y, w, h).also {
                if (!OfficialFormConstraints.isValidCropRect(it)) {
                    _uiState.update { st -> st.copy(localErrorKey = "invalid_input") }
                    return
                }
            }
        } else {
            null
        }
        viewModelScope.launch {
            _uiState.update { it.copy(isSubmitting = true, errorMessage = null, localErrorKey = null) }
            when (val res = repository.confirmOfficialPhoto(s.requestId, s.photoDocumentIdInput.trim(), confirm, crop)) {
                is AcmsDomainResult.Success -> {
                    _uiState.update { it.copy(isSubmitting = false) }
                    loadStatus()
                }
                else -> handleFailure(res)
            }
        }
    }

    fun addTableRow(tableKey: String, colKeys: List<String>) {
        _uiState.update { state ->
            val current = state.editableTables[tableKey].orEmpty()
            if (current.size >= OfficialFormConstraints.MAX_TABLE_ROWS) {
                return@update state.copy(localErrorKey = "invalid_input")
            }
            val emptyRow = colKeys.associateWith { "" }
            state.copy(editableTables = state.editableTables + (tableKey to (current + emptyRow)), localErrorKey = null)
        }
    }

    fun updateTableCell(tableKey: String, rowIndex: Int, colKey: String, value: String) {
        if (value.length > OfficialFormConstraints.MAX_TABLE_CELL_CHARS) {
            _uiState.update { it.copy(localErrorKey = "invalid_input") }
            return
        }
        _uiState.update { state ->
            val rows = state.editableTables[tableKey].orEmpty().toMutableList()
            if (rowIndex !in rows.indices) return@update state
            rows[rowIndex] = rows[rowIndex] + (colKey to value)
            state.copy(editableTables = state.editableTables + (tableKey to rows), localErrorKey = null)
        }
    }

    fun saveTableRows() {
        val s = _uiState.value
        if (s.requestId.isBlank() || s.isSubmitting) return
        if (!OfficialFormConstraints.validateTableRows(s.editableTables)) {
            _uiState.update { it.copy(localErrorKey = "invalid_input") }
            return
        }
        viewModelScope.launch {
            _uiState.update { it.copy(isSubmitting = true, errorMessage = null, localErrorKey = null) }
            when (val res = repository.submitOfficialRows(s.requestId, s.editableTables)) {
                is AcmsDomainResult.Success -> {
                    _uiState.update { it.copy(isSubmitting = false) }
                    loadStatus()
                }
                else -> handleFailure(res)
            }
        }
    }

    fun onSignatureStrokesChanged(strokes: List<List<Pair<Float, Float>>>, width: Float, height: Float) {
        _uiState.update { it.copy(rawStrokes = strokes, canvasWidth = width, canvasHeight = height, localErrorKey = null) }
    }

    fun clearSignatureCanvas() {
        _uiState.update { it.copy(rawStrokes = emptyList(), localErrorKey = null) }
    }

    fun requestSignatureConfirmation() {
        val s = _uiState.value
        if (OfficialFormConstraints.normalizeAndValidateStrokes(s.rawStrokes, s.canvasWidth, s.canvasHeight) == null) {
            _uiState.update { it.copy(localErrorKey = "invalid_input") }
            return
        }
        _uiState.update { it.copy(showSignConfirmDialog = true) }
    }

    fun dismissSignatureConfirmation() {
        _uiState.update { it.copy(showSignConfirmDialog = false) }
    }

    fun submitConfirmedSignature() {
        val s = _uiState.value
        _uiState.update { it.copy(showSignConfirmDialog = false) }
        if (s.requestId.isBlank() || s.isSubmitting) return
        viewModelScope.launch {
            _uiState.update { it.copy(isSubmitting = true, errorMessage = null, localErrorKey = null) }
            when (
                val res = repository.submitOfficialSignature(
                    requestId = s.requestId,
                    rawStrokes = s.rawStrokes,
                    canvasWidth = s.canvasWidth,
                    canvasHeight = s.canvasHeight,
                    confirm = true,
                )
            ) {
                is AcmsDomainResult.Success -> {
                    _uiState.update { it.copy(isSubmitting = false) }
                    loadStatus()
                }
                else -> handleFailure(res)
            }
        }
    }

    fun unsignForm() {
        val s = _uiState.value
        if (s.requestId.isBlank() || s.isSubmitting) return
        viewModelScope.launch {
            _uiState.update { it.copy(isSubmitting = true, errorMessage = null) }
            when (val res = repository.unsignOfficialForm(s.requestId)) {
                is AcmsDomainResult.Success -> {
                    _uiState.update { it.copy(isSubmitting = false, rawStrokes = emptyList()) }
                    loadStatus()
                }
                else -> handleFailure(res)
            }
        }
    }

    fun loadHtmlPreview() {
        val s = _uiState.value
        if (s.requestId.isBlank()) return
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, errorMessage = null) }
            when (val res = repository.loadOfficialPreviewHtml(s.requestId, s.selectedLang)) {
                is AcmsDomainResult.Success -> _uiState.update { it.copy(isLoading = false, htmlPreview = res.data) }
                else -> handleFailure(res)
            }
        }
    }

    fun generatePdf() {
        val s = _uiState.value
        val st = s.status ?: return
        if (!OfficialFormConstraints.canGeneratePdf(st) || s.isSubmitting) {
            _uiState.update { it.copy(localErrorKey = "invalid_input") }
            return
        }
        viewModelScope.launch {
            _uiState.update { it.copy(isSubmitting = true, errorMessage = null) }
            when (val res = repository.generateOfficialPdf(s.requestId, s.selectedLang)) {
                is AcmsDomainResult.Success -> {
                    _uiState.update {
                        it.copy(
                            isSubmitting = false,
                            generatedDocId = res.data.documentId ?: it.generatedDocId,
                            generatedBytes = res.data.bytes,
                        )
                    }
                    loadStatus()
                }
                else -> handleFailure(res)
            }
        }
    }

    fun downloadGeneratedPdf() {
        val docId = _uiState.value.generatedDocId ?: _uiState.value.status?.formDocumentId ?: return
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, errorMessage = null) }
            when (val res = repository.downloadPrivateDocument(docId)) {
                is AcmsDomainResult.Success -> _uiState.update { it.copy(isLoading = false, downloadedPdf = res.data) }
                else -> handleFailure(res)
            }
        }
    }

    fun closeOverlays() {
        _uiState.update { it.copy(htmlPreview = null, downloadedPdf = null) }
    }

    private fun handleFailure(result: AcmsDomainResult<*>) {
        when (result) {
            is AcmsDomainResult.ApiError -> _uiState.update {
                it.copy(isLoading = false, isSubmitting = false, errorMessage = result.envelope.firstDisplayMessage())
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
        private val repository: OfficialAndBillingRepository,
        private val initialLanguage: AcmsLanguage = AcmsLanguage.DARI,
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T =
            OfficialFormViewModel(repository, initialLanguage) as T
    }
}
