package gg.alertoverlay.app.update

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.Settings
import androidx.core.content.FileProvider
import gg.alertoverlay.app.R
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.File
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import java.security.MessageDigest

/**
 * Atualizacao obrigatoria pelo GitHub Releases: consulta a ultima release
 * publicada, baixa o APK dentro do app e abre o instalador do Android via
 * FileProvider (sem abrir o navegador nem o GitHub).
 */
object UpdateManager {

    private const val API_URL =
        "https://api.github.com/repos/virusonline90-pixel/alert-overlay/releases/latest"
    private const val USER_AGENT = "AlertOverlay-Android"

    data class UpdateInfo(
        val tag: String,
        val version: String,
        val downloadUrl: String,
        val size: Long,
        val sha256: String?,
        val body: String
    )

    suspend fun fetchLatest(): UpdateInfo? = withContext(Dispatchers.IO) {
        var conn: HttpURLConnection? = null
        try {
            conn = (URL(API_URL).openConnection() as HttpURLConnection).apply {
                connectTimeout = 15_000
                readTimeout = 15_000
                requestMethod = "GET"
                instanceFollowRedirects = true
                setRequestProperty("Accept", "application/vnd.github+json")
                setRequestProperty("User-Agent", USER_AGENT)
            }
            if (conn.responseCode != 200) return@withContext null
            val body = conn.inputStream.bufferedReader().use { it.readText() }
            val o = JSONObject(body)
            val tag = o.optString("tag_name").trim()
            if (tag.isEmpty()) return@withContext null
            val assets = o.optJSONArray("assets") ?: return@withContext null
            var chosen: JSONObject? = null
            for (i in 0 until assets.length()) {
                val a = assets.optJSONObject(i) ?: continue
                val name = a.optString("name")
                if (name.endsWith(".apk", ignoreCase = true)) {
                    chosen = a
                    if (name == "AlertOverlay-debug.apk") break
                }
            }
            val asset = chosen ?: return@withContext null
            val url = asset.optString("browser_download_url").trim()
            if (url.isEmpty()) return@withContext null
            val digest = asset.optString("digest").takeIf { it.startsWith("sha256:") }
                ?.removePrefix("sha256:")?.takeIf { it.isNotBlank() }
            UpdateInfo(
                tag = tag,
                version = tag.removePrefix("v").removePrefix("V"),
                downloadUrl = url,
                size = asset.optLong("size", -1L),
                sha256 = digest,
                body = o.optString("body", "").trim()
            )
        } catch (_: Throwable) {
            null
        } finally {
            runCatching { conn?.disconnect() }
        }
    }

    fun isNewer(remote: String, current: String?): Boolean {
        val r = parseVersion(remote) ?: return false
        val c = parseVersion(current) ?: return true
        for (i in 0 until maxOf(r.size, c.size)) {
            val rv = r.getOrElse(i) { 0 }
            val cv = c.getOrElse(i) { 0 }
            if (rv != cv) return rv > cv
        }
        return false
    }

    private fun parseVersion(raw: String?): List<Int>? {
        if (raw == null) return null
        val nums = Regex("\\d+").findAll(raw).map { it.value.toIntOrNull() ?: 0 }.toList()
        return nums.takeIf { it.isNotEmpty() }
    }

    suspend fun download(
        context: Context,
        info: UpdateInfo,
        dir: File,
        onProgress: (Int) -> Unit
    ): File = withContext(Dispatchers.IO) {
        if (!dir.exists() && !dir.mkdirs()) {
            throw IOException(context.getString(R.string.update_err_prepare))
        }
        val target = File(dir, "AlertOverlay-${info.tag}.apk")
        val part = File(dir, "update-${info.tag}.part")
        var conn: HttpURLConnection? = null
        try {
            conn = (URL(info.downloadUrl).openConnection() as HttpURLConnection).apply {
                connectTimeout = 20_000
                readTimeout = 30_000
                requestMethod = "GET"
                instanceFollowRedirects = true
                setRequestProperty("User-Agent", USER_AGENT)
                setRequestProperty("Accept", "application/octet-stream")
            }
            if (conn.responseCode !in 200..299) {
                throw IOException(context.getString(R.string.update_err_server, conn.responseCode))
            }
            val total = conn.contentLengthLong.takeIf { it > 0 } ?: info.size
            var written = 0L
            var lastPct = -1
            conn.inputStream.use { input ->
                part.outputStream().use { output ->
                    val buf = ByteArray(32 * 1024)
                    while (true) {
                        val n = input.read(buf)
                        if (n <= 0) break
                        output.write(buf, 0, n)
                        written += n
                        if (total > 0) {
                            val pct = ((written * 100) / total).toInt().coerceIn(0, 100)
                            if (pct != lastPct) {
                                lastPct = pct
                                withContext(Dispatchers.Main) { onProgress(pct) }
                            }
                        }
                    }
                    output.flush()
                }
            }
            if (written <= 0L) throw IOException(context.getString(R.string.update_err_empty))
            val expected = info.sha256
                ?: throw IOException(context.getString(R.string.update_err_digest_missing))
            val actual = sha256(part)
            if (!actual.equals(expected, ignoreCase = true)) {
                part.delete()
                throw IOException(context.getString(R.string.update_err_integrity))
            }
            if (target.exists()) target.delete()
            if (!part.renameTo(target)) {
                part.copyTo(target, overwrite = true)
                part.delete()
            }
            withContext(Dispatchers.Main) { onProgress(100) }
            target
        } catch (t: Throwable) {
            runCatching { part.delete() }
            throw if (t is IOException) t else IOException(t.message ?: context.getString(R.string.update_err_download))
        } finally {
            runCatching { conn?.disconnect() }
        }
    }

    private fun sha256(file: File): String {
        val md = MessageDigest.getInstance("SHA-256")
        file.inputStream().use { input ->
            val buf = ByteArray(32 * 1024)
            while (true) {
                val n = input.read(buf)
                if (n <= 0) break
                md.update(buf, 0, n)
            }
        }
        return md.digest().joinToString("") { "%02x".format(it) }
    }

    fun canInstall(context: Context): Boolean =
        context.packageManager.canRequestPackageInstalls()

    fun openInstallPermissionSettings(activity: Activity) {
        val intent = Intent(
            Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
            Uri.parse("package:${activity.packageName}")
        ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        runCatching { activity.startActivity(intent) }
    }

    fun install(activity: Activity, apk: File): Boolean = try {
        val uri = FileProvider.getUriForFile(
            activity,
            "${activity.packageName}.updates",
            apk
        )
        val intent = Intent(Intent.ACTION_VIEW).apply {
            setDataAndType(uri, "application/vnd.android.package-archive")
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        activity.startActivity(intent)
        true
    } catch (_: Throwable) {
        false
    }
}
