package com.du0ngvanba0.magiconlinemod.ui

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.util.LruCache
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.produceState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.du0ngvanba0.magiconlinemod.core.GameFrames
import com.du0ngvanba0.magiconlinemod.core.RemoteSync
import com.du0ngvanba0.magiconlinemod.ui.theme.AppColors
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

object BitmapCache {
    val cache = object : LruCache<String, Bitmap>(48 * 1024 * 1024) {
        override fun sizeOf(key: String, value: Bitmap): Int = value.byteCount
    }
}

/** Loads a bitmap off the main thread and memoises it in [BitmapCache]. */
@Composable
fun rememberBitmap(key: String?, loader: () -> Bitmap?): State<Bitmap?> {
    return produceState<Bitmap?>(initialValue = key?.let { BitmapCache.cache.get(it) }, key) {
        if (key == null) {
            value = null
            return@produceState
        }
        val hit = BitmapCache.cache.get(key)
        if (hit != null) {
            value = hit
            return@produceState
        }
        val bmp = withContext(Dispatchers.IO) { runCatching { loader() }.getOrNull() }
        if (bmp != null) BitmapCache.cache.put(key, bmp)
        value = bmp
    }
}

fun starColorOf(star: Int): Color = Color(GameFrames.starColor(star))

@Composable
fun BitmapBox(bitmap: Bitmap?, modifier: Modifier = Modifier, scale: ContentScale = ContentScale.Fit) {
    Box(modifier = modifier.background(MaterialTheme.colorScheme.surfaceVariant)) {
        if (bitmap != null) {
            Image(
                bitmap = bitmap.asImageBitmap(),
                contentDescription = null,
                contentScale = scale,
                modifier = Modifier.fillMaxSize()
            )
        }
    }
}

/** Remote MagicDB icon composited into the real in-game `squadRect_X` frame (same as PC / web). */
@Composable
fun RemoteIcon(iconName: String, star: Int, isAvatar: Boolean, size: androidx.compose.ui.unit.Dp, modifier: Modifier = Modifier) {
    val ctx = LocalContext.current
    val bmp by rememberBitmap(if (iconName.isEmpty()) null else "icon|$iconName|$star|$isAvatar") {
        val f = RemoteSync.downloadFileWithCache(ctx, "assets/icons/$iconName") ?: return@rememberBitmap null
        val raw = BitmapFactory.decodeFile(f.absolutePath) ?: return@rememberBitmap null
        if (star in 1..8) GameFrames.composeFramedSquare(ctx, star, raw, 144, isAvatar) else raw
    }
    BitmapBox(bmp, modifier.size(size).clip(RoundedCornerShape(8.dp)))
}

@Composable
fun StarPill(label: String, star: Int, modifier: Modifier = Modifier) {
    val c = starColorOf(star)
    val shape = RoundedCornerShape(6.dp)
    Text(
        text = label,
        color = c,
        fontSize = 11.sp,
        fontWeight = FontWeight.Bold,
        maxLines = 1,
        modifier = modifier
            .clip(shape)
            .background(c.copy(alpha = 0.16f))
            .border(1.dp, c, shape)
            .padding(horizontal = 7.dp, vertical = 2.dp)
    )
}

@Composable
fun Badge(text: String, color: Color, modifier: Modifier = Modifier) {
    val shape = RoundedCornerShape(6.dp)
    Text(
        text = text,
        color = color,
        fontSize = 10.sp,
        fontWeight = FontWeight.Bold,
        maxLines = 1,
        modifier = modifier
            .clip(shape)
            .background(color.copy(alpha = 0.14f))
            .border(1.dp, color.copy(alpha = 0.7f), shape)
            .padding(horizontal = 7.dp, vertical = 2.dp)
    )
}

