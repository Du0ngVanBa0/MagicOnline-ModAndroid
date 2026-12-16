package com.du0ngvanba0.magiconlinemod.ui

import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.du0ngvanba0.magiconlinemod.R
import com.du0ngvanba0.magiconlinemod.core.AppHolder
import com.du0ngvanba0.magiconlinemod.core.L10n
import com.du0ngvanba0.magiconlinemod.core.RemoteSync
import com.du0ngvanba0.magiconlinemod.core.UpdateReleaseInfo
import com.du0ngvanba0.magiconlinemod.ui.theme.AppColors
import com.du0ngvanba0.magiconlinemod.ui.theme.MagicTheme
import com.du0ngvanba0.magiconlinemod.ui.theme.ThemeStore
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class SplashActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        L10n.init(this)
        ThemeStore.init(this)
        val ver = runCatching { packageManager.getPackageInfo(packageName, 0).versionName ?: "1.0.0" }.getOrDefault("1.0.0")
        setContent {
            MagicTheme {
                SplashScreen(
                    versionName = ver,
                    onOpenMain = {
                        startActivity(Intent(this, MainActivity::class.java))
                        finish()
                    }
                )
            }
        }
    }
}

@Composable
private fun SplashScreen(versionName: String, onOpenMain: () -> Unit) {
    val ctx = androidx.compose.ui.platform.LocalContext.current
    val scope = rememberCoroutineScope()

    var status by remember { mutableStateOf(L10n.t("Đang khởi động MagicOnline Mod...", "Starting MagicOnline Mod...")) }
    var progress by remember { mutableFloatStateOf(0.1f) }
    var forceUpdate by remember { mutableStateOf<UpdateReleaseInfo?>(null) }
    var downloading by remember { mutableStateOf(false) }
    var dlProg by remember { mutableFloatStateOf(-1f) }
    var dlStatus by remember { mutableStateOf("") }
    var dlError by remember { mutableStateOf<String?>(null) }

    fun startDownload(info: UpdateReleaseInfo) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && !ctx.packageManager.canRequestPackageInstalls()) {
            ctx.startActivity(Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES, Uri.parse("package:${ctx.packageName}")))
            return
        }
        downloading = true
        dlError = null
        dlProg = -1f
        dlStatus = L10n.t("Đang kết nối máy chủ tải về...", "Connecting to download server...")
        scope.launch {
            runCatching {
                withContext(Dispatchers.IO) {
                    RemoteSync.downloadUpdateApk(ctx, info.apkDownloadUrl) { got, total ->
                        scope.launch(Dispatchers.Main) {
                            if (total > 0) {
                                dlProg = (got.toFloat() / total.toFloat()).coerceIn(0f, 1f)
                                dlStatus = String.format("%.1f MB / %.1f MB (%d%%)", got / 1048576.0, total / 1048576.0, (dlProg * 100).toInt())
                            } else {
                                dlStatus = String.format("%.1f MB", got / 1048576.0)
                            }
                        }
                    }
                }
            }.onSuccess { apkFile ->
                downloading = false
                RemoteSync.launchApkInstaller(ctx, apkFile)
            }.onFailure { err ->
                downloading = false
                dlError = err.message ?: "Download failed"
            }
        }
    }

    LaunchedEffect(Unit) {
        val startMs = System.currentTimeMillis()
        withContext(Dispatchers.IO) {
            scope.launch(Dispatchers.Main) {
                status = L10n.t("Đang nạp dữ liệu game gốc...", "Loading base game resources...")
                progress = 0.35f
            }
            val cat = AppHolder.catalog(ctx)
            cat.ensureBaseApkReady()
            if (cat.items.isEmpty()) cat.loadCatalog()
        }
        progress = 0.65f

        var foundUpdate: UpdateReleaseInfo? = null
        if (RemoteSync.isNetworkAvailable(ctx)) {
            status = L10n.t("Đang kiểm tra bản cập nhật mới...", "Checking for updates...")
            progress = 0.82f
            foundUpdate = withContext(Dispatchers.IO) { RemoteSync.checkForAppUpdate(versionName) }
        } else {
            status = L10n.t("Chế độ ngoại tuyến...", "Offline mode...")
        }

        val elapsed = System.currentTimeMillis() - startMs
        val minMs = 2200L
        status = if (foundUpdate != null) {
            L10n.t("Phát hiện phiên bản mới v${foundUpdate.latestVersion}!", "New version v${foundUpdate.latestVersion} found!")
        } else {
            L10n.t("Đã sẵn sàng! Chúc bạn mod game vui vẻ ♥", "Ready! Have fun modding ♥")
        }
        progress = 1f
        if (elapsed < minMs) delay(minMs - elapsed)

        if (foundUpdate != null) forceUpdate = foundUpdate else onOpenMain()
    }

    Surface(color = MaterialTheme.colorScheme.background, modifier = Modifier.fillMaxSize()) {
        Box(Modifier.fillMaxSize().padding(28.dp)) {
            Column(
                Modifier.align(Alignment.Center),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Surface(
                    shape = RoundedCornerShape(28.dp),
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(2.dp, MaterialTheme.colorScheme.primary),
                    modifier = Modifier.size(116.dp)
                ) {
                    Image(
                        painterResource(R.mipmap.ic_launcher),
                        contentDescription = null,
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(8.dp)
                            .clip(RoundedCornerShape(22.dp))
                    )
                }
                Spacer(Modifier.height(20.dp))
                Text("MagicOnline Mod Studio", fontSize = 22.sp, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onBackground)
                Spacer(Modifier.height(4.dp))
                Text("v$versionName · Android Edition", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
                Spacer(Modifier.height(14.dp))
                Text("from Du0ngVanBa0 with love ♥", fontSize = 14.sp, fontStyle = FontStyle.Italic, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Text("github.com/Du0ngVanBa0", fontSize = 11.sp, color = AppColors.extra.textMuted)
            }

            Column(
                Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .padding(bottom = 18.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(status, fontSize = 12.sp, textAlign = TextAlign.Center, color = MaterialTheme.colorScheme.onSurfaceVariant)
                LinearProgressIndicator(progress = { progress }, modifier = Modifier.fillMaxWidth().height(6.dp).clip(RoundedCornerShape(6.dp)))
            }
        }
    }

    forceUpdate?.let { info ->
        AlertDialog(
            onDismissRequest = {},
            title = { Text(L10n.t("Bắt buộc cập nhật v${info.latestVersion}", "Mandatory Update v${info.latestVersion}"), fontWeight = FontWeight.Bold) },
            text = {
                Column {
                    Text(
                        L10n.t("Đã có phiên bản mới v${info.latestVersion} (hiện tại: v$versionName).\n\n", "New version v${info.latestVersion} required (current: v$versionName).\n\n") +
                            info.releaseNotes.take(500)
                    )
                    if (downloading) {
                        Spacer(Modifier.height(12.dp))
                        Text(dlStatus, fontSize = 12.sp)
                        Spacer(Modifier.height(6.dp))
                        if (dlProg >= 0f) LinearProgressIndicator(progress = { dlProg }, modifier = Modifier.fillMaxWidth())
                        else LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                    }
                    dlError?.let {
                        Spacer(Modifier.height(8.dp))
                        Text(it, fontSize = 12.sp, color = AppColors.extra.danger)
                    }
                }
            },
            confirmButton = {
                Button(onClick = { startDownload(info) }, enabled = !downloading) {
                    Text(if (dlError != null) L10n.t("Thử lại", "Retry") else L10n.t("Tải & Cập nhật", "Download & Update"))
                }
            },
            dismissButton = {
                TextButton(onClick = { ctx.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(info.htmlUrl))) }) {
                    Text(L10n.t("Trình duyệt", "Browser"))
                }
            }
        )
    }
}
