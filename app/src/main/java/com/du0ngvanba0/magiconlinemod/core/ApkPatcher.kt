package com.du0ngvanba0.magiconlinemod.core

import android.app.DownloadManager
import android.content.ContentValues
import android.content.Context
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import com.android.apksig.ApkSigner
import java.io.BufferedOutputStream
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileOutputStream
import java.io.FilterOutputStream
import java.io.IOException
import java.io.OutputStream
import java.security.KeyFactory
import java.security.MessageDigest
import java.security.PrivateKey
import java.security.Signature
import java.security.cert.CertificateFactory
import java.security.cert.X509Certificate
import java.security.spec.PKCS8EncodedKeySpec
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.zip.CRC32
import java.util.zip.Deflater
import java.util.zip.ZipEntry
import java.util.zip.ZipFile
import java.util.zip.ZipOutputStream

data class PublishedApk(val displayName: String?, val directoryPath: String?, val contentUri: Uri? = null)

data class ExportResult(val installFile: File, val publishedApk: PublishedApk?)

object ApkPatcher {
    private const val LOADING_LAYER_HASH = "39bab44c44a1fb2dea723e21ad085a95"
    private const val GAME_PACKAGE = "zhenshi.rigou.on"
    private const val MODKEY_SHA256_HEX = "2b5a4a617e18c78a6ea21b3034873b7ea92228de591e9bddcc91989e93dd3b44"
    private const val DOWNLOAD_FOLDER = "MagicOnlineMod"

