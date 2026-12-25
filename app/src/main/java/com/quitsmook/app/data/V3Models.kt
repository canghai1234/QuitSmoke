package com.quitsmook.app.data

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject
import java.time.LocalDate

// ---------------------------------------------------------------------------
// v3.2 craving scenes, local suggestions, growth and daily steps
// ---------------------------------------------------------------------------

data class CravingScene(
    val label: String,
    val suggestion: String,
    val more: List<String>,
)

val CRAVING_SCENES: List<CravingScene> = listOf(
    CravingScene("饭后", "先离开饭桌，把烟盒收起。", listOf("去刷牙、漱口，或接一杯水慢慢喝。", "走动 2 分钟，再决定要不要抽。")),
    CravingScene("压力/焦虑", "先离开现场 2 分钟。", listOf("把眼前要做的事写成三小步，只做第一步。", "喝口温水，或者洗把脸。")),
    CravingScene("起床/睡醒", "先喝杯水、洗脸刷牙，打开窗帘。", listOf("把烟盒放到不顺手的抽屉里。", "提醒自己：先过好这一小时。")),
    CravingScene("如厕", "这次不带手机和烟进厕所。", listOf("缩短停留时间，起身后直接去洗手。", "离开卫生间，换个地方站一会儿。")),
    CravingScene("工作/学习间隙", "站起来伸展一下。", listOf("去倒杯水，或走到窗边看一分钟远处。", "先做 2 分钟下一件小事。")),
    CravingScene("通勤/开车", "把烟盒移出驾驶区和顺手口袋。", listOf("需要休息时在安全地点停车，下车走两步。", "手边放一瓶水，代替点烟的固定动作。")),
    CravingScene("咖啡/茶", "先把杯子放下。", listOf("改喝一杯水或无糖饮品。", "换个位置坐 2 分钟再决定。")),
    CravingScene("喝酒/应酬", "手里拿着水杯或饮料。", listOf("先离开包间或桌边一会儿。", "提前告诉朋友：我在戒烟，别递烟。")),
    CravingScene("社交/聚会", "先走到无烟区或门口透口气。", listOf("找一位不吸烟的同伴一起待一会儿。", "准备一句婉拒：我现在不抽了。")),
    CravingScene("无聊/空闲", "做一件两分钟的小事：收桌面、倒水或走动。", listOf("给认识的人发条消息聊两句。", "换一个坐的位置。")),
    CravingScene("熬夜/睡前", "先去洗漱，关掉屏幕，准备睡。", listOf("把烟盒放到远离床边的地方。", "对自己说：明天再决定也来得及。")),
    CravingScene("情绪低落/烦闷", "联系一位你信任的人。", listOf("出门走 3 分钟，或把此刻的感受写下来。", "若持续影响生活，向专业机构或医生求助。")),
    CravingScene("庆祝/放松", "举杯喝喜欢的无糖饮品。", listOf("先拍照、听一首喜欢的歌。", "告诉身边人：我正在戒烟。")),
    CravingScene("看到别人吸烟", "移开视线，或换一个位置。", listOf("暂时离开 1–2 分钟。", "看一眼自己的理由：我走自己的路。")),
    CravingScene("习惯性（手伸向烟盒）", "把烟盒、打火机挪出顺手位置。", listOf("手里拿水杯、笔或解压物。", "先站起来，换一件小事做。")),
    CravingScene("其他", "先离开当前位置 2 分钟。", listOf("喝口水，慢慢咽下。", "给这个场景写一句：下次可以……")),
)

