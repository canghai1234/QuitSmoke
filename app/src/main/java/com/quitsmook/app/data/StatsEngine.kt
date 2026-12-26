package com.quitsmook.app.data

import org.json.JSONArray
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.temporal.ChronoUnit
import kotlin.math.max
import kotlin.math.min

/**
 * Read-only statistics engine. The formulas intentionally mirror the original
 * Qt/SQLite implementation so old backups keep producing the same numbers.
 */
class StatsEngine(private val helper: QuitDatabase) {
    private val db get() = helper.readableDatabase
    private val zone: ZoneId get() = ZoneId.systemDefault()

    private fun midnight(date: LocalDate): Long = date.atStartOfDay(zone).toEpochSecond()

    fun savings(from: Long, to: Long, now: Long = System.currentTimeMillis() / 1000L): Savings {
        if (db.longValue("SELECT COUNT(*) FROM settings WHERE key='estimateEnabled' AND value='0'") > 0) return Savings()
        val profiles = db.rowList("SELECT * FROM smoking_profiles ORDER BY effective_ts") { cursor ->
            ProfileRow(
                effectiveTs = cursor.long("effective_ts"),
                dailyCigarettes = cursor.doubleValueCompat("daily_cigarettes"),
                pricePerPack = cursor.doubleValueCompat("price_per_pack"),
                cigarettesPerPack = cursor.doubleValueCompat("cigarettes_per_pack"),
            )
        }
        val sessions = db.rowList(
            "SELECT * FROM quit_sessions WHERE start_ts<=? AND (end_ts IS NULL OR end_ts>?) ORDER BY start_ts",
            arrayOf(to, from),
        ) { cursor ->
            SessionRow(
                id = cursor.long("id"),
                startTs = cursor.long("start_ts"),
                endTs = cursor.optLong("end_ts"),
            )
        }

        var avoided = 0.0
        var money = 0.0
        var rate = 0.0
        for (session in sessions) {
            val a = max(from, session.startTs)
            val b = if (session.endTs == null) to else min(to, session.endTs)
            for (i in profiles.indices) {
                val p = profiles[i]
                val lo = if (i == 0) a else max(a, p.effectiveTs)
                val cut = if (i + 1 < profiles.size) profiles[i + 1].effectiveTs else b + 1
                val hi = min(b, cut)
                val includeLast = cut > b && (b < to || to >= now)
                if (hi < lo || (hi == lo && !includeLast)) continue
                val unit = p.pricePerPack / 100.0 / p.cigarettesPerPack
                val upper = hi + if (includeLast) 1 else 0
                val smoked = db.longValue(
                    "SELECT COALESCE(SUM(count),0) FROM smoking_logs WHERE ts>=? AND ts<? AND session_id=?",
                    arrayOf(lo, upper, session.id),
                )
                val diff = (hi - lo) * p.dailyCigarettes / 86400.0 - smoked
                avoided += diff
                money += diff * unit
                rate = p.dailyCigarettes * unit
            }
        }
        return Savings(
            moneySaved = max(0.0, money),
            cigarettesAvoided = max(0L, (avoided + 1e-8).toLong()),
            dailySaving = rate,
            netMoney = money,
            netCount = avoided,
        )
    }

