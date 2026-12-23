package com.example.auth

import android.os.Build
import com.example.BuildConfig
import com.example.core.network.AcmsDomainResult
import com.example.core.network.AcmsErrorParser
import com.example.core.network.ApiErrorEnvelope
import com.example.core.network.RefreshedTokenPair
import com.example.core.network.executeDomainCall
import com.example.core.session.SessionManager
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

    data class BackendError(
        val code: AcmsBackendErrorCode,
        val httpStatus: Int = 0,
        val retryAfterSeconds: Long? = null,
        val requestId: String? = null,
        val message: String? = null,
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
    data object ContractUnavailable : SimpleApiOutcome
}

enum class RecoveryChannel(val apiValue: String) {
    EMAIL("email"),
    SMS("sms"),
    RUBIKA("rubika"),
}

sealed interface RecoveryStartOutcome {
    data class ChallengeIssued(val challengeId: String?, val channel: String? = null) : RecoveryStartOutcome
    data class Error(val envelope: ApiErrorEnvelope) : RecoveryStartOutcome
    data object NetworkUnavailable : RecoveryStartOutcome
    data object ServerUnavailable : RecoveryStartOutcome
    data object DuplicateIgnored : RecoveryStartOutcome
}

sealed interface RecoveryVerifyOutcome {
    data class Verified(val resetToken: String, val expiresInSeconds: Long? = null) : RecoveryVerifyOutcome
    data class Error(val envelope: ApiErrorEnvelope) : RecoveryVerifyOutcome
    data object NetworkUnavailable : RecoveryVerifyOutcome
    data object ServerUnavailable : RecoveryVerifyOutcome
    data object DuplicateIgnored : RecoveryVerifyOutcome
}

sealed interface RecoveryResetOutcome {
    data object Success : RecoveryResetOutcome
    data class Error(val envelope: ApiErrorEnvelope) : RecoveryResetOutcome
    data object NetworkUnavailable : RecoveryResetOutcome
    data object ServerUnavailable : RecoveryResetOutcome
    data object DuplicateIgnored : RecoveryResetOutcome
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

    suspend fun refreshSession(): UserSession?

    suspend fun fetchCurrentUser(): CurrentUserOutcome

    suspend fun listDevices(): AcmsDomainResult<List<MobileDeviceDto>>

    suspend fun revokeDevice(deviceId: String): AcmsDomainResult<DeviceRevokeResponse>

    suspend fun startPasswordRecovery(
        identifier: String,
        channel: RecoveryChannel,
    ): RecoveryStartOutcome

    suspend fun verifyPasswordRecovery(
        challengeId: String,
        code: String,
    ): RecoveryVerifyOutcome

    suspend fun resetPasswordWithToken(
        resetToken: String,
        password: String,
        confirmPassword: String,
    ): RecoveryResetOutcome

    suspend fun startPhoneVerification(): AcmsDomainResult<PhoneVerificationStartResponse>

    suspend fun verifyPhone(challengeId: String, code: String): AcmsDomainResult<OkResponse>

    suspend fun restoreValidSession(): UserSession?
    suspend fun logout()
    suspend fun logoutAll()
}

fun interface SessionRevocationDelegate {
    suspend fun revokeSession(accessToken: String, refreshToken: String?)
}

