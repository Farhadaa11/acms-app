package com.example.ui.registration

import android.Manifest
import android.annotation.SuppressLint
import android.content.pm.PackageManager
import android.net.Uri
import android.webkit.*
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import com.example.localization.AcmsLanguage
import com.example.localization.AcmsRegistrationStringCatalog
import com.example.webportal.WebPortalConfigFactory
import org.json.JSONObject

private class SignupSession(val origin: String, val locale: String) {
    var view: WebView? = null
    var picker: ValueCallback<Array<Uri>>? = null
    var camera: PermissionRequest? = null

    fun trusted(uri: Uri) = uri.scheme == "https" && "https://${uri.encodedAuthority}" == origin

    fun currentPath(): String? = view?.url?.let { Uri.parse(it) }?.takeIf(::trusted)?.path

    fun permission(granted: Boolean) {
        val request = camera ?: return
        camera = null
        if (granted && currentPath() == "/signup" && trusted(request.origin)) {
            request.grant(arrayOf(PermissionRequest.RESOURCE_VIDEO_CAPTURE))
        } else request.deny()
    }

    fun finishSelection(uri: Uri?) {
        val callback = picker ?: return
        picker = null
        val image = uri?.takeIf { it.scheme == "content" && currentPath() == "/signup" }
        callback.onReceiveValue(image?.let { arrayOf(it) })
    }

    fun close() {
        permission(false)
        finishSelection(null)
        view?.stopLoading()
        view?.destroy()
        view = null
    }
}

