package com.example.webportal

import android.app.DownloadManager
import android.content.Context
import android.content.Intent
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import android.net.NetworkRequest
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.print.PrintAttributes
import android.print.PrintManager
import android.webkit.CookieManager
import android.webkit.URLUtil
import android.webkit.WebView
import androidx.core.content.FileProvider
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.File
import java.util.concurrent.TimeUnit

object AcmsWebNetworkMonitor {

    fun isOnlineNow(context: Context): Boolean {
        val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
            ?: return true
        val activeNetwork = cm.activeNetwork ?: return false
        val caps = cm.getNetworkCapabilities(activeNetwork) ?: return false
        return caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET) &&
            caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED)
    }

    fun observeConnectivity(context: Context): Flow<Boolean> = callbackFlow {
        val appContext = context.applicationContext
        val cm = appContext.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
        if (cm == null) {
            trySend(true)
            close()
            return@callbackFlow
        }

        trySend(isOnlineNow(appContext))

        val callback = object : ConnectivityManager.NetworkCallback() {
            override fun onAvailable(network: Network) {
                trySend(isOnlineNow(appContext))
            }

            override fun onLost(network: Network) {
                trySend(isOnlineNow(appContext))
            }

            override fun onCapabilitiesChanged(
                network: Network,
                networkCapabilities: NetworkCapabilities,
            ) {
                val validated =
                    networkCapabilities.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET) &&
                        networkCapabilities.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED)
                trySend(validated)
            }
        }

        val request = NetworkRequest.Builder()
            .addCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
            .build()

        runCatching { cm.registerNetworkCallback(request, callback) }
            .onFailure { trySend(isOnlineNow(appContext)) }

        awaitClose {
            runCatching { cm.unregisterNetworkCallback(callback) }
        }
    }.distinctUntilChanged()
}

object AcmsWebFileAndPrintHelper {

    private const val MAX_DIRECT_DOWNLOAD_BYTES = 25L * 1024L * 1024L

    fun createCameraUploadUri(context: Context): Uri {
        val uploadsDir = File(context.cacheDir, "web_uploads").apply { mkdirs() }
        val photoFile = File(uploadsDir, "acms_cam_${System.currentTimeMillis()}.jpg")
        val authority = "${context.packageName}.fileprovider"
        return FileProvider.getUriForFile(context, authority, photoFile)
    }

    fun printCurrentWebPage(
        context: Context,
        webView: WebView?,
        documentTitle: String?,
        strings: AcmsWebPortalStrings,
    ): String {
        if (webView == null) return strings.printUnavailableMessage
        val printManager = context.getSystemService(Context.PRINT_SERVICE) as? PrintManager
            ?: return strings.printUnavailableMessage
        val jobName = (documentTitle?.takeIf { it.isNotBlank() } ?: "ACMS-Document")
            .replace(Regex("[^a-zA-Z0-9._-]"), "_")
            .take(40)
        val adapter = webView.createPrintDocumentAdapter(jobName)
        printManager.print(
            jobName,
            adapter,
            PrintAttributes.Builder().build(),
        )
        return strings.printStartedMessage
    }

    suspend fun downloadFileSafely(
        context: Context,
        url: String,
        contentDisposition: String?,
        mimeType: String?,
        userAgent: String?,
        config: WebPortalConfig,
        strings: AcmsWebPortalStrings,
    ): String {
        if (!WebPortalAccessPolicy.isAllowedDownloadUrl(url, config)) {
            return strings.downloadBlockedMessage
        }

        val guessedName = URLUtil.guessFileName(url, contentDisposition, mimeType)
            .replace(Regex("[^a-zA-Z0-9._-]"), "_")
            .ifBlank { "acms_document_${System.currentTimeMillis()}.pdf" }

        // On Android 10+ (API 29+), DownloadManager writes to public Downloads with zero storage permissions.
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            val enqueued = runCatching {
                val request = DownloadManager.Request(Uri.parse(url)).apply {
                    setTitle(guessedName)
                    setDescription(strings.portalTitle)
                    setMimeType(mimeType ?: "application/pdf")
                    setNotificationVisibility(DownloadManager.Request.VISIBILITY_VISIBLE_NOTIFY_COMPLETED)
                    setDestinationInExternalPublicDir(Environment.DIRECTORY_DOWNLOADS, guessedName)
                    val cookies = CookieManager.getInstance().getCookie(url)
                    if (!cookies.isNullOrBlank()) {
                        addRequestHeader("Cookie", cookies)
                    }
                    if (!userAgent.isNullOrBlank()) {
                        addRequestHeader("User-Agent", userAgent)
                    }
                }
                val dm = context.getSystemService(Context.DOWNLOAD_SERVICE) as? DownloadManager
                dm?.enqueue(request) != null
            }.getOrDefault(false)

            if (enqueued) {
                return strings.downloadStartedMessage
            }
        }

        // Fallback (and API 24-28): download into app-scoped Downloads folder (zero permissions) & open with FileProvider.
        return withContext(Dispatchers.IO) {
            runCatching {
                val client = OkHttpClient.Builder()
                    .connectTimeout(15, TimeUnit.SECONDS)
                    .readTimeout(30, TimeUnit.SECONDS)
                    .followRedirects(false)
                    .followSslRedirects(false)
                    .build()

                val reqBuilder = Request.Builder().url(url)
                val cookies = CookieManager.getInstance().getCookie(url)
                if (!cookies.isNullOrBlank()) {
                    reqBuilder.header("Cookie", cookies)
                }
                if (!userAgent.isNullOrBlank()) {
                    reqBuilder.header("User-Agent", userAgent)
                }

                client.newCall(reqBuilder.build()).execute().use { response ->
                    if (!response.isSuccessful) return@use strings.downloadFailedMessage
                    val body = response.body ?: return@use strings.downloadFailedMessage
                    if (body.contentLength() > MAX_DIRECT_DOWNLOAD_BYTES) {
                        return@use strings.downloadFailedMessage
                    }
                    val targetDir = context.getExternalFilesDir(Environment.DIRECTORY_DOWNLOADS)
                        ?: File(context.cacheDir, "web_uploads").apply { mkdirs() }
                    targetDir.mkdirs()
                    val outFile = File(targetDir, guessedName)
                    body.byteStream().use { input ->
                        outFile.outputStream().use { output ->
                            val buffer = ByteArray(8192)
                            var total = 0L
                            while (true) {
                                val read = input.read(buffer)
                                if (read == -1) break
                                total += read
                                if (total > MAX_DIRECT_DOWNLOAD_BYTES) {
                                    outFile.delete()
                                    return@use strings.downloadFailedMessage
                                }
                                output.write(buffer, 0, read)
                            }
                        }
                    }

                    withContext(Dispatchers.Main) {
                        val uri = FileProvider.getUriForFile(
                            context,
                            "${context.packageName}.fileprovider",
                            outFile,
                        )
                        val viewIntent = Intent(Intent.ACTION_VIEW).apply {
                            setDataAndType(uri, mimeType ?: "application/pdf")
                            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
                        }
                        runCatching { context.startActivity(viewIntent) }
                    }
                    strings.downloadSavedMessage
                }
            }.getOrElse { strings.downloadFailedMessage }
        }
    }
}
