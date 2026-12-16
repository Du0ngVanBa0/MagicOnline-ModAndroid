package com.du0ngvanba0.magiconlinemod.ui.screens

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
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.du0ngvanba0.magiconlinemod.core.DbData
import com.du0ngvanba0.magiconlinemod.core.DbRepository
import com.du0ngvanba0.magiconlinemod.core.L10n
import com.du0ngvanba0.magiconlinemod.ui.AppSearchField
import com.du0ngvanba0.magiconlinemod.ui.AppState
import com.du0ngvanba0.magiconlinemod.ui.ChipRow
import com.du0ngvanba0.magiconlinemod.ui.RemoteIcon
import com.du0ngvanba0.magiconlinemod.ui.Screen
import com.du0ngvanba0.magiconlinemod.ui.StarPill
import com.du0ngvanba0.magiconlinemod.ui.starColorOf
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

fun careerLabel(c: Int): String = when (c) {
    1 -> L10n.t("Đỡ đòn", "Defense")
    2 -> L10n.t("Hỗ trợ", "Support")
    3 -> L10n.t("Pháp sư", "Magic")
    4 -> L10n.t("Tấn công", "Attack")
    else -> L10n.t("Đa năng", "Balanced")
}

fun kindLabel(kind: Int): String = when (kind) {
    7 -> L10n.t("Mảnh tướng", "Hero Shard")
    4 -> L10n.t("Trang bị", "Equipment")
    5 -> L10n.t("Phụ kiện", "Outfit / Gear")
    6 -> L10n.t("Nguyên liệu", "Material")
    1, 2 -> L10n.t("Tài nguyên", "Currency")
    else -> L10n.t("Vật phẩm", "Item")
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DatabaseScreen(state: AppState) {
    val ctx = LocalContext.current
    var data by remember { mutableStateOf(DbRepository.cached) }
    var showDrops by remember { mutableStateOf(true) }
    var kindFilter by remember { mutableIntStateOf(0) }
    var careerFilter by remember { mutableIntStateOf(0) }
    var starFilter by remember { mutableIntStateOf(0) }
    var query by remember { mutableStateOf("") }

    LaunchedEffect(Unit) {
        if (data == null) {
            data = withContext(Dispatchers.IO) { DbRepository.load(ctx) }
        }
    }

    val filteredDrops = remember(data, kindFilter, starFilter, query) {
        val d = data?.drops ?: emptyList()
        val q = query.trim().lowercase()
        d.filter {
            (kindFilter == 0 || it.kind == kindFilter) &&
                (starFilter == 0 || it.star == starFilter) &&
                (q.isEmpty() || it.name.lowercase().contains(q) || kindLabel(it.kind).lowercase().contains(q))
        }
    }

    val filteredHeroes = remember(data, careerFilter, starFilter, query) {
        val h = data?.heroes ?: emptyList()
        val q = query.trim().lowercase()
        h.filter { g ->
            (careerFilter == 0 || g.career == careerFilter) &&
                (starFilter == 0 || g.maxStar == starFilter || g.variants.any { it.optInt("star") == starFilter }) &&
                (q.isEmpty() || g.name.lowercase().contains(q) || g.race.lowercase().contains(q) || g.quality.lowercase().contains(q))
        }
    }

    val kindOptions = listOf(
        0 to L10n.t("Tất cả loại", "All Types"),
        7 to L10n.t("Mảnh tướng", "Hero Shards"),
        4 to L10n.t("Trang bị", "Equipment"),
        5 to L10n.t("Phụ kiện", "Outfits"),
        6 to L10n.t("Nguyên liệu", "Materials")
    )
    val careerOptions = listOf(
        0 to L10n.t("Tất cả hệ", "All Roles"),
        4 to L10n.t("Tấn công", "Attack"),
        3 to L10n.t("Pháp sư", "Magic"),
        1 to L10n.t("Đỡ đòn", "Defense"),
        2 to L10n.t("Hỗ trợ", "Support")
    )
    val starOptions = (if (showDrops) listOf(0, 7, 6, 5, 4, 3) else listOf(0, 8, 7, 6, 5, 4, 3)).map {
        it to if (it == 0) L10n.t("Tất cả ★", "All ★") else "${it}★"
    }

    Column(
        Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
    ) {
        SingleChoiceSegmentedButtonRow(
            Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp)
        ) {
            SegmentedButton(
                selected = showDrops,
                onClick = {
                    showDrops = true
                    kindFilter = 0
                    starFilter = 0
                },
                shape = SegmentedButtonDefaults.itemShape(index = 0, count = 2)
            ) {
                Text(L10n.t("Tra cứu Ải rơi", "Drop Lookup"), fontSize = 13.sp, fontWeight = FontWeight.Bold)
            }
            SegmentedButton(
                selected = !showDrops,
                onClick = {
                    showDrops = false
                    careerFilter = 0
                    starFilter = 0
                },
                shape = SegmentedButtonDefaults.itemShape(index = 1, count = 2)
            ) {
                Text(L10n.t("Thông tin Tướng", "Hero Codex"), fontSize = 13.sp, fontWeight = FontWeight.Bold)
            }
        }

        if (showDrops) {
            ChipRow(options = kindOptions, selected = kindFilter, onSelect = { kindFilter = it })
        } else {
            ChipRow(options = careerOptions, selected = careerFilter, onSelect = { careerFilter = it })
        }
        Spacer(Modifier.height(4.dp))
        ChipRow(
            options = starOptions,
            selected = starFilter,
            onSelect = { starFilter = it },
            colorOf = { if (it == 0) null else starColorOf(it) }
        )

        Row(
            Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            AppSearchField(
                value = query,
                onChange = { query = it },
                hint = L10n.t("Tìm mảnh, trang bị hoặc tướng...", "Search shard, equip, hero..."),
                modifier = Modifier.weight(1f)
            )
            val cnt = if (showDrops) filteredDrops.size else filteredHeroes.size
            Text(
                "$cnt",
                fontSize = 12.sp,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(start = 10.dp)
            )
        }

        if (data == null) {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                CircularProgressIndicator()
            }
        } else {
            LazyVerticalGrid(
                columns = GridCells.Fixed(2),
                modifier = Modifier.weight(1f),
                contentPadding = PaddingValues(start = 12.dp, end = 12.dp, bottom = 14.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                if (showDrops) {
                    items(filteredDrops, key = { it.key }) { d ->
                        DbGridCard(
                            iconName = d.icon,
                            star = d.star,
                            isAvatar = d.kind == 7,
                            starText = if (d.star > 0) "${d.star}★" else "",
                            footText = L10n.t("${d.stages.size} ải →", "${d.stages.size} stages →"),
                            title = d.name,
                            subtitle = kindLabel(d.kind),
                            onClick = { state.push(Screen.DropDetail(d)) }
                        )
                    }
                } else {
                    items(filteredHeroes, key = { it.roleId }) { g ->
                        val starTxt = if (g.minStar != g.maxStar) "${g.minStar}★→${g.maxStar}★" else "${g.maxStar}★"
                        DbGridCard(
                            iconName = g.icon,
                            star = g.maxStar,
                            isAvatar = true,
                            starText = starTxt,
                            footText = g.quality.ifEmpty { L10n.t("Chi tiết →", "Details →") },
                            title = g.name,
                            subtitle = listOf(careerLabel(g.career), g.race).filter { it.isNotEmpty() }.joinToString(" · "),
                            onClick = { state.push(Screen.HeroDetail(g)) }
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun DbGridCard(
    iconName: String,
    star: Int,
    isAvatar: Boolean,
    starText: String,
    footText: String,
    title: String,
    subtitle: String,
    onClick: () -> Unit
) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(14.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Column(Modifier.padding(10.dp)) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                RemoteIcon(iconName = iconName, star = star, isAvatar = isAvatar, size = 50.dp)
                Column(Modifier.weight(1f), horizontalAlignment = Alignment.End) {
                    if (starText.isNotEmpty() && star > 0) {
                        StarPill(starText, star)
                    }
                    Spacer(Modifier.height(5.dp))
                    Text(footText, fontSize = 11.sp, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
                }
            }
            Spacer(Modifier.height(8.dp))
            Text(title, fontSize = 13.sp, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis, color = MaterialTheme.colorScheme.onSurface)
            Text(subtitle, fontSize = 11.sp, maxLines = 1, overflow = TextOverflow.Ellipsis, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}
