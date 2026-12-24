package com.example.webportal

import android.Manifest
import android.annotation.SuppressLint
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.net.Uri
import android.os.Build
import android.net.http.SslError
import android.view.ViewGroup
import android.webkit.CookieManager
import android.webkit.PermissionRequest
import android.webkit.SslErrorHandler
import android.webkit.ValueCallback
import android.webkit.WebChromeClient
import android.webkit.WebResourceError
import android.webkit.WebResourceRequest
import android.webkit.WebResourceResponse
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.outlined.Block
import androidx.compose.material.icons.outlined.CameraAlt
import androidx.compose.material.icons.outlined.CloudOff
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.Print
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.UploadFile
import androidx.compose.material.icons.outlined.WarningAmber
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.BuildConfig
import com.example.ui.theme.AcmsButtonShape
import com.example.ui.theme.AcmsCardShape
import kotlinx.coroutines.launch

@Composable
fun AcmsWebPortalScreen(
    viewModel: AcmsWebPortalViewModel,
    onNavigateBackToNative: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val scope = rememberCoroutineScope()
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val strings = remember(uiState.language) { AcmsWebPortalStringCatalog.forLanguage(uiState.language) }
    val snackbarHostState = remember { SnackbarHostState() }

    var webViewRef by remember { mutableStateOf<WebView?>(null) }
    var pendingFileCallback by remember { mutableStateOf<ValueCallback<Array<Uri>>?>(null) }
    var showUploadChoiceDialog by remember { mutableStateOf(false) }
    var pendingCameraCaptureUri by remember { mutableStateOf<Uri?>(null) }
    var pendingWebPermissionRequest by remember { mutableStateOf<PermissionRequest?>(null) }

    fun cancelPendingFileUpload() {
        pendingFileCallback?.onReceiveValue(null)
        pendingFileCallback = null
        showUploadChoiceDialog = false
    }

    val filePickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenMultipleDocuments(),
    ) { uris ->
        val callback = pendingFileCallback
        pendingFileCallback = null
        if (callback != null) {
            callback.onReceiveValue(if (uris.isEmpty()) null else uris.toTypedArray())
        }
    }

    val cameraPictureLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.TakePicture(),
    ) { captured ->
        val callback = pendingFileCallback
        val uri = pendingCameraCaptureUri
        pendingFileCallback = null
        pendingCameraCaptureUri = null
        if (callback != null) {
            callback.onReceiveValue(if (captured && uri != null) arrayOf(uri) else null)
        }
    }

    val cameraPermissionForUploadLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission(),
    ) { granted ->
        if (granted) {
            val captureUri = AcmsWebFileAndPrintHelper.createCameraUploadUri(context)
            pendingCameraCaptureUri = captureUri
            cameraPictureLauncher.launch(captureUri)
        } else {
            cancelPendingFileUpload()
            viewModel.showStatusMessage(strings.cameraPermissionRequired)
        }
    }

    val cameraPermissionForWebRtcLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission(),
    ) { granted ->
        val req = pendingWebPermissionRequest
        pendingWebPermissionRequest = null
        if (req != null) {
            if (granted) {
                req.grant(arrayOf(PermissionRequest.RESOURCE_VIDEO_CAPTURE))
            } else {
                req.deny()
                viewModel.showStatusMessage(strings.cameraPermissionRequired)
            }
        }
    }

    // Observe real-time network connectivity for Offline handling.
    LaunchedEffect(context) {
        AcmsWebNetworkMonitor.observeConnectivity(context).collect { connected ->
            viewModel.onNetworkConnectivityChanged(connected)
        }
    }

    // Show status snackbars (downloads, print, permission rationale).
    LaunchedEffect(uiState.statusBannerMessage) {
        val msg = uiState.statusBannerMessage ?: return@LaunchedEffect
        snackbarHostState.showSnackbar(msg)
        viewModel.consumeStatusMessage()
    }

    // Handle reload / reset triggers safely.
    LaunchedEffect(uiState.reloadNonce) {
        if (uiState.reloadNonce > 0) {
            val wv = webViewRef
            if (wv != null) {
                if (wv.url.isNullOrBlank() && uiState.config.isConfigured) {
                    wv.loadUrl(uiState.config.entryUrl)
                } else {
                    wv.reload()
                }
            }
        }
    }
    LaunchedEffect(uiState.homeResetNonce) {
        if (uiState.homeResetNonce > 0 && uiState.config.isConfigured) {
            webViewRef?.loadUrl(uiState.config.entryUrl)
        }
    }

    // Lifecycle & cleanup discipline so WebView never leaks.
    DisposableEffect(lifecycleOwner, webViewRef) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_RESUME -> webViewRef?.onResume()
                Lifecycle.Event.ON_PAUSE -> webViewRef?.onPause()
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
        }
    }

    DisposableEffect(Unit) {
        onDispose {
            pendingFileCallback?.onReceiveValue(null)
            pendingFileCallback = null
            pendingWebPermissionRequest?.deny()
            pendingWebPermissionRequest = null
            webViewRef?.apply {
                stopLoading()
                webChromeClient = null
                destroy()
            }
            webViewRef = null
        }
    }

    BackHandler {
        val wv = webViewRef
        if (uiState.blockKind != null || uiState.showOfflineOverlay) {
            viewModel.goHome()
        } else if (wv != null && wv.canGoBack()) {
            wv.goBack()
        } else {
            onNavigateBackToNative()
        }
    }

    Scaffold(
        modifier = modifier
            .fillMaxSize()
            .safeDrawingPadding()
            .testTag("acms_web_portal_screen"),
        snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
        topBar = {
            Column(modifier = Modifier.fillMaxWidth()) {
                Surface(
                    color = MaterialTheme.colorScheme.surface,
                    tonalElevation = 2.dp,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 8.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        IconButton(
                            onClick = {
                                val wv = webViewRef
                                if (wv != null && wv.canGoBack()) {
                                    wv.goBack()
                                } else {
                                    onNavigateBackToNative()
                                }
                            },
                            modifier = Modifier.testTag("web_portal_back_button"),
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                                contentDescription = strings.backCd,
                                tint = MaterialTheme.colorScheme.primary,
                            )
                        }

                        Column(
                            modifier = Modifier
                                .weight(1f)
                                .padding(horizontal = 6.dp),
                        ) {
                            Text(
                                text = uiState.pageTitle.ifBlank { strings.portalTitle },
                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            if (uiState.config.isConfigured) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(
                                        imageVector = Icons.Outlined.Lock,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(12.dp),
                                    )
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text(
                                        text = uiState.config.allowedHost,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }
                            }
                        }

                        IconButton(
                            onClick = { viewModel.goHome() },
                            modifier = Modifier.testTag("web_portal_home_button"),
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.Home,
                                contentDescription = strings.homeCd,
                            )
                        }

                        IconButton(
                            onClick = {
                                val msg = AcmsWebFileAndPrintHelper.printCurrentWebPage(
                                    context = context,
                                    webView = webViewRef,
                                    documentTitle = uiState.pageTitle,
                                    strings = strings,
                                )
                                viewModel.showStatusMessage(msg)
                            },
                            modifier = Modifier.testTag("web_portal_print_button"),
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.Print,
                                contentDescription = strings.printCd,
                            )
                        }

                        IconButton(
                            onClick = { viewModel.retry() },
                            modifier = Modifier.testTag("web_portal_refresh_button"),
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.Refresh,
                                contentDescription = strings.refreshCd,
                            )
                        }
                    }
                }

                if (uiState.config.isTemporaryTunnel) {
                    Surface(
                        color = MaterialTheme.colorScheme.secondaryContainer,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("web_portal_test_tunnel_banner"),
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.WarningAmber,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSecondaryContainer,
                                modifier = Modifier.size(16.dp),
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = strings.testTunnelBadge,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSecondaryContainer,
                            )
                        }
                    }
                }

                if (uiState.isLoading) {
                    LinearProgressIndicator(
                        progress = { (uiState.progress.coerceIn(5, 100)) / 100f },
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            }
        },
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
        ) {
            if (!uiState.config.isConfigured) {
                WebPortalStatusOverlay(
                    icon = {
                        Icon(
                            imageVector = Icons.Outlined.WarningAmber,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.error,
                            modifier = Modifier.size(48.dp),
                        )
                    },
                    title = strings.unconfiguredTitle,
                    description = uiState.config.configurationError.orEmpty(),
                    primaryButtonText = strings.backCd,
                    onPrimaryClick = onNavigateBackToNative,
                    secondaryButtonText = null,
                    onSecondaryClick = null,
                    testTag = "web_portal_unconfigured_card",
                )
            } else {
                HardenedAcmsWebView(
                    config = uiState.config,
                    onWebViewCreated = { webViewRef = it },
                    onPageStarted = viewModel::onPageStarted,
                    onProgressChanged = viewModel::onProgressChanged,
                    onPageFinished = viewModel::onPageFinished,
                    onHistoryUpdated = viewModel::onHistoryUpdated,
                    onMainFrameError = viewModel::onMainFrameNetworkError,
                    onMainFrameHttpError = viewModel::onMainFrameHttpError,
                    onBlockedRoute = viewModel::onNavigationBlocked,
                    onExternalUrl = viewModel::onExternalUrlRequested,
                    onShowFileChooser = { callback, _ ->
                        pendingFileCallback?.onReceiveValue(null)
                        pendingFileCallback = callback
                        showUploadChoiceDialog = true
                        true
                    },
                    onCameraPermissionRequest = { request ->
                        val origin = request.origin?.toString()
                        val wantsVideoOnly = request.resources.all { it == PermissionRequest.RESOURCE_VIDEO_CAPTURE }
                        if (!wantsVideoOnly || !WebPortalAccessPolicy.isAllowedOriginForCamera(origin, uiState.config)) {
                            request.deny()
                        } else {
                            val hasPerm = ContextCompat.checkSelfPermission(
                                context,
                                Manifest.permission.CAMERA,
                            ) == PackageManager.PERMISSION_GRANTED
                            if (hasPerm) {
                                request.grant(arrayOf(PermissionRequest.RESOURCE_VIDEO_CAPTURE))
                            } else {
                                pendingWebPermissionRequest?.deny()
                                pendingWebPermissionRequest = request
                                cameraPermissionForWebRtcLauncher.launch(Manifest.permission.CAMERA)
                            }
                        }
                    },
                    onDownloadRequested = { url, disposition, mime, ua ->
                        scope.launch {
                            val resultMsg = AcmsWebFileAndPrintHelper.downloadFileSafely(
                                context = context,
                                url = url,
                                contentDisposition = disposition,
                                mimeType = mime,
                                userAgent = ua,
                                config = uiState.config,
                                strings = strings,
                            )
                            viewModel.showStatusMessage(resultMsg)
                        }
                    },
                )

                when (uiState.blockKind) {
                    WebBlockKind.STAFF_OR_ADMIN_ROUTE -> {
                        WebPortalStatusOverlay(
                            icon = {
                                Icon(
                                    imageVector = Icons.Outlined.Block,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.error,
                                    modifier = Modifier.size(48.dp),
                                )
                            },
                            title = strings.blockedStaffTitle,
                            description = strings.blockedStaffDescription,
                            primaryButtonText = strings.goHomeButton,
                            onPrimaryClick = viewModel::goHome,
                            secondaryButtonText = strings.backCd,
                            onSecondaryClick = onNavigateBackToNative,
                            testTag = "web_portal_blocked_staff_card",
                        )
                    }

                    WebBlockKind.DISALLOWED_PATH -> {
                        WebPortalStatusOverlay(
                            icon = {
                                Icon(
                                    imageVector = Icons.Outlined.Block,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.error,
                                    modifier = Modifier.size(48.dp),
                                )
                            },
                            title = strings.blockedStaffTitle,
                            description = strings.blockedPathDescription,
                            primaryButtonText = strings.goHomeButton,
                            onPrimaryClick = viewModel::goHome,
                            secondaryButtonText = null,
                            onSecondaryClick = null,
                            testTag = "web_portal_blocked_path_card",
                        )
                    }

                    WebBlockKind.SSL_ERROR -> {
                        WebPortalStatusOverlay(
                            icon = {
                                Icon(
                                    imageVector = Icons.Outlined.Lock,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.error,
                                    modifier = Modifier.size(48.dp),
                                )
                            },
                            title = strings.sslErrorTitle,
                            description = strings.sslErrorDescription,
                            primaryButtonText = strings.goHomeButton,
                            onPrimaryClick = viewModel::goHome,
                            secondaryButtonText = strings.backCd,
                            onSecondaryClick = onNavigateBackToNative,
                            testTag = "web_portal_ssl_error_card",
                        )
                    }

                    WebBlockKind.INSECURE_HTTP -> {
                        WebPortalStatusOverlay(
                            icon = {
                                Icon(
                                    imageVector = Icons.Outlined.Lock,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.error,
                                    modifier = Modifier.size(48.dp),
                                )
                            },
                            title = strings.sslErrorTitle,
                            description = strings.insecureHttpBlocked,
                            primaryButtonText = strings.goHomeButton,
                            onPrimaryClick = viewModel::goHome,
                            secondaryButtonText = null,
                            onSecondaryClick = null,
                            testTag = "web_portal_http_blocked_card",
                        )
                    }

                    null -> Unit
                }

                if (uiState.blockKind == null && uiState.showOfflineOverlay) {
                    WebPortalStatusOverlay(
                        icon = {
                            Icon(
                                imageVector = Icons.Outlined.CloudOff,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(48.dp),
                            )
                        },
                        title = strings.offlineTitle,
                        description = strings.offlineDescription,
                        primaryButtonText = strings.retryButton,
                        onPrimaryClick = viewModel::retry,
                        secondaryButtonText = strings.goHomeButton,
                        onSecondaryClick = viewModel::goHome,
                        testTag = "web_portal_offline_card",
                    )
                }

                val httpCode = uiState.httpErrorCode
                if (uiState.blockKind == null && !uiState.showOfflineOverlay && httpCode != null && httpCode >= 400) {
                    WebPortalStatusOverlay(
                        icon = {
                            Icon(
                                imageVector = Icons.Outlined.WarningAmber,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.error,
                                modifier = Modifier.size(48.dp),
                            )
                        },
                        title = "${strings.httpErrorTitle} ($httpCode)",
                        description = strings.httpErrorDescription,
                        primaryButtonText = strings.retryButton,
                        onPrimaryClick = viewModel::retry,
                        secondaryButtonText = strings.goHomeButton,
                        onSecondaryClick = viewModel::goHome,
                        testTag = "web_portal_http_error_card",
                    )
                }
            }
        }
    }

    val pendingExternal = uiState.pendingExternalUrl
    if (pendingExternal != null) {
        AlertDialog(
            onDismissRequest = viewModel::dismissExternalUrl,
            title = { Text(strings.externalDialogTitle) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(strings.externalDialogMessage, style = MaterialTheme.typography.bodyMedium)
                    Text(
                        text = pendingExternal,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        viewModel.dismissExternalUrl()
                        runCatching {
                            val intent = Intent(Intent.ACTION_VIEW, Uri.parse(pendingExternal)).apply {
                                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                            }
                            context.startActivity(intent)
                        }
                    },
                ) {
                    Text(strings.openInBrowserButton)
                }
            },
            dismissButton = {
                TextButton(onClick = viewModel::dismissExternalUrl) {
                    Text(strings.cancelButton)
                }
            },
        )
    }

    if (showUploadChoiceDialog) {
        AlertDialog(
            onDismissRequest = { cancelPendingFileUpload() },
            title = { Text(strings.chooseUploadSourceTitle) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Button(
                        onClick = {
                            showUploadChoiceDialog = false
                            filePickerLauncher.launch(arrayOf("image/*", "application/pdf"))
                        },
                        shape = AcmsButtonShape,
                        modifier = Modifier
                            .fillMaxWidth()
                            .defaultMinSize(minHeight = 48.dp),
                    ) {
                        Icon(Icons.Outlined.UploadFile, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(strings.pickFileButton)
                    }
                    OutlinedButton(
                        onClick = {
                            showUploadChoiceDialog = false
                            val hasCam = ContextCompat.checkSelfPermission(
                                context,
                                Manifest.permission.CAMERA,
                            ) == PackageManager.PERMISSION_GRANTED
                            if (hasCam) {
                                val captureUri = AcmsWebFileAndPrintHelper.createCameraUploadUri(context)
                                pendingCameraCaptureUri = captureUri
                                cameraPictureLauncher.launch(captureUri)
                            } else {
                                cameraPermissionForUploadLauncher.launch(Manifest.permission.CAMERA)
                            }
                        },
                        shape = AcmsButtonShape,
                        modifier = Modifier
                            .fillMaxWidth()
                            .defaultMinSize(minHeight = 48.dp),
                    ) {
                        Icon(Icons.Outlined.CameraAlt, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(strings.takePhotoButton)
                    }
                }
            },
            confirmButton = {},
            dismissButton = {
                TextButton(onClick = { cancelPendingFileUpload() }) {
                    Text(strings.cancelButton)
                }
            },
        )
    }
}

