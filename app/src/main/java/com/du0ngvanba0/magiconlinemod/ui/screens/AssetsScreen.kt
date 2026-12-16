package com.du0ngvanba0.magiconlinemod.ui.screens

import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.du0ngvanba0.magiconlinemod.R
import com.du0ngvanba0.magiconlinemod.core.AppHolder
import com.du0ngvanba0.magiconlinemod.core.AssetItem
import com.du0ngvanba0.magiconlinemod.core.GameFrames
import com.du0ngvanba0.magiconlinemod.core.L10n
import com.du0ngvanba0.magiconlinemod.ui.AppSearchField
import com.du0ngvanba0.magiconlinemod.ui.AppState
import com.du0ngvanba0.magiconlinemod.ui.Badge
import com.du0ngvanba0.magiconlinemod.ui.BitmapBox
import com.du0ngvanba0.magiconlinemod.ui.ChipRow
import com.du0ngvanba0.magiconlinemod.ui.EditorArgs
import com.du0ngvanba0.magiconlinemod.ui.Screen
import com.du0ngvanba0.magiconlinemod.ui.StarPill
import com.du0ngvanba0.magiconlinemod.ui.rememberBitmap
import com.du0ngvanba0.magiconlinemod.ui.theme.AppColors
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

private class DisplayAssetRow(
    val item: AssetItem,
    val minStar: Int,
    val maxStar: Int,
    val sharedAcrossStars: Boolean
)

