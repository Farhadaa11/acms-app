package com.example.auth

import android.os.Build
import com.example.BuildConfig
import com.example.core.network.RefreshedTokenPair
import com.example.core.session.SessionManager
import com.squareup.moshi.Moshi
import com.squareup.moshi.kotlin.reflect.KotlinJsonAdapterFactory
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import retrofit2.HttpException
import java.io.IOException

enum class AcmsBackendErrorCode {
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
    UNAUTHORIZED,
    UNKNOWN;

    companion object {
        fun parse(rawCode: String?, httpStatus: Int): AcmsBackendErrorCode {
            val normalized = rawCode?.trim()?.uppercase()
            val matched = entries.firstOrNull { it.name == normalized }
            if (matched != null) return matched
            return when (httpStatus) {
                400 -> BAD_REQUEST
                401 -> UNAUTHORIZED
                403 -> ROLE_NOT_ALLOWED
                423 -> ACCOUNT_LOCKED
                429 -> RATE_LIMITED
                else -> UNKNOWN
            }
        }
    }
}

sealed interface AuthOutcome {
    data class Success(val session: UserSession) : AuthOutcome

    data class MfaRequired(
        val challengeId: String,
        val requestId: String? = null,
    ) : AuthOutcome

    data class FaceRequired(
        val challengeId: String,
        val steps: List<String> = emptyList(),
        val voiceCode: String? = null,
        val expiresAt: String? = null,
        val requestId: String? = null,
    ) : AuthOutcome

    data class BackendError(
        val code: AcmsBackendErrorCode,
        val httpStatus: Int = 0,
        val retryAfterSeconds: Long? = null,
    ) : AuthOutcome

    data object NetworkUnavailable : AuthOutcome
    data object ServerUnavailable : AuthOutcome
    data object DuplicateIgnored : AuthOutcome
}

sealed interface CurrentUserOutcome {
    data class Authenticated(val user: AuthMeUser, val session: UserSession) : CurrentUserOutcome
    data object Unauthenticated : CurrentUserOutcome
    data object RoleNotAllowed : CurrentUserOutcome
    data object NetworkUnavailable : CurrentUserOutcome
    data object ServerUnavailable : CurrentUserOutcome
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

    suspend fun verifyMfa(
        challengeId: String,
        code: String,
        rememberIdentifier: String? = null,
        rememberMe: Boolean = false,
    ): AuthOutcome

    suspend fun completeFaceChallenge(
        challengeId: String,
        rememberIdentifier: String? = null,
        rememberMe: Boolean = false,
    ): AuthOutcome

    suspend fun refreshSession(): UserSession?

    suspend fun fetchCurrentUser(): CurrentUserOutcome

    suspend fun requestPasswordReset(identifier: String): SimpleApiOutcome

    suspend fun register(
        fullName: String,
        documentNumber: String,
        identifier: String,
        password: String,
    ): SimpleApiOutcome

    suspend fun restoreValidSession(): UserSession?
    suspend fun logout()
    suspend fun logoutAll()
}

/**
 * Boundary for server-side session revocation on logout.
 */
fun interface SessionRevocationDelegate {
    suspend fun revokeSession(accessToken: String, refreshToken: String?)
}

/**
 * Coordinates verified `/api/mobile/auth/` authentication, single-flight token rotation,
 * `GET auth/me` CITIZEN verification, and AndroidKeyStore-protected session storage.
 * Never logs passwords, OTP codes, or tokens, never fabricates verification, and never exposes raw exceptions.
 */
