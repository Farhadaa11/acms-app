package com.example.ui.services

import androidx.compose.runtime.Immutable
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.auth.InputValidator
import com.example.consular.ConsularFieldType
import com.example.consular.ConsularRepository
import com.example.consular.ConsularResultOutcome
import com.example.consular.ConsularServiceCatalog
import com.example.consular.ConsularServiceId
import com.example.consular.ConsularSubmissionRequest
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

sealed interface ServiceResultDisplay {
    data object Idle : ServiceResultDisplay

    data class ServerResult(
        val trackingCode: String,
        val status: String,
        val message: String,
        val updatedAt: String,
        val officialPortalUrl: String,
    ) : ServiceResultDisplay

    data class NotFound(
        val trackingCode: String,
        val officialPortalUrl: String,
    ) : ServiceResultDisplay

    data object RateLimited : ServiceResultDisplay

    data class ValidatedFallback(
        val isNetworkError: Boolean,
        val serviceId: ConsularServiceId,
        val submittedFields: Map<String, String>,
        val officialPortalUrl: String,
    ) : ServiceResultDisplay
}

@Immutable
data class ConsularServicesUiState(
    val selectedServiceId: ConsularServiceId = ConsularServiceId.PASSPORT,
    val fieldValues: Map<String, String> = emptyMap(),
    val fieldErrors: Set<String> = emptySet(),
    val trackingCodeInput: String = "",
    val trackingCodeError: Boolean = false,
    val isSubmitting: Boolean = false,
    val isCheckingStatus: Boolean = false,
    val resultDisplay: ServiceResultDisplay = ServiceResultDisplay.Idle,
)