@SuppressLint("SetJavaScriptEnabled")
@Composable
fun CitizenSignup(language: AcmsLanguage, onProceedToLogin: () -> Unit, onNavigateBack: () -> Unit) {
    val context = LocalContext.current
    val strings = AcmsRegistrationStringCatalog.forLanguage(language)
    val config = remember { WebPortalConfigFactory.create() }
    val session = remember { SignupSession(config.originUrl, language.code.substringBefore('-')) }
    var error by remember { mutableStateOf(!config.isConfigured) }
    var loading by remember { mutableStateOf(true) }
    var verifying by remember { mutableStateOf(false) }
    val camera = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission(), session::permission)
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument(), session::finishSelection)
    val style = remember {
        val css = context.assets.open("signup.css").bufferedReader().use { it.readText() }
        """(() => {
            if (document.getElementById('acms-mobile')) return;
            const style = document.createElement('style');
            style.id = 'acms-mobile';
            style.textContent = ${JSONObject.quote(css)};
            document.head.appendChild(style);
        })()"""
    }
    fun back() {
        val web = session.view
        if (web == null || verifying || error) return onNavigateBack()
        web.evaluateJavascript("""
            (() => {
                const dialog = document.querySelector('.guideShade[open]');
                if (dialog) { dialog.dispatchEvent(new Event('cancel')); return true; }
                const prev = document.querySelector('form:not([hidden]) .signupBack');
                if (prev) { prev.click(); return true; }
                return false;
            })()
        """) { if (it != "true" && session.view === web) onNavigateBack() }
    }
    BackHandler { back() }
    DisposableEffect(session) { onDispose { session.close() } }
    val blue = Color(0xFF075AD7)
    Column(Modifier.fillMaxSize().background(blue).safeDrawingPadding().imePadding().testTag("citizen_signup")) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            TextButton(onClick = { back() }) { Text(strings.backButtonCd, color = Color.White) }
            Text(strings.screenTitle, color = Color.White,
                modifier = Modifier.weight(1f), style = MaterialTheme.typography.titleMedium)
            TextButton(onClick = onNavigateBack, modifier = Modifier.testTag("signup_close")) {
                Text(when (language) {
                    AcmsLanguage.ENGLISH -> "Close"
                    AcmsLanguage.PASHTO -> "تړل"
                    else -> "بستن"
                }, color = Color.White)
            }
        }
        Box(Modifier.fillMaxSize().background(Color.White)) {
            if (config.isConfigured) AndroidView(
                modifier = Modifier.fillMaxSize(),
                factory = { ctx ->
                    WebView(ctx).apply {
                        session.view = this
                        settings.apply {
                            javaScriptEnabled = true
                            domStorageEnabled = true
                            allowFileAccess = false
                            allowContentAccess = false
                            mixedContentMode = WebSettings.MIXED_CONTENT_NEVER_ALLOW
                            mediaPlaybackRequiresUserGesture = false
                        }
                        CookieManager.getInstance().setAcceptThirdPartyCookies(this, false)
                        webChromeClient = object : WebChromeClient() {
                            override fun onShowFileChooser(web: WebView, callback: ValueCallback<Array<Uri>>, params: FileChooserParams): Boolean {
                                if (session.currentPath() != "/signup" || session.picker != null) {
                                    callback.onReceiveValue(null)
                                    return true
                                }
                                session.picker = callback
                                runCatching { picker.launch(arrayOf("image/jpeg", "image/png", "image/webp")) }
                                    .onFailure { session.finishSelection(null) }
                                return true
                            }

                            override fun onPermissionRequest(request: PermissionRequest) {
                                if (session.camera != null || !session.trusted(request.origin) ||
                                    session.currentPath() != "/signup" || PermissionRequest.RESOURCE_VIDEO_CAPTURE !in request.resources) {
                                    request.deny()
                                    return
                                }
                                session.camera = request
                                if (ctx.checkSelfPermission(Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED) {
                                    session.permission(true)
                                } else camera.launch(Manifest.permission.CAMERA)
                            }

                            override fun onPermissionRequestCanceled(request: PermissionRequest) {
                                if (session.camera === request) session.camera = null
                            }
                        }
                        webViewClient = object : WebViewClient() {
                            override fun shouldOverrideUrlLoading(web: WebView, request: WebResourceRequest): Boolean {
                                val uri = request.url
                                if (!request.isForMainFrame || !session.trusted(uri)) return true
                                if (uri.path == "/login/citizen") onProceedToLogin()
                                return uri.path !in listOf("/signup", "/email-verification")
                            }

                            override fun doUpdateVisitedHistory(web: WebView, url: String, reload: Boolean) {
                                val uri = Uri.parse(url)
                                if (!session.trusted(uri)) return
                                verifying = uri.path == "/email-verification"
                                if (uri.path == "/login/citizen") onProceedToLogin()
                            }

                            override fun onPageFinished(web: WebView, url: String) {
                                if (!session.trusted(Uri.parse(url))) return
                                web.evaluateJavascript(style) { loading = false }
                            }

                            override fun onReceivedError(web: WebView, request: WebResourceRequest, failure: WebResourceError) {
                                if (request.isForMainFrame) error = true
                            }

                            override fun onReceivedHttpError(web: WebView, request: WebResourceRequest, response: WebResourceResponse) {
                                if (request.isForMainFrame) error = true
                            }
                        }
                        CookieManager.getInstance().setCookie(config.originUrl,
                            "acms_lang=${session.locale}; Path=/; Secure; SameSite=Lax") {
                            if (session.view === this) loadUrl(config.originUrl + "/signup")
                        }
                    }
                }
            )
            if (loading || error) Box(Modifier.fillMaxSize().background(Color.White), contentAlignment = Alignment.Center) {
                if (error) Button(onClick = {
                    error = false
                    loading = true
                    session.view?.loadUrl(config.originUrl + if (verifying) "/email-verification" else "/signup")
                }, enabled = config.isConfigured) {
                    Text(when (language) {
                        AcmsLanguage.ENGLISH -> "Connection failed · Retry"
                        AcmsLanguage.PASHTO -> "اړیکه ناکامه شوه، بیا هڅه وکړئ"
                        else -> "اتصال برقرار نشد، تلاش دوباره"
                    })
                } else CircularProgressIndicator(color = blue)
            }
        }
    }
}
