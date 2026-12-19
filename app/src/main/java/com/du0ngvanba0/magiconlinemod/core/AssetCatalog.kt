package com.du0ngvanba0.magiconlinemod.core

import android.content.Context
import android.graphics.Bitmap
import android.net.Uri
import org.json.JSONArray
import org.json.JSONObject
import java.io.BufferedReader
import java.io.File
import java.io.FileOutputStream
import java.io.InputStreamReader
import java.util.zip.ZipFile

data class AssetItem(
    val category: String,
    val id: String,
    val star: Int,
    val name: String,
    val subType: String,
    val relPath: String,
    val hashFile: String,
    val altRelPath: String,
    val altHashFile: String,
    val expectSize: String,
    val notes: String,
    val skinFile: String? = null
) {
    val isHero: Boolean get() = category == "NhanVat"
    val isAudio: Boolean get() = category == "AmThanh"

    fun parsePrimarySize(): Pair<Int, Int> {
        val part = expectSize.split("|").firstOrNull().orEmpty()
        return parseDim(part, 540, 750)
    }

    fun parseAltSize(): Pair<Int, Int> {
        val parts = expectSize.split("|")
        val part = if (parts.size > 1) parts[1] else "100x100"
        return parseDim(part, 100, 100)
    }

    private fun parseDim(s: String, defW: Int, defH: Int): Pair<Int, Int> {
        val segs = s.lowercase().split("x")
        if (segs.size == 2) {
            val w = segs[0].trim().toIntOrNull()
            val h = segs[1].trim().toIntOrNull()
            if (w != null && h != null && w > 0 && h > 0) return w to h
        }
        return defW to defH
    }
}

enum class BgmPlaybackMode(val code: Int) {
    PURE_ASSET_ONLY(0),
    SINGLE_LOOP_FOREVER(1),
    PLAYLIST_SEQUENTIAL(2),
    PLAYLIST_SHUFFLE(3);

    companion object {
        fun fromCode(code: Int): BgmPlaybackMode =
            values().firstOrNull { it.code == code } ?: PURE_ASSET_ONLY
    }
}

data class PlaylistTrack(
    val id: String,
    val title: String,
    val filePath: String,
    val durationSec: Int
)

class AssetCatalog(private val context: Context) {
    val customDir: File = File(context.filesDir, "custom_assets").apply { mkdirs() }
    val bgmDir: File = File(context.filesDir, "custom_bgm").apply { mkdirs() }
    val baseApkFile: File = File(context.filesDir, "base_game.apk")

    private val prefs = context.getSharedPreferences("magic_mod_catalog", Context.MODE_PRIVATE)
    @Volatile
    var items: List<AssetItem> = emptyList()
        private set

    @Volatile
    private var stockSkinHashes: Map<String, String> = emptyMap()

    @Volatile
    private var zipFile: ZipFile? = null
    private val zipLock = Any()

    fun ensureBaseApkReady(onStatus: ((String) -> Unit)? = null) {
        val bundledSize = try {
            context.assets.openFd("base_game.apk").use { it.length }
        } catch (_: Throwable) {
            -1L
        }
        val usingExternal = prefs.getBoolean("using_external_apk", false)
        if (!usingExternal && (!baseApkFile.exists() || (bundledSize > 0 && baseApkFile.length() != bundledSize))) {
            onStatus?.invoke(L10n.t("Đang khởi tạo dữ liệu game gốc (lần đầu ~3 giây)...", "Preparing base game data (first launch ~3s)..."))
            val tmp = File(context.filesDir, "base_game.apk.tmp")
            context.assets.open("base_game.apk").use { input ->
                FileOutputStream(tmp).use { output ->
                    val buf = ByteArray(131072)
                    while (true) {
                        val n = input.read(buf)
                        if (n <= 0) break
                        output.write(buf, 0, n)
                    }
                }
            }
            synchronized(zipLock) {
                try { zipFile?.close() } catch (_: Throwable) {}
                zipFile = null
                if (baseApkFile.exists()) baseApkFile.delete()
                tmp.renameTo(baseApkFile)
            }
        }
    }

