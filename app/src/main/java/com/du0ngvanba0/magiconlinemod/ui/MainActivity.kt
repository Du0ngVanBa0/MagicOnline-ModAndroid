package com.du0ngvanba0.magiconlinemod.ui

import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.Button
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Scaffold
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.du0ngvanba0.magiconlinemod.R
import com.du0ngvanba0.magiconlinemod.core.AppHolder
import com.du0ngvanba0.magiconlinemod.core.L10n
import com.du0ngvanba0.magiconlinemod.core.RemoteSync
import com.du0ngvanba0.magiconlinemod.core.UpdateReleaseInfo
import com.du0ngvanba0.magiconlinemod.ui.screens.AssetsScreen
import com.du0ngvanba0.magiconlinemod.ui.screens.BgmScreen
import com.du0ngvanba0.magiconlinemod.ui.screens.DatabaseScreen
import com.du0ngvanba0.magiconlinemod.ui.screens.DropDetailScreen
import com.du0ngvanba0.magiconlinemod.ui.screens.EditorScreen
import com.du0ngvanba0.magiconlinemod.ui.screens.ExportScreen
import com.du0ngvanba0.magiconlinemod.ui.screens.HeroDetailScreen
import com.du0ngvanba0.magiconlinemod.ui.screens.SkinGalleryScreen
import com.du0ngvanba0.magiconlinemod.ui.theme.AppColors
import com.du0ngvanba0.magiconlinemod.ui.theme.MagicTheme
import com.du0ngvanba0.magiconlinemod.ui.theme.ThemeMode
import com.du0ngvanba0.magiconlinemod.ui.theme.ThemeStore
import com.du0ngvanba0.magiconlinemod.ui.theme.isAppDark
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        L10n.init(this)
        ThemeStore.init(this)
        val ver = runCatching { packageManager.getPackageInfo(packageName, 0).versionName ?: "1.0.0" }.getOrDefault("1.0.0")
        setContent {
            MagicTheme {
                MainShell(versionName = ver)
            }
        }
    }
}

