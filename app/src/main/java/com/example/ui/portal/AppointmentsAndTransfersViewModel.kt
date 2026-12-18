package com.example.ui.portal

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.account.AccountDashboardResponse
import com.example.account.BinaryDownloadPayload
import com.example.account.ConsulateDto
import com.example.data.remote.AnnouncementDto
import com.example.localization.AcmsLanguage
import com.example.portal.AppointmentDto
import com.example.portal.AppointmentSlotDto
import com.example.portal.MobileMessageDto
import com.example.portal.PortalBusinessRules
import com.example.portal.PortalFeaturesRepository
import com.example.portal.SubmitTransferRequest
import com.example.portal.SubmitTransferResponse
import com.example.portal.TransferQuoteResponse
import com.example.core.network.AcmsDomainResult
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class PortalWorkspaceUiState(
    val language: AcmsLanguage = AcmsLanguage.DARI,
    val isLoading: Boolean = false,
    val isSubmitting: Boolean = false,
    val announcements: List<AnnouncementDto> = emptyList(),
    val announcementMediaPreview: BinaryDownloadPayload? = null,
    val themeVersion: String? = null,
    val accountSummary: AccountDashboardResponse? = null,
    val consulates: List<ConsulateDto> = emptyList(),
    val linkedRequestId: String = "",
    val linkedRequestStatus: String = "",
    val selectedConsulateId: String = "",
    val serviceIdInput: String = "",
    val searchDaysInput: String = "7",
    val recommendPeriod: String = "ANY",
    val preferredDateInput: String = "",
    val appointments: List<AppointmentDto> = emptyList(),
    val slots: List<AppointmentSlotDto> = emptyList(),
    val selectedSlotIdForReschedule: String? = null,
    val slipHtmlPreview: String? = null,
    val messages: List<MobileMessageDto> = emptyList(),
    val fromCurrency: String = "IRT",
    val toCurrency: String = "AFN",
    val amountInput: String = "",
    val transferQuote: TransferQuoteResponse? = null,
    val receiverInput: String = "",
    val sourceInput: String = "",
    val purposeInput: String = "",
    val transferIdemKey: String = "",
    val transferResult: SubmitTransferResponse? = null,
    val errorMessage: String? = null,
    val localErrorKey: String? = null,
)

