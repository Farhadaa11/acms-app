package com.example.core.di

import android.content.Context
import com.example.auth.ApiStatusResponse
import com.example.auth.AuthApiService
import com.example.auth.AuthMeResponse
import com.example.auth.AuthRepository
import com.example.auth.EncryptedSessionStore
import com.example.auth.FaceCompleteRequest
import com.example.auth.ForgotPasswordRequest
import com.example.auth.LogoutRequest
import com.example.auth.LogoutResponse
import com.example.auth.MfaVerifyRequest
import com.example.auth.MobileAuthResponse
import com.example.auth.MobileLoginRequest
import com.example.auth.RefreshTokenRequest
import com.example.auth.RefreshTokenResponse
import com.example.auth.RegisterRequest
import com.example.auth.SessionStorage
import com.example.consular.ConsularApiService
import com.example.consular.ConsularRepository
import com.example.consular.ConsularServiceResultResponse
import com.example.consular.ConsularSubmissionRequest
import com.example.core.config.AcmsApiConfig
import com.example.core.network.AcmsNetworkClientFactory
import com.example.core.network.AcmsRetrofitClient
import com.example.core.network.RefreshedTokenPair
import com.example.core.network.SessionInvalidationListener
import com.example.core.network.TokenRefreshDelegate
import com.example.core.security.KeystoreTokenStorageAdapter
import com.example.core.security.SecureTokenStorage
import com.example.core.session.SessionManager
import com.example.data.model.MobileHealthResponse
import com.example.data.remote.AcmsApiService
import com.example.data.repository.SystemHealthRepository
import retrofit2.HttpException

/**
 * Central constructor-injection container unifying `ACMS_BASE_URL` configuration,
 * TLS-hardened Retrofit/OkHttp networking, single-flight token rotation via `POST auth/refresh`,
 * AndroidKeyStore-protected session management, and repository wiring.
 */
class AcmsAppContainer(
    context: Context,
    baseUrl: String = AcmsApiConfig.normalizeMobileBaseUrl(),
    tokenRefreshDelegate: TokenRefreshDelegate? = null,
    channelHeaderValue: String? = "mobile",
    allowLocalhostHttpForTest: Boolean = false,
) {
    val normalizedBaseUrl: String = AcmsApiConfig.normalizeMobileBaseUrl(baseUrl)

    val isBackendConfigured: Boolean = AcmsApiConfig.isValidConfiguredBaseUrl(
        rawUrl = normalizedBaseUrl,
        allowLoopbackHttpForTest = allowLocalhostHttpForTest,
    )

    val sessionStore: SessionStorage = EncryptedSessionStore(context.applicationContext)

    val secureTokenStorage: SecureTokenStorage = KeystoreTokenStorageAdapter(sessionStore)

    val sessionManager: SessionManager = SessionManager(
        tokenStorage = secureTokenStorage,
    )

    private val refreshRetrofitClient: AcmsRetrofitClient by lazy {
        AcmsRetrofitClient(
            baseUrl = normalizedBaseUrl,
            allowLocalhostHttpForTest = allowLocalhostHttpForTest,
            networkFactory = AcmsNetworkClientFactory(
                tokenProvider = null,
                channelHeaderValue = channelHeaderValue,
            ),
        )
    }

    private val refreshAuthApiService: AuthApiService? by lazy {
        refreshRetrofitClient.createService(AuthApiService::class.java)
    }

    private val effectiveRefreshDelegate: TokenRefreshDelegate? = tokenRefreshDelegate ?: if (isBackendConfigured) {
        TokenRefreshDelegate { refreshToken, _ ->
            val service = refreshAuthApiService ?: return@TokenRefreshDelegate null
            try {
                val res = service.refreshToken(RefreshTokenRequest(refreshToken))
                if (res.accessToken.isBlank() || res.refreshToken.isBlank() || res.expiresIn <= 0L) {
                    null
                } else {
                    RefreshedTokenPair(
                        accessToken = res.accessToken,
                        expiresAtEpochSec = (System.currentTimeMillis() / 1000L) + res.expiresIn,
                        refreshToken = res.refreshToken,
                    )
                }
            } catch (http: HttpException) {
                if (http.code() == 401 || http.code() == 403) null else null
            } catch (_: Exception) {
                null
            }
        }
    } else {
        null
    }

    val networkClientFactory: AcmsNetworkClientFactory = AcmsNetworkClientFactory(
        tokenProvider = sessionStore,
        refreshDelegate = effectiveRefreshDelegate,
        onTokensRefreshed = { refreshed -> sessionManager.onTokensRefreshed(refreshed) },
        invalidationListener = object : SessionInvalidationListener {
            override suspend fun onRefreshFailed() {
                sessionManager.clearLocalSession()
            }
        },
        channelHeaderValue = channelHeaderValue,
    )

    val retrofitClient: AcmsRetrofitClient = AcmsRetrofitClient(
        baseUrl = normalizedBaseUrl,
        allowLocalhostHttpForTest = allowLocalhostHttpForTest,
        networkFactory = networkClientFactory,
    )

    val acmsApiService: AcmsApiService =
        retrofitClient.createService(AcmsApiService::class.java) ?: UnconfiguredAcmsApiService

    val systemHealthRepository: SystemHealthRepository = SystemHealthRepository(
        acmsApiService = acmsApiService,
        isBackendConfigured = isBackendConfigured,
    )

    val authApiService: AuthApiService =
        retrofitClient.createService(AuthApiService::class.java) ?: UnconfiguredAuthApiService

    val authRepository: AuthRepository = AuthRepository(
        apiService = authApiService,
        sessionStore = sessionStore,
        sessionManager = sessionManager,
    )

    val consularApiService: ConsularApiService =
        retrofitClient.createService(ConsularApiService::class.java) ?: UnconfiguredConsularApiService

    val consularRepository: ConsularRepository = ConsularRepository(
        apiService = consularApiService,
    )
}

