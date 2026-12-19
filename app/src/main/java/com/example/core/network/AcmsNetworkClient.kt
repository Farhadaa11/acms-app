package com.example.core.network

import com.example.BuildConfig
import com.example.core.config.AcmsApiConfig
import com.squareup.moshi.Moshi
import com.squareup.moshi.kotlin.reflect.KotlinJsonAdapterFactory
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import okhttp3.Authenticator
import okhttp3.ConnectionSpec
import okhttp3.Interceptor
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.Response
import okhttp3.Route
import okhttp3.logging.HttpLoggingInterceptor
import retrofit2.Retrofit
import retrofit2.converter.moshi.MoshiConverterFactory
import java.util.concurrent.TimeUnit

data class RefreshedTokenPair(
    val accessToken: String,
    val expiresAtEpochSec: Long,
    val refreshToken: String? = null,
    val refreshExpiresAtEpochSec: Long? = null,
)

interface AccessTokenProvider {
    suspend fun currentAccessToken(): String?
    suspend fun currentRefreshToken(): String? = null
    suspend fun currentDeviceId(): String? = null
}

fun interface TokenRefreshDelegate {
    suspend fun refreshAccessToken(refreshToken: String, deviceId: String?): RefreshedTokenPair?
}

interface SessionInvalidationListener {
    suspend fun onRefreshFailed()
}

/**
 * Attaches ACMS headers (`Accept: application/json` unless overridden by caller, `Cache-Control: no-store`,
 * `X-ACMS-Channel: mobile`) and Bearer / device headers strictly when targeting the configured ACMS origin.
 * Never sends authentication tokens to an unrelated domain.
 */
class AcmsAuthHeaderInterceptor(
    private val tokenProvider: AccessTokenProvider? = null,
    private val channelHeaderValue: String? = "mobile",
    private val allowedOriginHost: String? = null,
) : Interceptor {

    override fun intercept(chain: Interceptor.Chain): Response {
        val original = chain.request()
        val skipAuth = original.header(HEADER_INTERNAL_NO_AUTH) == "true"

        val builder = original.newBuilder()
            .removeHeader(HEADER_INTERNAL_NO_AUTH)
            .header("Accept-Language", com.example.localization.RequestLocale.current.code)
            .header("Cache-Control", "no-store")

        if (original.header("Accept") == null) {
            builder.header("Accept", "application/json")
        }

        val isSameOrigin = allowedOriginHost == null ||
            original.url.host.equals(allowedOriginHost, ignoreCase = true)

        if (!channelHeaderValue.isNullOrBlank() && isSameOrigin) {
            builder.header(HEADER_CHANNEL, channelHeaderValue)
        }

        if (!skipAuth && isSameOrigin && tokenProvider != null && original.header(HEADER_AUTHORIZATION) == null) {
            val (token, deviceId) = runBlocking {
                tokenProvider.currentAccessToken() to tokenProvider.currentDeviceId()
            }
            if (!token.isNullOrBlank()) {
                builder.header(HEADER_AUTHORIZATION, "Bearer $token")
            }
            if (!deviceId.isNullOrBlank()) {
                builder.header(HEADER_DEVICE_ID, deviceId)
            }
        }

        return chain.proceed(builder.build())
    }

    companion object {
        const val HEADER_AUTHORIZATION = "Authorization"
        const val HEADER_CHANNEL = "X-ACMS-Channel"
        const val HEADER_DEVICE_ID = "X-Device-Id"
        const val HEADER_INTERNAL_NO_AUTH = "X-Acms-No-Auth"
        const val HEADER_IDEMPOTENCY_KEY = "Idempotency-Key"
    }
}

/**
 * Single-flight OkHttp Authenticator for 401 token rotation on protected endpoints.
 * Skips public/challenge endpoints (including `/auth/face/step` where 401 carries `session.steps`).
 */
class AcmsTokenAuthenticator(
    private val tokenProvider: AccessTokenProvider,
    private val refreshDelegate: TokenRefreshDelegate? = null,
    private val onTokensRefreshed: (suspend (RefreshedTokenPair) -> Unit)? = null,
    private val invalidationListener: SessionInvalidationListener? = null,
) : Authenticator {

    private val refreshMutex = Mutex()

    override fun authenticate(route: Route?, response: Response): Request? {
        if (refreshDelegate == null) return null
        if (responseCount(response) >= MAX_AUTH_RETRIES) return null

        val requestPath = response.request.url.encodedPath
        if (NON_REFRESHABLE_AUTH_PATHS.any { requestPath.endsWith(it, ignoreCase = true) }) {
            return null
        }

        val failedToken = response.request.header(AcmsAuthHeaderInterceptor.HEADER_AUTHORIZATION)
            ?.removePrefix("Bearer ")
            ?.trim()

        val updatedAccessToken = runBlocking {
            refreshMutex.withLock {
                val latestToken = tokenProvider.currentAccessToken()
                if (!latestToken.isNullOrBlank() && latestToken != failedToken) {
                    return@withLock latestToken
                }

                val refreshToken = tokenProvider.currentRefreshToken()
                if (refreshToken.isNullOrBlank()) {
                    invalidationListener?.onRefreshFailed()
                    return@withLock null
                }

                val refreshed = refreshDelegate.refreshAccessToken(
                    refreshToken = refreshToken,
                    deviceId = tokenProvider.currentDeviceId(),
                )
                if (refreshed == null || refreshed.accessToken.isBlank() || refreshed.refreshToken.isNullOrBlank()) {
                    invalidationListener?.onRefreshFailed()
                    return@withLock null
                }

                onTokensRefreshed?.invoke(refreshed)
                refreshed.accessToken
            }
        } ?: return null

        return response.request.newBuilder()
            .header(AcmsAuthHeaderInterceptor.HEADER_AUTHORIZATION, "Bearer $updatedAccessToken")
            .build()
    }

    private fun responseCount(response: Response): Int {
        var count = 1
        var prior = response.priorResponse
        while (prior != null) {
            count++
            prior = prior.priorResponse
        }
        return count
    }

    companion object {
        private const val MAX_AUTH_RETRIES = 2
        private val NON_REFRESHABLE_AUTH_PATHS = setOf(
            "mobile/auth/login",
            "mobile/auth/refresh",
            "mobile/auth/mfa/verify",
            "mobile/auth/logout",
            "auth/login",
            "auth/refresh",
            "auth/mfa/verify",
            "auth/face-complete",
            "auth/logout",
            "auth/face/challenge",
            "auth/face/step",
            "auth/register",
            "auth/email/resend",
            "auth/email/verify",
            "auth/password-recovery/start",
            "auth/password-recovery/verify",
            "auth/password-recovery/reset",
        )
    }
}

