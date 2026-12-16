package com.du0ngvanba0.magiconlinemod.ui.screens

import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.du0ngvanba0.magiconlinemod.core.ApkPatcher
import com.du0ngvanba0.magiconlinemod.core.AppHolder
import com.du0ngvanba0.magiconlinemod.core.BgmPlaybackMode
import com.du0ngvanba0.magiconlinemod.core.ExportResult
import com.du0ngvanba0.magiconlinemod.core.L10n
import com.du0ngvanba0.magiconlinemod.core.RemoteSync
import com.du0ngvanba0.magiconlinemod.ui.AppState
import com.du0ngvanba0.magiconlinemod.ui.SectionCard
import com.du0ngvanba0.magiconlinemod.ui.theme.AppColors
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@Composable
fun ExportScreen(state: AppState, onCheckUpdate: () -> Unit) {
    val ctx = LocalContext.current
    val cat = remember(ctx) { AppHolder.catalog(ctx) }
    val scope = rememberCoroutineScope()

    var building by remember { mutableStateOf(false) }
    var buildLog by remember { mutableStateOf(L10n.t("Sẵn sàng đóng gói trực tiếp trên điện thoại.", "Ready to build directly on Android.")) }
    var lastExport by remember { mutableStateOf<ExportResult?>(null) }
    var showPermDialog by remember { mutableStateOf(false) }
    var confirmReset by remember { mutableStateOf(false) }

    val modTick = state.modVersion
    val modCount = remember(modTick) { cat.getModifiedCount() }
    val bgmMode = remember(modTick) { cat.getBgmMode() }
    val plCount = remember(modTick) { cat.getPlaylist().size }

    val pickBaseApk = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri: Uri? ->
        if (uri == null) return@rememberLauncherForActivityResult
        buildLog = L10n.t("Đang kiểm tra file APK game gốc...", "Validating base APK...")
        scope.launch {
            val ok = withContext(Dispatchers.IO) { cat.importExternalBaseApk(uri) }
            buildLog = if (ok) L10n.t("Nhập APK game gốc mới thành công!", "Imported new base game APK!")
            else L10n.t("File không phải APK MagicOnline hợp lệ.", "Invalid MagicOnline APK file.")
        }
    }

    fun installExport(res: ExportResult) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && !ctx.packageManager.canRequestPackageInstalls()) {
            showPermDialog = true
            return
        }
        RemoteSync.launchApkInstaller(ctx, res.installFile)
    }

    val bgmLabel = when (bgmMode) {
        BgmPlaybackMode.PURE_ASSET_ONLY -> L10n.t("Nhạc gốc game", "Original BGM")
        BgmPlaybackMode.SINGLE_LOOP_FOREVER -> L10n.t("Lặp 1 bài ($plCount MP3)", "Loop 1 track ($plCount MP3)")
        BgmPlaybackMode.PLAYLIST_SEQUENTIAL -> L10n.t("Playlist lần lượt ($plCount MP3)", "Sequential ($plCount MP3)")
        BgmPlaybackMode.PLAYLIST_SHUFFLE -> L10n.t("Playlist ngẫu nhiên ($plCount MP3)", "Shuffle ($plCount MP3)")
    }

    Column(
        Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        SectionCard(title = L10n.t("ĐÓNG GÓI & CÀI ĐẶT APK MOD", "BUILD & INSTALL MODDED APK")) {
            Text(
                L10n.t(
                    "• Số tài nguyên đã mod: $modCount file\n• Chế độ nhạc nền: $bgmLabel\n• Bảo vệ chống hot-update ghi đè: Bật tự động",
                    "• Modded assets: $modCount files\n• Background music: $bgmLabel\n• Hot-update Skin Shield: Auto-enabled"
                ),
                fontSize = 13.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                lineHeight = 20.sp
            )
            Spacer(Modifier.height(12.dp))
            Button(
                onClick = {
                    if (building) return@Button
                    building = true
                    lastExport = null
                    buildLog = L10n.t("Bắt đầu quá trình đóng gói APK...", "Starting APK build...")
                    scope.launch {
                        runCatching {
                            withContext(Dispatchers.IO) {
                                ApkPatcher.buildAndSignApk(ctx, cat, cat.getBgmMode(), cat.getPlaylist(), cat.getBgmVolume()) { msg ->
                                    scope.launch(Dispatchers.Main) {
                                        buildLog = if (buildLog.isEmpty()) msg else "$buildLog\n$msg"
                                    }
                                }
                            }
                        }.onSuccess { res ->
                            building = false
                            lastExport = res
                            if (res.savedToDownloads) {
                                buildLog += "\n" + L10n.t("Đã lưu tại: Downloads/MagicOnlineMod/${res.publicDisplayName}", "Saved at: Downloads/MagicOnlineMod/${res.publicDisplayName}")
                            }
                            installExport(res)
                        }.onFailure { err ->
                            building = false
                            buildLog += "\nERROR: ${err.message ?: err.javaClass.simpleName}"
                        }
                    }
                },
                enabled = !building,
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.fillMaxWidth().height(48.dp)
            ) {
                Text(L10n.t("XUẤT APK MOD (TỰ ĐỘNG KÝ SỐ)", "EXPORT & SIGN MODDED APK"), fontSize = 13.sp, fontWeight = FontWeight.Bold)
            }

            if (building) {
                Spacer(Modifier.height(10.dp))
                LinearProgressIndicator(Modifier.fillMaxWidth())
            }

            lastExport?.let { res ->
                Spacer(Modifier.height(10.dp))
                Button(
                    onClick = { installExport(res) },
                    colors = ButtonDefaults.buttonColors(containerColor = AppColors.extra.success),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth().height(46.dp)
                ) {
                    Text(L10n.t("CÀI ĐẶT GAME MOD NGAY", "INSTALL MODDED GAME NOW"), fontSize = 13.sp, fontWeight = FontWeight.Bold)
                }
            }

            Spacer(Modifier.height(10.dp))
            Text(
                L10n.t(
                    "Lưu ý: Nếu máy đang cài bản gốc tải từ trang chủ, hãy gỡ bản gốc 1 lần trước khi cài bản mod đầu tiên. Các lần mod sau tự cập nhật đè trực tiếp.",
                    "Note: Uninstall the official game once before installing your first modded APK. Future exports update in-place."
                ),
                fontSize = 11.sp,
                color = AppColors.extra.warning
            )
        }

        SectionCard(title = L10n.t("NHẬT KÝ ĐÓNG GÓI", "BUILD LOG")) {
            Text(buildLog, fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurface, lineHeight = 18.sp)
        }

        SectionCard(title = L10n.t("CẬP NHẬT & CÔNG CỤ", "UPDATES & UTILITIES")) {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(onClick = onCheckUpdate, shape = RoundedCornerShape(10.dp), modifier = Modifier.fillMaxWidth()) {
                    Text(L10n.t("Kiểm tra cập nhật ứng dụng (Auto-Update)", "Check for App Updates"), fontSize = 12.sp, fontWeight = FontWeight.Bold)
                }
                OutlinedButton(onClick = { pickBaseApk.launch(arrayOf("application/vnd.android.package-archive", "*/*")) }, shape = RoundedCornerShape(10.dp), modifier = Modifier.fillMaxWidth()) {
                    Text(L10n.t("Nhập APK game gốc phiên bản mới hơn (.apk)", "Import newer base game APK (.apk)"), fontSize = 12.sp)
                }
                OutlinedButton(
                    onClick = {
                        scope.launch {
                            withContext(Dispatchers.IO) { cat.resetToBundledBaseApk() }
                            Toast.makeText(ctx, L10n.t("Đã khôi phục nguồn game gốc!", "Restored bundled base APK!"), Toast.LENGTH_SHORT).show()
                        }
                    },
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(L10n.t("Khôi phục APK game gốc tích hợp sẵn", "Reset to bundled base APK"), fontSize = 12.sp)
                }
                TextButton(
                    onClick = { confirmReset = true },
                    colors = ButtonDefaults.textButtonColors(contentColor = AppColors.extra.danger),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(L10n.t("Xóa toàn bộ ảnh đã mod (làm lại từ đầu)", "Reset all modded skins"), fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                }
            }
        }
    }

    if (showPermDialog) {
        AlertDialog(
            onDismissRequest = { showPermDialog = false },
            title = { Text(L10n.t("Cấp quyền cài đặt APK", "Allow APK Installation")) },
            text = { Text(L10n.t("Hãy bật 'Cho phép từ nguồn này' để cài đặt bản game mod.", "Enable 'Allow from this source' to install your modded APK.")) },
            confirmButton = {
                Button(onClick = {
                    showPermDialog = false
                    ctx.startActivity(Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES, Uri.parse("package:${ctx.packageName}")))
                }) { Text(L10n.t("Mở cài đặt", "Open Settings")) }
            },
            dismissButton = { TextButton(onClick = { showPermDialog = false }) { Text(L10n.t("Để sau", "Later")) } }
        )
    }

    if (confirmReset) {
        AlertDialog(
            onDismissRequest = { confirmReset = false },
            title = { Text(L10n.t("Xác nhận xóa tất cả mod?", "Reset all mods?")) },
            text = { Text(L10n.t("Toàn bộ ảnh skin bạn đã thay sẽ quay về gốc.", "All modified skins will be reverted to original.")) },
            confirmButton = {
                Button(
                    onClick = {
                        cat.restoreAllAssets()
                        state.bumpMods()
                        confirmReset = false
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = AppColors.extra.danger)
                ) { Text(L10n.t("Xóa", "Reset")) }
            },
            dismissButton = { TextButton(onClick = { confirmReset = false }) { Text(L10n.t("Hủy", "Cancel")) } }
        )
    }
}