    fun overview(now: Long = System.currentTimeMillis() / 1000L): Overview {
        val saved = savings(0, now, now)
        val today = Instant.ofEpochSecond(now).atZone(zone).toLocalDate()
        val session = db.rowOne("SELECT * FROM quit_sessions WHERE end_ts IS NULL ORDER BY id DESC LIMIT 1") {
            Triple(it.long("id"), it.long("start_ts"), it.optLong("end_ts"))
        }
        val sessionId = session?.first ?: 0L
        val start = session?.second ?: 0L
        val lastSmoked = db.longValue(
            "SELECT COALESCE(MAX(ts),0) FROM smoking_logs WHERE session_id=?",
            arrayOf(sessionId),
        )
        val anchor = if (sessionId > 0) max(start, lastSmoked) else 0L
        val elapsed = if (anchor > 0) max(0L, now - anchor) else 0L

        var streak = 0
        var longest = 0
        var total = 0
        var last: LocalDate? = null
        db.rowList("SELECT date,smoked FROM checkins ORDER BY date") { cursor ->
            val d = runCatching { LocalDate.parse(cursor.text("date")) }.getOrNull()
            if (d == null) return@rowList null
            if (cursor.int("smoked") != 0) {
                streak = 0
            } else {
                total++
                streak = if (last != null && ChronoUnit.DAYS.between(last, d) == 1L) streak + 1 else 1
            }
            longest = max(longest, streak)
            last = d
            null
        }
        val checkRow = db.rowOne("SELECT smoked FROM checkins WHERE date=?", arrayOf(today.toString())) {
            it.int("smoked")
        }
        val cravingRow = db.rowOne(
            "SELECT COUNT(*) AS total,COUNT(resisted) AS known,COALESCE(SUM(resisted),0) AS wins FROM cravings",
        ) {
            Triple(it.int("total"), it.int("known"), it.int("wins"))
        }
        val totalCravings = cravingRow?.first ?: 0
        val known = cravingRow?.second ?: 0
        val wins = cravingRow?.third ?: 0
        val breathSeconds = db.longValue(
            "SELECT COALESCE(SUM(duration_sec),0) FROM breathing_sessions WHERE cycle_count>0",
        )
        val monthSuccess = db.doubleValue(
            "SELECT COALESCE(100*AVG(1-smoked),0) FROM checkins WHERE date BETWEEN ? AND ?",
            arrayOf(LocalDate.of(today.year, today.month, 1).toString(), today.toString()),
        )
        val totalSessions = db.longValue("SELECT COUNT(*) FROM quit_sessions").toInt()
        val stillCurrent = last != null && ChronoUnit.DAYS.between(last, today) <= 1L

        return Overview(
            sessionId = sessionId,
            start = start,
            anchor = anchor,
            moneySaved = saved.moneySaved,
            netMoney = saved.netMoney,
            netCount = saved.netCount,
            cigarettesAvoided = saved.cigarettesAvoided,
            dailySaving = saved.dailySaving,
            savedAt = now,
            currentStreak = if (stillCurrent) streak else 0,
            longestStreak = longest,
            totalDays = total,
            todayChecked = checkRow != null,
            todaySmoked = (checkRow ?: 0) != 0,
            totalCravings = totalCravings,
            resistedCount = wins,
            known = known,
            resistRate = if (known > 0) 100.0 * wins / known else 0.0,
            breathSeconds = breathSeconds,
            monthSuccessRate = monthSuccess,
            totalSessions = totalSessions,
        )
    }