@SuppressLint("SetJavaScriptEnabled")
@Composable
private fun HardenedAcmsWebView(
    config: WebPortalConfig,
    onWebViewCreated: (WebView) -> Unit,
    onPageStarted: (String, Boolean) -> Unit,
    onProgressChanged: (Int) -> Unit,
    onPageFinished: (String, String?, Boolean) -> Unit,
    onHistoryUpdated: (Boolean) -> Unit,
    onMainFrameError: () -> Unit,
    onMainFrameHttpError: (Int) -> Unit,
    onBlockedRoute: (WebBlockKind, String) -> Unit,
    onExternalUrl: (String) -> Unit,
    onShowFileChooser: (ValueCallback<Array<Uri>>, WebChromeClient.FileChooserParams?) -> Boolean,
    onCameraPermissionRequest: (PermissionRequest) -> Unit,
    onDownloadRequested: (String, String?, String?, String?) -> Unit,
) {
    AndroidView(
        modifier = Modifier
            .fillMaxSize()
            .testTag("acms_secure_webview"),
        factory = { ctx ->
            if (BuildConfig.DEBUG) {
                WebView.setWebContentsDebuggingEnabled(false)
            }
            WebView(ctx).apply {
                layoutParams = ViewGroup.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.MATCH_PARENT,
                )

                // Hardened WebSettings: no file/content URI access, no mixed content, no unnecessary JS bridges.
                settings.apply {
                    javaScriptEnabled = true
                    domStorageEnabled = true
                    allowFileAccess = false
                    allowContentAccess = false
                    @Suppress("DEPRECATION")
                    allowFileAccessFromFileURLs = false
                    @Suppress("DEPRECATION")
                    allowUniversalAccessFromFileURLs = false
                    mixedContentMode = WebSettings.MIXED_CONTENT_NEVER_ALLOW
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                        safeBrowsingEnabled = true
                    }
                    setSupportMultipleWindows(false)
                    javaScriptCanOpenWindowsAutomatically = false
                    builtInZoomControls = false
                    displayZoomControls = false
                    useWideViewPort = true
                    loadWithOverviewMode = true
                    cacheMode = WebSettings.LOAD_DEFAULT
                }

                val acmsWebView = this
                // Enable first-party HTTPS session cookies for Laravel/Next.js web auth, block third-party cookies.
                CookieManager.getInstance().apply {
                    setAcceptCookie(true)
                    setAcceptThirdPartyCookies(acmsWebView, false)
                }

                setDownloadListener { url, userAgent, contentDisposition, mimetype, _ ->
                    onDownloadRequested(url, contentDisposition, mimetype, userAgent)
                }

                webViewClient = object : WebViewClient() {
                    override fun shouldOverrideUrlLoading(
                        view: WebView?,
                        request: WebResourceRequest?,
                    ): Boolean {
                        val targetUrl = request?.url?.toString() ?: return true
                        return when (val decision = WebPortalAccessPolicy.evaluateNavigation(targetUrl, config)) {
                            is WebNavigationDecision.AllowInWebView -> false
                            is WebNavigationDecision.BlockStaffOrAdminRoute -> {
                                onBlockedRoute(WebBlockKind.STAFF_OR_ADMIN_ROUTE, decision.normalizedUrl)
                                true
                            }
                            is WebNavigationDecision.BlockInsecureScheme -> {
                                onBlockedRoute(WebBlockKind.INSECURE_HTTP, decision.rawUrl)
                                true
                            }
                            is WebNavigationDecision.BlockDisallowedPath -> {
                                onBlockedRoute(WebBlockKind.DISALLOWED_PATH, decision.normalizedUrl)
                                true
                            }
                            is WebNavigationDecision.ExternalHostRequiresConfirmation -> {
                                onExternalUrl(decision.url)
                                true
                            }
                            is WebNavigationDecision.BlockDangerousOrUnsupportedUrl -> true
                        }
                    }

                    override fun doUpdateVisitedHistory(view: WebView?, url: String?, isReload: Boolean) {
                        super.doUpdateVisitedHistory(view, url, isReload)
                        onHistoryUpdated(view?.canGoBack() == true)
                        if (!url.isNullOrBlank()) {
                            when (val decision = WebPortalAccessPolicy.evaluateNavigation(url, config)) {
                                is WebNavigationDecision.BlockStaffOrAdminRoute -> {
                                    view?.stopLoading()
                                    onBlockedRoute(WebBlockKind.STAFF_OR_ADMIN_ROUTE, decision.normalizedUrl)
                                }
                                is WebNavigationDecision.BlockInsecureScheme -> {
                                    view?.stopLoading()
                                    onBlockedRoute(WebBlockKind.INSECURE_HTTP, decision.rawUrl)
                                }
                                is WebNavigationDecision.BlockDisallowedPath -> {
                                    view?.stopLoading()
                                    onBlockedRoute(WebBlockKind.DISALLOWED_PATH, decision.normalizedUrl)
                                }
                                else -> Unit
                            }
                        }
                    }

                    override fun onPageStarted(view: WebView?, url: String?, favicon: Bitmap?) {
                        super.onPageStarted(view, url, favicon)
                        onPageStarted(url.orEmpty(), view?.canGoBack() == true)
                    }

                    override fun onPageFinished(view: WebView?, url: String?) {
                        super.onPageFinished(view, url)
                        onPageFinished(url.orEmpty(), view?.title, view?.canGoBack() == true)
                        CookieManager.getInstance().flush()
                    }

                    override fun onReceivedSslError(
                        view: WebView?,
                        handler: SslErrorHandler?,
                        error: SslError?,
                    ) {
                        // Strict SSL enforcement: NEVER call handler.proceed().
                        handler?.cancel()
                        onBlockedRoute(WebBlockKind.SSL_ERROR, error?.url.orEmpty())
                    }

                    override fun onReceivedError(
                        view: WebView?,
                        request: WebResourceRequest?,
                        error: WebResourceError?,
                    ) {
                        super.onReceivedError(view, request, error)
                        if (request?.isForMainFrame == true) {
                            onMainFrameError()
                        }
                    }

                    override fun onReceivedHttpError(
                        view: WebView?,
                        request: WebResourceRequest?,
                        errorResponse: WebResourceResponse?,
                    ) {
                        super.onReceivedHttpError(view, request, errorResponse)
                        if (request?.isForMainFrame == true && errorResponse != null) {
                            val code = errorResponse.statusCode
                            if (code >= 400) {
                                onMainFrameHttpError(code)
                            }
                        }
                    }
                }

                webChromeClient = object : WebChromeClient() {
                    override fun onProgressChanged(view: WebView?, newProgress: Int) {
                        onProgressChanged(newProgress)
                    }

                    override fun onShowFileChooser(
                        webView: WebView?,
                        filePathCallback: ValueCallback<Array<Uri>>?,
                        fileChooserParams: FileChooserParams?,
                    ): Boolean {
                        if (filePathCallback == null) return false
                        return onShowFileChooser(filePathCallback, fileChooserParams)
                    }

                    override fun onPermissionRequest(request: PermissionRequest?) {
                        if (request != null) {
                            onCameraPermissionRequest(request)
                        }
                    }
                }

                onWebViewCreated(this)
                loadUrl(config.entryUrl)
            }
        },
    )
}