/**
 * Coordinates Laravel `/api/mobile/auth/` authentication, single-flight token rotation,
 * `GET mobile/auth/me` active CITIZEN enforcement, `/mobile/devices` management,
 * 3-step `/auth/password-recovery/` and `/auth/phone-verification/`, and Keystore-protected storage.
 * Never logs credentials/tokens, never fabricates verification, and uses centralized [AcmsErrorParser].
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
            val deviceId = resolveValidDeviceId(normalizedIdentifier)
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
                deviceId = deviceId,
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
            val normalizedId = rememberIdentifier?.let(InputValidator::normalizeIdentifier)
            val deviceId = resolveValidDeviceId(normalizedId.orEmpty())
            val response = apiService.verifyMfa(
                MfaVerifyRequest(
                    challengeId = cleanChallengeId,
                    code = cleanCode,
                ),
            )
            handleAuthStepResponse(
                response = response,
                deviceId = deviceId,
                rememberMe = rememberMe,
                rememberIdentifier = normalizedId,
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
        deviceId: String,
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
            deviceId = deviceId,
            rememberMe = rememberMe,
            rememberIdentifier = rememberIdentifier,
        )
    }

    private suspend fun verifyAndPersistCitizenSession(
        accessToken: String,
        refreshToken: String,
        expiresInSeconds: Long,
        deviceId: String,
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
            identityVerificationStatus = user.identityVerificationStatus,
            identityVerificationNote = user.identityVerificationNote,
            deviceId = deviceId,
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
                identityVerificationStatus = user.identityVerificationStatus,
                identityVerificationNote = user.identityVerificationNote,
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

    override suspend fun listDevices(): AcmsDomainResult<List<MobileDeviceDto>> =
        executeDomainCall { apiService.listDevices().devices }

    override suspend fun revokeDevice(deviceId: String): AcmsDomainResult<DeviceRevokeResponse> =
        executeDomainCall { apiService.revokeDevice(deviceId.trim()) }

    override suspend fun startPasswordRecovery(
        identifier: String,
        channel: RecoveryChannel,
    ): RecoveryStartOutcome {
        if (!authMutex.tryLock()) return RecoveryStartOutcome.DuplicateIgnored
        return try {
            val res = apiService.startPasswordRecovery(
                PasswordRecoveryStartRequest(
                    identifier = InputValidator.normalizeIdentifier(identifier),
                    channel = channel.apiValue,
                ),
            )
            RecoveryStartOutcome.ChallengeIssued(
                challengeId = res.challengeId?.takeIf { it.isNotBlank() },
                channel = res.channel,
            )
        } catch (http: HttpException) {
            RecoveryStartOutcome.Error(AcmsErrorParser.parseHttpException(http))
        } catch (_: IOException) {
            RecoveryStartOutcome.NetworkUnavailable
        } catch (_: Exception) {
            RecoveryStartOutcome.ServerUnavailable
        } finally {
            authMutex.unlock()
        }
    }

    override suspend fun verifyPasswordRecovery(
        challengeId: String,
        code: String,
    ): RecoveryVerifyOutcome {
        if (!authMutex.tryLock()) return RecoveryVerifyOutcome.DuplicateIgnored
        return try {
            val res = apiService.verifyPasswordRecovery(
                PasswordRecoveryVerifyRequest(
                    challengeId = challengeId.trim(),
                    code = InputValidator.normalizeDigits(code.trim()),
                ),
            )
            if (res.resetToken.isBlank()) {
                RecoveryVerifyOutcome.ServerUnavailable
            } else {
                RecoveryVerifyOutcome.Verified(
                    resetToken = res.resetToken,
                    expiresInSeconds = res.expiresInSeconds,
                )
            }
        } catch (http: HttpException) {
            RecoveryVerifyOutcome.Error(AcmsErrorParser.parseHttpException(http))
        } catch (_: IOException) {
            RecoveryVerifyOutcome.NetworkUnavailable
        } catch (_: Exception) {
            RecoveryVerifyOutcome.ServerUnavailable
        } finally {
            authMutex.unlock()
        }
    }

    override suspend fun resetPasswordWithToken(
        resetToken: String,
        password: String,
        confirmPassword: String,
    ): RecoveryResetOutcome {
        if (!authMutex.tryLock()) return RecoveryResetOutcome.DuplicateIgnored
        return try {
            val res = apiService.resetPasswordRecovery(
                PasswordRecoveryResetRequest(
                    resetToken = resetToken.trim(),
                    password = password,
                    confirmPassword = confirmPassword,
                ),
            )
            if (res.ok) RecoveryResetOutcome.Success else RecoveryResetOutcome.ServerUnavailable
        } catch (http: HttpException) {
            RecoveryResetOutcome.Error(AcmsErrorParser.parseHttpException(http))
        } catch (_: IOException) {
            RecoveryResetOutcome.NetworkUnavailable
        } catch (_: Exception) {
            RecoveryResetOutcome.ServerUnavailable
        } finally {
            authMutex.unlock()
        }
    }

    override suspend fun startPhoneVerification(): AcmsDomainResult<PhoneVerificationStartResponse> =
        executeDomainCall { apiService.startPhoneVerification() }

    override suspend fun verifyPhone(challengeId: String, code: String): AcmsDomainResult<OkResponse> =
        executeDomainCall {
            apiService.verifyPhone(
                PhoneVerificationVerifyRequest(
                    challengeId = challengeId.trim(),
                    code = InputValidator.normalizeDigits(code.trim()),
                ),
            )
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

    private suspend fun resolveValidDeviceId(accountIdentifier: String): String {
        val candidate = if (accountIdentifier.isNotBlank()) {
            sessionStore.deviceIdForAccount(accountIdentifier).trim()
        } else {
            sessionStore.currentDeviceId()?.trim().orEmpty()
        }
        if (InputValidator.isValidDeviceId(candidate)) {
            return candidate
        }
        return EncryptedSessionStore.generateSecureDeviceId()
    }

    private fun mapHttpException(http: HttpException): AuthOutcome {
        val envelope = AcmsErrorParser.parseHttpException(http)
        val code = AcmsBackendErrorCode.parse(envelope.code, envelope.httpStatus)
        if (code == AcmsBackendErrorCode.UNKNOWN && envelope.httpStatus >= 500) {
            return AuthOutcome.ServerUnavailable
        }
        return AuthOutcome.BackendError(
            code = code,
            httpStatus = envelope.httpStatus,
            retryAfterSeconds = envelope.retryAfterSeconds,
            requestId = envelope.requestId,
            message = envelope.firstDisplayMessage(),
        )
    }

    companion object {
        private const val REQUIRED_MOBILE_ROLE = "CITIZEN"
    }
}