@Composable
fun <T> ChipRow(
    options: List<Pair<T, String>>,
    selected: T,
    onSelect: (T) -> Unit,
    modifier: Modifier = Modifier,
    colorOf: (T) -> Color? = { null }
) {
    LazyRow(
        modifier = modifier.fillMaxWidth(),
        contentPadding = PaddingValues(horizontal = 12.dp),
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        items(options) { (value, label) ->
            val tint = colorOf(value) ?: MaterialTheme.colorScheme.primary
            val isSel = value == selected
            FilterChip(
                selected = isSel,
                onClick = { onSelect(value) },
                label = { Text(label, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, maxLines = 1) },
                shape = RoundedCornerShape(10.dp),
                colors = FilterChipDefaults.filterChipColors(
                    containerColor = MaterialTheme.colorScheme.surface,
                    labelColor = if (colorOf(value) != null) tint else MaterialTheme.colorScheme.onSurfaceVariant,
                    selectedContainerColor = tint.copy(alpha = 0.18f),
                    selectedLabelColor = tint
                ),
                border = FilterChipDefaults.filterChipBorder(
                    enabled = true,
                    selected = isSel,
                    borderColor = MaterialTheme.colorScheme.outlineVariant,
                    selectedBorderColor = tint
                )
            )
        }
    }
}

@Composable
fun AppSearchField(value: String, onChange: (String) -> Unit, hint: String, modifier: Modifier = Modifier) {
    OutlinedTextField(
        value = value,
        onValueChange = onChange,
        singleLine = true,
        placeholder = { Text(hint, fontSize = 13.sp, color = AppColors.extra.textMuted, maxLines = 1, overflow = TextOverflow.Ellipsis) },
        leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant) },
        trailingIcon = {
            if (value.isNotEmpty()) {
                IconButton(onClick = { onChange("") }) {
                    Icon(Icons.Filled.Close, contentDescription = "Clear", tint = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        },
        shape = RoundedCornerShape(14.dp),
        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
        colors = OutlinedTextFieldDefaults.colors(
            focusedContainerColor = MaterialTheme.colorScheme.surface,
            unfocusedContainerColor = MaterialTheme.colorScheme.surface,
            focusedBorderColor = MaterialTheme.colorScheme.primary,
            unfocusedBorderColor = MaterialTheme.colorScheme.outlineVariant
        ),
        modifier = modifier.fillMaxWidth()
    )
}

@Composable
fun SectionCard(
    modifier: Modifier = Modifier,
    title: String? = null,
    content: @Composable () -> Unit
) {
    Card(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Column(Modifier.padding(14.dp)) {
            if (title != null) {
                Text(
                    title,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.primary,
                    letterSpacing = 0.4.sp,
                    modifier = Modifier.padding(bottom = 10.dp)
                )
            }
            content()
        }
    }
}

@Composable
fun ScreenTopBar(
    title: String,
    subtitle: String? = null,
    onBack: (() -> Unit)?,
    actions: @Composable () -> Unit = {}
) {
    Surface(color = MaterialTheme.colorScheme.surface, shadowElevation = 0.dp) {
        Column {
            Row(
                Modifier
                    .fillMaxWidth()
                    .height(60.dp)
                    .padding(horizontal = 6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (onBack != null) {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back", tint = MaterialTheme.colorScheme.onSurface)
                    }
                } else {
                    Box(Modifier.size(10.dp))
                }
                Column(Modifier.weight(1f)) {
                    Text(title, fontSize = 17.sp, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis, color = MaterialTheme.colorScheme.onSurface)
                    if (subtitle != null) {
                        Text(subtitle, fontSize = 11.sp, maxLines = 1, overflow = TextOverflow.Ellipsis, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
                actions()
            }
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
        }
    }
}

/** Full-screen surface used for pushed screens (consumes touches so lower layers never react). */
@Composable
fun FullScreenLayer(content: @Composable () -> Unit) {
    Surface(
        color = MaterialTheme.colorScheme.background,
        modifier = Modifier
            .fillMaxSize()
            .statusBarsPadding()
    ) {
        Box(
            Modifier
                .fillMaxSize()
                .pointerInput(Unit) {}
        ) { content() }
    }
}
