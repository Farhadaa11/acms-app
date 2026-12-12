package com.example.ui.login

import androidx.compose.runtime.Immutable
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.auth.AcmsAuthRepository
import com.example.auth.AuthOutcome
import com.example.auth.IdentifierValidationError
import com.example.auth.InputValidator
import com.example.auth.PasswordValidationError
import com.example.auth.RegistrationFieldError
import com.example.auth.SessionStorage
import com.example.auth.SimpleApiOutcome
import com.example.auth.UserSession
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
    INVALID_CREDENTIALS,
    RATE_LIMITED,
    NETWORK_UNAVAILABLE,
    SERVER_UNAVAILABLE,
}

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
    val session: UserSession? = null,
    // Registration fields
    val registerFullName: String = "",
    val registerDocumentNumber: String = "",
    val registerFullNameError: RegistrationFieldError? = null,
    val registerDocumentError: RegistrationFieldError? = null,
    val registerSuccess: Boolean = false,
    // Forgot password fields
    val forgotIdentifier: String = "",
    val forgotIdentifierError: IdentifierValidationError? = null,
    val forgotSuccess: Boolean = false,
    val forgotError: AuthUiError? = null,
    val isResetSubmitting: Boolean = false,
)

class LoginViewModel(
    private val authRepository: AcmsAuthRepository,
    private val sessionStorage: SessionStorage,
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
                identifierError = null,
                passwordError = null,
                registerFullNameError = null,
                registerDocumentError = null,
                registerSuccess = false,
            )
        }
    }

    fun onIdentifierChanged(value: String) {
        _uiState.update {
            it.copy(
                identifier = value,
                identifierError = null,
                authError = null,
            )
        }
    }

    fun onPasswordChanged(value: String) {
        _uiState.update {
            it.copy(
                password = value,
                passwordError = null,
                authError = null,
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

        val idErr = InputValidator.validateIdentifier(snapshot.identifier)
        val pwErr = InputValidator.validatePassword(snapshot.password)
        if (idErr != null || pwErr != null) {
            _uiState.update {
                it.copy(
                    identifierError = idErr,
                    passwordError = pwErr,
                    authError = null,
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
            )
        }

        viewModelScope.launch {
            val outcome = authRepository.login(
                identifier = snapshot.identifier,
                password = snapshot.password,
                rememberMe = snapshot.rememberMe,
            )
            when (outcome) {
                is AuthOutcome.Success -> {
                    _uiState.update {
                        it.copy(
                            isSubmitting = false,
                            password = "", // Clear sensitive password from memory
                            passwordVisible = false,
                            authError = null,
                            session = outcome.session,
                        )
                    }
                }
                AuthOutcome.InvalidCredentials -> {
                    _uiState.update {
                        it.copy(
                            isSubmitting = false,
                            authError = AuthUiError.INVALID_CREDENTIALS,
                        )
                    }
                }
                AuthOutcome.RateLimited -> {
                    _uiState.update {
                        it.copy(
                            isSubmitting = false,
                            authError = AuthUiError.RATE_LIMITED,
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

    fun submitRegistration() {
        val snapshot = _uiState.value
        if (snapshot.isSubmitting) return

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
        val idErr = InputValidator.validateIdentifier(snapshot.identifier)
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
                identifier = snapshot.identifier,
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
                    authError = null,
                )
            }
        }
    }

    class Factory(
        private val authRepository: AcmsAuthRepository,
        private val sessionStorage: SessionStorage,
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return LoginViewModel(authRepository, sessionStorage) as T
        }
    }
}