    fun importExternalBaseApk(uri: Uri): Boolean {
        val tmp = File(context.filesDir, "base_game_ext.apk.tmp")
        context.contentResolver.openInputStream(uri)?.use { input ->
            FileOutputStream(tmp).use { out -> input.copyTo(out, 131072) }
        } ?: return false
        val valid = try {
            ZipFile(tmp).use { z ->
                z.getEntry("assets/39bab44c44a1fb2dea723e21ad085a95") != null
            }
        } catch (_: Throwable) {
            false
        }
        if (!valid) {
            tmp.delete()
            return false
        }
        synchronized(zipLock) {
            try { zipFile?.close() } catch (_: Throwable) {}
            zipFile = null
            if (baseApkFile.exists()) baseApkFile.delete()
            tmp.renameTo(baseApkFile)
        }
        prefs.edit().putBoolean("using_external_apk", true).apply()
        return true
    }

    fun resetToBundledBaseApk() {
        prefs.edit().putBoolean("using_external_apk", false).apply()
        synchronized(zipLock) {
            try { zipFile?.close() } catch (_: Throwable) {}
            zipFile = null
            if (baseApkFile.exists()) baseApkFile.delete()
        }
        ensureBaseApkReady()
    }

    fun loadCatalog() {
        val loaded = ArrayList<AssetItem>()
        val seen = HashSet<String>()
        context.assets.open("asset_catalog.tsv").use { stream ->
            BufferedReader(InputStreamReader(stream, Charsets.UTF_8)).use { br ->
                br.readLine() // header
                while (true) {
                    val line = br.readLine() ?: break
                    if (line.isBlank()) continue
                    val cols = line.split('\t')
                    if (cols.size < 10) continue
                    val item = AssetItem(
                        category = cols[0].trim(),
                        id = cols[1].trim(),
                        star = cols[2].trim().toIntOrNull() ?: 0,
                        name = cols[3].trim(),
                        subType = cols[4].trim(),
                        relPath = cols[5].trim(),
                        hashFile = cols[6].trim(),
                        altRelPath = cols[7].trim(),
                        altHashFile = cols[8].trim(),
                        expectSize = cols[9].trim(),
                        notes = if (cols.size > 10) cols[10].trim() else ""
                    )
                    // Distinct hero IDs can refer to the same artwork.
                    val dedupKey = if (item.isHero) {
                        "${item.category}|${item.id}"
                    } else {
                        "${item.category}|${item.hashFile}|${item.altHashFile}|${item.star}|${item.name}"
                    }
                    if (seen.add(dedupKey)) {
                        loaded.add(item)
                    }
                }
            }
        }
        val sharedArt = loaded.filter { it.isHero && it.hashFile.isNotEmpty() && it.altHashFile.isNotEmpty() }
            .groupBy { it.hashFile to it.altHashFile }
            .filterValues { group -> group.map { it.star }.distinct().size > 1 }

        val stockHashes = HashMap<String, String>()
        val resolvedItems = loaded.map { item ->
            if (!item.isHero || (item.hashFile to item.altHashFile) !in sharedArt) return@map item
            val id = item.id.toIntOrNull()?.takeIf { it > 0 } ?: return@map item
            val skinFile = "studio_hero_$id.png"
            val portrait = TamgCrypto.md5Hex("images/bigFace/$skinFile")
            val avatar = TamgCrypto.md5Hex("images/face/$skinFile")
            stockHashes[portrait] = item.hashFile
            stockHashes[avatar] = item.altHashFile
            item.copy(hashFile = portrait, altHashFile = avatar, skinFile = skinFile)
        }
        stockSkinHashes = stockHashes
        items = resolvedItems
    }

    private fun getZip(): ZipFile {
        synchronized(zipLock) {
            val cur = zipFile
            if (cur != null) return cur
            if (!baseApkFile.exists()) ensureBaseApkReady()
            val opened = ZipFile(baseApkFile)
            zipFile = opened
            return opened
        }
    }

    fun isHashModified(hash: String): Boolean {
        if (hash.isEmpty()) return false
        return File(customDir, hash).exists()
    }

    fun isItemModified(item: AssetItem): Boolean {
        return isHashModified(item.hashFile) ||
            (item.altHashFile.isNotEmpty() && isHashModified(item.altHashFile))
    }

    fun getModifiedCount(): Int {
        val hashes = getAllModifiedHashes()
        return hashes.size
    }

