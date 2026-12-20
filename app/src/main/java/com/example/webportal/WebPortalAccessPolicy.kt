package com.example.webportal

import java.net.URI
import java.net.URLDecoder
import java.nio.charset.StandardCharsets

sealed class WebNavigationDecision {
    data class AllowInWebView(val normalizedUrl: String) : WebNavigationDecision()
    data class BlockStaffOrAdminRoute(val normalizedUrl: String, val matchedRule: String) : WebNavigationDecision()
    data class BlockInsecureScheme(val rawUrl: String, val scheme: String) : WebNavigationDecision()
    data class BlockDangerousOrUnsupportedUrl(val rawUrl: String) : WebNavigationDecision()
    data class ExternalHostRequiresConfirmation(val url: String, val host: String) : WebNavigationDecision()
    data class BlockDisallowedPath(val normalizedUrl: String) : WebNavigationDecision()
}

/**
 * Pure client-side navigation guard for the ACMS Citizen WebView.
 *
 * Security & Role Separation Contract:
 * 1. Mandatory HTTPS (no cleartext HTTP, no file/content/javascript/data/intent URLs).
 * 2. Strict host pinning to the configured ACMS origin; foreign HTTPS hosts (e.g. bank gateways)
 *    are never loaded inside the authenticated WebView and require explicit external handoff confirmation.
 * 3. Canonicalizes percent-encoding and dot-segments before blocking `/dashboard/...`, `/super/...`,
 *    `/admin/...`, `/staff/...`, and other internal/employee routes (with or without locale prefix).
 * 4. Server-side authorization MUST still enforce these role boundaries independently.
 */
object WebPortalAccessPolicy {

    private val localePrefixes = setOf(
        "fa", "fa-af", "ps", "ps-af", "en", "en-us", "en-gb", "dari", "pashto",
    )

    private val blockedStaffOrInternalPrefixes = listOf(
        "/dashboard",
        "/super",
        "/admin",
        "/staff",
        "/operator",
        "/employee",
        "/officer",
        "/consulate-staff",
        "/finance",
        "/finance-panel",
        "/gate",
        "/scanner",
        "/internal",
        "/console",
        "/horizon",
        "/telescope",
        "/nova",
        "/filament",
        "/phpmyadmin",
        "/api/dashboard",
        "/api/super",
        "/api/admin",
        "/api/staff",
        "/api/gate",
    )

    private val allowedCitizenAndPublicExactOrPrefixes = listOf(
        "/login",
        "/register",
        "/signup",
        "/email-verification",
        "/forgot-password",
        "/reset-password",
        "/logout",
        "/auth/login",
        "/auth/register",
        "/auth/logout",
        "/auth/mfa",
        "/auth/face",
        "/auth/email",
        "/auth/password-recovery",
        "/sanctum/csrf-cookie",
        "/locale",
        "/language",
        "/portal",
        "/citizen",
        "/account",
        "/profile",
        "/services",
        "/consular-services",
        "/requests",
        "/applications",
        "/my",
        "/passport",
        "/cases",
        "/documents",
        "/appointments",
        "/billing",
        "/invoices",
        "/pay",
        "/receipt",
        "/messages",
        "/notifications",
        "/transfers",
        "/biometric",
        "/verification",
        "/tariffs",
        "/rate",
        "/track",
        "/verify",
        "/complaints",
        "/announcements",
        "/faq",
        "/help",
        "/contact",
        "/privacy",
        "/terms",
        // Static/framework assets
        "/assets",
        "/_next",
        "/build",
        "/storage",
        "/public",
        "/css",
        "/js",
        "/images",
        "/img",
        "/fonts",
        "/media",
        "/favicon.ico",
        "/robots.txt",
        "/manifest.json",
        "/manifest.webmanifest",
        "/site.webmanifest",
        // Citizen web/API endpoints
        "/api/services",
        "/api/tariffs",
        "/api/rate",
        "/api/track",
        "/api/verify",
        "/api/complaints",
        "/api/announcements",
        "/api/theme",
        "/api/media",
        "/api/seo",
        "/api/account",
        "/api/my",
        "/api/requests",
        "/api/passport",
        "/api/documents",
        "/api/invoices",
        "/api/pay",
        "/api/receipt",
        "/api/appointments",
        "/api/transfers",
        "/api/auth",
        "/api/mobile",
        "/api/v1/biometric",
        "/api/messenger",
        "/api/face",
    )

