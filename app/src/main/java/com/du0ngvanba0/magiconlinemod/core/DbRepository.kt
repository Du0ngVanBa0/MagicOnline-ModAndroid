package com.du0ngvanba0.magiconlinemod.core

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject

class HeroGroup(
    val roleId: String,
    val name: String,
    val icon: String,
    val quality: String,
    val career: Int,
    val race: String,
    val minStar: Int,
    val maxStar: Int,
    val roleObj: JSONObject?,
    val variants: List<JSONObject>
)

class StageRow(
    val diff: Int,
    val ch: Int,
    val chName: String,
    val stg: Int,
    val stgName: String,
    val ap: Int,
    val gold: Int,
    val exp: Int,
    val bonus: Boolean
)

class DropItemEntry(
    val key: String,
    val name: String,
    val icon: String,
    val star: Int,
    val kind: Int,
    val stages: List<StageRow>
)

class DbData(val heroes: List<HeroGroup>, val drops: List<DropItemEntry>)

/** Parses MagicDB `heroes.json` + `drops.json` (same data as the web app) once and caches it in memory. */
object DbRepository {
    @Volatile
    var cached: DbData? = null
        private set

    fun load(context: Context, force: Boolean = false): DbData {
        cached?.let { if (!force) return it }
        val hTxt = RemoteSync.fetchOrCacheText(context, "heroes.json", RemoteSync.HEROES_JSON_URL, force)
        val dTxt = RemoteSync.fetchOrCacheText(context, "drops.json", RemoteSync.DROPS_JSON_URL, force)
        val data = DbData(parseHeroes(hTxt), parseDrops(dTxt))
        cached = data
        return data
    }

    private fun parseHeroes(txt: String?): List<HeroGroup> {
        if (txt.isNullOrEmpty()) return emptyList()
        val out = ArrayList<HeroGroup>()
        try {
            val root = JSONObject(txt)
            val roles = root.optJSONObject("roles") ?: JSONObject()
            val heroes = root.optJSONArray("heroes") ?: JSONArray()
            val byRole = LinkedHashMap<String, MutableList<JSONObject>>()
            for (i in 0 until heroes.length()) {
                val h = heroes.getJSONObject(i)
                val rid = h.opt("roleId")?.toString() ?: h.opt("id")?.toString() ?: continue
                byRole.getOrPut(rid) { ArrayList() }.add(h)
            }
            for ((rid, list) in byRole) {
                val sorted = list.sortedBy { it.optInt("star", 0) }
                val top = sorted.last()
                val role = roles.optJSONObject(rid)
                out.add(
                    HeroGroup(
                        roleId = rid,
                        name = top.optString("name"),
                        icon = top.optString("icon"),
                        quality = role?.optString("quality", "") ?: "",
                        career = role?.optInt("career", 0) ?: 0,
                        race = (role?.optString("race", "") ?: "").replace("人类", "Human"),
                        minStar = role?.optInt("minStar", 0)?.takeIf { it > 0 } ?: sorted.first().optInt("star", 0),
                        maxStar = role?.optInt("maxStar", 0)?.takeIf { it > 0 } ?: top.optInt("star", 0),
                        roleObj = role,
                        variants = sorted
                    )
                )
            }
            out.sortWith(compareByDescending<HeroGroup> { it.maxStar }.thenBy { it.name.lowercase() })
        } catch (_: Throwable) {
        }
        return out
    }

    private fun parseDrops(txt: String?): List<DropItemEntry> {
        if (txt.isNullOrEmpty()) return emptyList()
        val out = ArrayList<DropItemEntry>()
        try {
            val root = JSONObject(txt)
            val items = root.optJSONArray("items") ?: JSONArray()
            val stages = root.optJSONArray("stages") ?: JSONArray()
            val map = HashMap<String, MutableList<StageRow>>()
            for (i in 0 until stages.length()) {
                val st = stages.getJSONObject(i)
                val drops = st.optJSONArray("drops") ?: continue
                for (j in 0 until drops.length()) {
                    val dr = drops.getJSONObject(j)
                    val key = dr.optString("key")
                    if (key.isEmpty()) continue
                    map.getOrPut(key) { ArrayList() }.add(
                        StageRow(
                            diff = st.optInt("diff", 1),
                            ch = st.optInt("ch", 0),
                            chName = st.optString("chName"),
                            stg = st.optInt("stg", 0),
                            stgName = st.optString("stgName"),
                            ap = st.optInt("ap", 0),
                            gold = st.optInt("gold", 0),
                            exp = st.optInt("exp", 0),
                            bonus = dr.optBoolean("bonus", false)
                        )
                    )
                }
            }
            for (i in 0 until items.length()) {
                val it = items.getJSONObject(i)
                val key = it.optString("key")
                val list = map[key] ?: continue
                out.add(
                    DropItemEntry(
                        key = key,
                        name = it.optString("name"),
                        icon = it.optString("icon"),
                        star = it.optInt("star", 0),
                        kind = it.optInt("kind", 0),
                        stages = list.sortedWith(compareBy<StageRow> { s -> s.diff }.thenBy { s -> s.ch }.thenBy { s -> s.stg })
                    )
                )
            }
            out.sortWith(compareByDescending<DropItemEntry> { it.star }.thenBy { it.name.lowercase() })
        } catch (_: Throwable) {
        }
        return out
    }
}