fun sceneSuggestions(scene: String?, customScenes: List<String> = emptyList()): List<String> {
    if (scene.isNullOrBlank()) {
        return listOf("喝一杯水，慢慢咽下。", "离开当前位置 2 分钟，或者站起来走动一下。", "把烟盒、打火机收进不顺手的抽屉。")
    }
    CRAVING_SCENES.firstOrNull { it.label == scene && scene != "其他" }?.let { return listOf(it.suggestion) + it.more }
    if (scene == "其他") {
        return listOf("先离开当前位置 2 分钟。", "喝口水，慢慢咽下。", "给这个场景写一句：下次可以……")
    }
    if (customScenes.contains(scene)) {
        return listOf("先离开当前位置 2 分钟。", "喝口水，慢慢咽下。", "给这个场景写一句：下次可以……")
    }
    return listOf("喝一杯水，慢慢咽下。", "离开当前位置 2 分钟，或者站起来走动一下。", "把烟盒、打火机收进不顺手的抽屉。")
}

data class GrowthStage(val index: Int, val name: String, val minDays: Int, val motto: String)

val GROWTH_STAGES: List<GrowthStage> = listOf(
    GrowthStage(0, "初醒", 0, "先看见这一刻，就已经开始了。"),
    GrowthStage(1, "新芽", 1, "一点新绿，正在发生。"),
    GrowthStage(2, "扎根", 3, "把根往深处放一放。"),
    GrowthStage(3, "抽枝", 7, "一根新枝，伸向更开阔的地方。"),
    GrowthStage(4, "成荫", 14, "你为自己撑起了一小片阴凉。"),
    GrowthStage(5, "开花", 30, "一个月的光阴，开出了花。"),
    GrowthStage(6, "四季", 60, "你走过了不同的天气。"),
    GrowthStage(7, "常青", 100, "一百天，叶子依然常青。"),
    GrowthStage(8, "自由", 365, "把自由，慢慢过成日常。"),
)

fun growthStageFor(peakDays: Int): GrowthStage = GROWTH_STAGES.lastOrNull { peakDays >= it.minDays } ?: GROWTH_STAGES.first()

fun nextGrowthStage(peakDays: Int): GrowthStage? = GROWTH_STAGES.firstOrNull { it.minDays > peakDays }

val DAILY_STEPS: List<String> = listOf(
    "把水杯放到手边，想抽烟时先喝一口。",
    "把烟盒、打火机移出你常坐的位置。",
    "饭后先离开饭桌，去刷牙或走动 2 分钟。",
    "给想抽烟时的自己写一句话。",
    "在纸上写下一个最近常出现的吸烟场景。",
    "今天只留意一次“手伸向烟盒”的时刻，不评价它。",
    "把今天省下的钱记到你的心愿里。",
    "找一个人说一句：我正在努力戒烟。",
    "把今天的一杯咖啡或酒换成水或无糖饮品。",
    "整理一个不吸烟的小角落，放上水杯或绿植。",
    "睡前把手机放到够不到的位置，早点洗漱。",
    "起床后先喝一杯水，再去拿别的东西。",
    "给这周的自己写一句：我已经做到的一件小事。",
    "通勤时把烟盒留在包里，不放在顺手口袋。",
    "翻开你的个人理由，读完再出门。",
    "在压力大的时候，先站起来走 2 分钟。",
    "把一小笔节省的钱存进你的心愿目标。",
    "今天对递烟的人说一次：我现在不抽了。",
    "给明天的自己准备一件代替吸烟的小事。",
    "看看你的成长树，想一想它长到了哪里。",
    "今晚提前十分钟放下手机，慢慢呼吸三次再睡觉。",
)

fun dailyStepFor(date: LocalDate, index: Int = 0): String {
    val base = Math.floorMod(date.toEpochDay(), DAILY_STEPS.size.toLong()).toInt()
    return DAILY_STEPS[Math.floorMod(base + index, DAILY_STEPS.size)]
}

// ---------------------------------------------------------------------------
// Health recovery dataset (offline asset; content review pending)
// ---------------------------------------------------------------------------

data class HealthSource(val id: String, val label: String, val citation: String)

