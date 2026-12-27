package com.quitsmook.app.data

data class MilestoneDef(
    val id: String,
    val durationMinutes: Long,
    val durationText: String,
    val title: String,
    val description: String,
)

data class MilestoneStatus(
    val def: MilestoneDef,
    val targetSeconds: Long,
    val progress: Float,
    val percent: Int,
    val achieved: Boolean,
    val current: Boolean,
    val remainingSeconds: Long,
)

data class BadgeDef(
    val id: String,
    val category: String,
    val key: String,
    val threshold: Long,
    val title: String,
    val description: String,
)

data class BadgeStatus(
    val def: BadgeDef,
    val target: Long,
    val actual: Double,
    val unlocked: Boolean,
    val progress: Float,
    val unlockedAt: String,
    val earnedAt: Long = 0,
)

data class Savings(
    val moneySaved: Double = 0.0,
    val cigarettesAvoided: Long = 0,
    val dailySaving: Double = 0.0,
    val netMoney: Double = 0.0,
    val netCount: Double = 0.0,
)

data class Overview(
    val sessionId: Long = 0,
    val start: Long = 0,
    val anchor: Long = 0,
    val moneySaved: Double = 0.0,
    val netMoney: Double = 0.0,
    val netCount: Double = 0.0,
    val cigarettesAvoided: Long = 0,
    val dailySaving: Double = 0.0,
    val savedAt: Long = 0,
    val currentStreak: Int = 0,
    val longestStreak: Int = 0,
    val totalDays: Int = 0,
    val todayChecked: Boolean = false,
    val todaySmoked: Boolean = false,
    val totalCravings: Int = 0,
    val resistedCount: Int = 0,
    val known: Int = 0,
    val resistRate: Double = 0.0,
    val breathSeconds: Long = 0,
    val monthSuccessRate: Double = 0.0,
    val totalSessions: Int = 1,
)

data class AppSnapshot(
    val prefs: Map<String, String> = emptyMap(),
    val ready: Boolean = false,
    val overview: Overview = Overview(),
    val milestones: List<MilestoneStatus> = emptyList(),
    val badges: List<BadgeStatus> = emptyList(),
    val updatedAt: Long = 0,
    val latestCraving: Long = 0,
    val freshBadges: List<BadgeStatus> = emptyList(),
) {
    operator fun get(key: String): String = prefs[key].orEmpty()

    fun pref(key: String, fallback: String = ""): String = prefs[key] ?: fallback

    val estimatesEnabled get() = pref("estimateEnabled", "1") != "0"
    val dailyCigarettes: Int get() = pref("dailyCigarettes", "20").toIntOrNull()?.coerceIn(1, 500) ?: 20
    val pricePerPack: Double get() = pref("pricePerPack", "25.00").toDoubleOrNull() ?: 25.0
    val cigarettesPerPack: Int get() = pref("cigarettesPerPack", "20").toIntOrNull()?.coerceIn(1, 500) ?: 20
    val themeMode: String
        get() = pref("themeMode").ifBlank {
            if (pref("theme", "light") == "dark") "dark" else "system"
        }

    val personalMotivation: String get() = pref("personalMotivation").trim()
    val reasons: List<String>
        get() = pref("quitReasons").split(',').map { it.trim() }.filter { it.isNotEmpty() }

    val todayChecked: Boolean get() = overview.todayChecked
    val todaySmoked: Boolean get() = overview.todaySmoked
}

data class Checkin(
    val date: String,
    val sessionId: Long?,
    val smoked: Boolean,
    val mood: Int?,
    val cravingLevel: Int?,
    val note: String,
    val createdAt: Long,
    val updatedAt: Long,
    val count: Int = 0,
)

data class CravingItem(
    val id: Long,
    val sessionId: Long?,
    val ts: Long,
    val date: String,
    val intensity: Int?,
    val intensityAfter: Int?,
    val triggers: List<String>,
    val coping: List<String>,
    val resisted: Int?,
    val durationSec: Int,
    val mood: Int?,
    val source: String,
    val note: String,
    val updatedAt: Long,
    val count: Int? = null,
    val mainScene: String? = null,
    val todayCount: Int? = null,
)