class AppointmentsAndTransfersViewModel(
    private val repository: PortalFeaturesRepository,
    initialLanguage: AcmsLanguage = AcmsLanguage.DARI,
) : ViewModel() {

    private val _uiState = MutableStateFlow(
        PortalWorkspaceUiState(
            language = initialLanguage,
            transferIdemKey = repository.generateTransferIdemKey(),
        ),
    )
    val uiState: StateFlow<PortalWorkspaceUiState> = _uiState.asStateFlow()

    fun setLanguage(language: AcmsLanguage) {
        _uiState.update { it.copy(language = language) }
    }

    fun refreshPortalSummary() {
        viewModelScope.launch {
            when (val ann = repository.loadAnnouncements()) {
                is AcmsDomainResult.Success -> _uiState.update { it.copy(announcements = ann.data) }
                else -> Unit
            }
            when (val theme = repository.loadThemeConfig()) {
                is AcmsDomainResult.Success -> _uiState.update { it.copy(themeVersion = theme.data.version) }
                else -> Unit
            }
            when (val acc = repository.loadAccountDashboard()) {
                is AcmsDomainResult.Success -> {
                    val consulates = acc.data.consulates
                    _uiState.update {
                        it.copy(
                            accountSummary = acc.data,
                            consulates = consulates,
                            selectedConsulateId = it.selectedConsulateId.ifBlank { consulates.firstOrNull()?.id.orEmpty() },
                        )
                    }
                }
                else -> Unit
            }
        }
    }

    fun previewAnnouncementMedia(mediaId: String) {
        viewModelScope.launch {
            when (val res = repository.loadPublicMedia(mediaId)) {
                is AcmsDomainResult.Success -> _uiState.update { it.copy(announcementMediaPreview = res.data) }
                else -> Unit
            }
        }
    }

    fun openAppointmentsForCase(
        requestId: String,
        consulateId: String?,
        serviceId: String?,
        caseStatus: String?,
    ) {
        _uiState.update {
            it.copy(
                linkedRequestId = requestId,
                linkedRequestStatus = caseStatus.orEmpty(),
                selectedConsulateId = consulateId?.takeIf { c -> c.isNotBlank() } ?: it.selectedConsulateId,
                serviceIdInput = serviceId?.takeIf { s -> s.isNotBlank() } ?: it.serviceIdInput,
                errorMessage = null,
                localErrorKey = null,
            )
        }
        loadAppointments()
        if (_uiState.value.consulates.isEmpty()) refreshPortalSummary()
    }

    fun loadAppointments() {
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, errorMessage = null, localErrorKey = null) }
            when (val res = repository.getAppointments()) {
                is AcmsDomainResult.Success -> _uiState.update { it.copy(isLoading = false, appointments = res.data) }
                else -> handleFailure(res)
            }
        }
    }

    fun onAppointmentQueryChanged(
        consulateId: String? = null,
        serviceId: String? = null,
        days: String? = null,
        period: String? = null,
        preferredDate: String? = null,
    ) {
        _uiState.update {
            it.copy(
                selectedConsulateId = consulateId ?: it.selectedConsulateId,
                serviceIdInput = serviceId ?: it.serviceIdInput,
                searchDaysInput = days ?: it.searchDaysInput,
                recommendPeriod = period ?: it.recommendPeriod,
                preferredDateInput = preferredDate ?: it.preferredDateInput,
                localErrorKey = null,
            )
        }
    }

    fun loadSlots() {
        val s = _uiState.value
        val days = s.searchDaysInput.trim().toIntOrNull()
        if (s.selectedConsulateId.isBlank() || s.serviceIdInput.isBlank() || days == null || !PortalBusinessRules.isSlotSearchDaysValid(days)) {
            _uiState.update { it.copy(localErrorKey = "invalid_appointment_query") }
            return
        }
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, errorMessage = null, localErrorKey = null) }
            when (val res = repository.getSlots(s.selectedConsulateId, s.serviceIdInput.trim(), days)) {
                is AcmsDomainResult.Success -> _uiState.update { it.copy(isLoading = false, slots = res.data) }
                else -> handleFailure(res)
            }
        }
    }

    fun recommendSlots() {
        val s = _uiState.value
        if (s.selectedConsulateId.isBlank() || s.serviceIdInput.isBlank()) {
            _uiState.update { it.copy(localErrorKey = "invalid_appointment_query") }
            return
        }
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, errorMessage = null, localErrorKey = null) }
            when (
                val res = repository.getRecommendations(
                    consulateId = s.selectedConsulateId,
                    serviceId = s.serviceIdInput.trim(),
                    period = s.recommendPeriod,
                    preferredDate = s.preferredDateInput,
                )
            ) {
                is AcmsDomainResult.Success -> _uiState.update { it.copy(isLoading = false, slots = res.data) }
                else -> handleFailure(res)
            }
        }
    }

    fun selectSlotForReschedule(slotId: String) {
        _uiState.update { it.copy(selectedSlotIdForReschedule = slotId) }
    }

    fun bookSlot(slotId: String) {
        val s = _uiState.value
        if (s.isSubmitting) return
        if (PortalBusinessRules.countActiveAppointments(s.appointments) >= PortalBusinessRules.MAX_ACTIVE_APPOINTMENTS) {
            _uiState.update { it.copy(localErrorKey = "max_active_appointments") }
            return
        }
        viewModelScope.launch {
            _uiState.update { it.copy(isSubmitting = true, errorMessage = null, localErrorKey = null) }
            when (val res = repository.bookAppointment(slotId, s.linkedRequestId.ifBlank { null })) {
                is AcmsDomainResult.Success -> {
                    _uiState.update { it.copy(isSubmitting = false) }
                    loadAppointments()
                    loadSlots()
                }
                is AcmsDomainResult.ApiError -> {
                    handleFailure(res)
                    if (res.envelope.httpStatus == 409) loadSlots()
                }
                else -> handleFailure(res)
            }
        }
    }

    fun rescheduleAppointment(appointment: AppointmentDto, nowEpochMs: Long = System.currentTimeMillis()) {
        val newSlotId = _uiState.value.selectedSlotIdForReschedule ?: return
        if (!PortalBusinessRules.canRescheduleOrCancel(appointment.startsAt, nowEpochMs)) {
            _uiState.update { it.copy(localErrorKey = "four_hour_notice") }
            return
        }
        viewModelScope.launch {
            _uiState.update { it.copy(isSubmitting = true, errorMessage = null, localErrorKey = null) }
            when (val res = repository.rescheduleAppointment(appointment.id, newSlotId)) {
                is AcmsDomainResult.Success -> {
                    _uiState.update { it.copy(isSubmitting = false, selectedSlotIdForReschedule = null) }
                    loadAppointments()
                }
                is AcmsDomainResult.ApiError -> {
                    handleFailure(res)
                    if (res.envelope.httpStatus == 409) loadSlots()
                }
                else -> handleFailure(res)
            }
        }
    }

    fun cancelAppointment(appointment: AppointmentDto, nowEpochMs: Long = System.currentTimeMillis()) {
        if (!PortalBusinessRules.canRescheduleOrCancel(appointment.startsAt, nowEpochMs)) {
            _uiState.update { it.copy(localErrorKey = "four_hour_notice") }
            return
        }
        viewModelScope.launch {
            _uiState.update { it.copy(isSubmitting = true, errorMessage = null, localErrorKey = null) }
            when (val res = repository.cancelAppointment(appointment.id)) {
                is AcmsDomainResult.Success -> {
                    _uiState.update { it.copy(isSubmitting = false) }
                    loadAppointments()
                }
                else -> handleFailure(res)
            }
        }
    }

    fun viewAppointmentSlip(appointmentId: String) {
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, errorMessage = null) }
            when (val res = repository.loadAppointmentSlipHtml(appointmentId)) {
                is AcmsDomainResult.Success -> _uiState.update { it.copy(isLoading = false, slipHtmlPreview = res.data) }
                else -> handleFailure(res)
            }
        }
    }

    fun closeOverlays() {
        _uiState.update { it.copy(slipHtmlPreview = null, announcementMediaPreview = null) }
    }

    fun loadMobileMessages() {
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, errorMessage = null, localErrorKey = null) }
            when (val res = repository.loadMobileMessages()) {
                is AcmsDomainResult.Success -> _uiState.update { it.copy(isLoading = false, messages = res.data) }
                else -> handleFailure(res)
            }
        }
    }

    fun onTransferFieldChanged(
        from: String? = null,
        to: String? = null,
        amount: String? = null,
        receiver: String? = null,
        source: String? = null,
        purpose: String? = null,
    ) {
        _uiState.update {
            it.copy(
                fromCurrency = from ?: it.fromCurrency,
                toCurrency = to ?: it.toCurrency,
                amountInput = amount ?: it.amountInput,
                receiverInput = receiver ?: it.receiverInput,
                sourceInput = source ?: it.sourceInput,
                purposeInput = purpose ?: it.purposeInput,
                localErrorKey = null,
            )
        }
    }

    fun calculateTransferQuote() {
        val s = _uiState.value
        val amt = s.amountInput.trim().toDoubleOrNull()
        if (amt == null || amt <= 0.0) {
            _uiState.update { it.copy(localErrorKey = "invalid_transfer") }
            return
        }
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, errorMessage = null, localErrorKey = null) }
            when (val res = repository.calculateTransferQuote(s.fromCurrency, s.toCurrency, amt)) {
                is AcmsDomainResult.Success -> _uiState.update { it.copy(isLoading = false, transferQuote = res.data) }
                else -> handleFailure(res)
            }
        }
    }

    fun submitTransfer() {
        val s = _uiState.value
        if (s.isSubmitting) return
        val amt = s.amountInput.trim().toDoubleOrNull()
        if (amt == null || amt <= 0.0 || s.receiverInput.isBlank() || s.sourceInput.isBlank() || s.purposeInput.isBlank()) {
            _uiState.update { it.copy(localErrorKey = "invalid_transfer") }
            return
        }
        viewModelScope.launch {
            _uiState.update { it.copy(isSubmitting = true, errorMessage = null, localErrorKey = null) }
            when (
                val res = repository.submitTransfer(
                    SubmitTransferRequest(
                        sendCur = s.fromCurrency.trim().uppercase(),
                        receiveCur = s.toCurrency.trim().uppercase(),
                        amount = amt,
                        direction = "SEND",
                        idemKey = s.transferIdemKey,
                        receiver = s.receiverInput.trim(),
                        source = s.sourceInput.trim(),
                        purpose = s.purposeInput.trim(),
                    ),
                )
            ) {
                is AcmsDomainResult.Success -> {
                    _uiState.update {
                        it.copy(
                            isSubmitting = false,
                            transferResult = res.data,
                            transferIdemKey = repository.generateTransferIdemKey(),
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
        private val repository: PortalFeaturesRepository,
        private val initialLanguage: AcmsLanguage = AcmsLanguage.DARI,
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T =
            AppointmentsAndTransfersViewModel(repository, initialLanguage) as T
    }
}
