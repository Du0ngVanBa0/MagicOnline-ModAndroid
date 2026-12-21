package com.du0ngvanba0.magiconlinemod.core

import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageInstaller
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.net.Uri
import android.os.Build
import android.os.Handler
import android.os.Looper
import androidx.core.content.FileProvider
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.io.FileOutputStream
import java.net.HttpURLConnection
import java.net.URL

data class RemoteSkinItem(
    val id: String,
    val name: String,
    val bodyFile: String,
    val bigPath: String,
    val facePath: String,
    val width: Int,
    val height: Int,
    val isNew: Boolean
)

data class AppNotification(
    val id: String,
    val date: String,
    val titleVi: String,
    val titleEn: String,
    val bodyVi: String,
    val bodyEn: String,
    val targetRoute: String
) {
    val title: String get() = L10n.t(titleVi, titleEn)
    val body: String get() = L10n.t(bodyVi, bodyEn)
}

data class UpdateReleaseInfo(
    val latestVersion: String,
    val apkDownloadUrl: String,
    val htmlUrl: String,
    val releaseNotes: String,
    val forceUpdate: Boolean
)

object RemoteSync {
    const val MAGICDB_BASE = "https://du0ngvanba0.github.io/MagicDB/"
    const val SKINS_JSON_URL = "${MAGICDB_BASE}data/skins.json"
    const val NOTIFS_JSON_URL = "${MAGICDB_BASE}data/notifications.json"
    const val HEROES_JSON_URL = "${MAGICDB_BASE}data/heroes.json"
    const val DROPS_JSON_URL = "${MAGICDB_BASE}data/drops.json"
    // GitHub Releases endpoint for Android Mod Studio auto-updates (falls back cleanly to android_version.json)
    const val ANDROID_VERSION_JSON_URL = "${MAGICDB_BASE}data/android_version.json"
    const val GITHUB_RELEASES_API = "https://api.github.com/repos/Du0ngVanBa0/MagicOnline-ModAndroid/releases/latest"