private object UnconfiguredAcmsApiService : AcmsApiService {
    override suspend fun getMobileHealth(): MobileHealthResponse {
        error("ACMS_BASE_URL is not configured.")
    }
}

private object UnconfiguredAuthApiService : AuthApiService {
    override suspend fun login(request: MobileLoginRequest): MobileAuthResponse {
        error("ACMS_BASE_URL is not configured.")
    }

    override suspend fun verifyMfa(request: MfaVerifyRequest): MobileAuthResponse {
        error("ACMS_BASE_URL is not configured.")
    }

    override suspend fun completeFaceChallenge(request: FaceCompleteRequest): MobileAuthResponse {
        error("ACMS_BASE_URL is not configured.")
    }

    override suspend fun refreshToken(request: RefreshTokenRequest): RefreshTokenResponse {
        error("ACMS_BASE_URL is not configured.")
    }

    override suspend fun logout(request: LogoutRequest): LogoutResponse {
        error("ACMS_BASE_URL is not configured.")
    }

    override suspend fun logoutAll(): LogoutResponse {
        error("ACMS_BASE_URL is not configured.")
    }

    override suspend fun getMe(): AuthMeResponse {
        error("ACMS_BASE_URL is not configured.")
    }

    override suspend fun getMeWithToken(bearerAuthorization: String): AuthMeResponse {
        error("ACMS_BASE_URL is not configured.")
    }

    override suspend fun forgotPassword(request: ForgotPasswordRequest): ApiStatusResponse {
        error("ACMS_BASE_URL is not configured.")
    }

    override suspend fun register(request: RegisterRequest): ApiStatusResponse {
        error("ACMS_BASE_URL is not configured.")
    }
}

private object UnconfiguredConsularApiService : ConsularApiService {
    override suspend fun submitApplication(
        request: ConsularSubmissionRequest,
    ): ConsularServiceResultResponse {
        error("ACMS_BASE_URL is not configured.")
    }

    override suspend fun fetchServiceStatus(
        trackingCode: String,
    ): ConsularServiceResultResponse {
        error("ACMS_BASE_URL is not configured.")
    }
}
