package com.example.update

import android.app.Application
import android.content.pm.PackageInfo
import android.content.pm.PackageManager
import android.os.Build
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.BuildConfig
import com.example.core.config.AcmsApiConfig
import java.io.File
import java.io.InputStream
import java.security.MessageDigest
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.MutableStateFlow
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONObject

internal data class Release(val code: Int, val size: Long, val sha: String) {
    init {
        require(code > 0 && size in 1..250_000_000 && sha.matches(Regex("[a-f0-9]{64}")))
    }

    fun required(current: Int) = code > current

    fun copyVerified(input: InputStream, target: File, progress: (Int) -> Unit) {
        val hash = MessageDigest.getInstance("SHA-256")
        var count = 0L
        target.outputStream().use { output ->
            val bytes = ByteArray(65536)
            while (true) {
                val n = input.read(bytes)
                if (n < 0) break
                count += n
                require(count <= size)
                hash.update(bytes, 0, n)
                output.write(bytes, 0, n)
                progress((100 * count / size).toInt())
            }
            output.fd.sync()
        }
        check(count == size && hash.digest().joinToString("") { "%02x".format(it) } == sha)
    }
}

internal enum class Phase {
    CHECK,
    DOWNLOAD,
    READY,
    FAILED,
    OPEN,
}

internal data class UpdateState(
    val phase: Phase = Phase.CHECK,
    val percent: Int = 0,
    val file: File? = null,
)

internal class UpdateModel(app: Application) : AndroidViewModel(app) {
    val state = MutableStateFlow(UpdateState())
    private val dir = File(app.cacheDir, "citizen-update")
    private val client =
        OkHttpClient.Builder()
            .followRedirects(false)
            .followSslRedirects(false)
            .connectTimeout(10, TimeUnit.SECONDS)
            .readTimeout(30, TimeUnit.SECONDS)
            .build()
    private var running: Job? = null

    init {
        checkVersion()
    }

    private fun <T> fetch(name: String, read: (InputStream) -> T): T {
        val origin = AcmsApiConfig.deriveServerRootUrl()
        require(origin.startsWith("https://"))
        val request =
            Request.Builder()
                .url(origin + "downloads/android/" + name)
                .header("Cache-Control", "no-cache")
                .build()
        return client.newCall(request).execute().use { response ->
            check(response.code == 200)
            read(requireNotNull(response.body).byteStream())
        }
    }

    fun checkVersion() {
        if (running?.isActive == true) return
        state.value = UpdateState()
        running =
            viewModelScope.launch(Dispatchers.IO) {
                try {
                    val release =
                        fetch("latest.json") { stream ->
                            val text =
                                stream.bufferedReader().use { reader ->
                                    val buffer = CharArray(2048)
                                    val result = StringBuilder()
                                    while (true) {
                                        val n = reader.read(buffer)
                                        if (n < 0) break
                                        require(result.length + n <= buffer.size)
                                        result.append(buffer, 0, n)
                                    }
                                    result.toString()
                                }
                            val json = JSONObject(text)
                            Release(
                                json.getInt("versionCode"),
                                json.getLong("size"),
                                json.getString("sha256"),
                            )
                        }
                    if (!release.required(BuildConfig.VERSION_CODE)) {
                        dir.listFiles()?.forEach { it.delete() }
                        delay(800)
                        state.value = UpdateState(Phase.OPEN)
                        return@launch
                    }
                    dir.mkdirs()
                    val apk = File(dir, "citizen-${release.code}.apk")
                    val part = File(dir, "download.part")
                    state.value = UpdateState(Phase.DOWNLOAD)
                    try {
                        fetch(apk.name) { input ->
                            release.copyVerified(input, part) {
                                ensureActive()
                                state.value = UpdateState(Phase.DOWNLOAD, it)
                            }
                        }
                        check(part.renameTo(apk))
                        verifySigner(apk, release.code)
                        state.value = UpdateState(Phase.READY, 100, apk)
                    } catch (e: Exception) {
                        part.delete()
                        apk.delete()
                        throw e
                    }
                } catch (e: CancellationException) {
                    throw e
                } catch (_: Exception) {
                    state.value = UpdateState(Phase.FAILED)
                }
            }
    }

    @Suppress("DEPRECATION")
    private fun verifySigner(apk: File, code: Int) {
        val app = getApplication<Application>()
        val pm = app.packageManager
        val flags =
            if (Build.VERSION.SDK_INT >= 28) PackageManager.GET_SIGNING_CERTIFICATES
            else PackageManager.GET_SIGNATURES
        fun signatures(info: PackageInfo) =
            if (Build.VERSION.SDK_INT >= 28)
                requireNotNull(info.signingInfo).apkContentsSigners.toSet()
            else requireNotNull(info.signatures).toSet()
        val installed = pm.getPackageInfo(app.packageName, flags)
        val candidate = requireNotNull(pm.getPackageArchiveInfo(apk.absolutePath, flags))
        val version =
            if (Build.VERSION.SDK_INT >= 28) candidate.longVersionCode
            else candidate.versionCode.toLong()
        check(candidate.packageName == installed.packageName && version == code.toLong())
        val signers = signatures(installed)
        check(signers.isNotEmpty() && signers == signatures(candidate))
    }

    override fun onCleared() {
        client.dispatcher.cancelAll()
        super.onCleared()
    }
}