    fun evaluateNavigation(
        rawUrl: String?,
        config: WebPortalConfig,
    ): WebNavigationDecision {
        val trimmed = rawUrl?.trim().orEmpty()
        if (trimmed.isEmpty() || !config.isConfigured || config.allowedHost.isBlank()) {
            return WebNavigationDecision.BlockDangerousOrUnsupportedUrl(trimmed)
        }

        val uri = runCatching { URI(trimmed).normalize() }.getOrNull()
            ?: return WebNavigationDecision.BlockDangerousOrUnsupportedUrl(trimmed)

        val scheme = uri.scheme?.lowercase().orEmpty()
        if (scheme == "http") {
            return WebNavigationDecision.BlockInsecureScheme(trimmed, scheme)
        }
        if (scheme != "https") {
            return WebNavigationDecision.BlockDangerousOrUnsupportedUrl(trimmed)
        }

        val host = uri.host?.lowercase().orEmpty()
        if (host.isBlank()) {
            return WebNavigationDecision.BlockDangerousOrUnsupportedUrl(trimmed)
        }

        // Foreign HTTPS host (e.g., bank payment gateway or external link) cannot open inside ACMS WebView.
        if (!host.equals(config.allowedHost, ignoreCase = true)) {
            return WebNavigationDecision.ExternalHostRequiresConfirmation(
                url = trimmed,
                host = host,
            )
        }

        val canonicalPath = canonicalizePath(uri.rawPath)
        val pathWithoutLocale = stripLocalePrefix(canonicalPath)

        // 1. Check staff/admin/internal route blocks FIRST (both raw canonical & locale-stripped).
        for (blocked in blockedStaffOrInternalPrefixes) {
            if (matchesPrefix(canonicalPath, blocked) || matchesPrefix(pathWithoutLocale, blocked)) {
                return WebNavigationDecision.BlockStaffOrAdminRoute(
                    normalizedUrl = trimmed,
                    matchedRule = blocked,
                )
            }
        }

        // 2. Allow root landing (`/` or `/fa`, `/ps`, `/en`) and explicitly allowed citizen/public routes.
        if (canonicalPath == "/" || pathWithoutLocale == "/") {
            return WebNavigationDecision.AllowInWebView(trimmed)
        }

        val isAllowedCitizenRoute = allowedCitizenAndPublicExactOrPrefixes.any { prefix ->
            matchesPrefix(canonicalPath, prefix) || matchesPrefix(pathWithoutLocale, prefix)
        }

        return if (isAllowedCitizenRoute) {
            WebNavigationDecision.AllowInWebView(trimmed)
        } else {
            WebNavigationDecision.BlockDisallowedPath(trimmed)
        }
    }

    /**
     * Strict same-origin HTTPS check for WebView hardware permissions (e.g. Camera capture).
     */
    fun isAllowedOriginForCamera(originUrl: String?, config: WebPortalConfig): Boolean {
        if (!config.isConfigured || originUrl.isNullOrBlank()) return false
        val uri = runCatching { URI(originUrl.trim()) }.getOrNull() ?: return false
        val scheme = uri.scheme?.lowercase() ?: return false
        val host = uri.host?.lowercase() ?: return false
        return scheme == "https" && host.equals(config.allowedHost, ignoreCase = true)
    }

    /**
     * Strict same-origin HTTPS check for downloadable attachments/receipts triggered from WebView.
     */
    fun isAllowedDownloadUrl(downloadUrl: String?, config: WebPortalConfig): Boolean {
        if (!config.isConfigured || downloadUrl.isNullOrBlank()) return false
        val uri = runCatching { URI(downloadUrl.trim()) }.getOrNull() ?: return false
        val scheme = uri.scheme?.lowercase() ?: return false
        val host = uri.host?.lowercase() ?: return false
        if (scheme != "https" || !host.equals(config.allowedHost, ignoreCase = true)) return false
        val canonicalPath = canonicalizePath(uri.rawPath)
        val pathWithoutLocale = stripLocalePrefix(canonicalPath)
        return blockedStaffOrInternalPrefixes.none {
            matchesPrefix(canonicalPath, it) || matchesPrefix(pathWithoutLocale, it)
        }
    }

    internal fun canonicalizePath(rawPath: String?): String {
        var current = (rawPath ?: "/").ifBlank { "/" }
        repeat(2) {
            current = runCatching {
                URLDecoder.decode(current.replace("+", "%2B"), StandardCharsets.UTF_8.name())
            }.getOrDefault(current)
        }
        current = current.replace('\\', '/')
        val normalized = runCatching { URI("https://placeholder.local$current").normalize().path }.getOrNull()
            ?: current
        val collapsed = normalized.replace(Regex("/+"), "/").lowercase()
        return if (collapsed.length > 1) collapsed.trimEnd('/') else collapsed.ifEmpty { "/" }
    }

    internal fun stripLocalePrefix(canonicalPath: String): String {
        if (canonicalPath == "/") return "/"
        val segments = canonicalPath.trimStart('/').split('/')
        if (segments.isEmpty()) return "/"
        val first = segments.first().lowercase()
        return if (first in localePrefixes) {
            val rest = segments.drop(1).joinToString("/")
            if (rest.isEmpty()) "/" else "/$rest"
        } else {
            canonicalPath
        }
    }

    private fun matchesPrefix(path: String, prefix: String): Boolean {
        return path == prefix || path.startsWith("$prefix/")
    }
}