    fun range(from: LocalDate, to: LocalDate, now: Long = System.currentTimeMillis() / 1000L): RangeStats {
        val daysLong = ChronoUnit.DAYS.between(from, to) + 1
        if (from > to || daysLong < 1 || daysLong > 73050) return RangeStats()
        val days = daysLong.toInt()
        val start = midnight(from)
        val end = midnight(to.plusDays(1))
        val saved = savings(start, min(end, now), now)
        val today = Instant.ofEpochSecond(now).atZone(zone).toLocalDate()
        val effectiveTo = if (to > today) today else to

        val checkRow = db.rawQuery(
            "SELECT COUNT(*) AS n,COALESCE(SUM(1-smoked),0) AS good,AVG(mood) AS mood " +
                "FROM checkins WHERE date BETWEEN ? AND ?",
            arrayOf(from.toString(), effectiveTo.toString()),
        ).use { c ->
            if (c.moveToFirst()) Triple(c.getInt(0), c.getInt(1), if (c.isNull(2)) null else c.getDouble(2))
            else Triple(0, 0, null)
        }
        val n = checkRow.first
        val good = checkRow.second
        val breath = db.rawQuery(
            "SELECT COUNT(*) AS n,COALESCE(SUM(duration_sec),0) AS seconds FROM breathing_sessions " +
                "WHERE start_ts>=? AND start_ts<?",
            arrayOf(start.toString(), end.toString()),
        ).use { c ->
            if (c.moveToFirst()) c.getInt(0) to c.getLong(1) else 0 to 0L
        }
        val newBadges = db.longValue(
            "SELECT COUNT(*) FROM badges WHERE unlocked_at>=? AND unlocked_at<?",
            arrayOf(start, end),
        ).toInt()

        val buckets = LinkedHashMap<String, MutableBucket>()
        val dateToKey = HashMap<LocalDate, String>()

        fun keyFor(date: LocalDate): String = when {
            days <= 30 -> date.toString()
            days <= 183 -> from.plusDays(ChronoUnit.DAYS.between(from, date) / 7 * 7).toString()
            days <= 1120 -> "%04d-%02d".format(date.year, date.monthValue)
            else -> date.year.toString()
        }

        var d = from
        while (!d.isAfter(to)) {
            val key = keyFor(d)
            dateToKey[d] = key
            if (!buckets.containsKey(key)) {
                val label = when {
                    days <= 30 -> key
                    days <= 183 -> key.drop(5)
                    days <= 1120 -> key.drop(2)
                    else -> key
                }
                buckets[key] = MutableBucket(id = key, label = label)
            }
            d = d.plusDays(1)
        }

        val triggersCounts = LinkedHashMap<String, Int>()
        val methodCounts = LinkedHashMap<String, Int>()
        val methodWins = LinkedHashMap<String, Int>()
        val hoursCounts = LinkedHashMap<String, Int>()
        var cravingTotal = 0
        var known = 0
        var resisted = 0

        db.rowList(
            "SELECT local_date,ts,intensity,triggers,coping,resisted FROM cravings " +
                "WHERE local_date BETWEEN ? AND ?",
            arrayOf(from.toString(), to.toString()),
        ) { c ->
            val date = runCatching { LocalDate.parse(c.text("local_date")) }.getOrNull()
            if (date != null) {
                val bucket = dateToKey[date]?.let { buckets[it] }
                if (bucket != null) {
                    cravingTotal++
                    bucket.count++
                    val intensity = c.optInt("intensity")
                    if (intensity != null) {
                        bucket.intensitySum += intensity
                        bucket.rated++
                    }
                    val hour = Instant.ofEpochSecond(c.long("ts")).atZone(zone).hour
                    val hourKey = "%02d时".format(hour)
                    hoursCounts[hourKey] = (hoursCounts[hourKey] ?: 0) + 1
                    for (tag in parseTags(c.text("triggers"))) {
                        triggersCounts[tag] = (triggersCounts[tag] ?: 0) + 1
                    }
                    val result = c.optInt("resisted")
                    if (result != null) {
                        known++
                        resisted += result
                        for (tag in parseTags(c.text("coping"))) {
                            methodCounts[tag] = (methodCounts[tag] ?: 0) + 1
                            methodWins[tag] = (methodWins[tag] ?: 0) + result
                        }
                    }
                }
            }
            null
        }

        var smokedTotal = 0
        db.rowList(
            "SELECT local_date,SUM(count) AS n FROM smoking_logs WHERE local_date BETWEEN ? AND ? " +
                "GROUP BY local_date",
            arrayOf(from.toString(), to.toString()),
        ) { c ->
            val date = runCatching { LocalDate.parse(c.text("local_date")) }.getOrNull()
            val count = c.int("n")
            smokedTotal += count
            val bucket = date?.let { dateToKey[it] }?.let { buckets[it] }
            if (bucket != null) bucket.smoked += count
            null
        }
        db.rowList(
            "SELECT date,mood FROM checkins WHERE date BETWEEN ? AND ? AND mood IS NOT NULL",
            arrayOf(from.toString(), effectiveTo.toString()),
        ) { c ->
            val date = runCatching { LocalDate.parse(c.text("date")) }.getOrNull()
            val bucket = date?.let { dateToKey[it] }?.let { buckets[it] }
            if (bucket != null) {
                bucket.moodSum += c.int("mood")
                bucket.moods++
            }
            null
        }

        val chart = ArrayList<ChartBucket>(buckets.size)
        var running = 0.0
        var bucketStart = from
        for (bucket in buckets.values) {
            val limit = when {
                days <= 30 -> bucketStart.plusDays(1)
                days <= 183 -> bucketStart.plusDays(7)
                days <= 1120 -> LocalDate.of(bucketStart.year, bucketStart.monthValue, 1).plusMonths(1)
                else -> LocalDate.of(bucketStart.year + 1, 1, 1)
            }
            val bucketEnd = limit.coerceAtMost(to.plusDays(1))
            running += savings(
                midnight(bucketStart),
                min(midnight(bucketEnd), min(end, now)),
                now,
            ).netMoney
            chart += bucket.toChart(
                money = max(0.0, running),
                mood = if (bucket.moods > 0) bucket.moodSum / bucket.moods else null,
                intensity = if (bucket.rated > 0) bucket.intensitySum / bucket.rated else null,
            )
            bucketStart = limit
        }

        fun top(counts: Map<String, Int>, limit: Int = 12): List<NameCount> =
            counts.entries.sortedByDescending { it.value }.take(limit).map { NameCount(it.key, it.value) }

        val methods = methodCounts.entries.sortedByDescending { it.value }.map {
            NameCount(it.key, it.value, methodWins[it.key] ?: 0)
        }
        val triggers = top(triggersCounts, 3)
        val hours = top(hoursCounts, 3)
        val highlight = methods.firstOrNull { it.count >= 3 && it.wins > 0 }
        val insight = highlight?.let {
            "使用${it.name}的 ${it.count} 次记录里，有 ${it.wins} 次没有吸烟。"
        } ?: "想抽烟时，可以喝几口水，或离开让你想抽烟的环境。"
        val ov = overview(now)
        return RangeStats(
            days = days,
            from = from.toString(),
            to = to.toString(),
            moneySaved = saved.moneySaved,
            cigarettesAvoided = saved.cigarettesAvoided,
            checked = n,
            good = good,
            smokedDays = n - good,
            missing = days - n,
            successRate = if (n > 0) 100.0 * good / n else 0.0,
            coverage = 100.0 * n / days,
            mood = checkRow.third,
            breaths = breath.first,
            breathSeconds = breath.second,
            newBadges = newBadges,
            totalCravings = cravingTotal,
            resistedCount = resisted,
            known = known,
            resistRate = if (known > 0) 100.0 * resisted / known else 0.0,
            smokedCount = smokedTotal,
            chart = chart,
            topTriggers = triggers,
            methods = methods,
            hours = hours,
            longestStreak = ov.longestStreak,
            monthSuccessRate = ov.monthSuccessRate,
            insight = insight,
        )
    }

