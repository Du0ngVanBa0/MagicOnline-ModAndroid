package com.du0ngvanba0.magiconlinemod.ui.screens

import android.content.ContentValues
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import android.widget.Toast
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MenuAnchorType
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.du0ngvanba0.magiconlinemod.core.L10n
import com.du0ngvanba0.magiconlinemod.core.RemoteSkinItem
import com.du0ngvanba0.magiconlinemod.core.RemoteSync
import com.du0ngvanba0.magiconlinemod.ui.AppSearchField
import com.du0ngvanba0.magiconlinemod.ui.Badge
import com.du0ngvanba0.magiconlinemod.ui.BitmapBox
import com.du0ngvanba0.magiconlinemod.ui.FullScreenLayer
import com.du0ngvanba0.magiconlinemod.ui.ScreenTopBar
import com.du0ngvanba0.magiconlinemod.ui.rememberBitmap
import com.du0ngvanba0.magiconlinemod.ui.theme.AppColors
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SkinGalleryScreen(
    pickMode: Boolean,
    initialHint: String,
    onPick: ((File?, File?) -> Unit)?,
    onBack: () -> Unit
) {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()

    var allSkins by remember { mutableStateOf<List<RemoteSkinItem>>(emptyList()) }
    var loading by remember { mutableStateOf(true) }
    var query by remember { mutableStateOf("") }
    var sortMode by remember { mutableIntStateOf(0) } // 0 = New -> Old, 1 = A -> Z, 2 = Z -> A
    var sortExpanded by remember { mutableStateOf(false) }
    var previewPair by remember { mutableStateOf<Pair<RemoteSkinItem, File>?>(null) }

    fun reload(force: Boolean) {
        loading = true
        scope.launch {
            val loaded = withContext(Dispatchers.IO) { RemoteSync.loadSkins(ctx, force) }
            allSkins = loaded
            if (!force && query.isEmpty() && initialHint.isNotBlank()) {
                val hintLow = initialHint.trim().lowercase()
                if (loaded.any { it.name.lowercase().contains(hintLow) }) {
                    query = initialHint.trim()
                }
            }
            loading = false
        }
    }

    LaunchedEffect(Unit) { reload(false) }

    val filtered = remember(allSkins, query, sortMode) {
        val q = query.trim().lowercase()
        val base = if (q.isEmpty()) allSkins else allSkins.filter {
            it.name.lowercase().contains(q) || it.bodyFile.lowercase().contains(q)
        }
        when (sortMode) {
            1 -> base.sortedBy { it.name.lowercase() }
            2 -> base.sortedByDescending { it.name.lowercase() }
            else -> base.sortedWith(compareByDescending<RemoteSkinItem> { it.isNew }.thenBy { it.name.lowercase() })
        }
    }

    val sortLabels = listOf(L10n.t("Mới → Cũ", "New → Old"), "A → Z", "Z → A")
    val newCnt = allSkins.count { it.isNew }

    FullScreenLayer {
        Column(Modifier.fillMaxSize()) {
            ScreenTopBar(
                title = L10n.t("Kho Ảnh Mod Tham Khảo", "Mod Skin Gallery"),
                subtitle = "${filtered.size} / ${allSkins.size} skin · $newCnt NEW",
                onBack = onBack
            ) {
                IconButton(onClick = { reload(true) }) {
                    Icon(Icons.Filled.Refresh, contentDescription = "Refresh", tint = MaterialTheme.colorScheme.primary)
                }
            }

            Row(
                Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                AppSearchField(
                    value = query,
                    onChange = { query = it },
                    hint = L10n.t("Tìm tên tướng...", "Search hero..."),
                    modifier = Modifier.weight(1f)
                )

                ExposedDropdownMenuBox(
                    expanded = sortExpanded,
                    onExpandedChange = { sortExpanded = !sortExpanded },
                    modifier = Modifier.fillMaxWidth(0.36f)
                ) {
                    OutlinedTextField(
                        value = sortLabels[sortMode],
                        onValueChange = {},
                        readOnly = true,
                        singleLine = true,
                        trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = sortExpanded) },
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.menuAnchor(MenuAnchorType.PrimaryNotEditable, enabled = true)
                    )
                    ExposedDropdownMenu(expanded = sortExpanded, onDismissRequest = { sortExpanded = false }) {
                        sortLabels.forEachIndexed { idx, lbl ->
                            DropdownMenuItem(
                                text = { Text(lbl) },
                                onClick = {
                                    sortMode = idx
                                    sortExpanded = false
                                }
                            )
                        }
                    }
                }
            }

            if (loading && allSkins.isEmpty()) {
                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { CircularProgressIndicator() }
            } else {
                LazyVerticalGrid(
                    columns = GridCells.Fixed(2),
                    modifier = Modifier.weight(1f),
                    contentPadding = PaddingValues(start = 12.dp, end = 12.dp, bottom = 14.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(filtered, key = { it.id }) { skin ->
                        val thumb by rememberBitmap("skin_thumb|${skin.id}") {
                            val f = RemoteSync.downloadFileWithCache(ctx, skin.bigPath) ?: return@rememberBitmap null
                            val opts = BitmapFactory.Options().apply { inSampleSize = 2 }
                            BitmapFactory.decodeFile(f.absolutePath, opts)
                        }
                        Card(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(14.dp))
                                .clickable {
                                    scope.launch {
                                        val (bigF, faceF) = withContext(Dispatchers.IO) {
                                            RemoteSync.downloadFileWithCache(ctx, skin.bigPath) to
                                                if (skin.facePath.isNotEmpty()) RemoteSync.downloadFileWithCache(ctx, skin.facePath) else null
                                        }
                                        if (bigF == null) {
                                            Toast.makeText(ctx, L10n.t("Không tải được ảnh!", "Download failed!"), Toast.LENGTH_SHORT).show()
                                            return@launch
                                        }
                                        if (pickMode && onPick != null) {
                                            onPick(bigF, faceF)
                                            onBack()
                                        } else {
                                            previewPair = skin to bigF
                                        }
                                    }
                                },
                            shape = RoundedCornerShape(14.dp),
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                        ) {
                            Column(Modifier.padding(8.dp)) {
                                Box(
                                    Modifier
                                        .fillMaxWidth()
                                        .aspectRatio(0.75f)
                                        .clip(RoundedCornerShape(10.dp))
                                ) {
                                    BitmapBox(thumb, Modifier.fillMaxSize(), scale = ContentScale.Fit)
                                    if (skin.isNew) {
                                        Badge("NEW", AppColors.extra.danger, Modifier.padding(6.dp).align(Alignment.TopStart))
                                    }
                                }
                                Spacer(Modifier.height(6.dp))
                                Text(skin.name, fontSize = 13.sp, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis, color = MaterialTheme.colorScheme.onSurface)
                                Text(
                                    if (pickMode) L10n.t("Chạm để áp dụng", "Tap to apply") else "${skin.width}×${skin.height}",
                                    fontSize = 10.sp,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    previewPair?.let { (skin, bigF) ->
        val bmp = remember(bigF.absolutePath) { BitmapFactory.decodeFile(bigF.absolutePath) }
        AlertDialog(
            onDismissRequest = { previewPair = null },
            title = { Text(skin.name, fontWeight = FontWeight.Bold) },
            text = {
                if (bmp != null) {
                    Image(
                        bitmap = bmp.asImageBitmap(),
                        contentDescription = null,
                        contentScale = ContentScale.Fit,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(340.dp)
                            .clip(RoundedCornerShape(12.dp))
                    )
                }
            },
            confirmButton = {
                Button(onClick = {
                    runCatching {
                        val fileName = "${skin.id}.png"
                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                            val cv = ContentValues().apply {
                                put(MediaStore.Downloads.DISPLAY_NAME, fileName)
                                put(MediaStore.Downloads.MIME_TYPE, "image/png")
                                put(MediaStore.Downloads.RELATIVE_PATH, Environment.DIRECTORY_DOWNLOADS + "/MagicOnlineSkins")
                            }
                            ctx.contentResolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, cv)?.let { uri ->
                                ctx.contentResolver.openOutputStream(uri)?.use { out -> bigF.inputStream().use { it.copyTo(out) } }
                            }
                        } else {
                            @Suppress("DEPRECATION")
                            val dir = File(Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS), "MagicOnlineSkins")
                            dir.mkdirs()
                            bigF.copyTo(File(dir, fileName), overwrite = true)
                        }
                        Toast.makeText(ctx, L10n.t("Đã lưu vào Downloads/MagicOnlineSkins/$fileName", "Saved to Downloads/MagicOnlineSkins/$fileName"), Toast.LENGTH_SHORT).show()
                    }.onFailure {
                        Toast.makeText(ctx, it.message ?: "Save failed", Toast.LENGTH_SHORT).show()
                    }
                    previewPair = null
                }) {
                    Text(L10n.t("Tải PNG", "Save PNG"))
                }
            },
            dismissButton = {
                TextButton(onClick = { previewPair = null }) { Text(L10n.t("Đóng", "Close")) }
            }
        )
    }
}