@Composable
fun AssetsScreen(state: AppState) {
    val ctx = LocalContext.current
    val cat = remember(ctx) { AppHolder.catalog(ctx) }
    val scope = rememberCoroutineScope()

    var category by remember { mutableStateOf("NhanVat") }
    var query by remember { mutableStateOf("") }
    var audioTarget by remember { mutableStateOf<AssetItem?>(null) }

    val pickAudio = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri: Uri? ->
        val item = audioTarget ?: return@rememberLauncherForActivityResult
        audioTarget = null
        if (uri == null) return@rememberLauncherForActivityResult
        scope.launch {
            val ok = withContext(Dispatchers.IO) {
                val bytes = ctx.contentResolver.openInputStream(uri)?.use { it.readBytes() } ?: return@withContext false
                if (bytes.isEmpty()) return@withContext false
                cat.saveCustomBytes(item.hashFile, bytes)
                if (item.altHashFile.isNotEmpty()) cat.saveCustomBytes(item.altHashFile, bytes)
                true
            }
            if (ok) {
                state.bumpMods()
                Toast.makeText(ctx, L10n.t("Đã thay âm thanh: ${item.name}", "Replaced audio: ${item.name}"), Toast.LENGTH_SHORT).show()
            }
        }
    }

    val modTick = state.modVersion
    val rows = remember(category, query, modTick, cat.items) {
        val q = query.trim().lowercase()
        val raw = cat.items.filter { it ->
            val catOk = if (category == "MODDED") cat.isItemModified(it) else it.category == category
            catOk && (q.isEmpty() || it.name.lowercase().contains(q) || it.subType.lowercase().contains(q) ||
                it.relPath.lowercase().contains(q) || (it.star > 0 && "${it.star}*".contains(q)))
        }
        val grouped = LinkedHashMap<String, MutableList<AssetItem>>()
        for (it in raw) {
            val gKey = if (it.isHero) "${it.hashFile}|${it.altHashFile}" else "${it.category}|${it.id}|${it.hashFile}"
            grouped.getOrPut(gKey) { ArrayList() }.add(it)
        }
        grouped.values.map { list ->
            val best = list.maxByOrNull { it.star } ?: list[0]
            val stars = list.map { it.star }.filter { it > 0 }
            val minS = stars.minOrNull() ?: best.star
            val maxS = stars.maxOrNull() ?: best.star
            DisplayAssetRow(best, minS, maxS, minS > 0 && maxS > minS)
        }
    }

    val categories = listOf(
        "NhanVat" to L10n.t("Tướng", "Heroes"),
        "MODDED" to L10n.t("Đã mod", "Modded"),
        "GiaoDienUI" to L10n.t("Giao diện", "UI"),
        "HinhNen" to L10n.t("Hình nền", "Backgrounds"),
        "TrangBi" to L10n.t("Trang bị", "Equips"),
        "KhungSao" to L10n.t("Khung sao", "Frames"),
        "DaoCu" to L10n.t("Đạo cụ", "Items"),
        "AmThanh" to L10n.t("Âm thanh", "Audio")
    )

    Column(
        Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
    ) {
        // Gallery reference strip
        Card(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            shape = RoundedCornerShape(16.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f)),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.45f))
        ) {
            Row(
                Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(Modifier.weight(1f)) {
                    Text(
                        L10n.t("Kho Ảnh Mod Tham Khảo (257+ skin)", "Mod Skin Gallery (257+ skins)"),
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        L10n.t("Xem ảnh nét, tải PNG hoặc áp 1 chạm", "Browse crisp PNGs or 1-tap apply"),
                        fontSize = 11.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Spacer(Modifier.width(8.dp))
                Button(
                    onClick = { state.push(Screen.Gallery(pickMode = false, hint = "", onPick = null)) },
                    shape = RoundedCornerShape(10.dp),
                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 6.dp)
                ) {
                    Text(L10n.t("Mở kho", "Open"), fontSize = 12.sp, fontWeight = FontWeight.Bold)
                }
            }
        }

        ChipRow(options = categories, selected = category, onSelect = { category = it })

        Row(
            Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            AppSearchField(
                value = query,
                onChange = { query = it },
                hint = L10n.t("Tìm tên tướng, tệp hoặc sao...", "Search hero, file, star..."),
                modifier = Modifier.weight(1f)
            )
            Text(
                "${rows.size}",
                fontSize = 12.sp,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(start = 10.dp)
            )
        }

        LazyColumn(
            modifier = Modifier.weight(1f),
            contentPadding = PaddingValues(start = 12.dp, end = 12.dp, bottom = 14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            items(rows, key = { "${it.item.category}_${it.item.id}_${it.item.hashFile}" }) { row ->
                val item = row.item
                val isMod = cat.isItemModified(item)
                val previewHash = when {
                    item.isHero && item.altHashFile.isNotEmpty() && cat.isHashModified(item.altHashFile) -> item.altHashFile
                    item.isHero && cat.isHashModified(item.hashFile) -> item.hashFile
                    item.isHero && item.altHashFile.isNotEmpty() -> item.altHashFile
                    else -> item.hashFile
                }
                val modTs = remember(previewHash, modTick) {
                    File(cat.customDir, previewHash).let { if (it.exists()) it.lastModified() else 0L }
                }
                val thumb by rememberBitmap(if (item.isAudio) null else "asset|$previewHash|${row.maxStar}|$modTs") {
                    val raw = cat.loadCurrentBitmap(previewHash, 140) ?: return@rememberBitmap null
                    if (row.maxStar in 1..8 && (item.isHero || item.category == "TrangBi" || item.category == "DaoCu")) {
                        GameFrames.composeFramedSquare(ctx, row.maxStar, raw, 144, item.isHero)
                    } else raw
                }

                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .clickable {
                            if (item.isAudio) {
                                audioTarget = item
                            } else {
                                val (pw, ph) = item.parsePrimarySize()
                                val (aw, ah) = item.parseAltSize()
                                state.push(
                                    Screen.Editor(
                                        EditorArgs(
                                            name = if (row.maxStar > 0) "${item.name} (${row.maxStar}★)" else item.name,
                                            star = row.maxStar,
                                            minStar = row.minStar,
                                            category = item.category,
                                            primaryHash = item.hashFile,
                                            altHash = item.altHashFile,
                                            primaryW = pw,
                                            primaryH = ph,
                                            altW = aw,
                                            altH = ah
                                        )
                                    )
                                )
                            }
                        },
                    shape = RoundedCornerShape(14.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                ) {
                    Row(
                        Modifier.padding(10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        if (item.isAudio) {
                            Box(
                                Modifier
                                    .size(56.dp)
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(MaterialTheme.colorScheme.surfaceVariant),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    painterResource(R.drawable.ic_music),
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(26.dp)
                                )
                            }
                        } else {
                            BitmapBox(
                                thumb,
                                Modifier
                                    .size(56.dp)
                                    .clip(RoundedCornerShape(10.dp))
                            )
                        }

                        Column(
                            Modifier
                                .weight(1f)
                                .padding(horizontal = 12.dp)
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                Text(
                                    item.name,
                                    fontSize = 14.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                if (row.maxStar > 0) {
                                    val lbl = if (row.sharedAcrossStars) "${row.minStar}★→${row.maxStar}★" else "${row.maxStar}★"
                                    StarPill(lbl, row.maxStar)
                                }
                            }
                            Spacer(Modifier.height(2.dp))
                            val shareHint = if (row.sharedAcrossStars) L10n.t(" · dùng chung ảnh", " · shared art") else ""
                            Text(
                                "${item.subType} · ${item.expectSize.ifEmpty { item.category }}$shareHint",
                                fontSize = 11.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }

                        if (isMod) {
                            Badge(L10n.t("ĐÃ MOD", "MOD"), AppColors.extra.success)
                        }
                    }
                }
            }
        }
    }

    audioTarget?.let { item ->
        AlertDialog(
            onDismissRequest = { audioTarget = null },
            title = { Text(item.name, fontWeight = FontWeight.Bold) },
            text = {
                val modded = cat.isItemModified(item)
                Text(
                    "${item.relPath}\n\n" + if (modded) L10n.t("Trạng thái: Đã mod", "Status: Modded") else L10n.t("Trạng thái: Âm thanh gốc", "Status: Original")
                )
            },
            confirmButton = {
                Button(onClick = { pickAudio.launch(arrayOf("audio/mpeg", "audio/*")) }) {
                    Text(L10n.t("Chọn file MP3", "Pick MP3"))
                }
            },
            dismissButton = {
                Row {
                    if (cat.isItemModified(item)) {
                        TextButton(
                            onClick = {
                                cat.restoreItem(item)
                                state.bumpMods()
                                audioTarget = null
                            },
                            colors = ButtonDefaults.textButtonColors(contentColor = AppColors.extra.danger)
                        ) {
                            Text(L10n.t("Khôi phục gốc", "Restore"))
                        }
                    }
                    TextButton(onClick = { audioTarget = null }) { Text(L10n.t("Đóng", "Close")) }
                }
            }
        )
    }
}
