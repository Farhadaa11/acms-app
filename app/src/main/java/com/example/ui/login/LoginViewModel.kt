package com.example.ui.login

import androidx.compose.runtime.Immutable
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.auth.AcmsAuthRepository
import com.example.auth.AcmsBackendErrorCode
import com.example.auth.AuthOutcome
import com.example.auth.CurrentUserOutcome
import com.example.auth.IdentifierValidationError
import com.example.auth.InputValidator
import com.example.auth.MobileDeviceDto
import com.example.auth.PasswordValidationError
import com.example.auth.RecoveryChannel
import com.example.auth.RecoveryResetOutcome
import com.example.auth.RecoveryStartOutcome
import com.example.auth.RecoveryVerifyOutcome
import com.example.auth.SessionStorage
import com.example.auth.UserSession
import com.example.core.network.AcmsDomainResult
import com.example.core.session.SessionManager
import com.example.data.repository.MobileHealthStatus
import com.example.data.repository.SystemHealthRepository
import com.example.localization.AcmsLanguage
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

enum class AuthTab {
    LOGIN,
    REGISTER,
}

enum class PasswordRecoveryStep {
    START,
    VERIFY_CODE,
    RESET_PASSWORD,
    COMPLETED,
}

enum class AuthUiError {
    BAD_REQUEST,
    INVALID_CREDENTIALS,
    ACCOUNT_LOCKED,
    RATE_LIMITED,
    ROLE_NOT_ALLOWED,
    MFA_INVALID,
    MFA_CHALLENGE_EXPIRED,
    INVALID_TOKEN,
    MFA_SETUP_REQUIRED,
    MFA_DELIVERY_FAILED,
    FACE_ENROLL_REQUIRED,
    REGISTRATION_CONTRACT_PENDING,
    NETWORK_UNAVAILABLE,
    SERVER_UNAVAILABLE,
}

@Immutable
data class MfaChallengeUiState(
    val challengeId: String,
    val code: String = "",
    val codeError: Boolean = false,
    val requestId: String? = null,
)

@Immutable
data class PasswordRecoveryUiState(
    val step: PasswordRecoveryStep = PasswordRecoveryStep.START,
    val identifier: String = "",
    val channel: RecoveryChannel = RecoveryChannel.EMAIL,
    val identifierError: IdentifierValidationError? = null,
    val challengeId: String = "",
    val code: String = "",
    val codeError: Boolean = false,
    val resetToken: String = "",
    val newPassword: String = "",
    val confirmPassword: String = "",
    val newPasswordError: PasswordValidationError? = null,
    val isSubmitting: Boolean = false,
    val error: AuthUiError? = null,
    val serverErrorMessage: String? = null,
    val retryAfterSeconds: Long? = null,
)

@Immutable
data class DevicesUiState(
    val devices: List<MobileDeviceDto> = emptyList(),
    val isLoading: Boolean = false,
    val revokingDeviceId: String? = null,
    val error: AuthUiError? = null,
)

@Immutable
data class PhoneVerificationUiState(
    val challengeId: String? = null,
    val code: String = "",
    val codeError: Boolean = false,
    val alreadyVerified: Boolean = false,
    val verifiedSuccess: Boolean = false,
    val isSubmitting: Boolean = false,
    val error: AuthUiError? = null,
)

@Immutable
data class LoginUiState(
    val language: AcmsLanguage = AcmsLanguage.DARI,
    val activeTab: AuthTab = AuthTab.LOGIN,
    val identifier: String = "",
    val password: String = "",
    val passwordVisible: Boolean = false,
    val rememberMe: Boolean = false,
    val isSubmitting: Boolean = false,
    val identifierError: IdentifierValidationError? = null,
    val passwordError: PasswordValidationError? = null,
    val authError: AuthUiError? = null,
    val authErrorDetail: String? = null,
    val authRequestId: String? = null,
    val authRetryAfterSeconds: Long? = null,
    val session: UserSession? = null,
    val mfaChallenge: MfaChallengeUiState? = null,
    val recovery: PasswordRecoveryUiState = PasswordRecoveryUiState(),
    val devicesState: DevicesUiState = DevicesUiState(),
    val phoneVerification: PhoneVerificationUiState = PhoneVerificationUiState(),
    val serverHealthStatus: MobileHealthStatus = MobileHealthStatus.Idle,
    val isRefreshingProfile: Boolean = false,
)