    private fun parseTags(raw: String): List<String> {
        if (raw.isBlank()) return emptyList()
        return runCatching {
            val arr = JSONArray(raw)
            (0 until arr.length()).mapNotNull { i -> arr.optString(i).takeIf { it.isNotBlank() } }
        }.getOrDefault(emptyList())
    }

    private data class ProfileRow(
        val effectiveTs: Long,
        val dailyCigarettes: Double,
        val pricePerPack: Double,
        val cigarettesPerPack: Double,
    )

    private data class SessionRow(val id: Long, val startTs: Long, val endTs: Long?)

    private data class MutableBucket(
        val id: String,
        val label: String,
        var count: Int = 0,
        var smoked: Int = 0,
        var moodSum: Double = 0.0,
        var moods: Int = 0,
        var intensitySum: Double = 0.0,
        var rated: Int = 0,
    ) {
        fun toChart(money: Double, mood: Double?, intensity: Double?): ChartBucket = ChartBucket(
            date = id,
            label = label,
            count = count,
            smoked = smoked,
            mood = mood,
            intensity = intensity,
            rated = rated,
            moods = moods,
            money = money,
        )
    }
}

private fun android.database.Cursor.doubleValueCompat(column: String): Double {
    val index = getColumnIndexOrThrow(column)
    return if (isNull(index)) 0.0 else getDouble(index)
}