    fun hasConflictingInstalledGame(context: Context): Boolean {
        return try {
            val pm = context.packageManager
            val md = java.security.MessageDigest.getInstance("SHA-256")
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                val info = pm.getPackageInfo(GAME_PACKAGE, android.content.pm.PackageManager.GET_SIGNING_CERTIFICATES)
                val sigs = info.signingInfo?.apkContentsSigners ?: return false
                sigs.none { sig ->
                    md.digest(sig.toByteArray()).joinToString("") { "%02x".format(it) } == MODKEY_SHA256_HEX
                }
            } else {
                @Suppress("DEPRECATION")
                val info = pm.getPackageInfo(GAME_PACKAGE, android.content.pm.PackageManager.GET_SIGNATURES)
                @Suppress("DEPRECATION")
                val sigs = info.signatures ?: return false
                sigs.none { sig ->
                    md.digest(sig.toByteArray()).joinToString("") { "%02x".format(it) } == MODKEY_SHA256_HEX
                }
            }
        } catch (_: Throwable) {
            false
        }
    }
    private const val APK_MIME_TYPE = "application/vnd.android.package-archive"
    private const val EXPORT_PREFS = "apk_exports"
    private const val LAST_DIRECTORY = "last_public_directory"
    private val downloadRelativePath = "${Environment.DIRECTORY_DOWNLOADS}/$DOWNLOAD_FOLDER"

    @Suppress("DEPRECATION")
    fun legacyDownloadFolder(): File =
        File(Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS), DOWNLOAD_FOLDER)

    @Suppress("DEPRECATION")
    fun publicDownloadPath(context: Context): String =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            exportPreferences(context).getString(LAST_DIRECTORY, null) ?: downloadRelativePath
        } else {
            val folder = legacyDownloadFolder().absolutePath
            val root = Environment.getExternalStorageDirectory().absolutePath.trimEnd('/') + "/"
            folder.removePrefix(root)
        }

    private fun exportPreferences(context: Context) =
        context.getSharedPreferences(EXPORT_PREFS, Context.MODE_PRIVATE)

    private class CountingOutputStream(out: OutputStream) : FilterOutputStream(out) {
        var count: Long = 0L
            private set
        private var isClosed = false

        override fun write(b: Int) {
            out.write(b)
            count++
        }

        override fun write(b: ByteArray, off: Int, len: Int) {
            out.write(b, off, len)
            count += len
        }

        override fun close() {
            if (isClosed) return
            isClosed = true
            super.close()
        }
    }

    fun buildAndSignApk(
        context: Context,
        catalog: AssetCatalog,
        bgmMode: BgmPlaybackMode,
        playlist: List<PlaylistTrack>,
        volumePercent: Int,
        log: (String) -> Unit
    ): ExportResult {
        catalog.ensureBaseApkReady(log)

        val overrides = LinkedHashMap<String, ByteArray>()
        val noCompressAssets = HashSet<String>()
        val modifiedHashes = LinkedHashSet<String>()

        // 1. Collect all custom asset overrides (skins, UI, individual audio)
        val customFiles = catalog.getAllModifiedHashes()
        val heroSkins = catalog.items.filter { item ->
            item.skinFile != null && (item.hashFile in customFiles || item.altHashFile in customFiles)
        }
        val heroSkinHashes = heroSkins.flatMap { listOf(it.hashFile, it.altHashFile) }.toSet()
        val audioHashes = catalog.items
            .filter { it.isAudio }
            .flatMap { listOf(it.hashFile, it.altHashFile) }
            .filter { it.isNotEmpty() }
            .toHashSet()

        for ((hash, file) in customFiles) {
            val bytes = file.readBytes()
            overrides["assets/$hash"] = bytes
            if (hash !in heroSkinHashes) modifiedHashes.add(hash)
            if (audioHashes.contains(hash) || hash.endsWith(".mp3")) {
                noCompressAssets.add("assets/$hash")
            }
        }

        for (hash in heroSkinHashes) {
            val path = "assets/$hash"
            noCompressAssets.add(path)
            if (path !in overrides) {
                overrides[path] = checkNotNull(catalog.readCurrentAssetBytes(hash)) {
                    "Missing original artwork for hero skin file $hash."
                }
            }
        }

        // 2. Apply BGM playlist tracks if enabled
        val luaTrackPaths = ArrayList<String>()
        if (bgmMode == BgmPlaybackMode.PURE_ASSET_ONLY) {
            log(L10n.t("[1/4] Chế độ Nhạc: Giữ nguyên nhạc gốc của game.", "[1/4] Music Mode: Keep original game music."))
        } else {
            if (playlist.isEmpty()) {
                throw IllegalStateException(
                    L10n.t(
                        "Hãy thêm ít nhất 1 bài MP3 vào Playlist nhạc (hoặc chọn Giữ nhạc gốc).",
                        "Add at least 1 MP3 track to the BGM Playlist (or choose Keep Original Music)."
                    )
                )
            }
            val countToUse = if (bgmMode == BgmPlaybackMode.SINGLE_LOOP_FOREVER) 1 else playlist.size
            log(
                L10n.t(
                    "[1/4] Đang nạp $countToUse bài nhạc vào Playlist (âm lượng $volumePercent%)...",
                    "[1/4] Injecting $countToUse tracks into Playlist (volume $volumePercent%)..."
                )
            )
            for (i in 0 until countToUse) {
                val tr = playlist[i]
                val f = File(tr.filePath)
                if (!f.exists()) throw IllegalStateException("Missing MP3: ${tr.title}")
                val bytes = f.readBytes()
                val rel = "music/mod_bgm_${i + 1}.mp3"
                val h = TamgCrypto.md5Hex(rel)
                overrides["assets/$h"] = bytes
                overrides["assets/$h.mp3"] = bytes
                noCompressAssets.add("assets/$h")
                noCompressAssets.add("assets/$h.mp3")
                modifiedHashes.add(h)
                modifiedHashes.add("$h.mp3")
                luaTrackPaths.add(rel)
            }

            val firstBytes = File(playlist[0].filePath).readBytes()
            val hLogin = TamgCrypto.md5Hex("music/login.mp3")
            val hBg = TamgCrypto.md5Hex("music/background.mp3")
            for (h in listOf(hLogin, "$hLogin.mp3", hBg, "$hBg.mp3")) {
                overrides["assets/$h"] = firstBytes
                noCompressAssets.add("assets/$h")
                modifiedHashes.add(h)
            }
        }

        // 3. Inject LoadingLayer Skin Shield + BGM Hook (exact parity with PC ApkBuilder.cs)
        if (heroSkins.isNotEmpty() || modifiedHashes.isNotEmpty() || bgmMode != BgmPlaybackMode.PURE_ASSET_ONLY) {
            if (modifiedHashes.isNotEmpty()) {
                log(
                    L10n.t(
                        "[1/4] Bảo vệ ${modifiedHashes.size} tài nguyên mod chống hot-update ghi đè.",
                        "[1/4] Shielding ${modifiedHashes.size} modded assets against hot-update overwrite."
                    )
                )
            }
            val stockLuaBytes = catalog.readStockAssetBytes(LOADING_LAYER_HASH)
                ?: throw IllegalStateException("Missing LoadingLayer in base APK.")
            val patchedLua = injectLoadingLayerHooks(
                stockLuaBytes.toString(Charsets.UTF_8),
                modifiedHashes.toList(),
                bgmMode,
                luaTrackPaths,
                volumePercent,
                heroSkins
            )
            overrides["assets/$LOADING_LAYER_HASH"] = patchedLua.toByteArray(Charsets.UTF_8)
        }

        // 4. Repack base APK -> 4-byte zipaligned unsigned APK (strip META-INF signatures)
        val exportDir = File(context.cacheDir, "export").apply { mkdirs() }
        exportDir.listFiles()?.forEach { it.delete() }

        val stamp = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(Date())
        val finalName = "MagicOnline-CustomSkin-Signed_$stamp.apk"
        val unsignedFile = File(exportDir, "unsigned_tmp.apk")
        val signedFile = File(exportDir, finalName)

        log(L10n.t("[2/4] Đang đóng gói & căn chỉnh 4-byte APK...", "[2/4] Repacking & 4-byte aligning APK..."))
        repackAlignedApk(catalog.baseApkFile, unsignedFile, overrides, noCompressAssets)

        // 5. Sign with Google official apksig (v1 + v2 + v3) using bundled persistent PKCS12 keystore
        log(L10n.t("[3/4] Đang ký số APK (v1 + v2 + v3)...", "[3/4] Signing APK (Scheme v1 + v2 + v3)..."))
        signApk(context, unsignedFile, signedFile)
        unsignedFile.delete()

        // 6. Also save a copy into public Downloads/MagicOnlineMod/
        log(L10n.t("[4/4] Đang lưu vào thư mục $downloadRelativePath...", "[4/4] Saving copy to $downloadRelativePath..."))
        val publishedApk = copyToPublicDownloads(context, signedFile)
        log(
            L10n.t(
                "HOÀN TẤT! File APK đã sẵn sàng cài đặt: $finalName",
                "DONE! Signed APK ready to install: $finalName"
            )
        )

        return ExportResult(installFile = signedFile, publishedApk = publishedApk)
    }

    private fun repackAlignedApk(
        baseApk: File,
        outUnsigned: File,
        overrides: Map<String, ByteArray>,
        noCompressAssets: Set<String>
    ) {
        val written = HashSet<String>()
        ZipFile(baseApk).use { zf ->
            val cos = CountingOutputStream(BufferedOutputStream(FileOutputStream(outUnsigned), 131072))
            ZipOutputStream(cos).use { zos ->
                zos.setLevel(Deflater.DEFAULT_COMPRESSION)
                val entries = zf.entries()
                while (entries.hasMoreElements()) {
                    val ent = entries.nextElement()
                    val name = ent.name
                    // Strip old signature files so apksig signs cleanly
                    if (isSignatureEntry(name)) continue
                    if (!written.add(name)) continue

                    val overrideBytes = overrides[name]
                    if (overrideBytes != null) {
                        val store = noCompressAssets.contains(name) || ent.method == ZipEntry.STORED
                        writeEntryBytes(zos, cos, name, overrideBytes, store)
                    } else if (ent.isDirectory) {
                        continue
                    } else {
                        val data = zf.getInputStream(ent).use { it.readBytes() }
                        val forceStore = (name == "resources.arsc") ||
                            (ent.method == ZipEntry.STORED) ||
                            noCompressAssets.contains(name)
                        writeEntryBytes(zos, cos, name, data, forceStore)
                    }
                }

                // Write any brand-new entries (e.g. mod_bgm_1.mp3)
                for ((name, bytes) in overrides) {
                    if (written.add(name)) {
                        val store = noCompressAssets.contains(name) || name.endsWith(".mp3")
                        writeEntryBytes(zos, cos, name, bytes, store)
                    }
                }
            }
        }
    }

    private fun writeEntryBytes(
        zos: ZipOutputStream,
        cos: CountingOutputStream,
        name: String,
        data: ByteArray,
        stored: Boolean
    ) {
        val entry = ZipEntry(name)
        entry.time = 0L
        if (stored) {
            val align = if (name.endsWith(".so")) 4096 else 4
            zos.flush()
            val nameLen = name.toByteArray(Charsets.UTF_8).size
            val headerPos = cos.count
            val dataStartNoExtra = headerPos + 30L + nameLen
            val pad = ((align - (dataStartNoExtra % align)) % align).toInt()
            if (pad > 0) {
                entry.extra = ByteArray(pad)
            }
            val crc = CRC32().apply { update(data) }.value
            entry.method = ZipEntry.STORED
            entry.size = data.size.toLong()
            entry.compressedSize = data.size.toLong()
            entry.crc = crc
        } else {
            entry.method = ZipEntry.DEFLATED
        }
        zos.putNextEntry(entry)
        zos.write(data)
        zos.closeEntry()
    }

    private fun isSignatureEntry(name: String): Boolean {
        if (!name.startsWith("META-INF/")) return false
        val upper = name.uppercase(Locale.US)
        return upper == "META-INF/MANIFEST.MF" ||
            upper.endsWith(".SF") ||
            upper.endsWith(".RSA") ||
            upper.endsWith(".DSA") ||
            upper.endsWith(".EC") ||
            upper.startsWith("META-INF/SIG-")
    }

    private fun signApk(context: Context, inputApk: File, outputApk: File) {
        val pk8Bytes = context.assets.open("game_mod_key.pk8").use { it.readBytes() }
        val privateKey: PrivateKey = KeyFactory.getInstance("RSA")
            .generatePrivate(PKCS8EncodedKeySpec(pk8Bytes))
        val cert: X509Certificate = context.assets.open("game_mod_cert.der").use { stream ->
            CertificateFactory.getInstance("X.509").generateCertificate(stream) as X509Certificate
        }
        val chain = listOf(cert)

        try {
            if (Build.VERSION.SDK_INT >= 24) {
                val signerConfig = ApkSigner.SignerConfig.Builder("MODKEY", privateKey, chain).build()
                val signer = ApkSigner.Builder(listOf(signerConfig))
                    .setInputApk(inputApk)
                    .setOutputApk(outputApk)
                    .setV1SigningEnabled(true)
                    .setV2SigningEnabled(true)
                    .setV3SigningEnabled(true)
                    .setMinSdkVersion(21)
                    .build()
                signer.sign()
                return
            }
        } catch (_: LinkageError) {
            // Fall through to pure-Kotlin v1 JAR signer on legacy Android 5-6 (API 21-23)
        }
        signApkV1Jar(inputApk, outputApk, privateKey, cert)
    }

    private fun signApkV1Jar(
        inputApk: File,
        outputApk: File,
        privateKey: PrivateKey,
        cert: X509Certificate
    ) {
        val sha256 = MessageDigest.getInstance("SHA-256")
        val manifestBuf = StringBuilder("Manifest-Version: 1.0\r\nCreated-By: MagicOnline Mod Studio\r\n\r\n")
        val sfEntriesBuf = StringBuilder()

        ZipFile(inputApk).use { zf ->
            val cos = CountingOutputStream(BufferedOutputStream(FileOutputStream(outputApk), 131072))
            ZipOutputStream(cos).use { zos ->
                zos.setLevel(Deflater.DEFAULT_COMPRESSION)
                val entries = zf.entries()
                while (entries.hasMoreElements()) {
                    val ent = entries.nextElement()
                    if (ent.isDirectory || isSignatureEntry(ent.name)) continue
                    val data = zf.getInputStream(ent).use { it.readBytes() }
                    val stored = ent.method == ZipEntry.STORED
                    writeEntryBytes(zos, cos, ent.name, data, stored)

                    val digestB64 = android.util.Base64.encodeToString(sha256.digest(data), android.util.Base64.NO_WRAP)
                    val section = "Name: ${ent.name}\r\nSHA-256-Digest: $digestB64\r\n\r\n"
                    manifestBuf.append(section)
                    val secDigestB64 = android.util.Base64.encodeToString(
                        sha256.digest(section.toByteArray(Charsets.UTF_8)),
                        android.util.Base64.NO_WRAP
                    )
                    sfEntriesBuf.append("Name: ${ent.name}\r\nSHA-256-Digest: $secDigestB64\r\n\r\n")
                }

                val manifestBytes = manifestBuf.toString().toByteArray(Charsets.UTF_8)
                val manifestDigestB64 = android.util.Base64.encodeToString(sha256.digest(manifestBytes), android.util.Base64.NO_WRAP)
                val sfStr = "Signature-Version: 1.0\r\nCreated-By: MagicOnline Mod Studio\r\nSHA-256-Digest-Manifest: $manifestDigestB64\r\n\r\n$sfEntriesBuf"
                val sfBytes = sfStr.toByteArray(Charsets.UTF_8)

                val sig = Signature.getInstance("SHA256withRSA").apply {
                    initSign(privateKey)
                    update(sfBytes)
                }.sign()
                val rsaBlock = buildPkcs7SignedData(cert, sig)

                writeEntryBytes(zos, cos, "META-INF/MANIFEST.MF", manifestBytes, false)
                writeEntryBytes(zos, cos, "META-INF/MODKEY.SF", sfBytes, false)
                writeEntryBytes(zos, cos, "META-INF/MODKEY.RSA", rsaBlock, false)
            }
        }
    }

    private fun buildPkcs7SignedData(cert: X509Certificate, sigBytes: ByteArray): ByteArray {
        val sha256AlgId = derSeq(derOid(0x60, 0x86, 0x48, 0x01, 0x65, 0x03, 0x04, 0x02, 0x01), derNull())
        val rsaAlgId = derSeq(derOid(0x2A, 0x86, 0x48, 0x86, 0xF7, 0x0D, 0x01, 0x01, 0x01), derNull())
        val digestAlgs = derSet(sha256AlgId)
        val encapContentInfo = derSeq(derOid(0x2A, 0x86, 0x48, 0x86, 0xF7, 0x0D, 0x01, 0x07, 0x01))
        val certsTag = derTag(0xA0, cert.encoded)

        val issuerBytes = cert.issuerX500Principal.encoded
        val serialBytes = derInt(cert.serialNumber.toByteArray())
        val sid = derSeq(issuerBytes, serialBytes)

        val signerInfo = derSeq(
            derInt(byteArrayOf(1)),
            sid,
            sha256AlgId,
            rsaAlgId,
            derOctet(sigBytes)
        )
        val signedData = derSeq(
            derInt(byteArrayOf(1)),
            digestAlgs,
            encapContentInfo,
            certsTag,
            derSet(signerInfo)
        )
        return derSeq(
            derOid(0x2A, 0x86, 0x48, 0x86, 0xF7, 0x0D, 0x01, 0x07, 0x02),
            derTag(0xA0, signedData)
        )
    }

    private fun derTag(tag: Int, content: ByteArray): ByteArray {
        val out = ByteArrayOutputStream()
        out.write(tag)
        val len = content.size
        when {
            len < 128 -> out.write(len)
            len < 256 -> { out.write(0x81); out.write(len) }
            len < 65536 -> { out.write(0x82); out.write(len ushr 8); out.write(len and 0xFF) }
            else -> { out.write(0x83); out.write(len ushr 16); out.write((len ushr 8) and 0xFF); out.write(len and 0xFF) }
        }
        out.write(content)
        return out.toByteArray()
    }

    private fun derSeq(vararg parts: ByteArray): ByteArray {
        val b = ByteArrayOutputStream()
        parts.forEach { b.write(it) }
        return derTag(0x30, b.toByteArray())
    }

    private fun derSet(vararg parts: ByteArray): ByteArray {
        val b = ByteArrayOutputStream()
        parts.forEach { b.write(it) }
        return derTag(0x31, b.toByteArray())
    }

    private fun derInt(bytes: ByteArray): ByteArray = derTag(0x02, bytes)
    private fun derOctet(bytes: ByteArray): ByteArray = derTag(0x04, bytes)
    private fun derNull(): ByteArray = byteArrayOf(0x05, 0x00)
    private fun derOid(vararg raw: Int): ByteArray = derTag(0x06, raw.map { it.toByte() }.toByteArray())

    private fun copyToPublicDownloads(context: Context, src: File): PublishedApk? {
        return try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                val values = ContentValues().apply {
                    put(MediaStore.Downloads.DISPLAY_NAME, src.name)
                    put(MediaStore.Downloads.MIME_TYPE, APK_MIME_TYPE)
                    put(MediaStore.Downloads.RELATIVE_PATH, downloadRelativePath)
                    put(MediaStore.Downloads.IS_PENDING, 1)
                }
                val resolver = context.contentResolver
                val collection = MediaStore.Downloads.getContentUri(MediaStore.VOLUME_EXTERNAL_PRIMARY)
                val uri = resolver.insert(collection, values) ?: return null
                try {
                    val output = resolver.openOutputStream(uri) ?: throw IOException("Cannot open exported APK")
                    output.use { out -> src.inputStream().use { inp -> inp.copyTo(out, 131072) } }
                    val published = ContentValues().apply { put(MediaStore.Downloads.IS_PENDING, 0) }
                    if (resolver.update(uri, published, null, null) != 1) {
                        throw IOException("Cannot publish exported APK")
                    }
                } catch (e: Exception) {
                    runCatching { resolver.delete(uri, null, null) }
                    throw e
                }
                // Read the published location and any filename suffix added by the provider.
                val columns = arrayOf(MediaStore.Downloads.DISPLAY_NAME, MediaStore.Downloads.RELATIVE_PATH)
                val published = runCatching {
                    resolver.query(uri, columns, null, null, null)?.use { cursor ->
                        if (!cursor.moveToFirst()) return@use null
                        val path = cursor.getString(1)?.trimEnd('/')?.takeIf { it.isNotBlank() }
                        PublishedApk(cursor.getString(0), path, uri)
                    }
                }.getOrNull() ?: PublishedApk(null, null, uri)
                published.directoryPath?.let {
                    exportPreferences(context).edit().putString(LAST_DIRECTORY, it).apply()
                }
                published
            } else {
                val dir = legacyDownloadFolder()
                dir.mkdirs()
                val exported = src.copyTo(File(dir, src.name), overwrite = true)
                // Older Downloads apps list files registered with DownloadManager.
                runCatching {
                    val downloads = context.getSystemService(Context.DOWNLOAD_SERVICE) as? DownloadManager
                    @Suppress("DEPRECATION")
                    downloads?.addCompletedDownload(
                        exported.name, DOWNLOAD_FOLDER, false, APK_MIME_TYPE,
                        exported.absolutePath, exported.length(), false
                    )
                }
                PublishedApk(exported.name, publicDownloadPath(context), Uri.fromFile(exported))
            }
        } catch (_: Exception) {
            null
        }
    }

    private fun injectLoadingLayerHooks(
        originalLua: String,
        modifiedHashes: List<String>,
        mode: BgmPlaybackMode,
        trackPaths: List<String>,
        volumePercent: Int,
        heroSkins: List<AssetItem>
    ): String {
        var lua = originalLua
        val shieldSnippet = if (modifiedHashes.isNotEmpty()) {
            val hashList = modifiedHashes.joinToString(", ") { "\"$it\"" }
            """
	-- [ASSET STUDIO SKIN SHIELD - REMOVE HOT-UPDATE SHADOW COPIES OF USER-MODIFIED ASSETS ONLY]
	pcall(function()
		local CUSTOM_HASHES = { $hashList }
		local dirs = {}
		if system and system.sdPath and system.sdPath ~= "" then
			table.insert(dirs, system.sdPath .. (LoadingLayer.rootPath or "com.taihai.yaowei/"))
			table.insert(dirs, system.sdPath .. (LoadingLayer.expansionPath or "com.taihai.yaowei.expansion/"))
		end
		if CCFileUtils and CCFileUtils.sharedFileUtils then
			local wp = CCFileUtils:sharedFileUtils():getWritablePath()
			if wp and wp ~= "" then
				table.insert(dirs, wp .. (LoadingLayer.rootPath or "com.taihai.yaowei/"))
				table.insert(dirs, wp .. (LoadingLayer.expansionPath or "com.taihai.yaowei.expansion/"))
			end
		end
		for _, d in ipairs(dirs) do
			for _, h in ipairs(CUSTOM_HASHES) do
				pcall(os.remove, d .. h)
			end
		end
	end)"""
        } else ""

        if (shieldSnippet.isNotEmpty()) {
            val beforeCrlf = "function LoadingLayer:loadBeforeLua()\r\n\trequire \"script/Config\""
            val beforeLf = "function LoadingLayer:loadBeforeLua()\n\trequire \"script/Config\""
            val targetBefore = if (lua.contains(beforeCrlf)) beforeCrlf else beforeLf
            if (lua.contains(targetBefore)) {
                lua = lua.replace(targetBefore, "function LoadingLayer:loadBeforeLua()$shieldSnippet\n\trequire \"script/Config\"")
            }
        }

        val anchorCrlf = "function LoadingLayer:loadAfterLua()\r\n\trequire \"script/Require\"\r\n\trequire \"script/ui/Require\"\r\n\trequire \"script/model/Require\"\r\nend"
        val anchorLf = anchorCrlf.replace("\r\n", "\n")
        val anchor = if (lua.contains(anchorCrlf)) anchorCrlf else anchorLf
        if (!lua.contains(anchor)) {
            throw IllegalStateException("LoadingLayer:loadAfterLua() anchor not found.")
        }

        val bgmSnippet = if (mode != BgmPlaybackMode.PURE_ASSET_ONLY && trackPaths.isNotEmpty()) {
            val volFloat = String.format(Locale.US, "%.2f", (volumePercent / 100.0).coerceIn(0.05, 1.0))
            val tracksLua = trackPaths.joinToString(", ") { "\"$it\"" }
            val modeStr = when (mode) {
                BgmPlaybackMode.SINGLE_LOOP_FOREVER -> "single"
                BgmPlaybackMode.PLAYLIST_SHUFFLE -> "shuffle"
                else -> "seq"
            }
            """

	-- [ASSET STUDIO AUDIO ONLY - NO GAMEPLAY / SERVER LOGIC MODIFIED]
	pcall(function()
		if SimpleAudioEngine and SimpleAudioEngine.sharedEngine and not _G.modStudioBgmHooked then
			_G.modStudioBgmHooked = true
			math.randomseed(os.time())
			local PLAYLIST = { $tracksLua }
			local PLAY_MODE = "$modeStr"
			local TARGET_VOL = $volFloat
			local curIdx = (PLAY_MODE == "shuffle" and #PLAYLIST > 1) and math.random(1, #PLAYLIST) or 1
			local realEng = SimpleAudioEngine:sharedEngine()
			local started = false
			local appPaused = false

			local function isMusicMuted()
				local muted = false
				pcall(function()
					if CCUserDefault then
						muted = CCUserDefault:sharedUserDefault():getBoolForKey("MusicSwitch")
					end
				end)
				return muted
			end

			local function applyTargetVol()
				if not isMusicMuted() then
					realEng:setBackgroundMusicVolume(TARGET_VOL)
				end
			end

			local function playTrackAt(idx)
				curIdx = idx
				local loopOne = (PLAY_MODE == "single" or #PLAYLIST == 1)
				started = true
				appPaused = false
				realEng:playBackgroundMusic(PLAYLIST[curIdx], loopOne)
				applyTargetVol()
			end

			local modAudioProxy = {}
			function modAudioProxy:playBackgroundMusic(path, loop)
				applyTargetVol()
				if started and realEng:isBackgroundMusicPlaying() then
					return
				end
				playTrackAt(curIdx)
			end
			function modAudioProxy:stopBackgroundMusic(releaseData)
				return
			end
			function modAudioProxy:pauseBackgroundMusic()
				appPaused = true
				return realEng:pauseBackgroundMusic()
			end
			function modAudioProxy:resumeBackgroundMusic()
				appPaused = false
				return realEng:resumeBackgroundMusic()
			end
			function modAudioProxy:setBackgroundMusicVolume(vol)
				if vol and vol > 0 then
					return realEng:setBackgroundMusicVolume(TARGET_VOL)
				end
				return realEng:setBackgroundMusicVolume(0)
			end
			function modAudioProxy:preloadBackgroundMusic(path)
				return realEng:preloadBackgroundMusic(PLAYLIST[1])
			end

			setmetatable(modAudioProxy, {
				__index = function(tbl, key)
					local val = realEng[key]
					if type(val) == "function" then
						local wrapper = function(_, ...)
							return val(realEng, ...)
						end
						rawset(tbl, key, wrapper)
						return wrapper
					end
					return val
				end
			})

			SimpleAudioEngine.sharedEngine = function(_)
				return modAudioProxy
			end

			pcall(function() realEng:stopBackgroundMusic(true) end)
			playTrackAt(curIdx)

			if #PLAYLIST > 1 and PLAY_MODE ~= "single" and CCDirector then
				local sched = CCDirector:sharedDirector():getScheduler()
				if sched then
					sched:scheduleScriptFunc(function()
						pcall(function()
							if appPaused or isMusicMuted() then return end
							if not realEng:isBackgroundMusicPlaying() then
								local nextIdx = curIdx + 1
								if PLAY_MODE == "shuffle" then
									repeat
										nextIdx = math.random(1, #PLAYLIST)
									until nextIdx ~= curIdx
								elseif nextIdx > #PLAYLIST then
									nextIdx = 1
								end
								playTrackAt(nextIdx)
							end
						end)
					end, 0.5, false)
				end
			end
		end
	end)"""
        } else ""

        val skinSnippet = if (heroSkins.isEmpty()) "" else buildString {
            append("\n\tif XmlCharacter then")
            for (hero in heroSkins) {
                val id = hero.id.toInt()
                append("\n\t\tif XmlCharacter[$id] then XmlCharacter[$id].body = \"${hero.skinFile}\" end")
            }
            append("\n\tend")
        }
        val replacement = "function LoadingLayer:loadAfterLua()$shieldSnippet\n\trequire \"script/Require\"\n\trequire \"script/ui/Require\"\n\trequire \"script/model/Require\"$skinSnippet$bgmSnippet\nend"
        return lua.replace(anchor, replacement)
    }
}
