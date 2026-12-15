package com.example.core.session

import com.example.auth.SessionRevocationDelegate
import com.example.auth.UserSession
import com.example.core.network.RefreshedTokenPair
import com.example.core.security.SecureTokenStorage
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Coordinates encrypted session state, expiry validation, token updates,
 * single-session logout, and logout-all cleanup hooks.
 */
class SessionManager(
    private val tokenStorage: SecureTokenStorage,
    private val revocationDelegate: SessionRevocationDelegate? = null,
    private val logoutAllDelegate: (suspend (accessToken: String) -> Unit)? = null,
    private val nowEpochSecProvider: () -> Long = { System.currentTimeMillis() / 1000L },
) {
    private val _currentSession = MutableStateFlow<UserSession?>(null)
    val currentSession: StateFlow<UserSession?> = _currentSession.asStateFlow()

    suspend fun restoreSession(): UserSession? {
        val valid = tokenStorage.readValidSession(nowEpochSecProvider())
        _currentSession.value = valid
        return valid
    }

    suspend fun saveSession(session: UserSession) {
        tokenStorage.storeSession(session)
        _currentSession.value = session
    }

    suspend fun onTokensRefreshed(refreshed: RefreshedTokenPair) {
        tokenStorage.updateTokens(refreshed)
        _currentSession.value = tokenStorage.readValidSession(nowEpochSecProvider())
    }

    suspend fun logout() {
        val active = tokenStorage.readValidSession(nowEpochSecProvider())
        val delegate = revocationDelegate
        if (active != null && delegate != null) {
            runCatching {
                delegate.revokeSession(active.accessToken, active.refreshToken)
            }
        }
        clearLocalSession()
    }

    suspend fun logoutAll() {
        val active = tokenStorage.readValidSession(nowEpochSecProvider())
        val delegate = logoutAllDelegate
        if (active != null && delegate != null) {
            runCatching {
                delegate(active.accessToken)
            }
        }
        clearLocalSession()
    }

    suspend fun clearLocalSession() {
        tokenStorage.clearTokens()
        _currentSession.value = null
    }
}
