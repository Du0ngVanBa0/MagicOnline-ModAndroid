package com.du0ngvanba0.magiconlinemod.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.du0ngvanba0.magiconlinemod.core.DropItemEntry
import com.du0ngvanba0.magiconlinemod.core.L10n
import com.du0ngvanba0.magiconlinemod.ui.AppSearchField
import com.du0ngvanba0.magiconlinemod.ui.Badge
import com.du0ngvanba0.magiconlinemod.ui.ChipRow
import com.du0ngvanba0.magiconlinemod.ui.FullScreenLayer
import com.du0ngvanba0.magiconlinemod.ui.RemoteIcon
import com.du0ngvanba0.magiconlinemod.ui.ScreenTopBar
import com.du0ngvanba0.magiconlinemod.ui.StarPill
import com.du0ngvanba0.magiconlinemod.ui.theme.AppColors
import com.du0ngvanba0.magiconlinemod.ui.theme.ExtraColors

private fun diffMeta(diff: Int, extra: ExtraColors, fallback: Color): Pair<String, Color> = when (diff) {
    1 -> L10n.t("Thường", "Normal") to extra.modeNormal
    2 -> L10n.t("Tinh Anh", "Elite") to extra.modeHard
    3 -> L10n.t("Ác Mộng", "Nightmare") to extra.modeSss
    4 -> "SSS" to extra.danger
    else -> "Mode $diff" to fallback
}

@Composable
fun DropDetailScreen(entry: DropItemEntry, onBack: () -> Unit) {
    val extra = AppColors.extra
    val fallback = MaterialTheme.colorScheme.onSurfaceVariant
    var selectedDiff by remember { mutableIntStateOf(0) }
    var query by remember { mutableStateOf("") }

    val counts = remember(entry.stages) { entry.stages.groupingBy { it.diff }.eachCount() }
    val diffOptions = buildList {
        add(0 to L10n.t("Tất cả (${entry.stages.size})", "All (${entry.stages.size})"))
        for (d in 1..4) {
            val c = counts[d] ?: 0
            if (c > 0) add(d to "${diffMeta(d, extra, fallback).first} ($c)")
        }
    }

    val filtered = remember(entry.stages, selectedDiff, query) {
        val q = query.trim().lowercase()
        entry.stages.filter { s ->
            (selectedDiff == 0 || s.diff == selectedDiff) &&
                (q.isEmpty() || s.chName.lowercase().contains(q) || s.stgName.lowercase().contains(q) || "${s.ch}-${s.stg}".contains(q))
        }
    }

    FullScreenLayer {
        Column(Modifier.fillMaxSize()) {
            ScreenTopBar(title = L10n.t("Chi tiết ải rơi", "Drop Locations"), onBack = onBack)

            // Header Card with real in-game framed icon
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(12.dp),
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
            ) {
                Row(Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                    RemoteIcon(iconName = entry.icon, star = entry.star, isAvatar = entry.kind == 7, size = 64.dp)
                    Column(Modifier.padding(start = 14.dp)) {
                        Text(entry.name, fontSize = 17.sp, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onSurface)
                        Spacer(Modifier.height(5.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                            if (entry.star > 0) StarPill("${entry.star}★", entry.star)
                            Badge(kindLabel(entry.kind), MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        Spacer(Modifier.height(5.dp))
                        Text(
                            L10n.t("Hiển thị ${filtered.size} / ${entry.stages.size} ải rơi", "Showing ${filtered.size} / ${entry.stages.size} stages"),
                            fontSize = 11.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                }
            }

            ChipRow(
                options = diffOptions,
                selected = selectedDiff,
                onSelect = { selectedDiff = it },
                colorOf = { d -> if (d == 0) null else diffMeta(d, extra, fallback).second }
            )

            if (entry.stages.size > 6) {
                AppSearchField(
                    value = query,
                    onChange = { query = it },
                    hint = L10n.t("Lọc theo tên chương hoặc tên ải...", "Filter chapter or stage..."),
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                )
            } else {
                Spacer(Modifier.height(8.dp))
            }

            LazyColumn(
                modifier = Modifier.weight(1f),
                contentPadding = PaddingValues(start = 12.dp, end = 12.dp, bottom = 16.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                items(filtered) { s ->
                    val (label, col) = diffMeta(s.diff, extra, fallback)
                    Card(
                        shape = RoundedCornerShape(14.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                    ) {
                        Column(Modifier.fillMaxWidth().padding(12.dp)) {
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                                Badge(label, col)
                                Badge("Ch.${s.ch}-${s.stg}", MaterialTheme.colorScheme.onSurface)
                                if (s.bonus) Badge("BONUS", AppColors.extra.warning)
                            }
                            Spacer(Modifier.height(6.dp))
                            Text(
                                s.stgName.ifEmpty { "Stage ${s.ch}-${s.stg}" },
                                fontSize = 14.sp,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                L10n.t("Chương ${s.ch}: ${s.chName}", "Chapter ${s.ch}: ${s.chName}"),
                                fontSize = 11.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Spacer(Modifier.height(6.dp))
                            Text(
                                "⚡ ${s.ap} AP   ·   Gold: ${s.gold}   ·   EXP: ${s.exp}",
                                fontSize = 11.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                    }
                }
            }
        }
    }
}
