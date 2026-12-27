package com.quitsmook.app.data

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject

data class Reading(
    val id: String, val category: String, val title: String, val sections: List<Pair<String, String>>,
    val references: List<String>, val start: Long = 0, val related: String = "", val keywords: String = ""
) {
    val index = (listOf(category, title, keywords) + sections.map { it.second }).joinToString(" ")
}

class CoastContent private constructor(context: Context) {
    private val json = context.assets.open("coast.json").bufferedReader().use { JSONObject(it.readText()) }
    private fun JSONArray.strings() = List(length()) { getString(it) }
    private fun load(name: String): List<Reading> {
        val rows = json.getJSONArray(name)
        return List(rows.length()) { i ->
            val r = rows.getJSONObject(i)
            val parts = when (name) {
                "articles" -> listOf("" to r.getString("lead")) + r.getJSONArray("paragraphs").strings().map { "" to it }
                "reactions" -> listOf("何时求助" to r.getString("seekHelp"), "可能的原因" to r.getString("overview"),
                    "现在可以做什么" to r.getString("actions"))
                else -> listOf("" to r.getString("body"))
            }
            val refs = r.optJSONArray("sourceIds")?.strings().orEmpty().map {
                val source = json.getJSONObject("sources").getJSONObject(it)
                source.getString("label") + "\n" + source.getString("url")
            }
            Reading(r.getString("id"), r.optString("category", r.optString("when", "戒烟后反应")),
                r.getString("title"), parts, refs, r.optLong("startSec"), if (r.isNull("relatedArticle")) "" else r.getString("relatedArticle"),
                r.optJSONArray("keywords")?.strings().orEmpty().joinToString(" "))
        }
    }
    val stories = load("articles")
    val reactions = load("reactions")
    val timeline = load("timeline")
    val topics = load("topics")
    val entries = (stories + reactions + timeline + topics).associateBy(Reading::id)

    fun search(scope: List<Reading>, query: String): List<Reading> {
        val words = query.trim().split(Regex("\\s+")).filter { it.isNotEmpty() }
        if (words.isEmpty()) return scope
        return scope.filter { item -> words.all { item.index.contains(it, ignoreCase = true) } }
            .sortedByDescending { item -> words.sumOf { word ->
                when {
                    item.title.equals(word, ignoreCase = true) -> 8L
                    item.title.contains(word, ignoreCase = true) -> 4L
                    item.keywords.contains(word, ignoreCase = true) -> 2L
                    else -> 1L
                }
            } }
    }

    val everyday = stories.filter { it.category == "无烟日常" }

    fun dailyReading(day: Long): Reading = everyday[Math.floorMod(day, everyday.size.toLong()).toInt()]

    fun phase(seconds: Long) = timeline.lastOrNull { it.start <= seconds }
    fun recommend(o: Overview, recent: List<CravingItem>, inCalm: Boolean = false): Reading {
        val scene = recent.mapNotNull { it.mainScene }.groupingBy { it }.eachCount()
            .filterValues { it >= 3 }.maxByOrNull { it.value }?.key
        val number = if (o.todaySmoked) 31 else when (scene) {
            "饭后" -> 7
            "压力", "工作压力" -> 20
            "社交", "朋友聚会" -> 25
            "工作间隙" -> 13
            "睡前" -> 12
            "无聊" -> 23
            "咖啡" -> 9
            else -> when {
                o.savedAt - o.anchor > 60 * 86400 -> when {
                    inCalm && recent.isEmpty() -> 32
                    recent.isEmpty() -> return dailyReading(o.savedAt / 86400)
                    else -> listOf(32, 41, 25, 6)[((o.savedAt - o.anchor) / 86400 % 4).toInt()]
                }
                o.savedAt <= o.anchor -> 1
                else -> ((o.savedAt - o.anchor) / 86400 % 36).toInt() + 1
            }
        }
        return entries["coast.read.$number"] ?: stories.first()
    }

    companion object {
        @Volatile private var instance: CoastContent? = null
        fun get(context: Context) = instance ?: synchronized(this) {
            instance ?: CoastContent(context.applicationContext).also { instance = it }
        }
    }
}
