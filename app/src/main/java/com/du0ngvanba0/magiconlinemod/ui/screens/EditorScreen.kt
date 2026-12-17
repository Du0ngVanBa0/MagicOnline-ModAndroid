package com.du0ngvanba0.magiconlinemod.ui.screens

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import com.du0ngvanba0.magiconlinemod.core.AppHolder
import com.du0ngvanba0.magiconlinemod.core.GameFrames
import com.du0ngvanba0.magiconlinemod.core.L10n
import com.du0ngvanba0.magiconlinemod.core.TamgCrypto
import com.du0ngvanba0.magiconlinemod.ui.AppState
import com.du0ngvanba0.magiconlinemod.ui.ChipRow
import com.du0ngvanba0.magiconlinemod.ui.EditorArgs
import com.du0ngvanba0.magiconlinemod.ui.FullScreenLayer
import com.du0ngvanba0.magiconlinemod.ui.Screen
import com.du0ngvanba0.magiconlinemod.ui.ScreenTopBar
import com.du0ngvanba0.magiconlinemod.ui.TouchCropView
import com.du0ngvanba0.magiconlinemod.ui.starColorOf
import com.du0ngvanba0.magiconlinemod.ui.theme.AppColors
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun EditorScreen(args: EditorArgs, state: AppState, onBack: () -> Unit) {
    val ctx = LocalContext.current
    val cat = remember(ctx) { AppHolder.catalog(ctx) }
    val scope = rememberCoroutineScope()

    var editingAlt by remember { mutableStateOf(false) }
    var scaleVal by remember { mutableFloatStateOf(1f) }
    var removeBlack by remember { mutableStateOf(false) }
    var blackThreshold by remember { mutableIntStateOf(22) }
    var showGrid by remember { mutableStateOf(true) }
    var clipBottom by remember { mutableStateOf(false) }
    var hasCrop by remember { mutableStateOf(false) }
    var rawPicked by remember { mutableStateOf<Bitmap?>(null) }
    var unsavedPortraitEdit by remember { mutableStateOf(false) }
    var showPreview by remember { mutableStateOf(false) }
    var previewStar by remember(args.star) { mutableIntStateOf(args.star.coerceIn(1, 8)) }
    var previewBmp by remember { mutableStateOf<Bitmap?>(null) }
    var cropViewRef by remember { mutableStateOf<TouchCropView?>(null) }

    val activeHash = if (editingAlt) args.altHash else args.primaryHash
    val activeW = if (editingAlt) args.altW else args.primaryW
    val activeH = if (editingAlt) args.altH else args.primaryH
    val modTick = state.modVersion
    val isSlotModded = remember(activeHash, modTick) { cat.isHashModified(activeHash) }

    fun loadSlot() {
        val cv = cropViewRef ?: return
        cv.setTargetSize(activeW, activeH)
        clipBottom = false
        hasCrop = false
        scope.launch {
            val bmp = withContext(Dispatchers.IO) { cat.loadCurrentBitmap(activeHash) }
            rawPicked = bmp
            cv.setBitmap(bmp, fillCrop = false, keepExactIfSameSize = true)
        }
    }

    LaunchedEffect(editingAlt, cropViewRef) {
        if (cropViewRef != null) loadSlot()
    }

    fun applyBitmap(bmp: Bitmap, keepExactIfSameSize: Boolean) {
        rawPicked = bmp
        if (!editingAlt) unsavedPortraitEdit = true
        val cv = cropViewRef ?: return
        if (removeBlack) {
            val thresh = blackThreshold
            scope.launch {
                val cleaned = withContext(Dispatchers.IO) { TamgCrypto.removeOuterBlackBackground(bmp, thresh) }
                cv.setBitmap(cleaned, fillCrop = editingAlt, keepExactIfSameSize = keepExactIfSameSize)
            }
        } else {
            cv.setBitmap(bmp, fillCrop = editingAlt, keepExactIfSameSize = keepExactIfSameSize)
        }
    }

    fun saveCurrentSlot() {
        val out = cropViewRef?.renderOutputBitmap() ?: return
        scope.launch {
            withContext(Dispatchers.IO) {
                cat.saveCustomBitmap(activeHash, out)
                if (args.category == "KhungSao") GameFrames.invalidateCaches()
            }
            unsavedPortraitEdit = false
            state.bumpMods()
            Toast.makeText(ctx, L10n.t("Đã lưu skin vào danh sách mod!", "Saved custom skin!"), Toast.LENGTH_SHORT).show()
        }
    }

    val pickImage = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        scope.launch {
            val bmp = withContext(Dispatchers.IO) { ctx.contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it) } }
            if (bmp != null) applyBitmap(bmp, keepExactIfSameSize = false)
        }
    }

    fun buildPreviewBitmap(star: Int) {
        val live = cropViewRef?.renderOutputBitmap()
        scope.launch {
            previewBmp = withContext(Dispatchers.IO) {
                val portrait = if (!editingAlt) live else cat.loadCurrentBitmap(args.primaryHash)
                val avatar = when {
                    editingAlt -> live
                    args.altHash.isNotEmpty() && cat.isHashModified(args.altHash) -> cat.loadCurrentBitmap(args.altHash)
                    unsavedPortraitEdit && portrait != null && args.altHash.isNotEmpty() -> {
                        val side = minOf(portrait.width, portrait.height)
                        val cx = (portrait.width - side) / 2
                        val cy = ((portrait.height - side) * 0.15f).toInt().coerceIn(0, portrait.height - side)
                        Bitmap.createScaledBitmap(Bitmap.createBitmap(portrait, cx, cy, side, side), args.altW, args.altH, true)
                    }
                    args.altHash.isNotEmpty() -> cat.loadCurrentBitmap(args.altHash)
                    else -> null
                }
                when {
                    args.category == "NhanVat" || args.altHash.isNotEmpty() -> GameFrames.composePcHeroPreview(ctx, star, portrait, avatar)
                    args.category == "TrangBi" || args.category == "DaoCu" -> GameFrames.composeFramedSquare(ctx, star, live, 320, false)
                    else -> live
                }
            }
        }
    }

    val bgCol = MaterialTheme.colorScheme.background
    val ckA = MaterialTheme.colorScheme.surface
    val ckB = MaterialTheme.colorScheme.surfaceVariant
    val priCol = MaterialTheme.colorScheme.primary
    val dimCol = bgCol.copy(alpha = 0.72f)

    FullScreenLayer {
        Column(Modifier.fillMaxSize()) {
            ScreenTopBar(
                title = args.name,
                subtitle = "${activeW}×${activeH} px" + if (isSlotModded) L10n.t(" · ĐÃ MOD", " · MODDED") else "",
                onBack = onBack
            ) {
                Button(
                    onClick = { saveCurrentSlot() },
                    shape = RoundedCornerShape(10.dp),
                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 6.dp),
                    modifier = Modifier.padding(end = 8.dp)
                ) {
                    Text(L10n.t("Lưu mod", "Save"), fontSize = 13.sp, fontWeight = FontWeight.Bold)
                }
            }

            if (args.altHash.isNotEmpty()) {
                SingleChoiceSegmentedButtonRow(
                    Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 8.dp)
                ) {
                    SegmentedButton(
                        selected = !editingAlt,
                        onClick = { editingAlt = false; removeBlack = false },
                        shape = SegmentedButtonDefaults.itemShape(0, 2)
                    ) {
                        Text(L10n.t("Chân dung (${args.primaryW}×${args.primaryH})", "Portrait"), fontSize = 12.sp)
                    }
                    SegmentedButton(
                        selected = editingAlt,
                        onClick = { editingAlt = true; removeBlack = false },
                        shape = SegmentedButtonDefaults.itemShape(1, 2)
                    ) {
                        Text("Avatar (${args.altW}×${args.altH})", fontSize = 12.sp)
                    }
                }
            }

            val dragLabel = L10n.t("↕ Kéo vạch này để cắt", "↕ Drag line to crop")
            val clipLabel = L10n.t("↕ Cắt đáy", "↕ Clip")
            AndroidView(
                factory = { context ->
                    TouchCropView(context).apply {
                        onScaleChanged = { scaleVal = it.coerceIn(0.08f, 6f) }
                        onCropChanged = { _, _, _, bottom ->
                            hasCrop = isClipped()
                            clipBottom = isBottomPlaqueClipped() || (activeW == 540 && activeH == 750 && bottom <= TouchCropView.CARD_PLAQUE_Y + 3f)
                        }
                        cropViewRef = this
                    }
                },
                update = { cv ->
                    cv.setThemePalette(bgCol.toArgb(), ckA.toArgb(), ckB.toArgb(), priCol.toArgb(), dimCol.toArgb())
                    cv.setGuideLabels(dragLabel, clipLabel)
                    cv.setShowGrid(showGrid)
                },
                modifier = Modifier.fillMaxWidth().weight(1f).clipToBounds()
            )

            Surface(color = MaterialTheme.colorScheme.surface, tonalElevation = 2.dp) {
                Column(Modifier.padding(horizontal = 12.dp, vertical = 8.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text("${(scaleVal * 100).toInt()}%", fontSize = 11.sp, fontWeight = FontWeight.Bold, modifier = Modifier.width(38.dp))
                        Slider(
                            value = scaleVal.coerceIn(0.15f, 4f),
                            onValueChange = {
                                scaleVal = it
                                cropViewRef?.setScaleManual(it)
                            },
                            valueRange = 0.15f..4f,
                            modifier = Modifier.weight(1f)
                        )
                        OutlinedButton(
                            onClick = { cropViewRef?.fitCenter() },
                            shape = RoundedCornerShape(8.dp),
                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp),
                            modifier = Modifier.height(32.dp)
                        ) {
                            Text(L10n.t("Vừa", "Fit"), fontSize = 11.sp)
                        }
                        OutlinedButton(
                            onClick = { cropViewRef?.fillCropCenter() },
                            shape = RoundedCornerShape(8.dp),
                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp),
                            modifier = Modifier.height(32.dp)
                        ) {
                            Text(L10n.t("Đầy", "Fill"), fontSize = 11.sp)
                        }
                        OutlinedButton(
                            onClick = { cropViewRef?.resetExact1To1() },
                            shape = RoundedCornerShape(8.dp),
                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp),
                            modifier = Modifier.height(32.dp)
                        ) {
                            Text("1:1", fontSize = 11.sp)
                        }
                    }

                    Row(
                        Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        if (activeW == 540 && activeH == 750) {
                            Row(
                                Modifier.clickable {
                                    clipBottom = !clipBottom
                                    cropViewRef?.setBottomClip(clipBottom)
                                },
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Checkbox(checked = clipBottom, onCheckedChange = {
                                    clipBottom = it
                                    cropViewRef?.setBottomClip(it)
                                })
                                Text(L10n.t("Cắt 647", "Clip 647"), fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurface)
                            }
                        }
                        Row(
                            Modifier.clickable {
                                showGrid = !showGrid
                                cropViewRef?.setShowGrid(showGrid)
                            },
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Checkbox(checked = showGrid, onCheckedChange = {
                                showGrid = it
                                cropViewRef?.setShowGrid(it)
                            })
                            Text(L10n.t("Lưới", "Grid"), fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurface)
                        }
                        Row(
                            Modifier
                                .weight(1f)
                                .clickable {
                                    removeBlack = !removeBlack
                                    rawPicked?.let { applyBitmap(it, keepExactIfSameSize = true) }
                                },
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Checkbox(checked = removeBlack, onCheckedChange = {
                                removeBlack = it
                                rawPicked?.let { bmp -> applyBitmap(bmp, keepExactIfSameSize = true) }
                            })
                            Text(L10n.t("Nền đen", "No Black"), fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurface)
                        }
                        if (hasCrop) {
                            TextButton(
                                onClick = {
                                    cropViewRef?.resetCropBounds()
                                    clipBottom = false
                                    hasCrop = false
                                },
                                contentPadding = PaddingValues(horizontal = 6.dp, vertical = 2.dp),
                                modifier = Modifier.height(32.dp)
                            ) {
                                Text(L10n.t("Đặt lại cắt", "Reset crop"), fontSize = 11.sp)
                            }
                        }
                    }

                    if (removeBlack) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(L10n.t("Ngưỡng tách:", "Thresh:"), fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Slider(
                                value = blackThreshold.toFloat(),
                                onValueChange = { v ->
                                    blackThreshold = v.toInt().coerceIn(4, 65)
                                },
                                onValueChangeFinished = {
                                    rawPicked?.let { applyBitmap(it, keepExactIfSameSize = true) }
                                },
                                valueRange = 4f..65f,
                                modifier = Modifier.weight(1f).padding(horizontal = 6.dp)
                            )
                            Text("$blackThreshold", fontSize = 11.sp, fontWeight = FontWeight.Bold, modifier = Modifier.width(28.dp))
                        }
                    }

                    Spacer(Modifier.height(4.dp))

                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        OutlinedButton(
                            onClick = {
                                buildPreviewBitmap(previewStar)
                                showPreview = true
                            },
                            shape = RoundedCornerShape(10.dp),
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp)
                        ) {
                            Text(L10n.t("Xem trước", "Preview"), fontSize = 11.sp, fontWeight = FontWeight.Bold)
                        }
                        if (editingAlt) {
                            OutlinedButton(
                                onClick = {
                                    scope.launch {
                                        val pBmp = withContext(Dispatchers.IO) { cat.loadCurrentBitmap(args.primaryHash) }
                                        if (pBmp != null) {
                                            removeBlack = false
                                            applyBitmap(pBmp, keepExactIfSameSize = false)
                                            Toast.makeText(
                                                ctx,
                                                L10n.t("Đã nạp ảnh chân dung — hãy zoom chọn khuôn mặt!", "Loaded portrait — zoom to frame the face!"),
                                                Toast.LENGTH_SHORT
                                            ).show()
                                        }
                                    }
                                },
                                shape = RoundedCornerShape(10.dp),
                                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 6.dp)
                            ) {
                                Text(L10n.t("Từ chân dung", "From portrait"), fontSize = 11.sp)
                            }
                        }
                        Button(
                            onClick = {
                                val cleanHint = args.name.replace(Regex("\\s*\\(\\d+★\\)"), "").trim()
                                state.push(Screen.Gallery(pickMode = true, hint = cleanHint) { bigF, faceF ->
                                    val chosen = bigF ?: faceF
                                    if (chosen != null) {
                                        scope.launch {
                                            val bmp = withContext(Dispatchers.IO) { BitmapFactory.decodeFile(chosen.absolutePath) }
                                            if (bmp != null) {
                                                removeBlack = false
                                                applyBitmap(bmp, keepExactIfSameSize = !editingAlt)
                                                val cv = cropViewRef
                                                withContext(Dispatchers.IO) {
                                                    cv?.renderOutputBitmap()?.let { cat.saveCustomBitmap(activeHash, it) }
                                                    if (!editingAlt && args.altHash.isNotEmpty() && faceF != null) {
                                                        BitmapFactory.decodeFile(faceF.absolutePath)?.let { avRaw ->
                                                            cat.saveCustomBitmap(args.altHash, Bitmap.createScaledBitmap(avRaw, args.altW, args.altH, true))
                                                        }
                                                    }
                                                }
                                                unsavedPortraitEdit = false
                                                state.bumpMods()
                                                Toast.makeText(ctx, L10n.t("Đã áp dụng & lưu skin!", "Applied & saved skin!"), Toast.LENGTH_SHORT).show()
                                            }
                                        }
                                    }
                                })
                            },
                            shape = RoundedCornerShape(10.dp),
                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 6.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Text(L10n.t("Kho Ảnh Mod", "Mod Gallery"), fontSize = 11.sp, fontWeight = FontWeight.Bold)
                        }
                        OutlinedButton(
                            onClick = { pickImage.launch("image/*") },
                            shape = RoundedCornerShape(10.dp),
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp)
                        ) {
                            Text(L10n.t("Tải lên", "Upload"), fontSize = 11.sp)
                        }
                    }

                    Spacer(Modifier.height(6.dp))
                    TextButton(
                        onClick = {
                            cat.restoreHash(args.primaryHash)
                            if (args.altHash.isNotEmpty()) cat.restoreHash(args.altHash)
                            removeBlack = false
                            unsavedPortraitEdit = false
                            state.bumpMods()
                            loadSlot()
                            Toast.makeText(ctx, L10n.t("Đã khôi phục ảnh gốc!", "Restored original!"), Toast.LENGTH_SHORT).show()
                        },
                        colors = ButtonDefaults.textButtonColors(contentColor = AppColors.extra.danger),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            if (args.altHash.isNotEmpty()) L10n.t("Khôi phục ảnh gốc (Chân dung + Avatar)", "Restore Original (Portrait + Avatar)")
                            else L10n.t("Khôi phục ảnh gốc mục này", "Restore Original"),
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }
            }
        }
    }

    if (showPreview) {
        val minS = args.minStar.coerceIn(1, 8)
        val maxS = args.star.coerceIn(minS, 8)
        AlertDialog(
            onDismissRequest = { showPreview = false },
            title = { Text(L10n.t("Xem trước — ${args.name}", "Preview — ${args.name}"), fontSize = 16.sp, fontWeight = FontWeight.Bold) },
            text = {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    if ((args.category == "NhanVat" || args.altHash.isNotEmpty()) && maxS > minS) {
                        ChipRow(
                            options = (minS..maxS).map { it to "${it}★" },
                            selected = previewStar,
                            onSelect = {
                                previewStar = it
                                buildPreviewBitmap(it)
                            },
                            colorOf = { starColorOf(it) }
                        )
                        Spacer(Modifier.height(8.dp))
                    }
                    previewBmp?.let { bmp ->
                        Image(
                            bitmap = bmp.asImageBitmap(),
                            contentDescription = null,
                            contentScale = ContentScale.Fit,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(390.dp)
                                .clip(RoundedCornerShape(12.dp))
                        )
                    }
                    Spacer(Modifier.height(6.dp))
                    Text(
                        L10n.t("Xem trước 1:1 khung thật trong game (Thẻ tướng + Avatar đội hình)", "1:1 In-game real frame preview (Hero Card + Squad Avatar)"),
                        fontSize = 11.sp,
                        textAlign = TextAlign.Center,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            },
            confirmButton = {
                Button(onClick = { showPreview = false; saveCurrentSlot() }) {
                    Text(L10n.t("Ưng ý · Lưu mod", "Save"))
                }
            },
            dismissButton = {
                TextButton(onClick = { showPreview = false }) { Text(L10n.t("Chỉnh tiếp", "Edit")) }
            }
        )
    }
}