@Composable
private fun MainShell(versionName: String) {
    val ctx = LocalContext.current
    val cat = remember(ctx) { AppHolder.catalog(ctx) }
    val state = remember(ctx) { AppState(ctx) }
    val scope = rememberCoroutineScope()
    val dark = isAppDark()

    var ready by remember { mutableStateOf(cat.items.isNotEmpty() && cat.baseApkFile.exists()) }
    var dlInfo by remember { mutableStateOf<UpdateReleaseInfo?>(null) }
    var dlProgress by remember { mutableFloatStateOf(-1f) }
    var dlStatus by remember { mutableStateOf("") }

    LaunchedEffect(Unit) {
        if (!ready) {
            withContext(Dispatchers.IO) {
                cat.ensureBaseApkReady()
                if (cat.items.isEmpty()) cat.loadCatalog()
            }
            ready = true
        }
        val list = withContext(Dispatchers.IO) { RemoteSync.loadNotifications(ctx, false) }
        state.notifications = list
        state.reloadReadIds()
    }

    BackHandler(enabled = state.stack.isNotEmpty() || state.showNotifications) {
        if (state.showNotifications) {
            state.showNotifications = false
        } else {
            state.pop()
        }
    }

    fun checkUpdatesManual() {
        scope.launch {
            val info = withContext(Dispatchers.IO) { RemoteSync.checkForAppUpdate(versionName) }
            if (info != null) {
                state.updateInfo = info
            } else {
                Toast.makeText(
                    ctx,
                    L10n.t("Bạn đang dùng phiên bản mới nhất (v$versionName)!", "You are on the latest version (v$versionName)!"),
                    Toast.LENGTH_SHORT
                ).show()
            }
        }
    }

    fun startDownloadUpdate(info: UpdateReleaseInfo) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && !ctx.packageManager.canRequestPackageInstalls()) {
            ctx.startActivity(Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES, Uri.parse("package:${ctx.packageName}")))
            return
        }
        dlInfo = info
        dlProgress = -1f
        dlStatus = L10n.t("Đang kết nối máy chủ tải về...", "Connecting to download server...")
        scope.launch {
            runCatching {
                withContext(Dispatchers.IO) {
                    RemoteSync.downloadUpdateApk(ctx, info.apkDownloadUrl) { got, total ->
                        scope.launch(Dispatchers.Main) {
                            if (total > 0) {
                                dlProgress = (got.toFloat() / total.toFloat()).coerceIn(0f, 1f)
                                dlStatus = String.format("%.1f MB / %.1f MB (%d%%)", got / 1048576.0, total / 1048576.0, (dlProgress * 100).toInt())
                            } else {
                                dlStatus = String.format("%.1f MB", got / 1048576.0)
                            }
                        }
                    }
                }
            }.onSuccess { apkFile ->
                dlInfo = null
                RemoteSync.launchApkInstaller(ctx, apkFile)
            }.onFailure {
                dlInfo = null
                Toast.makeText(ctx, it.message ?: "Download failed", Toast.LENGTH_SHORT).show()
            }
        }
    }

    val modCount = remember(state.modVersion, ready) { cat.getModifiedCount() }

    Box(Modifier.fillMaxSize()) {
        Scaffold(
            containerColor = MaterialTheme.colorScheme.background,
            topBar = {
                Surface(color = MaterialTheme.colorScheme.surface) {
                    Column {
                        Row(
                            Modifier
                                .fillMaxWidth()
                                .height(60.dp)
                                .padding(horizontal = 12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Image(
                                painterResource(R.mipmap.ic_launcher),
                                contentDescription = null,
                                modifier = Modifier
                                    .size(34.dp)
                                    .clip(RoundedCornerShape(9.dp))
                            )
                            Column(
                                Modifier
                                    .weight(1f)
                                    .padding(horizontal = 10.dp)
                            ) {
                                Text(
                                    "MagicOnline Mod",
                                    fontSize = 16.sp,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    "v$versionName · $modCount mod",
                                    fontSize = 11.sp,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }

                            // Sun / Moon Light-Dark Theme Toggle (matches MagicDB Web)
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = MaterialTheme.colorScheme.surfaceVariant,
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                                modifier = Modifier
                                    .size(38.dp)
                                    .clip(RoundedCornerShape(10.dp))
                                    .semantics { contentDescription = "ToggleTheme" }
                                    .clickable {
                                        ThemeStore.set(ctx, if (dark) ThemeMode.LIGHT else ThemeMode.DARK)
                                    }
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        painterResource(if (dark) R.drawable.ic_sun else R.drawable.ic_moon),
                                        contentDescription = L10n.t("Giao diện Sáng/Tối", "Toggle Light/Dark"),
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            }

                            Spacer(Modifier.width(6.dp))

                            // Notification Bell with Unread Badge
                            BadgedBox(
                                badge = {
                                    if (state.unreadCount > 0) {
                                        Badge(containerColor = AppColors.extra.danger) {
                                            Text(if (state.unreadCount > 9) "9+" else "${state.unreadCount}", fontSize = 10.sp)
                                        }
                                    }
                                }
                            ) {
                                Surface(
                                    shape = RoundedCornerShape(10.dp),
                                    color = MaterialTheme.colorScheme.surfaceVariant,
                                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                                    modifier = Modifier
                                        .size(38.dp)
                                        .clip(RoundedCornerShape(10.dp))
                                        .semantics { contentDescription = "Notifications" }
                                        .clickable {
                                            state.showNotifications = true
                                        }
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Icon(
                                            painterResource(R.drawable.ic_bell),
                                            contentDescription = "Notifications",
                                            tint = MaterialTheme.colorScheme.onSurface,
                                            modifier = Modifier.size(18.dp)
                                        )
                                    }
                                }
                            }

                            Spacer(Modifier.width(6.dp))

                            // VI / EN Language Switcher
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = MaterialTheme.colorScheme.surfaceVariant,
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                                modifier = Modifier
                                    .height(38.dp)
                                    .clip(RoundedCornerShape(10.dp))
                                    .semantics { contentDescription = "SwitchLang" }
                                    .clickable { L10n.setEnglish(ctx, !L10n.isEnglish) }
                            ) {
                                Box(Modifier.padding(horizontal = 11.dp), contentAlignment = Alignment.Center) {
                                    Text(
                                        if (L10n.isEnglish) "EN" else "VI",
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                }
                            }
                        }
                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    }
                }
            },
            bottomBar = {
                Surface(color = MaterialTheme.colorScheme.surface) {
                    Column {
                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                        NavigationBar(
                            containerColor = MaterialTheme.colorScheme.surface,
                            tonalElevation = 0.dp
                        ) {
                            val items = listOf(
                                Triple(Tab.ASSETS, R.drawable.ic_skin, L10n.t("Mod Skin", "Mod Skin")),
                                Triple(Tab.BGM, R.drawable.ic_music, L10n.t("Nhạc BGM", "BGM Music")),
                                Triple(Tab.DATABASE, R.drawable.ic_database, L10n.t("Tra cứu", "Database")),
                                Triple(Tab.EXPORT, R.drawable.ic_export, L10n.t("Xuất APK", "Export APK"))
                            )
                            items.forEach { (tab, iconRes, label) ->
                                NavigationBarItem(
                                    selected = state.tab == tab,
                                    onClick = { state.tab = tab },
                                    icon = { Icon(painterResource(iconRes), contentDescription = label, modifier = Modifier.size(21.dp)) },
                                    label = { Text(label, fontSize = 11.sp, fontWeight = FontWeight.SemiBold, maxLines = 1) },
                                    colors = NavigationBarItemDefaults.colors(
                                        selectedIconColor = MaterialTheme.colorScheme.primary,
                                        selectedTextColor = MaterialTheme.colorScheme.primary,
                                        indicatorColor = AppColors.extra.accentSoft,
                                        unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                        unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                )
                            }
                        }
                    }
                }
            }
        ) { innerPad ->
            Box(Modifier.fillMaxSize().padding(innerPad)) {
                when (state.tab) {
                    Tab.ASSETS -> AssetsScreen(state)
                    Tab.BGM -> BgmScreen(state)
                    Tab.DATABASE -> DatabaseScreen(state)
                    Tab.EXPORT -> ExportScreen(state, onCheckUpdate = { checkUpdatesManual() })
                }
            }
        }

        // Render pushed screens stacked cleanly in order
        state.stack.forEach { screen ->
            when (screen) {
                is Screen.Editor -> EditorScreen(screen.args, state, onBack = { state.pop() })
                is Screen.Gallery -> SkinGalleryScreen(screen.pickMode, screen.hint, screen.onPick, onBack = { state.pop() })
                is Screen.DropDetail -> DropDetailScreen(screen.entry, onBack = { state.pop() })
                is Screen.HeroDetail -> HeroDetailScreen(screen.group, onBack = { state.pop() })
            }
        }
    }

    if (state.showNotifications) {
        NotificationsSheet(state)
    }

    state.updateInfo?.let { info ->
        AlertDialog(
            onDismissRequest = { if (!info.forceUpdate) state.updateInfo = null },
            title = { Text(L10n.t("Có bản cập nhật mới v${info.latestVersion}", "Update Available v${info.latestVersion}"), fontWeight = FontWeight.Bold) },
            text = {
                Column(
                    Modifier
                        .fillMaxWidth()
                        .heightIn(max = 280.dp)
                        .verticalScroll(rememberScrollState())
                ) {
                    Text(
                        L10n.t("Phiên bản hiện tại: v$versionName\n\n", "Current version: v$versionName\n\n") + info.releaseNotes,
                        fontSize = 13.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            },
            confirmButton = {
                Button(onClick = {
                    state.updateInfo = null
                    startDownloadUpdate(info)
                }) { Text(L10n.t("Cập nhật ngay", "Update Now")) }
            },
            dismissButton = {
                if (!info.forceUpdate) {
                    TextButton(onClick = { state.updateInfo = null }) { Text(L10n.t("Để sau", "Later")) }
                }
            }
        )
    }

    dlInfo?.let { info ->
        AlertDialog(
            onDismissRequest = {},
            title = { Text(L10n.t("Đang tải v${info.latestVersion}", "Downloading v${info.latestVersion}")) },
            text = {
                Column {
                    Text(dlStatus, fontSize = 13.sp)
                    Spacer(Modifier.height(10.dp))
                    if (dlProgress >= 0f) LinearProgressIndicator(progress = { dlProgress }, modifier = Modifier.fillMaxWidth())
                    else LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                }
            },
            confirmButton = {}
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalFoundationApi::class)
@Composable
private fun NotificationsSheet(state: AppState) {
    val colors = MaterialTheme.colorScheme
    val palette = AppColors.extra
    val accent = Color(0xFF315CDA)
    val actionColor = if (palette.isDark) Color(0xFFA1B8FF) else accent
    val sheetSurface = if (palette.isDark) Color(0xFF1B2337) else colors.surface
    val actionColors = ButtonDefaults.textButtonColors(contentColor = actionColor)
    ModalBottomSheet(
        onDismissRequest = { state.showNotifications = false },
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = sheetSurface,
        tonalElevation = 0.dp
    ) {
        Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp)) {
            Text(
                L10n.t("Thông báo cập nhật", "Notifications"),
                fontSize = 20.sp,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.padding(bottom = 12.dp)
            )
            if (state.notifications.isEmpty()) {
                Text(
                    L10n.t("Chưa có thông báo mới.", "No notifications yet."),
                    color = colors.onSurfaceVariant,
                    modifier = Modifier.padding(vertical = 12.dp)
                )
            } else {
                LazyColumn(Modifier.heightIn(max = 420.dp)) {
                    items(state.notifications, key = { it.id }) { notification ->
                        val unread = notification.id !in state.readIds
                        HorizontalDivider(color = colors.outlineVariant)
                        Row(
                            Modifier.fillMaxWidth().combinedClickable(
                                onClick = {
                                    state.setRead(notification.id, true)
                                    state.showNotifications = false
                                    state.push(Screen.Gallery(pickMode = false, hint = "", onPick = null))
                                },
                                onLongClickLabel = if (unread) L10n.t("Đánh dấu đã đọc", "Mark read")
                                    else L10n.t("Đánh dấu chưa đọc", "Mark unread"),
                                onLongClick = { state.setRead(notification.id, unread) }
                            ).padding(vertical = 11.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(
                                Modifier.padding(end = 10.dp).size(7.dp).clip(CircleShape)
                                    .background(if (unread) accent else colors.outlineVariant)
                            )
                            Column(Modifier.weight(1f)) {
                                Text(notification.title, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
                                Text(notification.date, fontSize = 11.sp, color = AppColors.extra.textMuted)
                                Text(
                                    notification.body,
                                    fontSize = 12.sp,
                                    lineHeight = 17.sp,
                                    color = colors.onSurfaceVariant,
                                    modifier = Modifier.padding(top = 3.dp)
                                )
                            }
                            Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, null, Modifier.size(20.dp), tint = colors.onSurfaceVariant)
                        }
                    }
                }
                HorizontalDivider(color = colors.outlineVariant)
            }
            Row(
                Modifier.fillMaxWidth().padding(vertical = 5.dp),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                TextButton(onClick = { state.markAllRead() }, enabled = state.unreadCount > 0, colors = actionColors) {
                    Text(L10n.t("Đánh dấu đã đọc", "Mark all read"))
                }
                TextButton(onClick = { state.showNotifications = false }, colors = actionColors) {
                    Text(L10n.t("Đóng", "Close"))
                }
            }
        }
    }
}
