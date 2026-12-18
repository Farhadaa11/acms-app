package com.example.webportal

import com.example.BuildConfig
import com.example.core.config.AcmsApiConfig
import java.net.URI

/**
 * Centralized configuration for the experimental ACMS Citizen WebView portal.
 *
 * Derives its origin from the single centralized `ACMS_BASE_URL` setting.
 * While Production URL is not finalized, temporary Cloudflare tunnel URLs are explicitly flagged
 * as non-production test environments.
 */
data class WebPortalConfig(
    val entryUrl: String,
    val originUrl: String,
    val allowedHost: String,
    val isConfigured: Boolean,
    val isTemporaryTunnel: Boolean,
    val configurationError: String? = null,
)

object WebPortalConfigFactory {

    fun create(
        rawApiOrWebUrl: String = BuildConfig.ACMS_BASE_URL,
        allowLoopbackForUnitTest: Boolean = false,
    ): WebPortalConfig {
        val trimmed = rawApiOrWebUrl.trim()
        if (trimmed.isEmpty() || trimmed.equals("UNCONFIGURED", ignoreCase = true)) {
            return WebPortalConfig(
                entryUrl = "",
                originUrl = "",
                allowedHost = "",
                isConfigured = false,
                isTemporaryTunnel = false,
                configurationError = "ACMS_BASE_URL is not configured.",
            )
        }

        // Derive root server origin from centralized ACMS_BASE_URL without hardcoding URLs.
        val rootWithSlash = AcmsApiConfig.deriveServerRootUrl(trimmed)
        if (rootWithSlash.isBlank()) {
            return WebPortalConfig(
                entryUrl = "",
                originUrl = "",
                allowedHost = "",
                isConfigured = false,
                isTemporaryTunnel = false,
                configurationError = "Invalid ACMS_BASE_URL format.",
            )
        }

        val parsed = runCatching { URI(rootWithSlash) }.getOrNull()
        val scheme = parsed?.scheme?.lowercase().orEmpty()
        val host = parsed?.host?.lowercase().orEmpty()

        val isLocal = AcmsApiConfig.isLocalDevHost(host)
        if (scheme != "https" && !(allowLoopbackForUnitTest && scheme == "http" && isLocal)) {
            return WebPortalConfig(
                entryUrl = "",
                originUrl = "",
                allowedHost = "",
                isConfigured = false,
                isTemporaryTunnel = false,
                configurationError = "HTTPS is mandatory for the ACMS Web Portal.",
            )
        }

        if (isLocal && !allowLoopbackForUnitTest) {
            return WebPortalConfig(
                entryUrl = "",
                originUrl = "",
                allowedHost = "",
                isConfigured = false,
                isTemporaryTunnel = false,
                configurationError = "Localhost URLs are prohibited for the Web Portal.",
            )
        }

        val cleanOrigin = rootWithSlash.trimEnd('/')
        val isTemp = host.endsWith(".trycloudflare.com") ||
            host.endsWith(".ngrok.io") ||
            host.endsWith(".ngrok-free.app")

        return WebPortalConfig(
            entryUrl = "$cleanOrigin/",
            originUrl = cleanOrigin,
            allowedHost = host,
            isConfigured = true,
            isTemporaryTunnel = isTemp,
            configurationError = null,
        )
    }
}
