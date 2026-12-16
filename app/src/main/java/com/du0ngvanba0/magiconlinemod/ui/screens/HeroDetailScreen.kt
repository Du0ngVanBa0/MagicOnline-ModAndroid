package com.du0ngvanba0.magiconlinemod.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.du0ngvanba0.magiconlinemod.core.HeroGroup
import com.du0ngvanba0.magiconlinemod.core.L10n
import com.du0ngvanba0.magiconlinemod.ui.Badge
import com.du0ngvanba0.magiconlinemod.ui.ChipRow
import com.du0ngvanba0.magiconlinemod.ui.FullScreenLayer
import com.du0ngvanba0.magiconlinemod.ui.RemoteIcon
import com.du0ngvanba0.magiconlinemod.ui.ScreenTopBar
import com.du0ngvanba0.magiconlinemod.ui.SectionCard
import com.du0ngvanba0.magiconlinemod.ui.starColorOf
import com.du0ngvanba0.magiconlinemod.ui.theme.AppColors
import org.json.JSONObject
import java.util.Locale

@Composable
fun HeroDetailScreen(group: HeroGroup, onBack: () -> Unit) {
    var varIdx by remember(group.roleId) { mutableIntStateOf((group.variants.size - 1).coerceAtLeast(0)) }
    var evolvePlus by remember { mutableIntStateOf(4) }

    val v = group.variants.getOrNull(varIdx) ?: return
    val star = v.optInt("star", group.maxStar)
    val role = group.roleObj

    val starOptions = group.variants.mapIndexed { idx, obj -> idx to "${obj.optInt("star", 0)}★" }
    val plusOptions = (0..4).map { it to "+$it" }

    FullScreenLayer {
        Column(Modifier.fillMaxSize()) {
            ScreenTopBar(title = L10n.t("Thông tin Tướng", "Hero Codex"), onBack = onBack)

            Column(
                Modifier
                    .weight(1f)
                    .verticalScroll(rememberScrollState())
                    .padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                SectionCard {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        RemoteIcon(iconName = v.optString("icon", group.icon), star = star, isAvatar = true, size = 68.dp)
                        Column(Modifier.padding(start = 14.dp)) {
                            Text(group.name, fontSize = 18.sp, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onSurface)
                            Spacer(Modifier.height(4.dp))
                            Text(
                                listOf(group.quality, careerLabel(group.career), group.race).filter { it.isNotEmpty() }.joinToString(" · "),
                                fontSize = 12.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                    }
                }

                if (starOptions.size > 1) {
                    ChipRow(
                        options = starOptions,
                        selected = varIdx,
                        onSelect = { varIdx = it },
                        colorOf = { idx -> starColorOf(group.variants[idx].optInt("star", 5)) }
                    )
                }

                ChipRow(
                    options = plusOptions,
                    selected = evolvePlus,
                    onSelect = { evolvePlus = it }
                )

                // Stats & Growth Card
                val f = (60 + evolvePlus * 10) / 1000.0
                SectionCard(title = L10n.t("CHỈ SỐ & TĂNG TRƯỞNG (Evolve +$evolvePlus)", "BASE STATS & GROWTH (Evolve +$evolvePlus)")) {
                    val rows = listOf(
                        "HP" to "${v.optInt("hp")}  (+${String.format(Locale.US, "%.1f", v.optDouble("hpGrow") * f)}/lv)",
                        "ATK" to "${v.optInt("atk")}  (+${String.format(Locale.US, "%.1f", v.optDouble("atkGrow") * f)}/lv)",
                        "DEF" to "${v.optInt("def")}  (+${String.format(Locale.US, "%.1f", v.optDouble("defGrow") * f)}/lv)",
                        "Magic" to "${v.optInt("mp")}  (+${String.format(Locale.US, "%.1f", v.optDouble("mpGrow") * f)}/lv)"
                    )
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        rows.forEach { (k, valStr) ->
                            Card(
                                shape = RoundedCornerShape(10.dp),
                                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                            ) {
                                Row(Modifier.fillMaxWidth().padding(horizontal = 10.dp, vertical = 7.dp)) {
                                    Text(k, fontSize = 12.sp, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.width(58.dp))
                                    Text(valStr, fontSize = 13.sp, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onSurface)
                                }
                            }
                        }
                    }
                    Spacer(Modifier.height(6.dp))
                    Text(
                        "Crit: ${v.optInt("crit") / 10.0}%  ·  Dodge: ${v.optInt("dodge") / 10.0}%  ·  Hit: ${v.optInt("hit") / 10.0}%  ·  Block: ${v.optInt("block") / 10.0}%",
                        fontSize = 11.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                // Skills Card
                SectionCard(title = L10n.t("KỸ NĂNG", "SKILLS")) {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        SkillBlock(L10n.t("Đánh thường", "Normal"), MaterialTheme.colorScheme.onSurfaceVariant, role?.optJSONObject("normal"))
                        SkillBlock(L10n.t("Nội tại", "Talent"), starColorOf(3), v.optJSONObject("talent"))
                        SkillBlock(L10n.t("Tuyệt kỹ", "Ultimate"), starColorOf(6), v.optJSONObject("ultimate"))
                    }
                }

                // Awakens Card
                val awakens = role?.optJSONArray("awakens")
                if (awakens != null && awakens.length() > 0) {
                    SectionCard(title = L10n.t("THỨC TỈNH (AWAKEN)", "AWAKEN")) {
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            for (i in 0 until awakens.length()) {
                                val aw = awakens.getJSONObject(i)
                                val st = aw.optInt("star", 0)
                                val pl = aw.optInt("plus", 0)
                                val tag = if (st > 0) "${st}★+$pl" else "#${i + 1}"
                                Card(
                                    shape = RoundedCornerShape(10.dp),
                                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)
                                ) {
                                    Column(Modifier.fillMaxWidth().padding(10.dp)) {
                                        Text("[$tag] ${aw.optString("name")}", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = starColorOf(st))
                                        Text(aw.optString("desc"), fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurface)
                                    }
                                }
                            }
                        }
                    }
                }

                // Fate Bonds Card
                val rels = role?.optJSONArray("relations")
                if (rels != null && rels.length() > 0) {
                    SectionCard(title = L10n.t("KÍCH DUYÊN (FATE BONDS)", "FATE BONDS")) {
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            for (i in 0 until rels.length()) {
                                val rel = rels.getJSONObject(i)
                                val bonuses = buildList {
                                    if (rel.optInt("hp") > 0) add("HP +${rel.optInt("hp") / 10}%")
                                    if (rel.optInt("atk") > 0) add("ATK +${rel.optInt("atk") / 10}%")
                                    if (rel.optInt("def") > 0) add("DEF +${rel.optInt("def") / 10}%")
                                    if (rel.optInt("mp") > 0) add("Magic +${rel.optInt("mp") / 10}%")
                                }
                                val pNames = buildList {
                                    val arr = rel.optJSONArray("partners")
                                    if (arr != null) {
                                        for (j in 0 until arr.length()) {
                                            val po = arr.optJSONObject(j)
                                            val pn = po?.optString("name") ?: arr.optString(j)
                                            val pr = po?.opt("roleId")?.toString()
                                            if (pn.isNotEmpty() && pr != group.roleId) add(pn)
                                        }
                                    }
                                }
                                val eq = rel.optString("equipName")
                                Card(
                                    shape = RoundedCornerShape(10.dp),
                                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)
                                ) {
                                    Column(Modifier.fillMaxWidth().padding(10.dp)) {
                                        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                                            Text(rel.optString("name"), fontSize = 13.sp, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onSurface, modifier = Modifier.weight(1f))
                                            Badge(bonuses.joinToString(", "), AppColors.extra.success)
                                        }
                                        Spacer(Modifier.height(3.dp))
                                        Text(
                                            if (eq.isNotEmpty()) L10n.t("Trang bị: $eq", "Equip: $eq") else L10n.t("Cùng ra trận: ${pNames.joinToString(", ")}", "Team with: ${pNames.joinToString(", ")}"),
                                            fontSize = 12.sp,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SkillBlock(tag: String, tagColor: Color, sk: JSONObject?) {
    if (sk == null) return
    Card(
        shape = RoundedCornerShape(10.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)
    ) {
        Column(Modifier.fillMaxWidth().padding(10.dp)) {
            Text("[$tag] ${sk.optString("name")}", fontSize = 13.sp, fontWeight = FontWeight.Bold, color = tagColor)
            Spacer(Modifier.height(2.dp))
            Text(sk.optString("desc"), fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurface)
        }
    }
}
