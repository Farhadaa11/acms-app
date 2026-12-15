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
import com.example.auth.PasswordValidationError
import com.example.auth.PhoneRegion
import com.example.auth.RegistrationFieldError
import com.example.auth.SessionStorage
import com.example.auth.SimpleApiOutcome
import com.example.auth.UserSession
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
data class FaceChallengeUiState(
    val challengeId: String,
    val steps: List<String> = emptyList(),
    val voiceCode: String? = null,
    val expiresAt: String? = null,
    val requestId: String? = null,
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
    val authRetryAfterSeconds: Long? = null,
    val session: UserSession? = null,
    val mfaChallenge: MfaChallengeUiState? = null,
    val faceChallenge: FaceChallengeUiState? = null,
    // Registration fields
    val registerFullName: String = "",
    val registerDocumentNumber: String = "",
    val registerPhoneRegion: PhoneRegion = PhoneRegion.AFGHANISTAN,
    val registerFullNameError: RegistrationFieldError? = null,
    val registerDocumentError: RegistrationFieldError? = null,
    val registerSuccess: Boolean = false,
    // Forgot password fields
    val forgotIdentifier: String = "",
    val forgotIdentifierError: IdentifierValidationError? = null,
    val forgotSuccess: Boolean = false,
    val forgotError: AuthUiError? = null,
    val isResetSubmitting: Boolean = false,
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
                                faceChallenge = null,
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
                authRetryAfterSeconds = null,
                identifierError = null,
                passwordError = null,
                registerFullNameError = null,
                registerDocumentError = null,
                registerSuccess = false,
                mfaChallenge = null,
                faceChallenge = null,
            )
        }
    }

    fun onIdentifierChanged(value: String) {
        _uiState.update {
            it.copy(
                identifier = value,
                identifierError = null,
                authError = null,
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

    fun submitFaceChallengeCompletion() {
        val snapshot = _uiState.value
        val face = snapshot.faceChallenge ?: return
        if (snapshot.isSubmitting) return

        _uiState.update {
            it.copy(
                isSubmitting = true,
                authError = null,
                authRetryAfterSeconds = null,
            )
        }

        viewModelScope.launch {
            val outcome = authRepository.completeFaceChallenge(
                challengeId = face.challengeId,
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
                faceChallenge = null,
                authError = null,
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
                        authRetryAfterSeconds = null,
                        mfaChallenge = null,
                        faceChallenge = null,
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
                        authRetryAfterSeconds = null,
                        faceChallenge = null,
                        mfaChallenge = MfaChallengeUiState(
                            challengeId = outcome.challengeId,
                            requestId = outcome.requestId,
                        ),
                    )
                }
            }
            is AuthOutcome.FaceRequired -> {
                _uiState.update {
                    it.copy(
                        isSubmitting = false,
                        password = "",
                        passwordVisible = false,
                        authError = null,
                        authRetryAfterSeconds = null,
                        mfaChallenge = null,
                        faceChallenge = FaceChallengeUiState(
                            challengeId = outcome.challengeId,
                            steps = outcome.steps,
                            voiceCode = outcome.voiceCode,
                            expiresAt = outcome.expiresAt,
                            requestId = outcome.requestId,
                        ),
                    )
                }
            }
            is AuthOutcome.BackendError -> {
                val mappedError = when (outcome.code) {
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
                val clearExpiredChallenge =
                    outcome.code == AcmsBackendErrorCode.MFA_CHALLENGE_EXPIRED
                _uiState.update {
                    it.copy(
                        isSubmitting = false,
                        authError = mappedError,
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

    fun onRegisterFullNameChanged(value: String) {
        _uiState.update {
            it.copy(
                registerFullName = value,
                registerFullNameError = null,
                authError = null,
                registerSuccess = false,
            )
        }
    }

    fun onRegisterDocumentChanged(value: String) {
        _uiState.update {
            it.copy(
                registerDocumentNumber = value,
                registerDocumentError = null,
                authError = null,
                registerSuccess = false,
            )
        }
    }

    fun onRegisterPhoneRegionSelected(region: PhoneRegion) {
        _uiState.update { current ->
            val trimmed = current.identifier.trim()
            val updatedIdentifier = when {
                trimmed.isEmpty() || trimmed == "+93" || trimmed == "+98" -> ""
                else -> current.identifier
            }
            current.copy(
                registerPhoneRegion = region,
                identifier = updatedIdentifier,
                identifierError = null,
                authError = null,
                registerSuccess = false,
            )
        }
    }

    fun submitRegistration() {
        val snapshot = _uiState.value
        if (snapshot.isSubmitting) return

        val normalizedRegisterIdentifier = InputValidator.normalizeRegistrationIdentifier(
            raw = snapshot.identifier,
            region = snapshot.registerPhoneRegion,
        )

        val nameError = if (InputValidator.validateFullName(snapshot.registerFullName)) {
            null
        } else {
            RegistrationFieldError.EMPTY_NAME
        }
        val docError = if (InputValidator.validateDocumentNumber(snapshot.registerDocumentNumber)) {
            null
        } else {
            RegistrationFieldError.INVALID_DOCUMENT
        }
        val idErr = InputValidator.validateIdentifier(normalizedRegisterIdentifier)
        val pwErr = InputValidator.validatePassword(snapshot.password)

        if (nameError != null || docError != null || idErr != null || pwErr != null) {
            _uiState.update {
                it.copy(
                    registerFullNameError = nameError,
                    registerDocumentError = docError,
                    identifierError = idErr,
                    passwordError = pwErr,
                )
            }
            return
        }

        _uiState.update { it.copy(isSubmitting = true, authError = null, registerSuccess = false) }

        viewModelScope.launch {
            val outcome = authRepository.register(
                fullName = snapshot.registerFullName,
                documentNumber = snapshot.registerDocumentNumber,
                identifier = normalizedRegisterIdentifier,
                password = snapshot.password,
            )
            when (outcome) {
                SimpleApiOutcome.Success -> {
                    _uiState.update {
                        it.copy(
                            isSubmitting = false,
                            password = "",
                            passwordVisible = false,
                            registerSuccess = true,
                            authError = null,
                        )
                    }
                }
                SimpleApiOutcome.RateLimited -> {
                    _uiState.update { it.copy(isSubmitting = false, authError = AuthUiError.RATE_LIMITED) }
                }
                SimpleApiOutcome.NetworkUnavailable -> {
                    _uiState.update { it.copy(isSubmitting = false, authError = AuthUiError.NETWORK_UNAVAILABLE) }
                }
                SimpleApiOutcome.ServerUnavailable -> {
                    _uiState.update { it.copy(isSubmitting = false, authError = AuthUiError.SERVER_UNAVAILABLE) }
                }
                SimpleApiOutcome.DuplicateIgnored -> {
                    _uiState.update { it.copy(isSubmitting = false) }
                }
            }
        }
    }

    fun prepareForgotPassword() {
        _uiState.update {
            it.copy(
                forgotIdentifier = it.identifier,
                forgotIdentifierError = null,
                forgotSuccess = false,
                forgotError = null,
            )
        }
    }

    fun onForgotIdentifierChanged(value: String) {
        _uiState.update {
            it.copy(
                forgotIdentifier = value,
                forgotIdentifierError = null,
                forgotError = null,
                forgotSuccess = false,
            )
        }
    }

    fun submitForgotPassword() {
        val snapshot = _uiState.value
        if (snapshot.isResetSubmitting) return

        val idErr = InputValidator.validateIdentifier(snapshot.forgotIdentifier)
        if (idErr != null) {
            _uiState.update { it.copy(forgotIdentifierError = idErr, forgotError = null) }
            return
        }

        _uiState.update { it.copy(isResetSubmitting = true, forgotError = null, forgotSuccess = false) }
        viewModelScope.launch {
            when (authRepository.requestPasswordReset(snapshot.forgotIdentifier)) {
                SimpleApiOutcome.Success -> {
                    _uiState.update { it.copy(isResetSubmitting = false, forgotSuccess = true) }
                }
                SimpleApiOutcome.RateLimited -> {
                    _uiState.update { it.copy(isResetSubmitting = false, forgotError = AuthUiError.RATE_LIMITED) }
                }
                SimpleApiOutcome.NetworkUnavailable -> {
                    _uiState.update { it.copy(isResetSubmitting = false, forgotError = AuthUiError.NETWORK_UNAVAILABLE) }
                }
                SimpleApiOutcome.ServerUnavailable -> {
                    _uiState.update { it.copy(isResetSubmitting = false, forgotError = AuthUiError.SERVER_UNAVAILABLE) }
                }
                SimpleApiOutcome.DuplicateIgnored -> {
                    _uiState.update { it.copy(isResetSubmitting = false) }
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
                    faceChallenge = null,
                    authError = null,
                    authRetryAfterSeconds = null,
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
                    faceChallenge = null,
                    authError = null,
                    authRetryAfterSeconds = null,
                )
            }
        }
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
