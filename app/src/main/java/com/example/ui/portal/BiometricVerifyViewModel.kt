package com.example.ui.portal

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.core.network.AcmsDomainResult
import com.example.localization.AcmsLanguage
import com.example.portal.PortalBusinessRules
import com.example.portal.PortalFeaturesRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/**
 * Strictly isolated state for `/requests/verification` (`sessionId`, `checkId`, `challengeToken`).
 * Never share identifiers with [V1BiometricFlowState].
 */
data class ServiceVerificationFlowState(
    val serviceId: String = "",
    val consentChecked: Boolean = false,
    val sessionId: String? = null,
    val expiresAt: String? = null,
    val activeFaceCheckId: String? = null,
    val activeFaceChallengeToken: String? = null,
    val activeFacePrompt: String? = null,
    val activeVoiceCheckId: String? = null,
    val activeVoiceChallengeToken: String? = null,
    val activeVoicePrompt: String? = null,
)

/**
 * Strictly isolated state for `/v1/biometric/challenges` (`biometricId` / `challengeId`).
 * Never share identifiers with [ServiceVerificationFlowState].
 */
data class V1BiometricFlowState(
    val requestIdInput: String = "",
    val consentChecked: Boolean = false,
    val biometricId: String? = null,
    val phrase: String? = null,
    val nonce: String? = null,
    val expiresAt: String? = null,
    val status: String? = null,
    val reason: String? = null,
    val statusChecksCount: Int = 0,
    val pollCapReached: Boolean = false,
    val challengeClosed: Boolean = false,
)

data class BiometricVerifyUiState(
    val language: AcmsLanguage = AcmsLanguage.DARI,
    val isSubmitting: Boolean = false,
    val serviceFlow: ServiceVerificationFlowState = ServiceVerificationFlowState(),
    val v1Flow: V1BiometricFlowState = V1BiometricFlowState(),
    val errorMessage: String? = null,
    val localErrorKey: String? = null,
)

