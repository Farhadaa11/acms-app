package com.example.auth

import kotlinx.coroutines.sync.Mutex
import retrofit2.HttpException
import java.io.IOException

sealed interface AuthOutcome {
    data class Success(val session: UserSession) : AuthOutcome
    data object InvalidCredentials : AuthOutcome
    data object RateLimited : AuthOutcome
    data object NetworkUnavailable : AuthOutcome
    data object ServerUnavailable : AuthOutcome
    data object DuplicateIgnored : AuthOutcome
}

sealed interface SimpleApiOutcome {
    data object Success : SimpleApiOutcome
    data object RateLimited : SimpleApiOutcome
    data object NetworkUnavailable : SimpleApiOutcome
    data object ServerUnavailable : SimpleApiOutcome
    data object DuplicateIgnored : SimpleApiOutcome
}

interface AcmsAuthRepository {
    suspend fun login(
        identifier: String,
        password: String,
        rememberMe: Boolean,
    ): AuthOutcome

    suspend fun requestPasswordReset(identifier: String): SimpleApiOutcome

    suspend fun register(
        fullName: String,
        documentNumber: String,
        identifier: String,
        password: String,
    ): SimpleApiOutcome

    suspend fun restoreValidSession(): UserSession?
    suspend fun logout()
}

/**
 * Coordinates server-side authentication with duplicate submission protection and encrypted session storage.
 * Never bypasses server authentication, never logs credentials, and never exposes raw exception strings.
 */
class AuthRepository(
    private val apiService: AuthApiService,
    private val sessionStore: SessionStorage,
    private val nowEpochSecProvider: () -> Long = { System.currentTimeMillis() / 1000L },
) : AcmsAuthRepository {

    private val authMutex = Mutex()

    override suspend fun login(
        identifier: String,
        password: String,
        rememberMe: Boolean,
    ): AuthOutcome {
        if (!authMutex.tryLock()) {
            return AuthOutcome.DuplicateIgnored
        }
        return try {
            val normalizedIdentifier = InputValidator.normalizeIdentifier(identifier)
            val response = apiService.login(
                LoginRequest(
                    identifier = normalizedIdentifier,
                    password = password,
                ),
            )
            if (response.accessToken.isBlank() || response.expiresInSeconds <= 0L) {
                return AuthOutcome.ServerUnavailable
            }

            val session = UserSession(
                accessToken = response.accessToken,
                expiresAtEpochSec = nowEpochSecProvider() + response.expiresInSeconds,
                displayName = response.citizenName.ifBlank { normalizedIdentifier },
            )
            sessionStore.saveSession(session)
            sessionStore.saveRememberMe(rememberMe, normalizedIdentifier)
            AuthOutcome.Success(session)
        } catch (http: HttpException) {
            when (http.code()) {
                401, 403 -> AuthOutcome.InvalidCredentials
                429 -> AuthOutcome.RateLimited
                else -> AuthOutcome.ServerUnavailable
            }
        } catch (_: IOException) {
            AuthOutcome.NetworkUnavailable
        } catch (_: Exception) {
            AuthOutcome.ServerUnavailable
        } finally {
            authMutex.unlock()
        }
    }

    override suspend fun requestPasswordReset(identifier: String): SimpleApiOutcome {
        if (!authMutex.tryLock()) {
            return SimpleApiOutcome.DuplicateIgnored
        }
        return try {
            apiService.forgotPassword(
                ForgotPasswordRequest(InputValidator.normalizeIdentifier(identifier)),
            )
            SimpleApiOutcome.Success
        } catch (http: HttpException) {
            when (http.code()) {
                429 -> SimpleApiOutcome.RateLimited
                else -> SimpleApiOutcome.ServerUnavailable
            }
        } catch (_: IOException) {
            SimpleApiOutcome.NetworkUnavailable
        } catch (_: Exception) {
            SimpleApiOutcome.ServerUnavailable
        } finally {
            authMutex.unlock()
        }
    }

    override suspend fun register(
        fullName: String,
        documentNumber: String,
        identifier: String,
        password: String,
    ): SimpleApiOutcome {
        if (!authMutex.tryLock()) {
            return SimpleApiOutcome.DuplicateIgnored
        }
        return try {
            apiService.register(
                RegisterRequest(
                    fullName = fullName.trim(),
                    documentNumber = documentNumber.trim(),
                    identifier = InputValidator.normalizeIdentifier(identifier),
                    password = password,
                ),
            )
            SimpleApiOutcome.Success
        } catch (http: HttpException) {
            when (http.code()) {
                429 -> SimpleApiOutcome.RateLimited
                else -> SimpleApiOutcome.ServerUnavailable
            }
        } catch (_: IOException) {
            SimpleApiOutcome.NetworkUnavailable
        } catch (_: Exception) {
            SimpleApiOutcome.ServerUnavailable
        } finally {
            authMutex.unlock()
        }
    }

    override suspend fun restoreValidSession(): UserSession? =
        sessionStore.readValidSession(nowEpochSecProvider())

    override suspend fun logout() {
        sessionStore.clearSession()
    }
}