data class CravingDraft(
    val id: Long = 0,
    val ts: Long,
    val intensity: Int? = null,
    val intensityAfter: Int? = null,
    val triggers: List<String> = emptyList(),
    val coping: List<String> = emptyList(),
    val resisted: Int? = null,
    val durationSec: Int = 0,
    val mood: Int? = null,
    val source: String = "app",
    val note: String = "",
    val count: Int = 1,
    val breathingSince: Long = 0,
    val mainScene: String? = null,
    val todayCount: Int? = null,
)

data class BreathingItem(
    val id: Long,
    val sessionId: Long?,
    val cravingId: Long?,
    val startTs: Long,
    val durationSec: Int,
    val cycleCount: Int,
    val mode: String,
    val completed: Boolean,
)

data class GoalItem(
    val id: Long,
    val title: String,
    val icon: String,
    val targetAmountCents: Long,
    val priority: Int,
    val status: String,
    val createdAt: Long,
    val completedAt: Long?,
    val note: String,
    val amount: Double,
    val saved: Double,
    val progress: Float,
    val daysNeeded: Int,
) {
    val isDone: Boolean get() = status == "done"
}

data class HealthRecord(
    val date: String,
    val breathing: Int?,
    val sleep: Int?,
    val energy: Int?,
    val exercise: Int?,
    val cough: Int?,
    val taste: Int?,
    val note: String,
    val createdAt: Long,
    val updatedAt: Long,
)

data class DayDetail(
    val date: String,
    val checkin: Checkin?,
    val cravings: List<CravingItem>,
    val breathing: List<BreathingItem>,
    val badges: List<UnlockedBadge>,
)

data class UnlockedBadge(val id: String, val unlockedAt: Long)

data class SessionItem(
    val id: Long,
    val startTs: Long,
    val endTs: Long?,
    val status: String,
    val endReason: String?,
    val note: String?,
)

data class NameCount(val name: String, val count: Int, val wins: Int = 0)

data class ChartBucket(
    val date: String,
    val label: String,
    val count: Int = 0,
    val smoked: Int = 0,
    val mood: Double? = null,
    val intensity: Double? = null,
    val rated: Int = 0,
    val moods: Int = 0,
    val money: Double = 0.0,
)

data class RangeStats(
    val days: Int = 0,
    val from: String = "",
    val to: String = "",
    val moneySaved: Double = 0.0,
    val cigarettesAvoided: Long = 0,
    val checked: Int = 0,
    val good: Int = 0,
    val smokedDays: Int = 0,
    val missing: Int = 0,
    val successRate: Double = 0.0,
    val coverage: Double = 0.0,
    val mood: Double? = null,
    val breaths: Int = 0,
    val breathSeconds: Long = 0,
    val newBadges: Int = 0,
    val totalCravings: Int = 0,
    val resistedCount: Int = 0,
    val known: Int = 0,
    val resistRate: Double = 0.0,
    val smokedCount: Int = 0,
    val chart: List<ChartBucket> = emptyList(),
    val topTriggers: List<NameCount> = emptyList(),
    val methods: List<NameCount> = emptyList(),
    val hours: List<NameCount> = emptyList(),
    val longestStreak: Int = 0,
    val monthSuccessRate: Double = 0.0,
    val insight: String = "",
)

data class DatabaseInfo(
    val checkins: Int = 0,
    val cravings: Int = 0,
    val breathingSessions: Int = 0,
    val goals: Int = 0,
    val healthRecords: Int = 0,
    val badges: Int = 0,
    val snapshots: List<String> = emptyList(),
)

val REASON_OPTIONS = listOf("身体健康", "家人", "孩子", "省钱", "掌握自己的选择", "运动", "口气清新")

val TRIGGER_OPTIONS = listOf(
    "起床后", "饭后", "喝酒", "咖啡", "工作压力", "情绪低落", "焦虑", "生气",
    "无聊", "开车", "上厕所", "熬夜", "朋友聚会", "看到别人吸烟", "闻到烟味", "习惯性动作",
)

val COPING_OPTIONS = listOf(
    "喝水", "深呼吸", "散步", "运动", "嚼口香糖", "刷牙", "吃水果", "听音乐", "洗脸",
    "离开吸烟环境", "和朋友聊天", "阅读戒烟理由", "延迟5分钟",
)

val GOAL_ICONS = listOf("🎁", "✈️", "⌚", "🎧", "📚", "🚲", "🍲", "🎮", "👟", "🌱", "📷", "💆")