/**
 * Shared TLS-hardened OkHttp + Moshi + Retrofit factory used across all ACMS Android modules.
 */
class AcmsNetworkClientFactory(
    private val tokenProvider: AccessTokenProvider? = null,
    private val refreshDelegate: TokenRefreshDelegate? = null,
    private val onTokensRefreshed: (suspend (RefreshedTokenPair) -> Unit)? = null,
    private val invalidationListener: SessionInvalidationListener? = null,
    private val channelHeaderValue: String? = "mobile",
    private val allowedOriginHost: String? = null,
) {
    val moshi: Moshi = Moshi.Builder()
        .addLast(KotlinJsonAdapterFactory())
        .build()

    fun createOkHttpClient(
        isHttps: Boolean,
        enableDebugLogging: Boolean = BuildConfig.DEBUG,
    ): OkHttpClient {
        val connectionSpecs = if (isHttps) {
            listOf(ConnectionSpec.MODERN_TLS, ConnectionSpec.COMPATIBLE_TLS)
        } else {
            listOf(ConnectionSpec.CLEARTEXT)
        }

        val builder = OkHttpClient.Builder()
            .connectionSpecs(connectionSpecs)
            .connectTimeout(15, TimeUnit.SECONDS)
            .readTimeout(30, TimeUnit.SECONDS)
            .writeTimeout(60, TimeUnit.SECONDS)
            .retryOnConnectionFailure(false)
            .followRedirects(false)
            .followSslRedirects(false)
            .addInterceptor(
                AcmsAuthHeaderInterceptor(
                    tokenProvider = tokenProvider,
                    channelHeaderValue = channelHeaderValue,
                    allowedOriginHost = allowedOriginHost,
                ),
            )

        if (tokenProvider != null && refreshDelegate != null) {
            builder.authenticator(
                AcmsTokenAuthenticator(
                    tokenProvider = tokenProvider,
                    refreshDelegate = refreshDelegate,
                    onTokensRefreshed = onTokensRefreshed,
                    invalidationListener = invalidationListener,
                ),
            )
        }

        if (enableDebugLogging) {
            // Log ONLY request method/URL/status (BASIC). Never log bodies, tokens, photos, or OTPs.
            val logging = HttpLoggingInterceptor().apply {
                level = HttpLoggingInterceptor.Level.BASIC
                redactHeader(AcmsAuthHeaderInterceptor.HEADER_AUTHORIZATION)
                redactHeader(AcmsAuthHeaderInterceptor.HEADER_DEVICE_ID)
                redactHeader("Cookie")
                redactHeader("Set-Cookie")
                redactHeader("X-Api-Key")
            }
            builder.addInterceptor(logging)
        }

        return builder.build()
    }

    fun createRetrofit(
        baseUrl: String,
        allowLocalhostHttpForTest: Boolean = false,
        enableDebugLogging: Boolean = BuildConfig.DEBUG,
    ): Retrofit {
        val retrofitUrl = AcmsApiConfig.normalizeRetrofitBaseUrl(baseUrl)
        val isHttps = retrofitUrl.startsWith("https://", ignoreCase = true)
        val host = AcmsApiConfig.deriveOriginHost(retrofitUrl).orEmpty()
        val isLocalDev = allowLocalhostHttpForTest &&
            retrofitUrl.startsWith("http://", ignoreCase = true) &&
            AcmsApiConfig.isLocalDevHost(host)

        require(retrofitUrl.isNotEmpty() && (isHttps || isLocalDev)) {
            "Cleartext HTTP is prohibited for ACMS endpoints."
        }

        return Retrofit.Builder()
            .baseUrl(retrofitUrl)
            .client(createOkHttpClient(isHttps = isHttps, enableDebugLogging = enableDebugLogging))
            .addConverterFactory(MoshiConverterFactory.create(moshi))
            .build()
    }
}