class AuthRepository(
    private val apiService: AuthApiService,
    private val sessionStore: SessionStorage,
    private val sessionManager: SessionManager? = null,
    private val nowEpochSecProvider: () -> Long = { System.currentTimeMillis() / 1000L },
    private val deviceLabelProvider: () -> String = {
        val raw = listOfNotNull(Build.MANUFACTURER, Build.MODEL)
            .joinToString(" ")
            .trim()
        raw.ifBlank { "Android Device" }.take(80)
    },
) : AcmsAuthRepository {

    private val authMutex = Mutex()
    private val refreshMutex = Mutex()
    private val errorMoshi = Moshi.Builder().addLast(KotlinJsonAdapterFactory()).build()
    private val errorAdapter = errorMoshi.adapter(AcmsBackendErrorBody::class.java)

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
            val deviceId = resolveValidDeviceId()
            val response = apiService.login(
                MobileLoginRequest(
                    username = normalizedIdentifier,
                    password = password,
                    deviceId = deviceId,
                    deviceLabel = deviceLabelProvider().take(80),
                    platform = "android",
                    appVersion = BuildConfig.VERSION_NAME.take(20),
                ),
            )
            handleAuthStepResponse(
                response = response,
                rememberMe = rememberMe,
                rememberIdentifier = normalizedIdentifier,
            )
        } catch (http: HttpException) {
            mapHttpException(http)
        } catch (_: IOException) {
            AuthOutcome.NetworkUnavailable
        } catch (_: Exception) {
            AuthOutcome.ServerUnavailable
        } finally {
            authMutex.unlock()
        }
    }

    override suspend fun verifyMfa(
        challengeId: String,
        code: String,
        rememberIdentifier: String?,
        rememberMe: Boolean,
    ): AuthOutcome {
        val cleanChallengeId = challengeId.trim()
        val cleanCode = InputValidator.normalizeDigits(code.trim())
        if (!InputValidator.isValidChallengeId(cleanChallengeId) || !InputValidator.isValidMfaCode(cleanCode)) {
            return AuthOutcome.BackendError(code = AcmsBackendErrorCode.BAD_REQUEST, httpStatus = 400)
        }
        if (!authMutex.tryLock()) {
            return AuthOutcome.DuplicateIgnored
        }
        return try {
            val response = apiService.verifyMfa(
                MfaVerifyRequest(
                    challengeId = cleanChallengeId,
                    code = cleanCode,
                ),
            )
            handleAuthStepResponse(
                response = response,
                rememberMe = rememberMe,
                rememberIdentifier = rememberIdentifier?.let(InputValidator::normalizeIdentifier),
            )
        } catch (http: HttpException) {
            mapHttpException(http)
        } catch (_: IOException) {
            AuthOutcome.NetworkUnavailable
        } catch (_: Exception) {
            AuthOutcome.ServerUnavailable
        } finally {
            authMutex.unlock()
        }
    }

    override suspend fun completeFaceChallenge(
        challengeId: String,
        rememberIdentifier: String?,
        rememberMe: Boolean,
    ): AuthOutcome {
        val cleanChallengeId = challengeId.trim()
        if (!InputValidator.isValidChallengeId(cleanChallengeId)) {
            return AuthOutcome.BackendError(code = AcmsBackendErrorCode.BAD_REQUEST, httpStatus = 400)
        }
        if (!authMutex.tryLock()) {
            return AuthOutcome.DuplicateIgnored
        }
        return try {
            val response = apiService.completeFaceChallenge(
                FaceCompleteRequest(challengeId = cleanChallengeId),
            )
            handleAuthStepResponse(
                response = response,
                rememberMe = rememberMe,
                rememberIdentifier = rememberIdentifier?.let(InputValidator::normalizeIdentifier),
            )
        } catch (http: HttpException) {
            mapHttpException(http)
        } catch (_: IOException) {
            AuthOutcome.NetworkUnavailable
        } catch (_: Exception) {
            AuthOutcome.ServerUnavailable
        } finally {
            authMutex.unlock()
        }
    }

    private suspend fun handleAuthStepResponse(
        response: MobileAuthResponse,
        rememberMe: Boolean,
        rememberIdentifier: String?,
    ): AuthOutcome {
        if (response.mfaRequired) {
            val challenge = response.challengeId?.trim().orEmpty()
            return if (challenge.isNotEmpty()) {
                AuthOutcome.MfaRequired(challengeId = challenge, requestId = response.requestId)
            } else {
                AuthOutcome.ServerUnavailable
            }
        }

        if (response.faceRequired) {
            val challenge = response.challengeId?.trim().orEmpty()
            return if (challenge.isNotEmpty()) {
                AuthOutcome.FaceRequired(
                    challengeId = challenge,
                    steps = response.steps.orEmpty(),
                    voiceCode = response.voiceCode,
                    expiresAt = response.expiresAt,
                    requestId = response.requestId,
                )
            } else {
                AuthOutcome.ServerUnavailable
            }
        }

        val accessToken = response.accessToken?.trim().orEmpty()
        val refreshToken = response.refreshToken?.trim().orEmpty()
        val expiresIn = response.expiresIn ?: 0L
        if (accessToken.isBlank() || refreshToken.isBlank() || expiresIn <= 0L) {
            return AuthOutcome.ServerUnavailable
        }

        return verifyAndPersistCitizenSession(
            accessToken = accessToken,
            refreshToken = refreshToken,
            expiresInSeconds = expiresIn,
            rememberMe = rememberMe,
            rememberIdentifier = rememberIdentifier,
        )
    }

    private suspend fun verifyAndPersistCitizenSession(
        accessToken: String,
        refreshToken: String,
        expiresInSeconds: Long,
        rememberMe: Boolean,
        rememberIdentifier: String?,
    ): AuthOutcome {
        val meResponse = try {
            apiService.getMeWithToken("Bearer $accessToken")
        } catch (http: HttpException) {
            runCatching { apiService.logout(LogoutRequest(refreshToken)) }
            return mapHttpException(http)
        } catch (_: IOException) {
            return AuthOutcome.NetworkUnavailable
        } catch (_: Exception) {
            return AuthOutcome.ServerUnavailable
        }

        val user = meResponse.user ?: return AuthOutcome.ServerUnavailable
        if (!user.role.equals(REQUIRED_MOBILE_ROLE, ignoreCase = true) || !user.active) {
            runCatching { apiService.logout(LogoutRequest(refreshToken)) }
            clearLocalState()
            return AuthOutcome.BackendError(
                code = AcmsBackendErrorCode.ROLE_NOT_ALLOWED,
                httpStatus = 403,
            )
        }

        val session = UserSession(
            accessToken = accessToken,
            expiresAtEpochSec = nowEpochSecProvider() + expiresInSeconds,
            displayName = user.fullName.ifBlank { user.username.ifBlank { rememberIdentifier.orEmpty() } },
            refreshToken = refreshToken,
            roles = setOf(user.role.uppercase()),
            userId = user.id,
            username = user.username,
            active = user.active,
        )
        persistSession(session)
        if (rememberIdentifier != null) {
            sessionStore.saveRememberMe(rememberMe, rememberIdentifier)
        }
        return AuthOutcome.Success(session)
    }

    override suspend fun refreshSession(): UserSession? {
        val tokenAtEntry = sessionStore.readStoredSessionUnexpiredCheck()?.accessToken
        return refreshMutex.withLock {
            val existing = sessionStore.readStoredSessionUnexpiredCheck()
            val now = nowEpochSecProvider()
            if (existing != null &&
                !tokenAtEntry.isNullOrBlank() &&
                existing.accessToken != tokenAtEntry &&
                now < existing.expiresAtEpochSec
            ) {
                return@withLock existing
            }
            val storedRefreshToken = existing?.refreshToken?.trim().orEmpty()
            if (storedRefreshToken.isBlank()) {
                clearLocalState()
                return@withLock null
            }

            try {
                val refreshed = apiService.refreshToken(RefreshTokenRequest(storedRefreshToken))
                if (refreshed.accessToken.isBlank() || refreshed.refreshToken.isBlank() || refreshed.expiresIn <= 0L) {
                    clearLocalState()
                    return@withLock null
                }
                val pair = RefreshedTokenPair(
                    accessToken = refreshed.accessToken,
                    expiresAtEpochSec = nowEpochSecProvider() + refreshed.expiresIn,
                    refreshToken = refreshed.refreshToken,
                )
                if (sessionManager != null) {
                    sessionManager.onTokensRefreshed(pair)
                } else {
                    sessionStore.updateTokens(pair, nowEpochSecProvider())
                }
                sessionStore.readValidSession(nowEpochSecProvider())
            } catch (http: HttpException) {
                if (http.code() == 401 || http.code() == 403) {
                    clearLocalState()
                }
                null
            } catch (_: Exception) {
                null
            }
        }
    }

    override suspend fun fetchCurrentUser(): CurrentUserOutcome {
        val stored = sessionStore.readValidSession(nowEpochSecProvider())
            ?: restoreValidSession()
            ?: return CurrentUserOutcome.Unauthenticated

        return try {
            val response = apiService.getMe()
            val user = response.user ?: return CurrentUserOutcome.ServerUnavailable
            if (!user.role.equals(REQUIRED_MOBILE_ROLE, ignoreCase = true) || !user.active) {
                logout()
                return CurrentUserOutcome.RoleNotAllowed
            }
            val updated = stored.copy(
                displayName = user.fullName.ifBlank { user.username.ifBlank { stored.displayName } },
                roles = setOf(user.role.uppercase()),
                userId = user.id,
                username = user.username,
                active = user.active,
            )
            persistSession(updated)
            CurrentUserOutcome.Authenticated(user = user, session = updated)
        } catch (http: HttpException) {
            when (http.code()) {
                401 -> {
                    clearLocalState()
                    CurrentUserOutcome.Unauthenticated
                }
                403 -> {
                    clearLocalState()
                    CurrentUserOutcome.RoleNotAllowed
                }
                else -> CurrentUserOutcome.ServerUnavailable
            }
        } catch (_: IOException) {
            CurrentUserOutcome.NetworkUnavailable
        } catch (_: Exception) {
            CurrentUserOutcome.ServerUnavailable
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

    override suspend fun restoreValidSession(): UserSession? {
        val now = nowEpochSecProvider()
        val valid = sessionStore.readValidSession(now)
        if (valid != null) {
            sessionManager?.saveSession(valid)
            return valid
        }
        val stored = sessionStore.readStoredSessionUnexpiredCheck()
        if (stored != null && !stored.refreshToken.isNullOrBlank()) {
            return refreshSession()
        }
        return null
    }

    override suspend fun logout() {
        val storedRefresh = sessionStore.readStoredSessionUnexpiredCheck()?.refreshToken?.trim()
        if (!storedRefresh.isNullOrBlank()) {
            runCatching {
                apiService.logout(LogoutRequest(refreshToken = storedRefresh))
            }
        }
        clearLocalState()
    }

    override suspend fun logoutAll() {
        runCatching {
            apiService.logoutAll()
        }
        clearLocalState()
    }

    private suspend fun persistSession(session: UserSession) {
        if (sessionManager != null) {
            sessionManager.saveSession(session)
        } else {
            sessionStore.saveSession(session)
        }
    }

    private suspend fun clearLocalState() {
        if (sessionManager != null) {
            sessionManager.clearLocalSession()
        } else {
            sessionStore.clearSession()
        }
    }

    private suspend fun resolveValidDeviceId(): String {
        val candidate = sessionStore.currentDeviceId()?.trim().orEmpty()
        if (InputValidator.isValidDeviceId(candidate)) {
            return candidate
        }
        return java.util.UUID.randomUUID().toString()
    }

    private fun mapHttpException(http: HttpException): AuthOutcome {
        val status = http.code()
        val retryAfter = http.response()?.headers()?.get("Retry-After")?.trim()?.toLongOrNull()
        val parsedCode = runCatching {
            val bodyStr = http.response()?.errorBody()?.string()
            if (!bodyStr.isNullOrBlank()) errorAdapter.fromJson(bodyStr)?.code else null
        }.getOrNull()

        val code = AcmsBackendErrorCode.parse(parsedCode, status)
        if (code == AcmsBackendErrorCode.UNKNOWN && status >= 500) {
            return AuthOutcome.ServerUnavailable
        }
        return AuthOutcome.BackendError(
            code = code,
            httpStatus = status,
            retryAfterSeconds = retryAfter,
        )
    }

    companion object {
        private const val REQUIRED_MOBILE_ROLE = "CITIZEN"
    }
}