class ConsularServicesViewModel(
    private val repository: ConsularRepository,
) : ViewModel() {

    private val _uiState = MutableStateFlow(ConsularServicesUiState())
    val uiState: StateFlow<ConsularServicesUiState> = _uiState.asStateFlow()

    fun selectService(serviceId: ConsularServiceId) {
        _uiState.update { current ->
            current.copy(
                selectedServiceId = serviceId,
                fieldErrors = emptySet(),
                resultDisplay = ServiceResultDisplay.Idle,
            )
        }
    }

    fun onFieldValueChanged(key: String, value: String) {
        _uiState.update { current ->
            val updatedValues = current.fieldValues.toMutableMap().apply {
                put(key, value)
            }
            current.copy(
                fieldValues = updatedValues,
                fieldErrors = current.fieldErrors - key,
            )
        }
    }

    fun onTrackingCodeChanged(value: String) {
        _uiState.update {
            it.copy(
                trackingCodeInput = value,
                trackingCodeError = false,
            )
        }
    }

    fun submitServiceRequest() {
        val snapshot = _uiState.value
        if (snapshot.isSubmitting || snapshot.isCheckingStatus) return

        val spec = ConsularServiceCatalog.byId(snapshot.selectedServiceId)
        val allFields = ConsularServiceCatalog.commonApplicantFields + spec.extraFields
        val errors = mutableSetOf<String>()

        for (field in allFields) {
            val raw = snapshot.fieldValues[field.key].orEmpty().trim()
            if (field.required && raw.isEmpty()) {
                errors.add(field.key)
            } else if (field.fieldType == ConsularFieldType.PHONE && raw.isNotEmpty()) {
                if (InputValidator.validateIdentifier(raw) != null) {
                    errors.add(field.key)
                }
            }
        }

        if (errors.isNotEmpty()) {
            _uiState.update { it.copy(fieldErrors = errors) }
            return
        }

        val normalizedMobile = InputValidator.normalizeIdentifier(
            snapshot.fieldValues["mobile_number"].orEmpty(),
        )
        val detailsMap = spec.extraFields.associate { field ->
            field.key to InputValidator.normalizeDigits(
                snapshot.fieldValues[field.key].orEmpty().trim(),
            )
        }.filterValues { it.isNotEmpty() }

        val request = ConsularSubmissionRequest(
            serviceType = spec.id.name,
            applicantName = snapshot.fieldValues["full_name"].orEmpty().trim(),
            fatherName = snapshot.fieldValues["father_name"].orEmpty().trim(),
            documentNumber = InputValidator.normalizeDigits(
                snapshot.fieldValues["tazkira_number"].orEmpty().trim(),
            ),
            mobileNumber = normalizedMobile,
            missionLocation = snapshot.fieldValues["mission_location"].orEmpty().trim(),
            details = detailsMap,
        )

        _uiState.update { it.copy(isSubmitting = true, fieldErrors = emptySet()) }

        viewModelScope.launch {
            when (val outcome = repository.submitServiceApplication(request)) {
                is ConsularResultOutcome.ServerSuccess -> {
                    _uiState.update {
                        it.copy(
                            isSubmitting = false,
                            resultDisplay = ServiceResultDisplay.ServerResult(
                                trackingCode = outcome.result.trackingCode,
                                status = outcome.result.status,
                                message = outcome.result.resultMessage,
                                updatedAt = outcome.result.updatedAt,
                                officialPortalUrl = outcome.result.officialPortalUrl.ifBlank { spec.officialUrl },
                            ),
                        )
                    }
                }
                is ConsularResultOutcome.NotFound -> {
                    _uiState.update {
                        it.copy(
                            isSubmitting = false,
                            resultDisplay = ServiceResultDisplay.NotFound(
                                trackingCode = outcome.trackingCode,
                                officialPortalUrl = spec.officialUrl,
                            ),
                        )
                    }
                }
                ConsularResultOutcome.RateLimited -> {
                    _uiState.update {
                        it.copy(
                            isSubmitting = false,
                            resultDisplay = ServiceResultDisplay.RateLimited,
                        )
                    }
                }
                is ConsularResultOutcome.NetworkOrServerUnavailable -> {
                    _uiState.update {
                        it.copy(
                            isSubmitting = false,
                            resultDisplay = ServiceResultDisplay.ValidatedFallback(
                                isNetworkError = outcome.isNetworkError,
                                serviceId = spec.id,
                                submittedFields = outcome.submittedPayloadSummary,
                                officialPortalUrl = spec.officialUrl,
                            ),
                        )
                    }
                }
            }
        }
    }

    fun checkServiceResult() {
        val snapshot = _uiState.value
        if (snapshot.isSubmitting || snapshot.isCheckingStatus) return

        val cleanedCode = InputValidator.normalizeDigits(snapshot.trackingCodeInput.trim())
        if (cleanedCode.length < 4) {
            _uiState.update { it.copy(trackingCodeError = true) }
            return
        }

        val spec = ConsularServiceCatalog.byId(snapshot.selectedServiceId)
        _uiState.update { it.copy(isCheckingStatus = true, trackingCodeError = false) }

        viewModelScope.launch {
            when (val outcome = repository.checkTrackingResult(cleanedCode)) {
                is ConsularResultOutcome.ServerSuccess -> {
                    _uiState.update {
                        it.copy(
                            isCheckingStatus = false,
                            resultDisplay = ServiceResultDisplay.ServerResult(
                                trackingCode = outcome.result.trackingCode.ifBlank { cleanedCode },
                                status = outcome.result.status,
                                message = outcome.result.resultMessage,
                                updatedAt = outcome.result.updatedAt,
                                officialPortalUrl = outcome.result.officialPortalUrl.ifBlank { spec.officialUrl },
                            ),
                        )
                    }
                }
                is ConsularResultOutcome.NotFound -> {
                    _uiState.update {
                        it.copy(
                            isCheckingStatus = false,
                            resultDisplay = ServiceResultDisplay.NotFound(
                                trackingCode = cleanedCode,
                                officialPortalUrl = spec.officialUrl,
                            ),
                        )
                    }
                }
                ConsularResultOutcome.RateLimited -> {
                    _uiState.update {
                        it.copy(
                            isCheckingStatus = false,
                            resultDisplay = ServiceResultDisplay.RateLimited,
                        )
                    }
                }
                is ConsularResultOutcome.NetworkOrServerUnavailable -> {
                    _uiState.update {
                        it.copy(
                            isCheckingStatus = false,
                            resultDisplay = ServiceResultDisplay.ValidatedFallback(
                                isNetworkError = outcome.isNetworkError,
                                serviceId = spec.id,
                                submittedFields = mapOf("tracking_code" to cleanedCode),
                                officialPortalUrl = spec.officialUrl,
                            ),
                        )
                    }
                }
            }
        }
    }

    class Factory(
        private val repository: ConsularRepository,
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return ConsularServicesViewModel(repository) as T
        }
    }
}