data class HealthNode(
    val id: String,
    val kind: String,
    val headline: Boolean,
    val groups: List<String>,
    val startSec: Long?,
    val endSec: Long?,
    val timeLabel: String,
    val title: String,
    val summary: String,
    val detail: String,
    val caveat: String,
    val evidence: String,
    val sources: List<String>,
)

data class HealthDataset(
    val contentVersion: String,
    val reviewStatus: String,
    val sources: List<HealthSource>,
    val nodes: List<HealthNode>,
) {
    val timeline: List<HealthNode> get() = nodes.filter { it.kind == "timeline" && it.headline }

    fun sourceLabel(id: String): String = sources.firstOrNull { it.id == id }?.label ?: id

    fun status(node: HealthNode, elapsedSec: Long): String {
        if (node.kind != "timeline" || node.startSec == null) return "reference"
        val end = node.endSec
        return when {
            end != null && elapsedSec >= end -> "passed"
            elapsedSec >= node.startSec -> "current"
            else -> "upcoming"
        }
    }

    /** First headline node that has not completely passed. */
    fun nextNode(elapsedSec: Long): HealthNode? =
        timeline.sortedWith(compareBy<HealthNode> { it.startSec ?: Long.MAX_VALUE }.thenBy { it.id })
            .firstOrNull { node ->
                val end = node.endSec
                end == null || elapsedSec < end
            }
}

object HealthRecovery {
    @Volatile private var cache: HealthDataset? = null

    fun load(context: Context): HealthDataset {
        cache?.let { return it }
        synchronized(this) {
            cache?.let { return it }
            val text = context.assets.open("health_recovery.json").bufferedReader(Charsets.UTF_8).use { it.readText() }
            val root = JSONObject(text)
            val srcArray = root.optJSONArray("sources") ?: JSONArray()
            val sources = (0 until srcArray.length()).map { i ->
                val o = srcArray.getJSONObject(i)
                HealthSource(o.optString("id"), o.optString("label"), o.optString("citation"))
            }
            val nodeArray = root.optJSONArray("nodes") ?: JSONArray()
            val nodes = (0 until nodeArray.length()).map { i ->
                val o = nodeArray.getJSONObject(i)
                val g = o.optJSONArray("groups") ?: JSONArray()
                val s = o.optJSONArray("sources") ?: JSONArray()
                HealthNode(
                    id = o.optString("id"),
                    kind = o.optString("kind"),
                    headline = o.optBoolean("headline"),
                    groups = (0 until g.length()).map { g.optString(it) },
                    startSec = if (o.isNull("startSec")) null else o.optLong("startSec"),
                    endSec = if (o.isNull("endSec")) null else o.optLong("endSec"),
                    timeLabel = o.optString("timeLabel"),
                    title = o.optString("title"),
                    summary = o.optString("summary"),
                    detail = o.optString("detail"),
                    caveat = o.optString("caveat"),
                    evidence = o.optString("evidence"),
                    sources = (0 until s.length()).map { s.optString(it) },
                )
            }
            val dataset = HealthDataset(
                contentVersion = root.optString("contentVersion"),
                reviewStatus = root.optJSONObject("review")?.optString("status").orEmpty(),
                sources = sources,
                nodes = nodes,
            ).also { cache = it }
            return dataset
        }
    }

    fun clearCache() { cache = null }
}

val HEALTH_GROUP_LABELS: List<Pair<String, String>> = listOf(
    "all" to "全部",
    "cardio" to "心脑血管",
    "respiratory" to "呼吸与肺",
    "cancer" to "癌症风险",
    "senses" to "口腔与感官",
    "reproductive" to "生殖·孕期·家人",
    "bones_eyes" to "骨骼与眼睛",
    "mind" to "心理与整体",
    "metabolic" to "代谢与其他",
    "transition" to "过渡与常见变化",
    "safety" to "安全提示",
)

const val EVIDENCE_A = "A"
const val EVIDENCE_B = "B"
const val EVIDENCE_C = "C"
