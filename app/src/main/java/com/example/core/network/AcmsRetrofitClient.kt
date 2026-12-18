package com.example.core.network

import com.example.BuildConfig
import com.example.core.config.AcmsApiConfig
import retrofit2.Retrofit

/**
 * Centralized Retrofit builder backed by [AcmsNetworkClientFactory] and [AcmsApiConfig].
 * Enforces HTTPS in release builds, attaches consistent mobile channel & origin-scoped bearer headers,
 * and rejects duplicate or unconfigured base URLs.
 */
class AcmsRetrofitClient(
    private val baseUrl: String = AcmsApiConfig.normalizeRetrofitBaseUrl(),
    private val allowLocalhostHttpForTest: Boolean = BuildConfig.DEBUG,
    private val networkFactory: AcmsNetworkClientFactory = AcmsNetworkClientFactory(
        allowedOriginHost = AcmsApiConfig.deriveOriginHost(baseUrl),
    ),
) {
    val canonicalBaseUrl: String = AcmsApiConfig.normalizeApiBaseUrl(baseUrl)
    val normalizedBaseUrl: String = AcmsApiConfig.normalizeRetrofitBaseUrl(baseUrl)

    val isConfigured: Boolean = AcmsApiConfig.isValidConfiguredBaseUrl(
        rawUrl = canonicalBaseUrl,
        allowLoopbackHttpForTest = allowLocalhostHttpForTest,
    )

    private val retrofit: Retrofit? by lazy {
        if (!isConfigured) {
            null
        } else {
            networkFactory.createRetrofit(
                baseUrl = normalizedBaseUrl,
                allowLocalhostHttpForTest = allowLocalhostHttpForTest,
                enableDebugLogging = BuildConfig.DEBUG,
            )
        }
    }

    fun <T> createService(serviceClass: Class<T>): T? =
        retrofit?.create(serviceClass)
}
