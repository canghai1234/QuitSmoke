package com.quitsmook.app.data

import java.time.LocalDate
import java.time.Instant
import java.time.ZoneId
import java.time.YearMonth
import java.time.temporal.ChronoUnit

/** Same order and anniversary thresholds as the badge collection. A restart
 * resets the clock but keeps badges earned during previous attempts. */
fun List<BadgeStatus>.nextTimeGoal(seconds: Long) =
    filter { it.def.key == "elapsed" && it.target > seconds }.minByOrNull { it.target }

data class CoastDay(val date: LocalDate, val inPlan: Boolean, val count: Int?, val wins: Int)

data class CoastWeek(val days: List<CoastDay>) {
    val active = days.count { it.inPlan }
    val clear = days.count { it.inPlan && it.count == 0 }
    val smoked = days.count { it.inPlan && (it.count ?: 0) > 0 }
    val unmarked = active - clear - smoked
    val wins = days.sumOf { it.wins }
}

data class CalmRound(val session: Long, val started: Long, val deadline: Long, val tip: Int) {
    fun remaining(realtime: Long) = ((deadline - realtime + 999) / 1000).coerceIn(0, 180).toInt()
    fun canResume(current: Long, realtime: Long) =
        current == session && deadline - realtime in 1L..180000L
}

fun AppSnapshot.quietHome(now: Long): Boolean {
    if (!ready || overview.anchor <= 0 || now < overview.anchor) return false
    return when (this["homeRhythm"]) {
        "quiet" -> true
        "support" -> false
        else -> now - overview.anchor >= 30 * 86400L && now - latestCraving >= 14 * 86400L
    }
}

data class Anniversary(val months: Long, val at: Long, val date: LocalDate, val previous: Long) {
    val label get() = when {
        months % 12 == 0L -> "${months / 12} 周年"
        months < 12 -> "$months 个月"
        else -> "${months / 12} 年 ${months % 12} 个月"
    }
    fun progress(now: Long) = ((now - previous).toFloat() / (at - previous)).coerceIn(0f, 1f)
}

// Always count from the original local date. Jan 31 → Feb 28 → Mar 31.
fun nextAnniversary(anchor: Long, now: Long, zone: ZoneId = ZoneId.systemDefault(), annual: Boolean = false): Anniversary {
    val start = Instant.ofEpochSecond(anchor).atZone(zone)
    val current = Instant.ofEpochSecond(now).atZone(zone)
    val step = if (annual) 12L else 1L
    var months = ChronoUnit.MONTHS.between(YearMonth.from(start), YearMonth.from(current)).coerceAtLeast(0) / step * step
    if (months == 0L || start.plusMonths(months).toEpochSecond() <= now) months += step
    val next = start.plusMonths(months)
    return Anniversary(months, next.toEpochSecond(), next.toLocalDate(), start.plusMonths(months - step).toEpochSecond())
}


// Backdated plans often unlock many badges at the same instant.
val recentBadges = compareByDescending<BadgeStatus> { it.earnedAt }
    .thenByDescending { it.progress }
    .thenByDescending { if (it.def.key == "elapsed") it.target else 0L }