@Composable
private fun WebPortalStatusOverlay(
    icon: @Composable () -> Unit,
    title: String,
    description: String,
    primaryButtonText: String,
    onPrimaryClick: () -> Unit,
    secondaryButtonText: String?,
    onSecondaryClick: (() -> Unit)?,
    testTag: String,
) {
    Surface(
        color = MaterialTheme.colorScheme.background.copy(alpha = 0.97f),
        modifier = Modifier
            .fillMaxSize()
            .testTag(testTag),
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .fillMaxSize()
                .padding(24.dp),
        ) {
            Surface(
                shape = AcmsCardShape,
                color = MaterialTheme.colorScheme.surface,
                tonalElevation = 3.dp,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 460.dp),
            ) {
                Column(
                    modifier = Modifier.padding(24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    icon()
                    Text(
                        text = title,
                        style = MaterialTheme.typography.titleLarge,
                        color = MaterialTheme.colorScheme.primary,
                        textAlign = TextAlign.Center,
                    )
                    Text(
                        text = description,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center,
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Button(
                        onClick = onPrimaryClick,
                        shape = AcmsButtonShape,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(50.dp),
                    ) {
                        Text(primaryButtonText)
                    }
                    if (secondaryButtonText != null && onSecondaryClick != null) {
                        OutlinedButton(
                            onClick = onSecondaryClick,
                            shape = AcmsButtonShape,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp),
                        ) {
                            Text(secondaryButtonText)
                        }
                    }
                }
            }
        }
    }
}