class LoginViewModel(
    private val authRepository: AcmsAuthRepository,
    private val sessionStorage: SessionStorage,
    private val systemHealthRepository: SystemHealthRepository? = null,
    private val sessionManager: SessionManager? = null,
) : ViewModel() {

    private val _uiState = MutableStateFlow(LoginUiState())
    val uiState: StateFlow<LoginUiState> = _uiState.asStateFlow()

    init {
        viewModelScope.launch {
            val prefs = sessionStorage.preferencesFlow.first()
            com.example.localization.RequestLocale.current = prefs.language
            val restoredSession = authRepository.restoreValidSession()
            _uiState.update { current ->
                current.copy(
                    language = prefs.language,
                    rememberMe = prefs.rememberMe,
                    identifier = if (current.identifier.isEmpty() && prefs.rememberMe) {
                        prefs.rememberedIdentifier
                    } else {
                        current.identifier
                    },
                    session = restoredSession,
                )
            }
        }
        if (sessionManager != null) {
            viewModelScope.launch {
                var hadSession = _uiState.value.session != null
                sessionManager.currentSession.collect { managedSession ->
                    if (managedSession != null) {
                        hadSession = true
                        _uiState.update { it.copy(session = managedSession) }
                    } else if (hadSession) {
                        hadSession = false
                        _uiState.update {
                            it.copy(
                                session = null,
                                mfaChallenge = null,
                            )
                        }
                    }
                }
            }
        }
        if (systemHealthRepository != null) {
            refreshServerHealth()
        }
    }

    fun refreshServerHealth() {
        val healthRepo = systemHealthRepository ?: return
        if (_uiState.value.serverHealthStatus is MobileHealthStatus.Checking) return
        _uiState.update { it.copy(serverHealthStatus = MobileHealthStatus.Checking) }
        viewModelScope.launch {
            val status = healthRepo.checkMobileHealth()
            _uiState.update { it.copy(serverHealthStatus = status) }
        }
    }

    fun selectLanguage(language: AcmsLanguage) {
        com.example.localization.RequestLocale.current = language
        _uiState.update { it.copy(language = language) }
        viewModelScope.launch {
            sessionStorage.saveLanguage(language)
        }
    }

    fun selectTab(tab: AuthTab) {
        _uiState.update {
            it.copy(
                activeTab = tab,
                authError = null,
                authErrorDetail = null,
                authRequestId = null,
                authRetryAfterSeconds = null,
                identifierError = null,
                passwordError = null,
                mfaChallenge = null,
            )
        }
    }

    fun onIdentifierChanged(value: String) {
        _uiState.update {
            it.copy(
                identifier = value,
                identifierError = null,
                authError = null,
                authErrorDetail = null,
                authRequestId = null,
                authRetryAfterSeconds = null,
            )
        }
    }

    fun onPasswordChanged(value: String) {
        _uiState.update {
            it.copy(
                password = value,
                passwordError = null,
                authError = null,
                authErrorDetail = null,
                authRequestId = null,
                authRetryAfterSeconds = null,
            )
        }
    }

    fun togglePasswordVisibility() {
        _uiState.update { it.copy(passwordVisible = !it.passwordVisible) }
    }

    fun onRememberMeChanged(enabled: Boolean) {
        val currentIdentifier = _uiState.value.identifier
        _uiState.update { it.copy(rememberMe = enabled) }
        viewModelScope.launch {
            sessionStorage.saveRememberMe(enabled, currentIdentifier)
        }
    }

    fun submitLogin() {
        val snapshot = _uiState.value
        if (snapshot.isSubmitting) return

        val idErr = InputValidator.validateLoginUsername(snapshot.identifier)
        val pwErr = InputValidator.validatePassword(snapshot.password)
        if (idErr != null || pwErr != null) {
            _uiState.update {
                it.copy(
                    identifierError = idErr,
                    passwordError = pwErr,
                    authError = null,
                    authErrorDetail = null,
                    authRequestId = null,
                    authRetryAfterSeconds = null,
                )
            }
            return
        }

        _uiState.update {
            it.copy(
                isSubmitting = true,
                identifierError = null,
                passwordError = null,
                authError = null,
                authErrorDetail = null,
                authRequestId = null,
                authRetryAfterSeconds = null,
            )
        }

        viewModelScope.launch {
            val outcome = authRepository.login(
                identifier = snapshot.identifier,
                password = snapshot.password,
                rememberMe = snapshot.rememberMe,
            )
            applyAuthOutcome(outcome)
        }
    }

    fun onMfaCodeChanged(value: String) {
        _uiState.update { current ->
            val mfa = current.mfaChallenge ?: return@update current
            current.copy(
                mfaChallenge = mfa.copy(code = value, codeError = false),
                authError = null,
                authErrorDetail = null,
                authRetryAfterSeconds = null,
            )
        }
    }

    fun submitMfaVerification() {
        val snapshot = _uiState.value
        val mfa = snapshot.mfaChallenge ?: return
        if (snapshot.isSubmitting) return

        if (!InputValidator.isValidMfaCode(mfa.code)) {
            _uiState.update {
                it.copy(
                    mfaChallenge = mfa.copy(codeError = true),
                    authError = null,
                )
            }
            return
        }

        _uiState.update {
            it.copy(
                isSubmitting = true,
                mfaChallenge = mfa.copy(codeError = false),
                authError = null,
                authErrorDetail = null,
                authRetryAfterSeconds = null,
            )
        }

        viewModelScope.launch {
            val outcome = authRepository.verifyMfa(
                challengeId = mfa.challengeId,
                code = mfa.code,
                rememberIdentifier = snapshot.identifier,
                rememberMe = snapshot.rememberMe,
            )
            applyAuthOutcome(outcome)
        }
    }

    fun cancelAuthChallenge() {
        _uiState.update {
            it.copy(
                mfaChallenge = null,
                authError = null,
                authErrorDetail = null,
                authRequestId = null,
                authRetryAfterSeconds = null,
                isSubmitting = false,
            )
        }
    }

    private fun applyAuthOutcome(outcome: AuthOutcome) {
        when (outcome) {
            is AuthOutcome.Success -> {
                _uiState.update {
                    it.copy(
                        isSubmitting = false,
                        password = "",
                        passwordVisible = false,
                        authError = null,
                        authErrorDetail = null,
                        authRequestId = null,
                        authRetryAfterSeconds = null,
                        mfaChallenge = null,
                        session = outcome.session,
                    )
                }
            }
            is AuthOutcome.MfaRequired -> {
                _uiState.update {
                    it.copy(
                        isSubmitting = false,
                        password = "",
                        passwordVisible = false,
                        authError = null,
                        authErrorDetail = null,
                        authRequestId = outcome.requestId,
                        authRetryAfterSeconds = null,
                        mfaChallenge = MfaChallengeUiState(
                            challengeId = outcome.challengeId,
                            requestId = outcome.requestId,
                        ),
                    )
                }
            }
            is AuthOutcome.BackendError -> {
                val mappedError = mapBackendErrorCode(outcome.code)
                val clearExpiredChallenge =
                    outcome.code == AcmsBackendErrorCode.MFA_CHALLENGE_EXPIRED
                _uiState.update {
                    it.copy(
                        isSubmitting = false,
                        authError = mappedError,
                        authErrorDetail = outcome.message,
                        authRequestId = outcome.requestId,
                        authRetryAfterSeconds = outcome.retryAfterSeconds,
                        mfaChallenge = if (clearExpiredChallenge) null else it.mfaChallenge,
                    )
                }
            }
            AuthOutcome.NetworkUnavailable -> {
                _uiState.update {
                    it.copy(
                        isSubmitting = false,
                        authError = AuthUiError.NETWORK_UNAVAILABLE,
                    )
                }
            }
            AuthOutcome.ServerUnavailable -> {
                _uiState.update {
                    it.copy(
                        isSubmitting = false,
                        authError = AuthUiError.SERVER_UNAVAILABLE,
                    )
                }
            }
            AuthOutcome.DuplicateIgnored -> {
                _uiState.update { it.copy(isSubmitting = false) }
            }
        }
    }

    fun refreshCurrentUser() {
        if (_uiState.value.isRefreshingProfile) return
        _uiState.update { it.copy(isRefreshingProfile = true) }
        viewModelScope.launch {
            when (val result = authRepository.fetchCurrentUser()) {
                is CurrentUserOutcome.Authenticated -> {
                    _uiState.update {
                        it.copy(
                            isRefreshingProfile = false,
                            session = result.session,
                        )
                    }
                }
                CurrentUserOutcome.Unauthenticated,
                CurrentUserOutcome.RoleNotAllowed -> {
                    _uiState.update {
                        it.copy(
                            isRefreshingProfile = false,
                            session = null,
                            authError = if (result is CurrentUserOutcome.RoleNotAllowed) {
                                AuthUiError.ROLE_NOT_ALLOWED
                            } else {
                                AuthUiError.INVALID_TOKEN
                            },
                        )
                    }
                }
                CurrentUserOutcome.NetworkUnavailable,
                CurrentUserOutcome.ServerUnavailable -> {
                    _uiState.update { it.copy(isRefreshingProfile = false) }
                }
            }
        }
    }

    // ---- 3-Step Password Recovery ----

    fun prepareForgotPassword() {
        _uiState.update {
            it.copy(
                recovery = PasswordRecoveryUiState(
                    identifier = it.identifier,
                ),
            )
        }
    }

    fun onForgotIdentifierChanged(value: String) {
        _uiState.update {
            it.copy(
                recovery = it.recovery.copy(
                    identifier = value,
                    identifierError = null,
                    error = null,
                    serverErrorMessage = null,
                ),
            )
        }
    }

    fun onRecoveryChannelSelected(channel: RecoveryChannel) {
        _uiState.update {
            it.copy(
                recovery = it.recovery.copy(
                    channel = channel,
                    error = null,
                    serverErrorMessage = null,
                ),
            )
        }
    }

    fun submitRecoveryStart() {
        val rec = _uiState.value.recovery
        if (rec.isSubmitting) return

        val idErr = InputValidator.validateLoginUsername(rec.identifier)
        if (idErr != null) {
            _uiState.update {
                it.copy(recovery = rec.copy(identifierError = idErr, error = null))
            }
            return
        }

        _uiState.update {
            it.copy(
                recovery = rec.copy(
                    isSubmitting = true,
                    identifierError = null,
                    error = null,
                    serverErrorMessage = null,
                    retryAfterSeconds = null,
                ),
            )
        }
        viewModelScope.launch {
            when (val res = authRepository.startPasswordRecovery(rec.identifier, rec.channel)) {
                is RecoveryStartOutcome.ChallengeIssued -> {
                    _uiState.update { state ->
                        val nextChallenge = res.challengeId.orEmpty()
                        state.copy(
                            recovery = state.recovery.copy(
                                isSubmitting = false,
                                challengeId = nextChallenge,
                                step = if (nextChallenge.isNotBlank()) {
                                    PasswordRecoveryStep.VERIFY_CODE
                                } else {
                                    PasswordRecoveryStep.START
                                },
                            ),
                        )
                    }
                }
                is RecoveryStartOutcome.Error -> {
                    val code = AcmsBackendErrorCode.parse(res.envelope.code, res.envelope.httpStatus)
                    _uiState.update { state ->
                        state.copy(
                            recovery = state.recovery.copy(
                                isSubmitting = false,
                                error = mapBackendErrorCode(code),
                                serverErrorMessage = res.envelope.firstDisplayMessage(),
                                retryAfterSeconds = res.envelope.retryAfterSeconds,
                            ),
                        )
                    }
                }
                RecoveryStartOutcome.NetworkUnavailable -> {
                    _uiState.update { state ->
                        state.copy(
                            recovery = state.recovery.copy(
                                isSubmitting = false,
                                error = AuthUiError.NETWORK_UNAVAILABLE,
                            ),
                        )
                    }
                }
                RecoveryStartOutcome.ServerUnavailable -> {
                    _uiState.update { state ->
                        state.copy(
                            recovery = state.recovery.copy(
                                isSubmitting = false,
                                error = AuthUiError.SERVER_UNAVAILABLE,
                            ),
                        )
                    }
                }
                RecoveryStartOutcome.DuplicateIgnored -> {
                    _uiState.update { state ->
                        state.copy(recovery = state.recovery.copy(isSubmitting = false))
                    }
                }
            }
        }
    }

    fun onRecoveryCodeChanged(value: String) {
        _uiState.update {
            it.copy(
                recovery = it.recovery.copy(
                    code = value,
                    codeError = false,
                    error = null,
                    serverErrorMessage = null,
                ),
            )
        }
    }

    fun submitRecoveryCodeVerification() {
        val rec = _uiState.value.recovery
        if (rec.isSubmitting) return

        if (!InputValidator.isValidSixDigitOtp(rec.code)) {
            _uiState.update {
                it.copy(recovery = rec.copy(codeError = true, error = null))
            }
            return
        }

        _uiState.update {
            it.copy(
                recovery = rec.copy(
                    isSubmitting = true,
                    codeError = false,
                    error = null,
                    serverErrorMessage = null,
                ),
            )
        }
        viewModelScope.launch {
            when (val res = authRepository.verifyPasswordRecovery(rec.challengeId, rec.code)) {
                is RecoveryVerifyOutcome.Verified -> {
                    _uiState.update { state ->
                        state.copy(
                            recovery = state.recovery.copy(
                                isSubmitting = false,
                                resetToken = res.resetToken,
                                step = PasswordRecoveryStep.RESET_PASSWORD,
                            ),
                        )
                    }
                }
                is RecoveryVerifyOutcome.Error -> {
                    val code = AcmsBackendErrorCode.parse(res.envelope.code, res.envelope.httpStatus)
                    _uiState.update { state ->
                        state.copy(
                            recovery = state.recovery.copy(
                                isSubmitting = false,
                                error = mapBackendErrorCode(code),
                                serverErrorMessage = res.envelope.firstDisplayMessage(),
                                retryAfterSeconds = res.envelope.retryAfterSeconds,
                            ),
                        )
                    }
                }
                RecoveryVerifyOutcome.NetworkUnavailable -> {
                    _uiState.update { state ->
                        state.copy(
                            recovery = state.recovery.copy(
                                isSubmitting = false,
                                error = AuthUiError.NETWORK_UNAVAILABLE,
                            ),
                        )
                    }
                }
                RecoveryVerifyOutcome.ServerUnavailable -> {
                    _uiState.update { state ->
                        state.copy(
                            recovery = state.recovery.copy(
                                isSubmitting = false,
                                error = AuthUiError.SERVER_UNAVAILABLE,
                            ),
                        )
                    }
                }
                RecoveryVerifyOutcome.DuplicateIgnored -> {
                    _uiState.update { state ->
                        state.copy(recovery = state.recovery.copy(isSubmitting = false))
                    }
                }
            }
        }
    }

    fun onRecoveryNewPasswordChanged(value: String) {
        _uiState.update {
            it.copy(
                recovery = it.recovery.copy(
                    newPassword = value,
                    newPasswordError = null,
                    error = null,
                    serverErrorMessage = null,
                ),
            )
        }
    }

    fun onRecoveryConfirmPasswordChanged(value: String) {
        _uiState.update {
            it.copy(
                recovery = it.recovery.copy(
                    confirmPassword = value,
                    newPasswordError = null,
                    error = null,
                    serverErrorMessage = null,
                ),
            )
        }
    }

    fun submitRecoveryPasswordReset() {
        val rec = _uiState.value.recovery
        if (rec.isSubmitting) return

        val pwErr = InputValidator.validateStrongRecoveryPassword(rec.newPassword)
            ?: if (rec.newPassword != rec.confirmPassword) PasswordValidationError.MISMATCH else null
        if (pwErr != null) {
            _uiState.update {
                it.copy(recovery = rec.copy(newPasswordError = pwErr))
            }
            return
        }

        _uiState.update {
            it.copy(
                recovery = rec.copy(
                    isSubmitting = true,
                    newPasswordError = null,
                    error = null,
                    serverErrorMessage = null,
                ),
            )
        }
        viewModelScope.launch {
            when (
                val res = authRepository.resetPasswordWithToken(
                    resetToken = rec.resetToken,
                    password = rec.newPassword,
                    confirmPassword = rec.confirmPassword,
                )
            ) {
                RecoveryResetOutcome.Success -> {
                    _uiState.update { state ->
                        state.copy(
                            recovery = state.recovery.copy(
                                isSubmitting = false,
                                newPassword = "",
                                confirmPassword = "",
                                resetToken = "",
                                code = "",
                                step = PasswordRecoveryStep.COMPLETED,
                            ),
                        )
                    }
                }
                is RecoveryResetOutcome.Error -> {
                    val code = AcmsBackendErrorCode.parse(res.envelope.code, res.envelope.httpStatus)
                    _uiState.update { state ->
                        state.copy(
                            recovery = state.recovery.copy(
                                isSubmitting = false,
                                error = mapBackendErrorCode(code),
                                serverErrorMessage = res.envelope.firstDisplayMessage(),
                            ),
                        )
                    }
                }
                RecoveryResetOutcome.NetworkUnavailable -> {
                    _uiState.update { state ->
                        state.copy(
                            recovery = state.recovery.copy(
                                isSubmitting = false,
                                error = AuthUiError.NETWORK_UNAVAILABLE,
                            ),
                        )
                    }
                }
                RecoveryResetOutcome.ServerUnavailable -> {
                    _uiState.update { state ->
                        state.copy(
                            recovery = state.recovery.copy(
                                isSubmitting = false,
                                error = AuthUiError.SERVER_UNAVAILABLE,
                            ),
                        )
                    }
                }
                RecoveryResetOutcome.DuplicateIgnored -> {
                    _uiState.update { state ->
                        state.copy(recovery = state.recovery.copy(isSubmitting = false))
                    }
                }
            }
        }
    }

    // ---- Connected Devices & Phone Verification ----

    fun loadDevices() {
        if (_uiState.value.devicesState.isLoading) return
        _uiState.update {
            it.copy(devicesState = it.devicesState.copy(isLoading = true, error = null))
        }
        viewModelScope.launch {
            when (val res = authRepository.listDevices()) {
                is AcmsDomainResult.Success -> {
                    _uiState.update {
                        it.copy(
                            devicesState = DevicesUiState(
                                devices = res.data,
                                isLoading = false,
                            ),
                        )
                    }
                }
                is AcmsDomainResult.ApiError -> {
                    val code = AcmsBackendErrorCode.parse(res.envelope.code, res.envelope.httpStatus)
                    _uiState.update {
                        it.copy(
                            devicesState = it.devicesState.copy(
                                isLoading = false,
                                error = mapBackendErrorCode(code),
                            ),
                        )
                    }
                }
                AcmsDomainResult.NetworkUnavailable,
                AcmsDomainResult.Timeout -> {
                    _uiState.update {
                        it.copy(
                            devicesState = it.devicesState.copy(
                                isLoading = false,
                                error = AuthUiError.NETWORK_UNAVAILABLE,
                            ),
                        )
                    }
                }
                AcmsDomainResult.Unconfigured,
                AcmsDomainResult.UnknownError -> {
                    _uiState.update {
                        it.copy(
                            devicesState = it.devicesState.copy(
                                isLoading = false,
                                error = AuthUiError.SERVER_UNAVAILABLE,
                            ),
                        )
                    }
                }
            }
        }
    }

    fun revokeDevice(deviceId: String) {
        if (_uiState.value.devicesState.revokingDeviceId != null) return
        _uiState.update {
            it.copy(devicesState = it.devicesState.copy(revokingDeviceId = deviceId, error = null))
        }
        viewModelScope.launch {
            when (val res = authRepository.revokeDevice(deviceId)) {
                is AcmsDomainResult.Success -> {
                    _uiState.update {
                        it.copy(devicesState = it.devicesState.copy(revokingDeviceId = null))
                    }
                    loadDevices()
                }
                is AcmsDomainResult.ApiError -> {
                    val code = AcmsBackendErrorCode.parse(res.envelope.code, res.envelope.httpStatus)
                    _uiState.update {
                        it.copy(
                            devicesState = it.devicesState.copy(
                                revokingDeviceId = null,
                                error = mapBackendErrorCode(code),
                            ),
                        )
                    }
                }
                AcmsDomainResult.NetworkUnavailable,
                AcmsDomainResult.Timeout -> {
                    _uiState.update {
                        it.copy(
                            devicesState = it.devicesState.copy(
                                revokingDeviceId = null,
                                error = AuthUiError.NETWORK_UNAVAILABLE,
                            ),
                        )
                    }
                }
                else -> {
                    _uiState.update {
                        it.copy(
                            devicesState = it.devicesState.copy(
                                revokingDeviceId = null,
                                error = AuthUiError.SERVER_UNAVAILABLE,
                            ),
                        )
                    }
                }
            }
        }
    }

    fun startPhoneVerification() {
        val current = _uiState.value.phoneVerification
        if (current.isSubmitting) return
        _uiState.update {
            it.copy(
                phoneVerification = current.copy(
                    isSubmitting = true,
                    error = null,
                    verifiedSuccess = false,
                ),
            )
        }
        viewModelScope.launch {
            when (val res = authRepository.startPhoneVerification()) {
                is AcmsDomainResult.Success -> {
                    _uiState.update { state ->
                        state.copy(
                            phoneVerification = state.phoneVerification.copy(
                                isSubmitting = false,
                                alreadyVerified = res.data.alreadyVerified,
                                challengeId = res.data.challengeId,
                            ),
                        )
                    }
                }
                is AcmsDomainResult.ApiError -> {
                    val code = AcmsBackendErrorCode.parse(res.envelope.code, res.envelope.httpStatus)
                    _uiState.update { state ->
                        state.copy(
                            phoneVerification = state.phoneVerification.copy(
                                isSubmitting = false,
                                error = mapBackendErrorCode(code),
                            ),
                        )
                    }
                }
                AcmsDomainResult.NetworkUnavailable,
                AcmsDomainResult.Timeout -> {
                    _uiState.update { state ->
                        state.copy(
                            phoneVerification = state.phoneVerification.copy(
                                isSubmitting = false,
                                error = AuthUiError.NETWORK_UNAVAILABLE,
                            ),
                        )
                    }
                }
                else -> {
                    _uiState.update { state ->
                        state.copy(
                            phoneVerification = state.phoneVerification.copy(
                                isSubmitting = false,
                                error = AuthUiError.SERVER_UNAVAILABLE,
                            ),
                        )
                    }
                }
            }
        }
    }

    fun onPhoneVerificationCodeChanged(value: String) {
        _uiState.update {
            it.copy(
                phoneVerification = it.phoneVerification.copy(
                    code = value,
                    codeError = false,
                    error = null,
                ),
            )
        }
    }

    fun submitPhoneVerificationCode() {
        val pv = _uiState.value.phoneVerification
        val challengeId = pv.challengeId?.trim().orEmpty()
        if (pv.isSubmitting || challengeId.isEmpty()) return

        if (!InputValidator.isValidSixDigitOtp(pv.code)) {
            _uiState.update {
                it.copy(phoneVerification = pv.copy(codeError = true))
            }
            return
        }

        _uiState.update {
            it.copy(phoneVerification = pv.copy(isSubmitting = true, codeError = false, error = null))
        }
        viewModelScope.launch {
            when (val res = authRepository.verifyPhone(challengeId, pv.code)) {
                is AcmsDomainResult.Success -> {
                    _uiState.update { state ->
                        state.copy(
                            phoneVerification = state.phoneVerification.copy(
                                isSubmitting = false,
                                verifiedSuccess = res.data.ok,
                                code = "",
                                challengeId = null,
                            ),
                        )
                    }
                }
                is AcmsDomainResult.ApiError -> {
                    val code = AcmsBackendErrorCode.parse(res.envelope.code, res.envelope.httpStatus)
                    _uiState.update { state ->
                        state.copy(
                            phoneVerification = state.phoneVerification.copy(
                                isSubmitting = false,
                                error = mapBackendErrorCode(code),
                            ),
                        )
                    }
                }
                AcmsDomainResult.NetworkUnavailable,
                AcmsDomainResult.Timeout -> {
                    _uiState.update { state ->
                        state.copy(
                            phoneVerification = state.phoneVerification.copy(
                                isSubmitting = false,
                                error = AuthUiError.NETWORK_UNAVAILABLE,
                            ),
                        )
                    }
                }
                else -> {
                    _uiState.update { state ->
                        state.copy(
                            phoneVerification = state.phoneVerification.copy(
                                isSubmitting = false,
                                error = AuthUiError.SERVER_UNAVAILABLE,
                            ),
                        )
                    }
                }
            }
        }
    }

    fun logout() {
        viewModelScope.launch {
            authRepository.logout()
            _uiState.update {
                it.copy(
                    session = null,
                    password = "",
                    passwordVisible = false,
                    mfaChallenge = null,
                    authError = null,
                    authErrorDetail = null,
                    authRequestId = null,
                    authRetryAfterSeconds = null,
                    devicesState = DevicesUiState(),
                    phoneVerification = PhoneVerificationUiState(),
                )
            }
        }
    }

    fun logoutAll() {
        viewModelScope.launch {
            authRepository.logoutAll()
            _uiState.update {
                it.copy(
                    session = null,
                    password = "",
                    passwordVisible = false,
                    mfaChallenge = null,
                    authError = null,
                    authErrorDetail = null,
                    authRequestId = null,
                    authRetryAfterSeconds = null,
                    devicesState = DevicesUiState(),
                    phoneVerification = PhoneVerificationUiState(),
                )
            }
        }
    }

    private fun mapBackendErrorCode(code: AcmsBackendErrorCode): AuthUiError = when (code) {
        AcmsBackendErrorCode.BAD_REQUEST -> AuthUiError.BAD_REQUEST
        AcmsBackendErrorCode.INVALID_CREDENTIALS -> AuthUiError.INVALID_CREDENTIALS
        AcmsBackendErrorCode.ACCOUNT_LOCKED -> AuthUiError.ACCOUNT_LOCKED
        AcmsBackendErrorCode.RATE_LIMITED -> AuthUiError.RATE_LIMITED
        AcmsBackendErrorCode.ROLE_NOT_ALLOWED -> AuthUiError.ROLE_NOT_ALLOWED
        AcmsBackendErrorCode.MFA_INVALID -> AuthUiError.MFA_INVALID
        AcmsBackendErrorCode.MFA_CHALLENGE_EXPIRED -> AuthUiError.MFA_CHALLENGE_EXPIRED
        AcmsBackendErrorCode.INVALID_TOKEN,
        AcmsBackendErrorCode.UNAUTHORIZED -> AuthUiError.INVALID_TOKEN
        AcmsBackendErrorCode.MFA_SETUP_REQUIRED -> AuthUiError.MFA_SETUP_REQUIRED
        AcmsBackendErrorCode.MFA_DELIVERY_FAILED -> AuthUiError.MFA_DELIVERY_FAILED
        AcmsBackendErrorCode.FACE_ENROLL_REQUIRED -> AuthUiError.FACE_ENROLL_REQUIRED
        AcmsBackendErrorCode.UNKNOWN -> AuthUiError.SERVER_UNAVAILABLE
    }

    class Factory(
        private val authRepository: AcmsAuthRepository,
        private val sessionStorage: SessionStorage,
        private val systemHealthRepository: SystemHealthRepository? = null,
        private val sessionManager: SessionManager? = null,
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return LoginViewModel(
                authRepository = authRepository,
                sessionStorage = sessionStorage,
                systemHealthRepository = systemHealthRepository,
                sessionManager = sessionManager,
            ) as T
        }
    }
}
