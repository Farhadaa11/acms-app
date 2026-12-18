package com.example

import com.example.localization.AcmsLanguage
import com.example.webportal.AcmsWebPortalViewModel
import com.example.webportal.WebBlockKind
import com.example.webportal.WebNavigationDecision
import com.example.webportal.WebPortalAccessPolicy
import com.example.webportal.WebPortalConfigFactory
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class Phase2WebPortalUnitTest {

    private val tempTestConfig = WebPortalConfigFactory.create(
        rawApiOrWebUrl = "https://sandwich-the-air-seconds.trycloudflare.com/api",
    )

    private val futureProdConfig = WebPortalConfigFactory.create(
        rawApiOrWebUrl = "https://acms.mfa.gov.af/api",
    )

    @Test
    fun `config derives origin from centralized url and flags temporary cloudflare tunnel`() {
        assertTrue(tempTestConfig.isConfigured)
        assertTrue(tempTestConfig.isTemporaryTunnel)
        assertEquals("https://sandwich-the-air-seconds.trycloudflare.com/", tempTestConfig.entryUrl)
        assertEquals("sandwich-the-air-seconds.trycloudflare.com", tempTestConfig.allowedHost)

        assertTrue(futureProdConfig.isConfigured)
        assertFalse(futureProdConfig.isTemporaryTunnel)
        assertEquals("https://acms.mfa.gov.af/", futureProdConfig.entryUrl)
    }

    @Test
    fun `config rejects localhost, cleartext http, and unconfigured urls`() {
        val localCfg = WebPortalConfigFactory.create("http://localhost:8000/api")
        assertFalse(localCfg.isConfigured)

        val emulatorCfg = WebPortalConfigFactory.create("http://10.0.2.2:8000/api")
        assertFalse(emulatorCfg.isConfigured)

        val httpCfg = WebPortalConfigFactory.create("http://acms.example/api")
        assertFalse(httpCfg.isConfigured)

        val emptyCfg = WebPortalConfigFactory.create("")
        assertFalse(emptyCfg.isConfigured)
    }

    @Test
    fun `policy allows public, auth, citizen portal, and static asset routes`() {
        val allowedPaths = listOf(
            "/",
            "/fa",
            "/ps/services",
            "/en/login",
            "/register",
            "/forgot-password",
            "/portal",
            "/portal/cases/123",
            "/citizen/dashboard-help",
            "/services",
            "/requests/new",
            "/passport/apply",
            "/appointments",
            "/billing/invoices",
            "/pay/status",
            "/receipt/445",
            "/account/profile",
            "/_next/static/chunks/main.js",
            "/assets/app.css",
            "/api/services",
            "/api/account",
        )

        for (path in allowedPaths) {
            val url = "${tempTestConfig.originUrl}$path"
            val decision = WebPortalAccessPolicy.evaluateNavigation(url, tempTestConfig)
            assertTrue("Expected AllowInWebView for $url but got $decision", decision is WebNavigationDecision.AllowInWebView)
        }
    }

    @Test
    fun `policy strictly blocks dashboard, super, admin, staff and encoded bypass attempts`() {
        val blockedPaths = listOf(
            "/dashboard",
            "/dashboard/",
            "/dashboard/users",
            "/fa/dashboard/cases",
            "/ps-af/dashboard",
            "/super",
            "/super/tenants",
            "/en/super/audit",
            "/admin",
            "/admin/settings",
            "/staff/review",
            "/finance/ledger",
            "/operator/queue",
            "/gate/scanner",
            "/api/admin/users",
            "/api/dashboard/stats",
            "/%64ashboard/users",
            "/portal/../dashboard/users",
            "/%252fsuper/settings",
            "//dashboard//cases",
        )

        for (path in blockedPaths) {
            val url = "${tempTestConfig.originUrl}$path"
            val decision = WebPortalAccessPolicy.evaluateNavigation(url, tempTestConfig)
            assertTrue(
                "Expected BlockStaffOrAdminRoute for $url but got $decision",
                decision is WebNavigationDecision.BlockStaffOrAdminRoute,
            )
        }
    }

    @Test
    fun `policy enforces ssl, rejects dangerous schemes, and gates foreign hosts`() {
        val httpDecision = WebPortalAccessPolicy.evaluateNavigation(
            "http://sandwich-the-air-seconds.trycloudflare.com/portal",
            tempTestConfig,
        )
        assertTrue(httpDecision is WebNavigationDecision.BlockInsecureScheme)

        val jsDecision = WebPortalAccessPolicy.evaluateNavigation("javascript:alert(1)", tempTestConfig)
        assertTrue(jsDecision is WebNavigationDecision.BlockDangerousOrUnsupportedUrl)

        val fileDecision = WebPortalAccessPolicy.evaluateNavigation("file:///etc/passwd", tempTestConfig)
        assertTrue(fileDecision is WebNavigationDecision.BlockDangerousOrUnsupportedUrl)

        val intentDecision = WebPortalAccessPolicy.evaluateNavigation("intent://scan/#Intent;end", tempTestConfig)
        assertTrue(intentDecision is WebNavigationDecision.BlockDangerousOrUnsupportedUrl)

        val gatewayDecision = WebPortalAccessPolicy.evaluateNavigation(
            "https://shaparak.example-bank.ir/pay/123",
            tempTestConfig,
        )
        assertTrue(gatewayDecision is WebNavigationDecision.ExternalHostRequiresConfirmation)

        val unknownRouteDecision = WebPortalAccessPolicy.evaluateNavigation(
            "${tempTestConfig.originUrl}/unlisted-internal-endpoint",
            tempTestConfig,
        )
        assertTrue(unknownRouteDecision is WebNavigationDecision.BlockDisallowedPath)
    }

    @Test
    fun `camera origin and download url checks enforce same-origin https and block staff paths`() {
        assertTrue(
            WebPortalAccessPolicy.isAllowedOriginForCamera(
                "https://sandwich-the-air-seconds.trycloudflare.com",
                tempTestConfig,
            ),
        )
        assertFalse(
            WebPortalAccessPolicy.isAllowedOriginForCamera(
                "http://sandwich-the-air-seconds.trycloudflare.com",
                tempTestConfig,
            ),
        )
        assertFalse(
            WebPortalAccessPolicy.isAllowedOriginForCamera(
                "https://evil.example.com",
                tempTestConfig,
            ),
        )

        assertTrue(
            WebPortalAccessPolicy.isAllowedDownloadUrl(
                "https://sandwich-the-air-seconds.trycloudflare.com/api/documents/5?view=1",
                tempTestConfig,
            ),
        )
        assertFalse(
            WebPortalAccessPolicy.isAllowedDownloadUrl(
                "https://sandwich-the-air-seconds.trycloudflare.com/dashboard/export.csv",
                tempTestConfig,
            ),
        )
        assertFalse(
            WebPortalAccessPolicy.isAllowedDownloadUrl(
                "https://evil.example.com/payload.apk",
                tempTestConfig,
            ),
        )
    }

    @Test
    fun `view model tracks offline recovery, blocked routes, and language changes`() {
        val vm = AcmsWebPortalViewModel(tempTestConfig)
        assertEquals(tempTestConfig.entryUrl, vm.uiState.value.currentUrl)
        assertFalse(vm.uiState.value.showOfflineOverlay)

        vm.onNetworkConnectivityChanged(false)
        assertTrue(vm.uiState.value.showOfflineOverlay)

        vm.onMainFrameNetworkError()
        vm.onNetworkConnectivityChanged(true)
        assertFalse(vm.uiState.value.showOfflineOverlay)
        assertEquals(1, vm.uiState.value.reloadNonce)

        vm.onNavigationBlocked(WebBlockKind.STAFF_OR_ADMIN_ROUTE, "https://x.trycloudflare.com/dashboard")
        assertEquals(WebBlockKind.STAFF_OR_ADMIN_ROUTE, vm.uiState.value.blockKind)

        vm.goHome()
        assertNull(vm.uiState.value.blockKind)
        assertEquals(tempTestConfig.entryUrl, vm.uiState.value.currentUrl)

        vm.setLanguage(AcmsLanguage.PASHTO)
        assertEquals(AcmsLanguage.PASHTO, vm.uiState.value.language)
    }
}