    fun getAllModifiedHashes(): Map<String, File> {
        val map = LinkedHashMap<String, File>()
        customDir.listFiles()?.forEach { f ->
            if (f.isFile && f.length() > 0) {
                map[f.name] = f
            }
        }
        return map
    }

    fun readStockAssetBytes(hash: String): ByteArray? {
        if (hash.isEmpty()) return null
        val stockHash = stockSkinHashes[hash] ?: hash
        return synchronized(zipLock) {
            try {
                val z = getZip()
                val ent = z.getEntry("assets/$stockHash") ?: return@synchronized null
                z.getInputStream(ent).use { it.readBytes() }
            } catch (_: Throwable) {
                null
            }
        }
    }

    fun readCurrentAssetBytes(hash: String): ByteArray? {
        if (hash.isEmpty()) return null
        val custom = File(customDir, hash)
        if (custom.exists()) return custom.readBytes()
        val stockHash = stockSkinHashes[hash]
        if (stockHash != null) {
            val sharedCustom = File(customDir, stockHash)
            if (sharedCustom.exists()) return sharedCustom.readBytes()
        }
        return readStockAssetBytes(hash)
    }

    fun loadCurrentBitmap(hash: String, maxDim: Int = 0): Bitmap? {
        val bytes = readCurrentAssetBytes(hash) ?: return null
        return TamgCrypto.decodeBitmap(bytes, maxDim)
    }

    fun saveCustomBytes(hash: String, bytes: ByteArray) {
        if (hash.isEmpty() || bytes.isEmpty()) return
        if (!customDir.exists()) customDir.mkdirs()
        val dst = File(customDir, hash)
        val tmp = File(customDir, "$hash.tmp")
        FileOutputStream(tmp).use { out ->
            out.write(bytes)
            out.fd.sync()
        }
        if (dst.exists()) dst.delete()
        if (!tmp.renameTo(dst)) {
            tmp.copyTo(dst, overwrite = true)
            tmp.delete()
        }
    }

    fun saveCustomBitmap(hash: String, bitmap: Bitmap) {
        saveCustomBytes(hash, TamgCrypto.encodePng(bitmap))
    }

    fun restoreHash(hash: String) {
        if (hash.isEmpty()) return
        val f = File(customDir, hash)
        if (f.exists()) f.delete()
    }

    fun restoreItem(item: AssetItem) {
        restoreHash(item.hashFile)
        if (item.altHashFile.isNotEmpty()) restoreHash(item.altHashFile)
    }

    fun restoreAllAssets() {
        customDir.listFiles()?.forEach { it.delete() }
    }

    // --- BGM Playlist state ---
    fun getBgmMode(): BgmPlaybackMode = BgmPlaybackMode.fromCode(prefs.getInt("bgm_mode", 0))
    fun setBgmMode(mode: BgmPlaybackMode) = prefs.edit().putInt("bgm_mode", mode.code).apply()

    fun getBgmVolume(): Int = prefs.getInt("bgm_vol", 85).coerceIn(10, 100)
    fun setBgmVolume(vol: Int) = prefs.edit().putInt("bgm_vol", vol.coerceIn(10, 100)).apply()

    fun getPlaylist(): MutableList<PlaylistTrack> {
        val raw = prefs.getString("bgm_playlist", "[]") ?: "[]"
        val list = mutableListOf<PlaylistTrack>()
        try {
            val arr = JSONArray(raw)
            for (i in 0 until arr.length()) {
                val o = arr.getJSONObject(i)
                val path = o.optString("filePath")
                if (File(path).exists()) {
                    list.add(
                        PlaylistTrack(
                            id = o.optString("id"),
                            title = o.optString("title"),
                            filePath = path,
                            durationSec = o.optInt("durationSec", 0)
                        )
                    )
                }
            }
        } catch (_: Throwable) {}
        return list
    }

    fun savePlaylist(tracks: List<PlaylistTrack>) {
        val arr = JSONArray()
        for (tr in tracks) {
            arr.put(
                JSONObject()
                    .put("id", tr.id)
                    .put("title", tr.title)
                    .put("filePath", tr.filePath)
                    .put("durationSec", tr.durationSec)
            )
        }
        prefs.edit().putString("bgm_playlist", arr.toString()).apply()
    }
}