    fun isNetworkAvailable(context: Context): Boolean {
        return try {
            val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager ?: return false
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
                val net = cm.activeNetwork ?: return false
                val caps = cm.getNetworkCapabilities(net) ?: return false
                caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
            } else {
                @Suppress("DEPRECATION")
                cm.activeNetworkInfo?.isConnected == true
            }
        } catch (_: Throwable) {
            true
        }
    }

    fun fetchText(urlStr: String, timeoutMs: Int = 12000): String {
        val conn = (URL(urlStr).openConnection() as HttpURLConnection).apply {
            requestMethod = "GET"
            connectTimeout = timeoutMs
            readTimeout = timeoutMs
            instanceFollowRedirects = true
            setRequestProperty("User-Agent", "MagicOnline-ModAndroid/1.0")
            setRequestProperty("Cache-Control", "no-cache")
        }
        try {
            val code = conn.responseCode
            if (code !in 200..299) throw IllegalStateException("HTTP $code")
            return conn.inputStream.bufferedReader(Charsets.UTF_8).use { it.readText() }
        } finally {
            conn.disconnect()
        }
    }

    fun fetchOrCacheText(context: Context, cacheName: String, urlStr: String, forceRefresh: Boolean = false): String? {
        val cacheDir = File(context.cacheDir, "remote_json").apply { mkdirs() }
        val file = File(cacheDir, cacheName)
        if (!forceRefresh && file.exists() && (System.currentTimeMillis() - file.lastModified() < 5 * 60 * 1000L)) {
            return file.readText(Charsets.UTF_8)
        }
        return try {
            val txt = fetchText(urlStr)
            file.writeText(txt, Charsets.UTF_8)
            txt
        } catch (_: Throwable) {
            if (file.exists()) file.readText(Charsets.UTF_8) else null
        }
    }

    fun downloadFileWithCache(context: Context, relPath: String): File? {
        val cleanRel = relPath.trimStart('/')
        val cacheRoot = File(context.cacheDir, "skin_ref_cache").apply { mkdirs() }
        val dst = File(cacheRoot, cleanRel.replace('/', '_'))
        if (dst.exists() && dst.length() > 100) return dst
        return try {
            val url = URL(MAGICDB_BASE + cleanRel)
            val conn = (url.openConnection() as HttpURLConnection).apply {
                connectTimeout = 12000
                readTimeout = 20000
                instanceFollowRedirects = true
                setRequestProperty("User-Agent", "MagicOnline-ModAndroid/1.0")
            }
            try {
                if (conn.responseCode !in 200..299) return null
                val tmp = File(cacheRoot, dst.name + ".tmp")
                conn.inputStream.use { inp ->
                    FileOutputStream(tmp).use { out -> inp.copyTo(out, 32768) }
                }
                if (dst.exists()) dst.delete()
                tmp.renameTo(dst)
                dst
            } finally {
                conn.disconnect()
            }
        } catch (_: Throwable) {
            null
        }
    }

    fun loadSkins(context: Context, forceRefresh: Boolean = false): List<RemoteSkinItem> {
        val txt = fetchOrCacheText(context, "skins.json", SKINS_JSON_URL, forceRefresh) ?: return emptyList()
        val list = ArrayList<RemoteSkinItem>()
        try {
            val root = JSONObject(txt)
            val arr = root.optJSONArray("skins") ?: return emptyList()
            for (i in 0 until arr.length()) {
                val o = arr.getJSONObject(i)
                list.add(
                    RemoteSkinItem(
                        id = o.optString("id"),
                        name = o.optString("name"),
                        bodyFile = o.optString("bodyFile"),
                        bigPath = o.optString("big"),
                        facePath = o.optString("face"),
                        width = o.optInt("w", 540),
                        height = o.optInt("h", 750),
                        isNew = o.optBoolean("isNew", false)
                    )
                )
            }
        } catch (_: Throwable) {}
        return list
    }

    fun loadNotifications(context: Context, forceRefresh: Boolean = false): List<AppNotification> {
        val txt = fetchOrCacheText(context, "notifications.json", NOTIFS_JSON_URL, forceRefresh) ?: return emptyList()
        val list = ArrayList<AppNotification>()
        try {
            val arr = JSONObject(txt).optJSONArray("notifications") ?: return emptyList()
            for (i in 0 until arr.length()) {
                val o = arr.getJSONObject(i)
                list.add(
                    AppNotification(
                        id = o.optString("id"),
                        date = o.optString("date"),
                        titleVi = o.optString("titleVi"),
                        titleEn = o.optString("titleEn"),
                        bodyVi = o.optString("bodyVi"),
                        bodyEn = o.optString("bodyEn"),
                        targetRoute = o.optString("targetRoute", "skins")
                    )
                )
            }
        } catch (_: Throwable) {}
        return list
    }

    fun getReadNotificationIds(context: Context): MutableSet<String> {
        val prefs = context.getSharedPreferences("magic_mod_notifs", Context.MODE_PRIVATE)
        return (prefs.getStringSet("read_ids", emptySet()) ?: emptySet()).toMutableSet()
    }

    fun setNotificationRead(context: Context, id: String, read: Boolean) {
        val set = getReadNotificationIds(context)
        if (read) set.add(id) else set.remove(id)
        context.getSharedPreferences("magic_mod_notifs", Context.MODE_PRIVATE)
            .edit().putStringSet("read_ids", set).apply()
    }

    fun markAllNotificationsRead(context: Context, items: List<AppNotification>) {
        val set = getReadNotificationIds(context)
        items.forEach { set.add(it.id) }
        context.getSharedPreferences("magic_mod_notifs", Context.MODE_PRIVATE)
            .edit().putStringSet("read_ids", set).apply()
    }

    fun checkForAppUpdate(currentVersion: String): UpdateReleaseInfo? {
        // 1. Primary: GitHub Releases API (direct APK asset with 0 Drive quota/virus warning)
        try {
            val raw = fetchText(GITHUB_RELEASES_API, 8000)
            val obj = JSONObject(raw)
            val tag = obj.optString("tag_name", "").trimStart('v', 'V')
            if (tag.isNotEmpty() && compareVersions(tag, currentVersion) > 0) {
                val assets = obj.optJSONArray("assets") ?: JSONArray()
                var apkUrl = ""
                for (i in 0 until assets.length()) {
                    val a = assets.getJSONObject(i)
                    val name = a.optString("name", "").lowercase()
                    if (name.endsWith(".apk")) {
                        apkUrl = a.optString("browser_download_url", "")
                        break
                    }
                }
                if (apkUrl.isNotEmpty()) {
                    return UpdateReleaseInfo(
                        latestVersion = tag,
                        apkDownloadUrl = apkUrl,
                        htmlUrl = obj.optString("html_url", apkUrl),
                        releaseNotes = pickLocalizedReleaseNotes(obj.optString("body", "")),
                        forceUpdate = true
                    )
                }
            }
        } catch (_: Throwable) {}

        // 2. Fallback: MagicDB hosted android_version.json
        try {
            val raw = fetchText(ANDROID_VERSION_JSON_URL, 8000)
            val obj = JSONObject(raw)
            val ver = obj.optString("version", "").trimStart('v', 'V')
            val apkUrl = obj.optString("apkUrl", "")
            if (ver.isNotEmpty() && apkUrl.isNotEmpty() && compareVersions(ver, currentVersion) > 0) {
                return UpdateReleaseInfo(
                    latestVersion = ver,
                    apkDownloadUrl = apkUrl,
                    htmlUrl = obj.optString("fallbackUrl", apkUrl),
                    releaseNotes = if (L10n.isEnglish) obj.optString("notesEn", "") else obj.optString("notesVi", ""),
                    forceUpdate = true
                )
            }
        } catch (_: Throwable) {}

        return null
    }

    private fun pickLocalizedReleaseNotes(rawBody: String): String {
        val text = rawBody.trim()
        if (text.isEmpty()) return ""
        val sepIdx = text.indexOf("\n---")
        if (sepIdx < 0) return text
        val viPart = text.substring(0, sepIdx).trim()
        val enRaw = text.substring(sepIdx + 4).trim().trimStart('-').trim()
        val enPart = enRaw.replace(Regex("^##\\s*English Release Notes\\s*\\n*", RegexOption.IGNORE_CASE), "").trim()
        return if (L10n.isEnglish && enPart.isNotEmpty()) enPart else viPart
    }

    fun downloadUpdateApk(
        context: Context,
        urlStr: String,
        onProgress: (downloadedBytes: Long, totalBytes: Long) -> Unit
    ): File {
        val dir = File(context.cacheDir, "updates").apply { mkdirs() }
        dir.listFiles()?.forEach { it.delete() }
        val dst = File(dir, "MagicOnline-ModStudio-Update.apk")
        val conn = (URL(urlStr).openConnection() as HttpURLConnection).apply {
            connectTimeout = 15000
            readTimeout = 30000
            instanceFollowRedirects = true
            setRequestProperty("User-Agent", "MagicOnline-ModAndroid/1.0")
        }
        try {
            if (conn.responseCode !in 200..299) throw IllegalStateException("HTTP ${conn.responseCode}")
            val total = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) conn.contentLengthLong else conn.contentLength.toLong()
            conn.inputStream.use { inp ->
                FileOutputStream(dst).use { out ->
                    val buf = ByteArray(65536)
                    var got = 0L
                    var lastReport = 0L
                    while (true) {
                        val n = inp.read(buf)
                        if (n <= 0) break
                        out.write(buf, 0, n)
                        got += n
                        if (got - lastReport >= 256 * 1024 || (total > 0 && got >= total)) {
                            lastReport = got
                            onProgress(got, total)
                        }
                    }
                }
            }
            return dst
        } finally {
            conn.disconnect()
        }
    }

    fun launchApkInstaller(context: Context, apkFile: File, publicUri: Uri? = null) {
        if (context is android.app.Activity) {
            InstallResultReceiver.setHostActivity(context)
        }
        val appCtx = context.applicationContext
        Thread {
            val sessionOk = runCatching {
                val pi = appCtx.packageManager.packageInstaller
                val params = PackageInstaller.SessionParams(PackageInstaller.SessionParams.MODE_FULL_INSTALL)
                val sessionId = pi.createSession(params)
                pi.openSession(sessionId).use { session ->
                    session.openWrite("base.apk", 0, apkFile.length()).use { out ->
                        apkFile.inputStream().use { inp -> inp.copyTo(out, 131072) }
                        session.fsync(out)
                    }
                    val cbIntent = Intent(appCtx, InstallResultReceiver::class.java).apply {
                        setPackage(appCtx.packageName)
                    }
                    val flags = PendingIntent.FLAG_UPDATE_CURRENT or
                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) PendingIntent.FLAG_MUTABLE else 0
                    val piSender = PendingIntent.getBroadcast(appCtx, sessionId, cbIntent, flags)
                    session.commit(piSender.intentSender)
                }
                true
            }.getOrDefault(false)

            if (!sessionOk) {
                Handler(Looper.getMainLooper()).post {
                    launchApkInstallerFallback(appCtx, apkFile, publicUri)
                }
            }
        }.start()
    }

    private fun launchApkInstallerFallback(context: Context, apkFile: File, publicUri: Uri?) {
        try {
            val uri: Uri = when {
                Build.VERSION.SDK_INT >= Build.VERSION_CODES.N -> {
                    val extDir = context.externalCacheDir ?: context.cacheDir
                    val shareFile = File(extDir, apkFile.name).also { dst ->
                        if (apkFile.absolutePath != dst.absolutePath) apkFile.copyTo(dst, overwrite = true)
                    }
                    FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", shareFile)
                }
                publicUri != null && publicUri.scheme == "file" -> publicUri
                else -> {
                    val extDir = context.externalCacheDir ?: context.cacheDir
                    val shareFile = File(extDir, apkFile.name).also { dst ->
                        if (apkFile.absolutePath != dst.absolutePath) apkFile.copyTo(dst, overwrite = true)
                    }
                    shareFile.setReadable(true, false)
                    Uri.fromFile(shareFile)
                }
            }
            val intent = Intent(Intent.ACTION_VIEW).apply {
                setDataAndType(uri, "application/vnd.android.package-archive")
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(intent)
        } catch (t: Throwable) {
            android.widget.Toast.makeText(
                context,
                L10n.t("Không thể mở trình cài APK: ${t.message}", "Failed to open APK installer: ${t.message}"),
                android.widget.Toast.LENGTH_LONG
            ).show()
        }
    }

    fun compareVersions(a: String, b: String): Int {
        val pa = a.split('.').map { it.filter { c -> c.isDigit() }.toIntOrNull() ?: 0 }
        val pb = b.split('.').map { it.filter { c -> c.isDigit() }.toIntOrNull() ?: 0 }
        val max = maxOf(pa.size, pb.size)
        for (i in 0 until max) {
            val va = if (i < pa.size) pa[i] else 0
            val vb = if (i < pb.size) pb[i] else 0
            if (va != vb) return va.compareTo(vb)
        }
        return 0
    }
}
