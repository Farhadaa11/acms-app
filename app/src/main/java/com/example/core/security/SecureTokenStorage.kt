package com.example.core.security

import com.example.auth.SessionStorage
import com.example.auth.UserSession
import com.example.core.network.RefreshedTokenPair

/**
 * Security boundary abstracting AndroidKeyStore-protected session & token persistence.
 */
interface SecureTokenStorage {
    suspend fun storeSession(session: UserSession)
    suspend fun readValidSession(nowEpochSec: Long = System.currentTimeMillis() / 1000L): UserSession?
    suspend fun readStoredSessionIgnoringExpiry(): UserSession? = readValidSession()
    suspend fun updateTokens(refreshed: RefreshedTokenPair)
    suspend fun clearTokens()
    suspend fun getOrCreateDeviceId(): String?
}

class KeystoreTokenStorageAdapter(
    private val sessionStorage: SessionStorage,
) : SecureTokenStorage {
    override suspend fun storeSession(session: UserSession) {
        sessionStorage.saveSession(session)
    }

    override suspend fun readValidSession(nowEpochSec: Long): UserSession? =
        sessionStorage.readValidSession(nowEpochSec)

    override suspend fun readStoredSessionIgnoringExpiry(): UserSession? =
        sessionStorage.readStoredSessionUnexpiredCheck()

    override suspend fun updateTokens(refreshed: RefreshedTokenPair) {
        sessionStorage.updateTokens(refreshed)
    }

    override suspend fun clearTokens() {
        sessionStorage.clearSession()
    }

    override suspend fun getOrCreateDeviceId(): String? =
        sessionStorage.currentDeviceId()
}
