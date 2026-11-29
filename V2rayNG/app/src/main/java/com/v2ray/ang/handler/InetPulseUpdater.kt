package com.v2ray.ang.handler

import android.content.Context
import android.content.Intent
import android.os.Build
import androidx.core.content.FileProvider
import com.v2ray.ang.AppConfig
import com.v2ray.ang.util.LogUtil
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.File
import java.util.concurrent.TimeUnit

/**
 * InetPulse: «Обновить» downloads the new APK inside the app (with progress) and opens the system
 * installer at once — no browser and no «Загрузки» folder. The copy on our server is tried first
 * (the bot mirrors every release), GitHub is the fallback.
 */
object InetPulseUpdater {
    private const val MIN_APK_SIZE = 1_000_000L
    private const val UPDATE_DIR = "update"

    private val client: OkHttpClient by lazy {
        OkHttpClient.Builder()
            .connectTimeout(20, TimeUnit.SECONDS)
            .readTimeout(60, TimeUnit.SECONDS)
            .followRedirects(true)
            .followSslRedirects(true)
            .build()
    }

    /** Where to take the APK from: our server (arm64 build when the phone is arm64), then GitHub. */
    fun sources(
        serverApkUrl: String,
        githubUrl: String?,
        primaryAbi: String? = Build.SUPPORTED_ABIS.firstOrNull(),
    ): List<String> {
        val server = serverApkUrl.trimEnd('/')
        val arm64 = primaryAbi == "arm64-v8a"
        return listOfNotNull(if (arm64) "$server/arm64" else server, githubUrl?.takeIf { it.isNotBlank() }).distinct()
    }

    /**
     * Downloads the first source that answers into the cache. [onProgress] gets 0..100, or -1 when the
     * size is unknown. Throws when no source gave a valid APK.
     */
    suspend fun download(context: Context, urls: List<String>, onProgress: (Int) -> Unit): File =
        withContext(Dispatchers.IO) {
            val dir = File(context.cacheDir, UPDATE_DIR).apply { mkdirs() }
            dir.listFiles()?.forEach { it.delete() }                // old updates are not needed
            val part = File(dir, "InetPulse.apk.part")
            var lastError: Exception? = null
            for (url in urls) {
                try {
                    fetch(url, part, onProgress)
                    val apk = File(dir, "InetPulse.apk")
                    if (!part.renameTo(apk)) throw IllegalStateException("rename failed")
                    return@withContext apk
                } catch (e: CancellationException) {
                    part.delete()
                    throw e
                } catch (e: Exception) {
                    LogUtil.w(AppConfig.TAG, "InetPulse update: download failed from ${hostOf(url)}", e)
                    part.delete()
                    lastError = e
                }
            }
            throw lastError ?: IllegalStateException("no update source")
        }

    private suspend fun fetch(url: String, target: File, onProgress: (Int) -> Unit) {
        client.newCall(Request.Builder().url(url).get().build()).execute().use { response ->
            if (!response.isSuccessful) throw IllegalStateException("HTTP ${response.code}")
            val body = response.body
            val total = body.contentLength()
            var done = 0L
            var shown = -2
            body.byteStream().use { input ->
                target.outputStream().use { output ->
                    val buffer = ByteArray(64 * 1024)
                    while (true) {
                        currentCoroutineContext().ensureActive()
                        val n = input.read(buffer)
                        if (n < 0) break
                        output.write(buffer, 0, n)
                        done += n
                        val percent = if (total > 0) (done * 100 / total).toInt() else -1
                        if (percent != shown) {
                            shown = percent
                            onProgress(percent)
                        }
                    }
                }
            }
        }
        val head = target.inputStream().use { ByteArray(2).also { b -> it.read(b) } }
        if (target.length() < MIN_APK_SIZE || head[0] != 'P'.code.toByte() || head[1] != 'K'.code.toByte()) {
            throw IllegalStateException("not an APK (${target.length()} bytes)")
        }
    }

    /** Opens the system installer for [apk]; Android asks once to allow installs from InetPulse. */
    fun install(context: Context, apk: File) {
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.cache", apk)
        val intent = Intent(Intent.ACTION_VIEW)
            .setDataAndType(uri, "application/vnd.android.package-archive")
            .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
        context.startActivity(intent)
    }

    private fun hostOf(url: String): String = runCatching { java.net.URI(url).host }.getOrNull() ?: "?"
}
