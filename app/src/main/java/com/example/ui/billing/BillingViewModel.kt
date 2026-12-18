package com.example.ui.billing

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.account.BinaryDownloadPayload
import com.example.account.BinaryUploadGuard
import com.example.auth.InputValidator
import com.example.billing.GatewayPayResponse
import com.example.billing.InvoiceDto
import com.example.billing.ManualPayAccountResponse
import com.example.billing.ManualPaySubmitResponse
import com.example.billing.OfficialAndBillingRepository
import com.example.billing.OfficialFormConstraints
import com.example.billing.PayCapabilitiesResponse
import com.example.billing.PaymentRecordDto
import com.example.billing.ReceiptDetailsResponse
import com.example.core.network.AcmsDomainResult
import com.example.localization.AcmsLanguage
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class BillingUiState(
    val language: AcmsLanguage = AcmsLanguage.DARI,
    val trackingCode: String = "",
    val isLoading: Boolean = false,
    val isSubmitting: Boolean = false,
    val copiesInput: String = "",
    val invoices: List<InvoiceDto> = emptyList(),
    val capabilities: PayCapabilitiesResponse? = null,
    val manualAccount: ManualPayAccountResponse? = null,
    val latestPayment: PaymentRecordDto? = null,
    val receiptDetails: ReceiptDetailsResponse? = null,
    val downloadedReceiptDoc: BinaryDownloadPayload? = null,
    val receiptRef: String = "",
    val paidAtIso: String = "",
    val bankName: String = "",
    val note: String = "",
    val selectedReceiptBytes: ByteArray? = null,
    val selectedReceiptName: String = "",
    val manualSubmitResult: ManualPaySubmitResponse? = null,
    val gatewaySession: GatewayPayResponse? = null,
    val pendingExternalUrl: String? = null,
    val awaitingGatewayReturnVerification: Boolean = false,
    val errorMessage: String? = null,
    val localErrorKey: String? = null,
)

