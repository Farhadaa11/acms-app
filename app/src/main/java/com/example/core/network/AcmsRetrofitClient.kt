package com.example.core.network

import com.example.BuildConfig
import com.example.core.config.AcmsApiConfig
import retrofit2.Retrofit

/**
 * Centralized Retrofit builder backed by [AcmsNetworkClientFactory] and [AcmsApiConfig].
 * Enforces HTTPS in production, attaches consistent mobile channel & bearer headers,
 * and rejects duplicate or unconfigured base URLs.
 */
class AcmsRetrofitClient(
    private val baseUrl: String = AcmsApiConfig.normalizeMobileBaseUrl(),
    private val allowLocalhostHttpForTest: Boolean = false,
    private val networkFactory: AcmsNetworkClientFactory = AcmsNetworkClientFactory(),
) {
    val normalizedBaseUrl: String = AcmsApiConfig.normalizeMobileBaseUrl(baseUrl)

    val isConfigured: Boolean = AcmsApiConfig.isValidConfiguredBaseUrl(
        rawUrl = normalizedBaseUrl,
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
