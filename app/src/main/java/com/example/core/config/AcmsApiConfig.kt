package com.example.core.config

import com.example.BuildConfig
import java.net.URI

/**
 * Single centralized API URL configuration for ACMS Citizen.
 *
 * Follows Laravel `/api` convention (`mobile-fa.md` Section 2):
 * - Canonical config `baseUrl` ends with `/api` and has NO trailing slash
 *   (e.g., `http://10.0.2.2:8000/api` for emulator dev, `https://acms.example/api` in production).
 * - Retrofit `baseUrl` appends `/` (`.../api/`) so relative routes (`mobile/health`, `account`,
 *   `services`, etc.) never duplicate `/api` and never drop the `/api` prefix.
 * - Release builds strictly require HTTPS.
 */
object AcmsApiConfig {
    const val ENV_VAR_NAME = "ACMS_BASE_URL"
    const val API_SUFFIX = "/api"

    fun rawConfiguredUrl(): String = BuildConfig.ACMS_BASE_URL

    /**
     * Normalizes an input URL to canonical `<scheme>://<host>[:port][/prefix]/api` without trailing slash.
     * Collapses legacy `/api/mobile` suffixes and accidental `/api/api` duplications.
     */
    fun normalizeApiBaseUrl(rawUrl: String = rawConfiguredUrl()): String {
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
        path = path.trimEnd('/')

        // Migrate legacy `/api/mobile` configuration to `/api`
        if (path.endsWith("/api/mobile", ignoreCase = true)) {
            path = path.dropLast("/mobile".length)
        }
        while (path.contains("/api/api", ignoreCase = true)) {
            path = path.replace(Regex("/api/api", RegexOption.IGNORE_CASE), "/api")
        }

        val normalizedPath = when {
            path.isEmpty() -> API_SUFFIX
            path.endsWith(API_SUFFIX, ignoreCase = true) -> path
            else -> "$path$API_SUFFIX"
        }

        val portPart = if (parsed.port != -1) ":${parsed.port}" else ""
        return "$scheme://$host$portPart$normalizedPath"
    }

    /**
     * Returns Retrofit-compatible baseUrl ending with `/` (e.g. `https://host/api/`).
     */
    fun normalizeRetrofitBaseUrl(rawUrl: String = rawConfiguredUrl()): String {
        val canonical = normalizeApiBaseUrl(rawUrl)
        return if (canonical.isEmpty()) "" else "$canonical/"
    }

    /**
     * Legacy alias kept for compatibility with existing callers/tests; returns canonical `/api/`.
     */
    fun normalizeMobileBaseUrl(rawUrl: String = rawConfiguredUrl()): String =
        normalizeRetrofitBaseUrl(rawUrl)

    fun isValidConfiguredBaseUrl(
        rawUrl: String = rawConfiguredUrl(),
        allowLoopbackHttpForTest: Boolean = BuildConfig.DEBUG,
    ): Boolean {
        val canonical = normalizeApiBaseUrl(rawUrl)
        if (canonical.isEmpty()) return false
        val parsed = runCatching { URI(canonical) }.getOrNull() ?: return false
        val scheme = parsed.scheme?.lowercase() ?: return false
        val host = parsed.host?.lowercase() ?: return false

        if (scheme == "https") return true
        if (scheme == "http" && allowLoopbackHttpForTest && isLocalDevHost(host)) {
            return true
        }
        return false
    }

    fun isLocalDevHost(host: String): Boolean {
        val clean = host.trim().lowercase()
        return clean == "10.0.2.2" ||
            clean == "localhost" ||
            clean == "127.0.0.1"
    }

    fun deriveOriginHost(rawUrl: String = rawConfiguredUrl()): String? {
        val canonical = normalizeApiBaseUrl(rawUrl)
        if (canonical.isEmpty()) return null
        return runCatching { URI(canonical).host?.lowercase() }.getOrNull()?.takeIf { it.isNotBlank() }
    }

    fun deriveOriginPort(rawUrl: String = rawConfiguredUrl()): Int {
        val canonical = normalizeApiBaseUrl(rawUrl)
        if (canonical.isEmpty()) return -1
        val parsed = runCatching { URI(canonical) }.getOrNull() ?: return -1
        return if (parsed.port != -1) parsed.port else if (parsed.scheme.equals("https", true)) 443 else 80
    }

    fun deriveServerRootUrl(rawUrl: String = rawConfiguredUrl()): String {
        val canonical = normalizeApiBaseUrl(rawUrl)
        if (canonical.isEmpty()) return ""
        val parsed = runCatching { URI(canonical) }.getOrNull() ?: return ""
        val portPart = if (parsed.port != -1) ":${parsed.port}" else ""
        return "${parsed.scheme}://${parsed.host}$portPart/"
    }

    /**
     * Resolves a server-returned relative URL (e.g. `/api/requests/form?id=12` or `documents/5?view=1`)
     * against the configured server origin without ever duplicating `/api` and rejecting foreign hosts
     * when [requireSameOrigin] is true.
     */
    fun resolveServerUrl(
        serverReturnedPath: String,
        configuredBaseUrl: String = rawConfiguredUrl(),
        requireSameOrigin: Boolean = true,
    ): String? {
        val trimmed = serverReturnedPath.trim()
        if (trimmed.isEmpty()) return null
        val canonicalBase = normalizeApiBaseUrl(configuredBaseUrl)
        if (canonicalBase.isEmpty()) return null

        val baseUri = runCatching { URI(canonicalBase) }.getOrNull() ?: return null
        val baseOrigin = "${baseUri.scheme}://${baseUri.host}${if (baseUri.port != -1) ":${baseUri.port}" else ""}"

        if (trimmed.startsWith("http://", ignoreCase = true) || trimmed.startsWith("https://", ignoreCase = true)) {
            val target = runCatching { URI(trimmed) }.getOrNull() ?: return null
            if (requireSameOrigin) {
                val targetPort = if (target.port != -1) target.port else if (target.scheme.equals("https", true)) 443 else 80
                val basePort = if (baseUri.port != -1) baseUri.port else if (baseUri.scheme.equals("https", true)) 443 else 80
                val sameHost = target.host.equals(baseUri.host, ignoreCase = true) &&
                    target.scheme.equals(baseUri.scheme, ignoreCase = true) &&
                    targetPort == basePort
                if (!sameHost) return null
            }
            return trimmed
        }

        val cleanRelative = trimmed.replace(Regex("^/api/api", RegexOption.IGNORE_CASE), "/api")
        return when {
            cleanRelative.startsWith("/api/", ignoreCase = true) ||
                cleanRelative.equals("/api", ignoreCase = true) -> "$baseOrigin$cleanRelative"
            cleanRelative.startsWith("/") -> "$baseOrigin$cleanRelative"
            cleanRelative.startsWith("api/", ignoreCase = true) -> "$baseOrigin/$cleanRelative"
            else -> "$canonicalBase/$cleanRelative"
        }
    }
}