class BiometricVerifyViewModel(
    private val repository: PortalFeaturesRepository,
    initialLanguage: AcmsLanguage = AcmsLanguage.DARI,
) : ViewModel() {

    private val _uiState = MutableStateFlow(BiometricVerifyUiState(language = initialLanguage))
    val uiState: StateFlow<BiometricVerifyUiState> = _uiState.asStateFlow()

    fun setLanguage(language: AcmsLanguage) {
        _uiState.update { it.copy(language = language) }
    }

    fun prefillForCase(requestId: String?, serviceId: String?) {
        _uiState.update {
            it.copy(
                serviceFlow = it.serviceFlow.copy(serviceId = serviceId?.takeIf { s -> s.isNotBlank() } ?: it.serviceFlow.serviceId),
                v1Flow = it.v1Flow.copy(requestIdInput = requestId?.takeIf { r -> r.isNotBlank() } ?: it.v1Flow.requestIdInput),
                errorMessage = null,
                localErrorKey = null,
            )
        }
    }

    fun onServiceVerifyInputsChanged(serviceId: String? = null, consent: Boolean? = null) {
        _uiState.update {
            it.copy(
                serviceFlow = it.serviceFlow.copy(
                    serviceId = serviceId ?: it.serviceFlow.serviceId,
                    consentChecked = consent ?: it.serviceFlow.consentChecked,
                ),
                localErrorKey = null,
            )
        }
    }

    fun startServiceVerificationSession() {
        val sf = _uiState.value.serviceFlow
        if (!sf.consentChecked || sf.serviceId.isBlank() || _uiState.value.isSubmitting) {
            _uiState.update { it.copy(localErrorKey = "invalid_biometric_input") }
            return
        }
        viewModelScope.launch {
            _uiState.update { it.copy(isSubmitting = true, errorMessage = null, localErrorKey = null) }
            when (val res = repository.startServiceVerificationSession(sf.serviceId.trim(), true)) {
                is AcmsDomainResult.Success -> _uiState.update {
                    it.copy(
                        isSubmitting = false,
                        serviceFlow = it.serviceFlow.copy(
                            sessionId = res.data.sessionId,
                            expiresAt = res.data.expiresAt,
                            activeFaceCheckId = null,
                            activeFaceChallengeToken = null,
                            activeVoiceCheckId = null,
                            activeVoiceChallengeToken = null,
                        ),
                    )
                }
                else -> handleFailure(res)
            }
        }
    }

    fun issueServiceChallenge(kind: String) {
        val sessionId = _uiState.value.serviceFlow.sessionId ?: return
        if (_uiState.value.isSubmitting) return
        val normalizedKind = kind.trim().uppercase()
        viewModelScope.launch {
            _uiState.update { it.copy(isSubmitting = true, errorMessage = null) }
            when (val res = repository.issueServiceVerificationChallenge(sessionId, normalizedKind)) {
                is AcmsDomainResult.Success -> _uiState.update { state ->
                    val updated = if (normalizedKind == "VOICE") {
                        state.serviceFlow.copy(
                            activeVoiceCheckId = res.data.checkId,
                            activeVoiceChallengeToken = res.data.challengeToken,
                            activeVoicePrompt = res.data.prompt,
                        )
                    } else {
                        state.serviceFlow.copy(
                            activeFaceCheckId = res.data.checkId,
                            activeFaceChallengeToken = res.data.challengeToken,
                            activeFacePrompt = res.data.prompt,
                        )
                    }
                    state.copy(isSubmitting = false, serviceFlow = updated)
                }
                else -> handleFailure(res)
            }
        }
    }

    fun onV1InputsChanged(requestId: String? = null, consent: Boolean? = null) {
        _uiState.update {
            it.copy(
                v1Flow = it.v1Flow.copy(
                    requestIdInput = requestId ?: it.v1Flow.requestIdInput,
                    consentChecked = consent ?: it.v1Flow.consentChecked,
                ),
                localErrorKey = null,
            )
        }
    }

    fun createV1Challenge(purpose: String) {
        val v1 = _uiState.value.v1Flow
        if (!v1.consentChecked || _uiState.value.isSubmitting) {
            _uiState.update { it.copy(localErrorKey = "invalid_biometric_input") }
            return
        }
        if (purpose.equals("request", ignoreCase = true) && v1.requestIdInput.isBlank()) {
            _uiState.update { it.copy(localErrorKey = "invalid_biometric_input") }
            return
        }
        viewModelScope.launch {
            _uiState.update { it.copy(isSubmitting = true, errorMessage = null, localErrorKey = null) }
            when (val res = repository.createV1BiometricChallenge(purpose, true, v1.requestIdInput.takeIf { purpose == "request" })) {
                is AcmsDomainResult.Success -> _uiState.update {
                    it.copy(
                        isSubmitting = false,
                        v1Flow = it.v1Flow.copy(
                            biometricId = res.data.challengeId,
                            phrase = res.data.phrase,
                            nonce = res.data.nonce,
                            expiresAt = res.data.expiresAt,
                            status = "created",
                            reason = null,
                            statusChecksCount = 0,
                            pollCapReached = false,
                            challengeClosed = false,
                        ),
                    )
                }
                else -> handleFailure(res)
            }
        }
    }

    fun uploadV1Face(bytes: ByteArray, fileName: String = "face.jpg") {
        val biometricId = _uiState.value.v1Flow.biometricId ?: return
        if (_uiState.value.v1Flow.challengeClosed || _uiState.value.isSubmitting) return
        if (!PortalBusinessRules.isValidV1FaceUpload(bytes)) {
            _uiState.update { it.copy(localErrorKey = "invalid_upload_file") }
            return
        }
        viewModelScope.launch {
            _uiState.update { it.copy(isSubmitting = true, errorMessage = null, localErrorKey = null) }
            when (val res = repository.uploadV1Face(biometricId, bytes, fileName)) {
                is AcmsDomainResult.Success -> applyV1StatusResponse(res.data.status, res.data.reason, incrementCheck = false)
                else -> handleFailure(res)
            }
        }
    }

    fun uploadV1Phrase(bytes: ByteArray, fileName: String = "phrase.m4a") {
        val biometricId = _uiState.value.v1Flow.biometricId ?: return
        if (_uiState.value.v1Flow.challengeClosed || _uiState.value.isSubmitting) return
        if (!PortalBusinessRules.isValidV1PhraseUpload(bytes)) {
            _uiState.update { it.copy(localErrorKey = "invalid_upload_file") }
            return
        }
        viewModelScope.launch {
            _uiState.update { it.copy(isSubmitting = true, errorMessage = null, localErrorKey = null) }
            when (val res = repository.uploadV1Phrase(biometricId, bytes, fileName)) {
                is AcmsDomainResult.Success -> applyV1StatusResponse(res.data.status, res.data.reason, incrementCheck = false)
                else -> handleFailure(res)
            }
        }
    }

    fun checkV1Status() {
        val v1 = _uiState.value.v1Flow
        val biometricId = v1.biometricId ?: return
        if (v1.challengeClosed || _uiState.value.isSubmitting) return
        if (v1.statusChecksCount >= PortalBusinessRules.MAX_BIOMETRIC_STATUS_CHECKS) {
            _uiState.update { it.copy(v1Flow = it.v1Flow.copy(pollCapReached = true)) }
            return
        }
        viewModelScope.launch {
            _uiState.update { it.copy(isSubmitting = true, errorMessage = null, localErrorKey = null) }
            when (val res = repository.checkV1BiometricStatus(biometricId)) {
                is AcmsDomainResult.Success -> applyV1StatusResponse(res.data.status, res.data.reason, incrementCheck = true)
                else -> handleFailure(res)
            }
        }
    }

    private fun applyV1StatusResponse(status: String, reason: String?, incrementCheck: Boolean) {
        val expiredClosed = status.equals("failed", true) && reason.equals("expired", true)
        _uiState.update { state ->
            val nextCount = if (incrementCheck) state.v1Flow.statusChecksCount + 1 else state.v1Flow.statusChecksCount
            state.copy(
                isSubmitting = false,
                v1Flow = state.v1Flow.copy(
                    status = status,
                    reason = reason,
                    statusChecksCount = nextCount,
                    pollCapReached = nextCount >= PortalBusinessRules.MAX_BIOMETRIC_STATUS_CHECKS,
                    challengeClosed = expiredClosed,
                ),
            )
        }
    }

    private fun handleFailure(result: AcmsDomainResult<*>) {
        when (result) {
            is AcmsDomainResult.ApiError -> _uiState.update {
                it.copy(isSubmitting = false, errorMessage = result.envelope.firstDisplayMessage())
            }
            AcmsDomainResult.NetworkUnavailable,
            AcmsDomainResult.Timeout -> _uiState.update {
                it.copy(isSubmitting = false, localErrorKey = "network_unavailable")
            }
            AcmsDomainResult.Unconfigured,
            AcmsDomainResult.UnknownError -> _uiState.update {
                it.copy(isSubmitting = false, localErrorKey = "server_unavailable")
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
            BiometricVerifyViewModel(repository, initialLanguage) as T
    }
}
