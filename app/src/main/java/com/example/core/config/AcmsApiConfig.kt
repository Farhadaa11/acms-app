package com.example.core.config

import com.example.BuildConfig
import java.net.URI

/**
 * Single centralized API URL configuration for ACMS Citizen.
 * Reads [BuildConfig.ACMS_BASE_URL] (injected from .env / .env.example via Secrets Gradle Plugin),
 * normalizes trailing slashes, prevents accidental duplicate `/api/mobile/` segments,
 * and ensures release builds never accept cleartext HTTP.
 */
object AcmsApiConfig {
    const val ENV_VAR_NAME = "ACMS_BASE_URL"
    const val MOBILE_API_SEGMENT = "api/mobile/"

    fun rawConfiguredUrl(): String = BuildConfig.ACMS_BASE_URL

    fun normalizeMobileBaseUrl(rawUrl: String = rawConfiguredUrl()): String {
        val trimmed = rawUrl.trim()
        if (trimmed.isEmpty() || trimmed.equals("UNCONFIGURED", ignoreCase = true)) {
            return ""
        }

        val parsed = runCatching { URI(trimmed) }.getOrNull() ?: return ""
        val scheme = parsed.scheme?.lowercase() ?: return ""
        val host = parsed.host ?: return ""
        if (host.isBlank()) return ""

        var path = (parsed.rawPath ?: "").trim()
        while (path.contains("//")) {
            path = path.replace("//", "/")
        }
        // Collapse accidental duplicate `/api/mobile/api/mobile`
        while (path.contains("/api/mobile/api/mobile", ignoreCase = true)) {
            path = path.replace(Regex("/api/mobile/api/mobile", RegexOption.IGNORE_CASE), "/api/mobile")
        }

        val normalizedPath = when {
            path.isEmpty() || path == "/" -> "/$MOBILE_API_SEGMENT"
            path.endsWith("/api/mobile", ignoreCase = true) -> "$path/"
            path.endsWith("/api/mobile/", ignoreCase = true) -> path
            else -> if (path.endsWith("/")) path else "$path/"
        }

        val portPart = if (parsed.port != -1) ":${parsed.port}" else ""
        return "$scheme://$host$portPart$normalizedPath"
    }

    fun isValidConfiguredBaseUrl(
        rawUrl: String = rawConfiguredUrl(),
        allowLoopbackHttpForTest: Boolean = false,
    ): Boolean {
        val normalized = normalizeMobileBaseUrl(rawUrl)
        if (normalized.isEmpty()) return false
        if (normalized.startsWith("https://", ignoreCase = true)) return true
        if (allowLoopbackHttpForTest &&
            (normalized.startsWith("http://localhost", ignoreCase = true) ||
                normalized.startsWith("http://127.0.0.1", ignoreCase = true))
        ) {
            return true
        }
        return false
    }

    fun deriveServerRootUrl(mobileBaseUrl: String = normalizeMobileBaseUrl()): String {
        val normalized = normalizeMobileBaseUrl(mobileBaseUrl)
        if (normalized.isEmpty()) return ""
        val parsed = runCatching { URI(normalized) }.getOrNull() ?: return ""
        val portPart = if (parsed.port != -1) ":${parsed.port}" else ""
        return "${parsed.scheme}://${parsed.host}$portPart/"
    }
}