class BillingViewModel(
    private val repository: OfficialAndBillingRepository,
    initialLanguage: AcmsLanguage = AcmsLanguage.DARI,
) : ViewModel() {

    private val _uiState = MutableStateFlow(BillingUiState(language = initialLanguage))
    val uiState: StateFlow<BillingUiState> = _uiState.asStateFlow()

    fun setLanguage(language: AcmsLanguage) {
        _uiState.update { it.copy(language = language) }
    }

    fun openForTrackingCode(trackingCode: String) {
        _uiState.update {
            BillingUiState(
                language = it.language,
                trackingCode = trackingCode.trim(),
            )
        }
        refreshAll()
    }

    fun refreshAll() {
        val code = _uiState.value.trackingCode
        if (code.isBlank()) return
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, errorMessage = null, localErrorKey = null) }
            when (val capRes = repository.getPaymentCapabilities()) {
                is AcmsDomainResult.Success -> _uiState.update { it.copy(capabilities = capRes.data) }
                else -> Unit
            }
            when (val manRes = repository.getManualBankAccount()) {
                is AcmsDomainResult.Success -> _uiState.update { st ->
                    st.copy(
                        manualAccount = manRes.data,
                        bankName = st.bankName.ifBlank { manRes.data.bankName.orEmpty() },
                    )
                }
                else -> Unit
            }
            when (val payRes = repository.getLatestPaymentStatus(code)) {
                is AcmsDomainResult.Success -> _uiState.update {
                    it.copy(latestPayment = payRes.data, awaitingGatewayReturnVerification = false)
                }
                else -> Unit
            }
            when (val invRes = repository.getInvoices(code)) {
                is AcmsDomainResult.Success -> _uiState.update { it.copy(isLoading = false, invoices = invRes.data) }
                else -> handleFailure(invRes)
            }
        }
    }

    fun onCopiesChanged(raw: String) {
        _uiState.update { it.copy(copiesInput = raw, localErrorKey = null) }
    }

    fun issueOrReuseInvoice() {
        val s = _uiState.value
        if (s.trackingCode.isBlank() || s.isSubmitting) return
        val copies = if (s.copiesInput.isBlank()) {
            null
        } else {
            val parsed = InputValidator.normalizeDigits(s.copiesInput.trim()).toIntOrNull()
            if (parsed == null || parsed !in 0..100) {
                _uiState.update { it.copy(localErrorKey = "invalid_input") }
                return
            }
            parsed
        }
        viewModelScope.launch {
            _uiState.update { it.copy(isSubmitting = true, errorMessage = null, localErrorKey = null) }
            when (val res = repository.createOrReuseInvoice(s.trackingCode, copies)) {
                is AcmsDomainResult.Success -> {
                    _uiState.update { it.copy(isSubmitting = false) }
                    refreshAll()
                }
                else -> handleFailure(res)
            }
        }
    }

    fun onManualFormChanged(
        receiptRef: String? = null,
        paidAtIso: String? = null,
        bankName: String? = null,
        note: String? = null,
    ) {
        _uiState.update {
            it.copy(
                receiptRef = receiptRef ?: it.receiptRef,
                paidAtIso = paidAtIso ?: it.paidAtIso,
                bankName = bankName ?: it.bankName,
                note = note ?: it.note,
                localErrorKey = null,
            )
        }
    }

    fun onReceiptFileSelected(bytes: ByteArray, fileName: String) {
        if (BinaryUploadGuard.detectDocumentMime(bytes) == null || !BinaryUploadGuard.isWithinSizeLimit(bytes)) {
            _uiState.update { it.copy(localErrorKey = "invalid_upload_file") }
            return
        }
        _uiState.update { it.copy(selectedReceiptBytes = bytes, selectedReceiptName = fileName, localErrorKey = null) }
    }

    fun submitManualPayment() {
        val s = _uiState.value
        if (s.isSubmitting || s.trackingCode.isBlank()) return
        if (s.latestPayment?.status.equals("PENDING_APPROVAL", ignoreCase = true)) {
            return
        }
        val bytes = s.selectedReceiptBytes
        if (bytes == null ||
            !InputValidator.validateReceiptReference(s.receiptRef) ||
            !OfficialFormConstraints.isValidIsoDateTimeWithTimezone(s.paidAtIso) ||
            s.bankName.isBlank()
        ) {
            _uiState.update { it.copy(localErrorKey = "invalid_input") }
            return
        }
        viewModelScope.launch {
            _uiState.update { it.copy(isSubmitting = true, errorMessage = null, localErrorKey = null) }
            when (
                val res = repository.submitManualReceipt(
                    trackingCode = s.trackingCode,
                    receiptRef = s.receiptRef,
                    paidAtIsoWithTz = s.paidAtIso,
                    bankName = s.bankName,
                    note = s.note,
                    receiptBytes = bytes,
                    fileName = s.selectedReceiptName,
                )
            ) {
                is AcmsDomainResult.Success -> {
                    _uiState.update {
                        it.copy(
                            isSubmitting = false,
                            manualSubmitResult = res.data,
                            selectedReceiptBytes = null,
                        )
                    }
                    refreshAll()
                }
                else -> handleFailure(res)
            }
        }
    }

    fun startGatewayPayment() {
        val s = _uiState.value
        val caps = s.capabilities ?: return
        val mode = caps.mode.uppercase()
        if ((mode != "GATEWAY" && mode != "BOTH") || !caps.gatewayAvailable || s.isSubmitting) return
        viewModelScope.launch {
            _uiState.update { it.copy(isSubmitting = true, errorMessage = null, localErrorKey = null) }
            when (val res = repository.startGatewayPayment(s.trackingCode)) {
                is AcmsDomainResult.Success -> {
                    val url = res.data.redirectUrl
                    if (OfficialFormConstraints.isSafeHttpsRedirectUrl(url)) {
                        _uiState.update {
                            it.copy(
                                isSubmitting = false,
                                gatewaySession = res.data,
                                pendingExternalUrl = url,
                                awaitingGatewayReturnVerification = true,
                            )
                        }
                    } else {
                        _uiState.update { it.copy(isSubmitting = false, localErrorKey = "invalid_input") }
                    }
                }
                else -> handleFailure(res)
            }
        }
    }

    fun consumePendingExternalUrl() {
        _uiState.update { it.copy(pendingExternalUrl = null) }
    }

    fun checkLatestPaymentStatus() {
        val code = _uiState.value.trackingCode
        if (code.isBlank()) return
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, errorMessage = null) }
            when (val res = repository.getLatestPaymentStatus(code)) {
                is AcmsDomainResult.Success -> {
                    _uiState.update {
                        it.copy(
                            isLoading = false,
                            latestPayment = res.data,
                            awaitingGatewayReturnVerification = false,
                        )
                    }
                    refreshAll()
                }
                else -> handleFailure(res)
            }
        }
    }

    fun loadReceipt() {
        val code = _uiState.value.trackingCode
        if (code.isBlank()) return
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, errorMessage = null) }
            when (val res = repository.getReceiptDetails(code)) {
                is AcmsDomainResult.Success -> {
                    _uiState.update { it.copy(isLoading = false, receiptDetails = res.data) }
                    val docId = res.data.receipt?.documentId ?: res.data.payment?.documentId
                    if (!docId.isNullOrBlank()) {
                        when (val binRes = repository.downloadPrivateDocument(docId)) {
                            is AcmsDomainResult.Success -> _uiState.update { it.copy(downloadedReceiptDoc = binRes.data) }
                            else -> Unit
                        }
                    }
                }
                else -> handleFailure(res)
            }
        }
    }

    fun closeReceiptPreview() {
        _uiState.update { it.copy(downloadedReceiptDoc = null) }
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
            BillingViewModel(repository, initialLanguage) as T
    }
}
