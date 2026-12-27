package com.quitsmook.app.data

import android.content.ContentValues
import android.content.Context
import android.database.Cursor
import android.database.sqlite.SQLiteDatabase
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.time.DayOfWeek
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.format.DateTimeParseException
import java.util.Locale
import kotlin.math.ceil
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToLong

/**
 * Local, offline repository. It keeps the v1 SQLite schema and JSON snapshot
 * format of the Qt application so existing backups can be restored directly.
 */
class QuitRepository(context: Context) {
    private val appContext = context.applicationContext
    private val helper = QuitDatabase(appContext)
    private val db: SQLiteDatabase get() = helper.writableDatabase
    private val engine = StatsEngine(helper)
    private val zone: ZoneId get() = ZoneId.systemDefault()

    private var milestoneCache: List<MilestoneDef>? = null
    private var badgeCache: List<BadgeDef>? = null

    fun nowSec(): Long = System.currentTimeMillis() / 1000L

    fun today(now: Long = nowSec()): LocalDate =
        Instant.ofEpochSecond(now).atZone(zone).toLocalDate()

    fun dateAt(ts: Long): String = Instant.ofEpochSecond(ts).atZone(zone).toLocalDate().toString()

    fun parseTime(date: String, time: String): Long? = try {
        val d = LocalDate.parse(date)
        val t = LocalTime.parse(time, DateTimeFormatter.ofPattern("HH:mm", Locale.US))
        d.atTime(t).atZone(zone).toEpochSecond()
    } catch (_: DateTimeParseException) {
        null
    }

    fun midnight(date: LocalDate): Long = date.atStartOfDay(zone).toEpochSecond()

    fun endOfDay(date: LocalDate): Long = date.plusDays(1).atStartOfDay(zone).toEpochSecond() - 1

    fun readPrefs(): Map<String, String> {
        val out = LinkedHashMap(QuitDatabase.DEFAULTS)
        db.rawQuery("SELECT key,value FROM settings", null).use { cursor ->
            while (cursor.moveToNext()) out[cursor.getString(0)] = cursor.getString(1).orEmpty()
        }
        return out
    }

    private fun putSetting(key: String, value: String) {
        db.execSQL(
            "INSERT OR REPLACE INTO settings(key,value) VALUES(?,?)",
            arrayOf(key, value),
        )
    }

    private fun <T> transaction(block: () -> T): T {
        val database = db
        database.beginTransaction()
        try {
            val result = block()
            database.setTransactionSuccessful()
            return result
        } finally {
            database.endTransaction()
        }
    }

    private fun fail(message: String): Nothing = throw IllegalArgumentException(message)

    private fun result(block: () -> Unit): Result<Unit> = try {
        block()
        Result.success(Unit)
    } catch (error: Exception) {
        Result.failure(IllegalArgumentException(error.message ?: "未保存，请稍后重试"))
    }

    private fun asLong(value: Any?, fallback: Long): Long = when (value) {
        is Long -> value
        is Int -> value.toLong()
        is Double -> value.toLong()
        is String -> value.toLongOrNull() ?: fallback
        else -> fallback
    }

    private fun asInt(value: Any?, fallback: Int): Int = asLong(value, fallback.toLong()).toInt()

    private fun asDouble(value: Any?, fallback: Double): Double = when (value) {
        is Double -> value
        is Float -> value.toDouble()
        is Int -> value.toDouble()
        is Long -> value.toDouble()
        is String -> value.toDoubleOrNull() ?: fallback
        else -> fallback
    }

    // ---------------------------------------------------------------------
    // Snapshot, milestones and badges
    // ---------------------------------------------------------------------

    fun loadSnapshot(now: Long = nowSec()): AppSnapshot {
        val prefs = readPrefs()
        val activeCount = db.longValue("SELECT COUNT(*) FROM quit_sessions WHERE end_ts IS NULL")
        val ready = prefs["onboardingCompleted"] == "1" && activeCount > 0
        if (!ready) {
            return AppSnapshot(
                prefs = prefs,
                ready = false,
                updatedAt = now,
            )
        }
        val start = prefs["quitDateTime"]?.toLongOrNull() ?: 0L
        if (start > 0 && now >= start) {
            db.execSQL("UPDATE quit_sessions SET status='active' WHERE status='planned' AND end_ts IS NULL")
        }
        val overview = engine.overview(now)
        val elapsed = if (overview.anchor > 0) max(0L, now - overview.anchor) else 0L
        val milestones = milestones(elapsed)
        val (badges, fresh) = evaluateBadges(overview, prefs, elapsed, now)
        return AppSnapshot(
            prefs = prefs,
            ready = true,
            overview = overview,
            milestones = milestones,
            badges = badges,
            updatedAt = now,
            freshBadges = fresh,
            latestCraving = db.longValue("SELECT COALESCE(MAX(ts),0) FROM cravings WHERE session_id=?", arrayOf(overview.sessionId)),
        )
    }

    private fun milestoneDefs(): List<MilestoneDef> = milestoneCache ?: run {
        val parsed = runCatching {
            val array = JSONArray(appContext.assets.open("milestones.json").bufferedReader().use { it.readText() })
            (0 until array.length()).map { i ->
                val o = array.getJSONObject(i)
                MilestoneDef(
                    id = o.optString("id"),
                    durationMinutes = o.optLong("durationMinutes"),
                    durationText = o.optString("durationText"),
                    title = o.optString("title"),
                    description = o.optString("description"),
                )
            }
        }.getOrNull().orEmpty()
        (if (parsed.isEmpty()) MILESTONE_FALLBACK else parsed).also { milestoneCache = it }
    }

    fun milestones(elapsedSeconds: Long): List<MilestoneStatus> {
        var locked = false
        return milestoneDefs().map { def ->
            val target = def.durationMinutes * 60L
            val progress = if (target > 0) {
                (elapsedSeconds.toDouble() / target.toDouble()).coerceIn(0.0, 1.0)
            } else 0.0
            val current = !locked && elapsedSeconds < target
            if (current) locked = true
            MilestoneStatus(
                def = def,
                targetSeconds = target,
                progress = progress.toFloat(),
                percent = (progress * 100).toInt(),
                achieved = elapsedSeconds >= target,
                current = current,
                remainingSeconds = max(0L, target - elapsedSeconds),
            )
        }
    }

    private fun badgeDefs(): List<BadgeDef> = badgeCache ?: run {
        val parsed = runCatching {
            val array = JSONArray(appContext.assets.open("badges.json").bufferedReader().use { it.readText() })
            (0 until array.length()).map { i ->
                val o = array.getJSONObject(i)
                BadgeDef(
                    id = o.optString("id"),
                    category = o.optString("category"),
                    key = o.optString("key"),
                    threshold = o.optLong("threshold"),
                    title = o.optString("title"),
                    description = o.optString("description"),
                )
            }
        }.getOrNull().orEmpty()
        parsed.also { badgeCache = it }
    }

    private fun anniversarySeconds(startTs: Long, years: Int): Long {
        if (startTs <= 0) return 0L
        return try {
            Instant.ofEpochSecond(startTs).atZone(zone).plusYears(years.toLong()).toEpochSecond() - startTs
        } catch (_: Exception) {
            0L
        }
    }

    private fun badgeActual(key: String, overview: Overview, prefs: Map<String, String>): Double =
        when (key) {
            "elapsed" -> (if (overview.anchor > 0) overview.savedAt - overview.anchor else 0L).coerceAtLeast(0L).toDouble()
            "resistedCount" -> overview.resistedCount.toDouble()
            "longestStreak" -> overview.longestStreak.toDouble()
            "moneySaved" -> overview.moneySaved
            "cigarettesAvoided" -> overview.cigarettesAvoided.toDouble()
            "breathSeconds" -> overview.breathSeconds.toDouble()
            "reason" -> if (!prefs["personalMotivation"].orEmpty().isBlank() ||
                !prefs["quitReasons"].orEmpty().isBlank()
            ) 1.0 else 0.0
            "reward" -> db.longValue("SELECT COUNT(*) FROM goals WHERE status='done'").toDouble()
            "restart" -> if (overview.anchor > 0 && overview.savedAt - overview.anchor >= 604800 &&
                overview.totalSessions > 1
            ) 1.0 else 0.0
            else -> 0.0
        }

    private fun evaluateBadges(
        overview: Overview,
        prefs: Map<String, String>,
        elapsed: Long,
        now: Long,
    ): Pair<List<BadgeStatus>, List<BadgeStatus>> {
        val unlocked = HashMap<String, Long>()
        db.rowList("SELECT id,unlocked_at FROM badges") { cursor ->
            unlocked[cursor.text("id")] = cursor.long("unlocked_at")
        }.forEach { /* mapped into unlocked above */ }
        val freshIds = HashSet<String>()
        val all = badgeDefs().map { def ->
            val target = when {
                def.threshold < 0 -> anniversarySeconds(overview.anchor, (-def.threshold).toInt())
                else -> def.threshold
            }
            val actual = badgeActual(def.key, overview, prefs)
            val reached = overview.start <= now && target > 0 && actual >= target
            var wasUnlocked = unlocked.containsKey(def.id)
            if (reached && !wasUnlocked) {
                db.insertWithOnConflict(
                    "badges",
                    null,
                    ContentValues().apply {
                        put("id", def.id)
                        put("unlocked_at", now)
                    },
                    SQLiteDatabase.CONFLICT_IGNORE,
                )
                wasUnlocked = true
                unlocked[def.id] = now
                freshIds.add(def.id)
            }
            val status = BadgeStatus(
                def = def,
                target = target,
                actual = actual,
                unlocked = wasUnlocked,
                progress = if (wasUnlocked) 1f else (actual / max(1.0, target.toDouble())).coerceIn(0.0, 1.0).toFloat(),
                earnedAt = unlocked[def.id] ?: 0L,
                unlockedAt = unlocked[def.id]?.let { dateAt(it) }.orEmpty(),
            )
            status
        }
        return all to all.filter { it.def.id in freshIds }
    }

    // ---------------------------------------------------------------------
    // Onboarding and settings
    // ---------------------------------------------------------------------

    fun completeOnboarding(data: Map<String, Any?>): Result<Unit> = result {
        val prefs = readPrefs()
        if (prefs["onboardingCompleted"] == "1") fail("已创建计划")
        val now = nowSec()
        val start = asLong(data["quitDateTime"], now)
        val daily = asInt(data["dailyCigarettes"], 20)
        val perPack = asInt(data["cigarettesPerPack"], 20)
        val price = asDouble(data["pricePerPack"], 25.0)
        validateProfile(start, now, daily, perPack, price)
        val cents = (price * 100.0).roundToLong()
        transaction {
            db.execSQL(
                "INSERT INTO quit_sessions(start_ts,status,created_at) VALUES(?,?,?)",
                arrayOf(start, if (start > now) "planned" else "active", now),
            )
            putSetting("onboardingCompleted", "1")
            putSetting("estimateEnabled", if (data["estimateEnabled"] == false) "0" else "1")
            putSetting("quitDateTime", start.toString())
            putSetting("dailyCigarettes", daily.toString())
            putSetting("cigarettesPerPack", perPack.toString())
            putSetting("pricePerPack", String.format(Locale.US, "%.2f", price))
            putSetting("themeMode", "system")
            putSetting("theme", "light")
            putSetting("smokingYears", data["smokingYears"]?.toString().orEmpty())
            putSetting("personalMotivation", data["personalMotivation"]?.toString().orEmpty())
            putSetting("quitReasons", data["quitReasons"]?.toString().orEmpty())
            db.execSQL(
                "INSERT OR REPLACE INTO smoking_profiles(effective_ts,daily_cigarettes,price_per_pack," +
                    "cigarettes_per_pack) VALUES(?,?,?,?)",
                arrayOf(start, daily, cents, perPack),
            )
        }
    }

    private fun validateProfile(start: Long, now: Long, daily: Int, perPack: Int, price: Double) {
        if (daily !in 1..500 || perPack !in 1..500 || !price.isFinite() || price < 0 || price > 1_000_000) {
            fail("支数应为 1 至 500 的整数，价格须在 0 至 100 万元之间")
        }
        if (start < 1 || start > now + 10L * 365L * 86400L + 3L * 86400L) {
            fail("请检查戒烟日期与时间")
        }
    }

    fun saveSettings(data: Map<String, Any?>): Result<Unit> = result {
        val prefs = readPrefs()
        if (prefs["onboardingCompleted"] != "1") fail("请先创建戒烟计划")
        val now = nowSec()
        val oldStart = prefs["quitDateTime"]?.toLongOrNull() ?: 0L
        val newStart = if (data.containsKey("quitDateTime")) asLong(data["quitDateTime"], oldStart) else oldStart
        val daily = asInt(data["dailyCigarettes"], prefs["dailyCigarettes"]?.toIntOrNull() ?: 20)
        val perPack = asInt(data["cigarettesPerPack"], prefs["cigarettesPerPack"]?.toIntOrNull() ?: 20)
        val price = asDouble(data["pricePerPack"], prefs["pricePerPack"]?.toDoubleOrNull() ?: 25.0)
        validateProfile(newStart, now, daily, perPack, price)
        if (data.containsKey("reminderTime")) {
            val t = data["reminderTime"]?.toString().orEmpty()
            if (runCatching { LocalTime.parse(t, DateTimeFormatter.ofPattern("HH:mm", Locale.US)) }.isFailure) {
                fail("时间请使用 HH:mm")
            }
        }
        if (data.containsKey("theme") && data["theme"] !in listOf("dark", "light")) fail("主题无效")
        if (data.containsKey("themeMode") && data["themeMode"] !in listOf("system", "light", "dark")) fail("主题无效")
        val moved = newStart != oldStart
        if (moved) {
            val maxEnd = db.longValue("SELECT COALESCE(MAX(end_ts),0) FROM quit_sessions WHERE end_ts IS NOT NULL")
            if (newStart < maxEnd) fail("起点不能与历史计划重叠")
            if (oldStart <= now && newStart > now) fail("已开始的计划不能改到未来")
            val currentSession = db.longValue(
                "SELECT COALESCE(id,0) FROM quit_sessions WHERE end_ts IS NULL ORDER BY id DESC LIMIT 1",
            )
            val logsBefore = db.longValue(
                "SELECT COUNT(*) FROM smoking_logs WHERE session_id=? AND ts<?",
                arrayOf(currentSession, newStart),
            )
            if (logsBefore > 0) fail("新起点会跳过本次吸烟记录。如需重新计时，请在设置中开启新计划")
        }
        val cents = (price * 100.0).roundToLong()
        val oldCents = ((prefs["pricePerPack"]?.toDoubleOrNull() ?: 25.0) * 100.0).roundToLong()
        val firstEstimate = prefs["estimateEnabled"] == "0" && data["estimateEnabled"] == true
        val profileChanged = firstEstimate || daily != (prefs["dailyCigarettes"]?.toIntOrNull() ?: 20) ||
            perPack != (prefs["cigarettesPerPack"]?.toIntOrNull() ?: 20) || cents != oldCents

        transaction {
            if (moved) {
                if (oldStart > now) db.execSQL("DELETE FROM smoking_profiles WHERE effective_ts>?", arrayOf(now))
                db.execSQL(
                    "UPDATE quit_sessions SET start_ts=?,status=? WHERE end_ts IS NULL",
                    arrayOf(newStart, if (newStart > now) "planned" else "active"),
                )
                putSetting("quitDateTime", newStart.toString())
            }
            if (firstEstimate) {
                db.delete("smoking_profiles", null, null)
                putSetting("estimateEnabled", "1")
            }
            if (profileChanged || moved) {
                if (oldStart > now && !moved) {
                    db.execSQL("DELETE FROM smoking_profiles WHERE effective_ts>?", arrayOf(now))
                }
                val earliest = db.longValue("SELECT COALESCE(MIN(effective_ts),0) FROM smoking_profiles")
                val effective = when {
                    firstEstimate -> db.longValue("SELECT MIN(start_ts) FROM quit_sessions")
                    newStart > now -> newStart
                    moved && earliest > 0 && newStart < earliest -> newStart
                    else -> now + 1
                }
                db.execSQL(
                    "INSERT OR REPLACE INTO smoking_profiles(effective_ts,daily_cigarettes,price_per_pack," +
                        "cigarettes_per_pack) VALUES(?,?,?,?)",
                    arrayOf(effective, daily, cents, perPack),
                )
                putSetting("dailyCigarettes", daily.toString())
                putSetting("cigarettesPerPack", perPack.toString())
                putSetting("pricePerPack", String.format(Locale.US, "%.2f", price))
            }
            val fields = listOf(
                "theme", "themeMode", "personalMotivation", "quitReasons", "smokingYears",
                "widgetPrivacy", "widgetTheme", "widgetMoney", "widgetCount", "widgetButtons",
                "widgetOpacity", "animationEnabled", "reminderTime", "reminderEnabled",
                "reminderText", "reminderPrivate", "vibrationEnabled", "breathingMode",
                "reminderDays", "quietStart", "quietEnd", "notifyProgress", "notifyWeekly", "notifyGoals", "notifyStage", "eventsOnly",
            )
            for (key in fields) {
                if (data.containsKey(key)) putSetting(key, data[key]?.toString().orEmpty())
            }
            if (data.containsKey("themeMode")) {
                putSetting("theme", if (data["themeMode"] == "dark") "dark" else "light")
            }
        }
    }

    fun restartQuitSession(startTs: Long): Result<Unit> = result {
        val prefs = readPrefs()
        val oldStart = prefs["quitDateTime"]?.toLongOrNull() ?: 0L
        val now = nowSec()
        if (prefs["onboardingCompleted"] != "1" || oldStart <= 0) fail("尚未创建戒烟计划")
        val current = db.rowOne("SELECT id,start_ts,status FROM quit_sessions WHERE end_ts IS NULL ORDER BY id DESC LIMIT 1") {
            Triple(it.long("id"), it.long("start_ts"), it.text("status"))
        } ?: fail("没有正在进行的计划")
        val oldId = current.first
        val attemptStart = current.second
        val planned = current.third == "planned" || attemptStart > now
        if (startTs <= 0 || startTs > now) fail("新的开始时间不能晚于现在")
        if (planned && startTs < now - 120) fail("准备中的计划只可从现在开始；不能回填到过去的日期")
        if (!planned && startTs < attemptStart) fail("新的开始时间不能早于当前这次尝试的起点")
        val lastEndedAt = db.longValue(
            "SELECT COALESCE(MAX(end_ts),0) FROM quit_sessions WHERE id<>? AND end_ts IS NOT NULL",
            arrayOf(oldId),
        )
        if (startTs < lastEndedAt) fail("新的开始时间会与更早的计划重叠，请选择一个更晚的时间")
        transaction {
            if (planned) {
                // A not-yet-started plan is cancelled, never left overlapping.
                db.execSQL(
                    "UPDATE quit_sessions SET end_ts=start_ts,status='ended',end_reason=? WHERE id=?",
                    arrayOf("重新开始（取消准备计划）", oldId),
                )
            } else {
                db.execSQL(
                    "UPDATE quit_sessions SET end_ts=?,status='ended',end_reason=? WHERE id=?",
                    arrayOf(startTs, "重新开始", oldId),
                )
            }
            val newId = db.insertOrThrow(
                "quit_sessions",
                null,
                ContentValues().apply {
                    put("start_ts", startTs)
                    put("status", "active")
                    put("created_at", now)
                    put("end_reason", "重新开始")
                },
            )
            if (!planned) {
                // Records at/after the new start belong to the new attempt.
                // Without this reassignment the new attempt would be empty
                // while old logs kept anchoring the finished attempt.
                db.execSQL("UPDATE smoking_logs SET session_id=? WHERE session_id=? AND ts>=?", arrayOf(newId, oldId, startTs))
                db.execSQL("UPDATE cravings SET session_id=? WHERE session_id=? AND ts>=?", arrayOf(newId, oldId, startTs))
                db.execSQL("UPDATE breathing_sessions SET session_id=? WHERE session_id=? AND start_ts>=?", arrayOf(newId, oldId, startTs))
                val startDate = Instant.ofEpochSecond(startTs).atZone(zone).toLocalDate().toString()
                db.execSQL("UPDATE checkins SET session_id=? WHERE session_id=? AND date>=?", arrayOf(newId, oldId, startDate))
            }
            putSetting("quitDateTime", startTs.toString())
        }
    }

    fun getQuitSessions(): List<SessionItem> = db.rowList("SELECT * FROM quit_sessions ORDER BY id DESC") { c ->
        SessionItem(
            id = c.long("id"),
            startTs = c.long("start_ts"),
            endTs = c.optLong("end_ts"),
            status = c.text("status"),
            endReason = c.optText("end_reason"),
            note = c.optText("note"),
        )
    }

    // ---------------------------------------------------------------------
    // Cravings and breathing
    // ---------------------------------------------------------------------

    private fun sessionFor(stamp: Long): Long? = db.rowOne(
        "SELECT id FROM quit_sessions WHERE start_ts<=? AND (end_ts IS NULL OR end_ts>=?) " +
            "ORDER BY id DESC LIMIT 1",
        arrayOf(stamp, stamp),
    ) { it.long("id") }

    private fun tagsJson(values: List<String>): String {
        val array = JSONArray()
        values.map { it.trim() }.filter { it.isNotEmpty() }.distinct().forEach(array::put)
        return array.toString()
    }

    private fun parseTags(raw: String): List<String> = runCatching {
        val arr = JSONArray(raw)
        (0 until arr.length()).mapNotNull { i -> arr.optString(i).takeIf { it.isNotBlank() } }
    }.getOrDefault(emptyList())

    private fun CravingItem.toValues(): ContentValues = ContentValues().apply {
        if (intensity == null) putNull("intensity") else put("intensity", intensity)
        if (intensityAfter == null) putNull("intensity_after") else put("intensity_after", intensityAfter)
        put("triggers", tagsJson(triggers))
        put("coping", tagsJson(coping))
        if (resisted == null || resisted < 0) putNull("resisted") else put("resisted", resisted)
        put("duration_sec", durationSec)
        if (mood == null) putNull("mood") else put("mood", mood)
        put("source", source)
        put("note", note)
        put("updated_at", updatedAt)
    }

    fun saveCraving(draft: CravingDraft): Result<Long> {
        return try {
            val id = recordCraving(draft)
            if (draft.mainScene != null || draft.todayCount != null) {
                saveCravingExtras(id, draft.mainScene, draft.todayCount)
            }
            Result.success(id)
        } catch (error: Exception) {
            Result.failure(IllegalArgumentException(error.message ?: "烟瘾记录未保存"))
        }
    }

    private fun readCravingExtras(): JSONObject = runCatching {
        JSONObject(readPrefs()["cravingExtras"].orEmpty().ifBlank { "{}" })
    }.getOrElse { JSONObject() }

    private fun saveCravingExtras(id: Long, mainScene: String?, todayCount: Int?) {
        val extras = readCravingExtras()
        val o = JSONObject()
        o.put("mainScene", mainScene?.takeIf { it.isNotBlank() } ?: JSONObject.NULL)
        if (todayCount == null) o.put("todayCount", JSONObject.NULL) else o.put("todayCount", todayCount)
        extras.put(id.toString(), o)
        putSetting("cravingExtras", extras.toString())
    }

    private fun removeCravingExtras(id: Long) {
        val extras = readCravingExtras()
        if (extras.has(id.toString())) {
            extras.remove(id.toString())
            putSetting("cravingExtras", extras.toString())
        }
    }

    private fun recordCraving(draft: CravingDraft): Long {
        val prefs = readPrefs()
        if (prefs["onboardingCompleted"] != "1") fail("请先完成引导")
        val now = nowSec()
        val ts = draft.ts
        if (ts < 1 || ts > now) fail("记录时间无效")
        val edit = draft.id > 0
        var date = dateAt(ts)
        var oldDate: String? = null
        if (edit) {
            val prev = db.rowOne("SELECT ts,local_date FROM cravings WHERE id=?", arrayOf(draft.id)) {
                it.long("ts") to it.text("local_date")
            } ?: fail("找不到这条记录")
            if (prev.first == ts) date = prev.second
            oldDate = db.rowOne("SELECT local_date FROM smoking_logs WHERE craving_id=?", arrayOf(draft.id)) {
                it.text("local_date")
            }
        }
        val resisted = draft.resisted?.takeIf { it >= 0 }
        if (resisted == 0 && draft.count !in 1..500) fail("请填写实际吸烟支数")
        if (draft.intensity != null && draft.intensity !in 1..5) fail("烟瘾强度应为 1 至 5")
        if (draft.intensityAfter != null && draft.intensityAfter !in 1..5) fail("强度应为 1 至 5")
        val sessionId = sessionFor(ts)
        return transaction {
            val id: Long
            if (edit) {
                val values = ContentValues().apply {
                    if (sessionId == null) putNull("session_id") else put("session_id", sessionId)
                    put("ts", ts)
                    put("local_date", date)
                    if (draft.intensity == null) putNull("intensity") else put("intensity", draft.intensity)
                    if (draft.intensityAfter == null) putNull("intensity_after") else put("intensity_after", draft.intensityAfter)
                    put("triggers", tagsJson(draft.triggers))
                    put("coping", tagsJson(draft.coping))
                    if (resisted == null) putNull("resisted") else put("resisted", resisted)
                    put("duration_sec", draft.durationSec.coerceAtLeast(0))
                    if (draft.mood == null) putNull("mood") else put("mood", draft.mood)
                    put("source", draft.source)
                    put("note", draft.note)
                    put("updated_at", now)
                }
                db.update("cravings", values, "id=?", arrayOf(draft.id.toString()))
                db.delete("smoking_logs", "craving_id=?", arrayOf(draft.id.toString()))
                id = draft.id
            } else {
                val values = ContentValues().apply {
                    if (sessionId == null) putNull("session_id") else put("session_id", sessionId)
                    put("ts", ts)
                    put("local_date", date)
                    if (draft.intensity == null) putNull("intensity") else put("intensity", draft.intensity)
                    if (draft.intensityAfter == null) putNull("intensity_after") else put("intensity_after", draft.intensityAfter)
                    put("triggers", tagsJson(draft.triggers))
                    put("coping", tagsJson(draft.coping))
                    if (resisted == null) putNull("resisted") else put("resisted", resisted)
                    put("duration_sec", draft.durationSec.coerceAtLeast(0))
                    if (draft.mood == null) putNull("mood") else put("mood", draft.mood)
                    put("source", draft.source)
                    put("note", draft.note)
                    put("updated_at", now)
                }
                id = db.insertOrThrow("cravings", null, values)
            }
            if (resisted == 0) {
                db.execSQL(
                    "INSERT INTO smoking_logs(session_id,craving_id,ts,local_date,count,source,created_at) " +
                        "VALUES(?,?,?,?,?,'craving',?)",
                    arrayOf(sessionId, id, ts, date, draft.count, now),
                )
                db.execSQL(
                    "UPDATE checkins SET smoked=1,updated_at=? WHERE date=?",
                    arrayOf(now, date),
                )
            }
            if (oldDate != null) {
                val remaining = db.longValue("SELECT COUNT(*) FROM smoking_logs WHERE local_date=?", arrayOf(oldDate))
                if (remaining == 0L) db.execSQL("UPDATE checkins SET smoked=0 WHERE date=?", arrayOf(oldDate))
            }
            if (!edit && draft.breathingSince > 0) {
                db.execSQL(
                    "UPDATE breathing_sessions SET craving_id=? WHERE start_ts>=? AND craving_id IS NULL",
                    arrayOf(id, draft.breathingSince),
                )
            }
            id
        }
    }

    fun deleteCraving(id: Long): Result<Unit> = result {
        transaction {
            val date = db.rowOne("SELECT local_date FROM smoking_logs WHERE craving_id=?", arrayOf(id)) {
                it.text("local_date")
            }
            db.delete("smoking_logs", "craving_id=?", arrayOf(id.toString()))
            if (date != null) {
                val remaining = db.longValue("SELECT COUNT(*) FROM smoking_logs WHERE local_date=?", arrayOf(date))
                if (remaining == 0L) db.execSQL("UPDATE checkins SET smoked=0 WHERE date=?", arrayOf(date))
            }
            val removed = db.delete("cravings", "id=?", arrayOf(id.toString()))
            if (removed == 0) fail("找不到这条记录")
            removeCravingExtras(id)
        }
    }

    fun coastWeek(today: LocalDate): CoastWeek {
        val from = today.minusDays(6)
        val start = db.longValue("SELECT COALESCE(MIN(start_ts),0) FROM quit_sessions")
        val first = if (start > 0) LocalDate.parse(dateAt(start)) else today.plusDays(1)
        val rows = db.rowList(
            "SELECT date AS day, smoked AS n FROM checkins WHERE date BETWEEN ? AND ? " +
                "UNION ALL SELECT local_date, SUM(count) FROM smoking_logs " +
                "WHERE local_date BETWEEN ? AND ? GROUP BY local_date",
            arrayOf(from.toString(), today.toString(), from.toString(), today.toString())
        ) { it.text("day") to it.int("n") }.toMap()
        val wins = getWinsByDay(today)
        return CoastWeek(List(7) { index ->
            val day = from.plusDays(index.toLong())
            CoastDay(day, day >= first, rows[day.toString()], wins[index])
        })
    }

    fun getWinsByDay(today: LocalDate): List<Int> {
        val from = today.minusDays(6)
        val wins = db.rowList("SELECT local_date,COUNT(*) AS n FROM cravings WHERE resisted=1 AND local_date>=? AND local_date<=? GROUP BY local_date",
            arrayOf(from.toString(),today.toString())) { it.text("local_date") to it.int("n") }.toMap()
        return List(7) { wins[from.plusDays(it.toLong()).toString()] ?: 0 }
    }

    fun getCravings(limit: Int = 500): List<CravingItem> {
        val extras = readCravingExtras()
        return db.rowList(
            "SELECT c.*, l.count AS count FROM cravings c LEFT JOIN smoking_logs l ON l.craving_id=c.id " +
                "ORDER BY c.ts DESC,c.id DESC LIMIT ?",
            arrayOf(limit),
        ) { c ->
            val id = c.long("id")
            val e = extras.optJSONObject(id.toString())
            CravingItem(
            id = c.long("id"),
            sessionId = c.optLong("session_id"),
            ts = c.long("ts"),
            date = c.text("local_date"),
            intensity = c.optInt("intensity"),
            intensityAfter = c.optInt("intensity_after"),
            triggers = parseTags(c.text("triggers")),
            coping = parseTags(c.text("coping")),
            resisted = c.optInt("resisted"),
            durationSec = c.int("duration_sec"),
            mood = c.optInt("mood"),
            source = c.text("source"),
            note = c.text("note"),
                updatedAt = c.long("updated_at"),
                count = c.optInt("count"),
                mainScene = e?.optString("mainScene")?.takeIf { it.isNotBlank() && it != "null" },
                todayCount = if (e != null && e.has("todayCount") && !e.isNull("todayCount")) e.optInt("todayCount") else null,
            )
        }
    }

    fun saveBreathingSession(
        startTs: Long,
        durationSec: Int,
        cycleCount: Int,
        mode: String,
        cravingId: Long? = null,
    ): Result<Long> {
        return try {
            if (durationSec < 1) fail("练习时间太短")
            val id = transaction {
                db.insertOrThrow(
                    "breathing_sessions",
                    null,
                    ContentValues().apply {
                        val sessionId = sessionFor(startTs)
                        if (sessionId == null) putNull("session_id") else put("session_id", sessionId)
                        if (cravingId == null) putNull("craving_id") else put("craving_id", cravingId)
                        put("start_ts", startTs)
                        put("duration_sec", durationSec)
                        put("cycle_count", cycleCount.coerceAtLeast(0))
                        put("mode", mode)
                        put("completed", if (cycleCount > 0) 1 else 0)
                    },
                )
            }
            Result.success(id)
        } catch (error: Exception) {
            Result.failure(IllegalArgumentException(error.message ?: "呼吸练习未保存"))
        }
    }

    // ---------------------------------------------------------------------
    // Check-ins and diary
    // ---------------------------------------------------------------------

    private fun countLogs(date: String): Int =
        db.longValue("SELECT COALESCE(SUM(count),0) FROM smoking_logs WHERE local_date=?", arrayOf(date)).toInt()

    fun getCheckin(date: String): Checkin? {
        val row = db.rowOne("SELECT * FROM checkins WHERE date=?", arrayOf(date)) { c ->
            Checkin(
                date = c.text("date"),
                sessionId = c.optLong("session_id"),
                smoked = c.int("smoked") != 0,
                mood = c.optInt("mood"),
                cravingLevel = c.optInt("craving_level"),
                note = c.text("note"),
                createdAt = c.long("created_at"),
                updatedAt = c.long("updated_at"),
            )
        }
        val count = countLogs(date)
        if (row == null && count == 0) return null
        val base = row ?: Checkin(
            date = date,
            sessionId = sessionFor(midnight(LocalDate.parse(date))),
            smoked = count > 0,
            mood = null,
            cravingLevel = null,
            note = "",
            createdAt = 0,
            updatedAt = 0,
        )
        return base.copy(count = count, smoked = if (count > 0) true else base.smoked)
    }

    // Keep just the affected day's editable rows. Never restore a whole database
    // to undo one tap, and never roll a newer edit back over an older one.
    private data class DayRows(val checkins: List<ContentValues>, val logs: List<ContentValues>)
    private fun dayRows(date: String): DayRows {
        fun rows(sql: String) = db.rowList(sql, arrayOf(date)) { cursor ->
            ContentValues().also { android.database.DatabaseUtils.cursorRowToContentValues(cursor, it) }
        }
        return DayRows(rows("SELECT * FROM checkins WHERE date=?"),
            rows("SELECT * FROM smoking_logs WHERE local_date=? ORDER BY id"))
    }

    data class Change(val craving: Long?, val undo: () -> Result<Unit>)

    fun recordDay(date: String, count: Int?, time: Long? = null, draft: CravingDraft? = null,
                  expected: Checkin? = getCheckin(date), note: String? = null): Result<Change> = runCatching {
        transaction {
            val before = dayRows(date)
            val old = getCheckin(date)
            if (old != expected) fail("当天记录已变化，请重新打开确认")
            val active = db.longValue("SELECT id FROM quit_sessions WHERE end_ts IS NULL ORDER BY id DESC LIMIT 1")
            if (date > today().toString() || date < dateAt(db.longValue("SELECT MIN(start_ts) FROM quit_sessions"))) fail("日期不在计划内")
            if (time != null && (dateAt(time) != date || time > nowSec() || sessionFor(time) == null)) fail("请选择计划开始后、现在以前的时间")
            val earned = db.rowList("SELECT id FROM badges") { it.text("id") }.toSet()
            val cravingId = if (draft != null) {
                if (dateAt(draft.ts) != date || draft.id != 0L || sessionFor(draft.ts) == null) fail("请核对记录时间")
                if (draft.resisted == 0 && (old?.count ?: 0) + draft.count > 500) fail("当天总数超出上限")
                val id = saveCraving(draft).getOrThrow()
                if (draft.resisted == 0 && (old == null || old.createdAt == 0L)) {
                    db.execSQL("INSERT OR IGNORE INTO checkins(date,session_id,smoked,created_at,updated_at) VALUES(?,?,1,?,?)",
                        arrayOf(date, sessionFor(draft.ts), nowSec(), nowSec()))
                }
                id
            } else {
                if (count == null) deleteCheckin(date).getOrThrow()
                else saveCheckin(date, count > 0, count, old?.mood, old?.cravingLevel, note ?: old?.note.orEmpty(), time).getOrThrow()
                null
            }
            val after = dayRows(date)
            val timestamp = nowSec()
            val extras = readCravingExtras()
            Change(cravingId) {
                result {
                    transaction {
                        if (nowSec() !in timestamp..(timestamp + 7) || dayRows(date) != after ||
                            db.longValue("SELECT id FROM quit_sessions WHERE end_ts IS NULL ORDER BY id DESC LIMIT 1") != active)
                            fail("记录已变化，请在日历核对")
                        if (cravingId != null) {
                            if (db.longValue("SELECT updated_at FROM cravings WHERE id=?", arrayOf(cravingId)) > timestamp ||
                                readCravingExtras().optString(cravingId.toString()) != extras.optString(cravingId.toString()))
                                fail("烟瘾记录已更新")
                            deleteCraving(cravingId).getOrThrow()
                        }
                        db.delete("checkins", "date=?", arrayOf(date))
                        before.checkins.forEach { db.insertOrThrow("checkins", null, it) }
                        db.delete("smoking_logs", "local_date=? AND source='checkin'", arrayOf(date))
                        before.logs.filter { it.getAsString("source") == "checkin" }
                            .forEach { db.insertOrThrow("smoking_logs", null, it) }
                        val keys = if (draft != null) setOf("resistedCount", "moneySaved", "cigarettesAvoided")
                                   else setOf("longestStreak", "moneySaved", "cigarettesAvoided", "elapsed", "restart")
                        badgeDefs().filter { it.key in keys && it.id !in earned }.forEach {
                            db.delete("badges", "id=? AND unlocked_at>=?", arrayOf(it.id, timestamp.toString()))
                        }
                    }
                }
            }
        }
    }

    fun setScene(id: Long, scene: String): Result<Unit> = result {
        transaction {
            if (db.longValue("SELECT COUNT(*) FROM cravings WHERE id=?", arrayOf(id)) == 0L) fail("记录不存在")
            val extras = readCravingExtras().optJSONObject(id.toString())
            saveCravingExtras(id, scene, extras?.takeUnless { it.isNull("todayCount") }?.optInt("todayCount"))
        }
    }

    fun saveCheckin(
        date: String,
        smoked: Boolean,
        count: Int,
        mood: Int?,
        cravingLevel: Int?,
        note: String,
        eventTime: Long? = null,
    ): Result<Unit> = result {
        val day = today()
        val localDate = try {
            LocalDate.parse(date)
        } catch (_: Exception) {
            fail("只能记录今天或过去的日期")
        }
        val todayStr = day.toString()
        if (localDate > day || date.length != 10) fail("只能记录今天或过去的日期")
        val now = nowSec()
        val stamp = eventTime ?: if (date == todayStr) now else endOfDay(localDate)
        val sessionId = sessionFor(stamp)
        val total = if (smoked) count else 0
        if (smoked && total !in 1..500) fail("请填写当天吸烟总支数")
        if (mood != null && mood !in 1..5) fail("心情应为 1 至 5")
        if (cravingLevel != null && cravingLevel !in 1..5) fail("烟瘾强度应为 1 至 5")
        transaction {
            val recorded = db.longValue(
                "SELECT COALESCE(SUM(count),0) FROM smoking_logs WHERE local_date=? AND source!='checkin'",
                arrayOf(date),
            ).toInt()
            if (total < recorded) fail("烟瘾记录中已有 $recorded 支，请先核对烟瘾记录")
            val delta = total - countLogs(date)
            if (delta > 0) {
                db.execSQL(
                    "INSERT INTO smoking_logs(session_id,craving_id,ts,local_date,count,source,created_at) " +
                        "VALUES(?,NULL,?,?,?,'checkin',?)",
                    arrayOf(sessionId, stamp, date, delta, now),
                )
            } else if (delta < 0) {
                var remaining = -delta
                val entries = db.rowList("SELECT id,count FROM smoking_logs WHERE local_date=? AND source='checkin' ORDER BY ts DESC,id DESC",
                    arrayOf(date)) { it.long("id") to it.int("count") }
                for ((id, amount) in entries) {
                    if (remaining == 0) break
                    if (amount <= remaining) db.delete("smoking_logs", "id=?", arrayOf(id.toString()))
                    else db.execSQL("UPDATE smoking_logs SET count=count-? WHERE id=?", arrayOf(remaining, id))
                    remaining -= minOf(remaining, amount)
                }
            }
            val createdAt = db.rowOne("SELECT created_at FROM checkins WHERE date=?", arrayOf(date)) {
                it.long("created_at")
            } ?: now
            db.execSQL(
                "INSERT OR REPLACE INTO checkins(date,session_id,smoked,mood,craving_level,note,created_at,updated_at) " +
                    "VALUES(?,?,?,?,?,?,?,?)",
                arrayOf<Any?>(date, sessionId, if (smoked) 1 else 0, mood, cravingLevel, note, createdAt, now),
            )
        }
    }

    fun quickCheckin(): Result<Unit> {
        val day = today().toString()
        if (getCheckin(day) != null) return Result.failure(IllegalArgumentException("已有记录，请在足迹页核对后编辑"))
        return saveCheckin(day, false, 0, null, null, "")
    }

    fun deleteCheckin(date: String): Result<Unit> = result {
        transaction {
            db.delete("smoking_logs", "local_date=? AND source='checkin'", arrayOf(date))
            db.delete("checkins", "date=?", arrayOf(date))
        }
    }

    fun getMonthCheckins(year: Int, month: Int): List<Checkin> {
        val start = LocalDate.of(year, month, 1)
        val end = start.plusMonths(1)
        return db.rowList(
            "SELECT * FROM checkins WHERE date>=? AND date<? ORDER BY date",
            arrayOf(start.toString(), end.toString()),
        ) { c ->
            Checkin(
                date = c.text("date"),
                sessionId = c.optLong("session_id"),
                smoked = c.int("smoked") != 0,
                mood = c.optInt("mood"),
                cravingLevel = c.optInt("craving_level"),
                note = c.text("note"),
                createdAt = c.long("created_at"),
                updatedAt = c.long("updated_at"),
            )
        }
    }

    fun searchDiary(keyword: String, limit: Int = 400): List<Checkin> = db.rowList(
        "SELECT * FROM checkins WHERE COALESCE(note,'')!='' AND instr(COALESCE(note,''),?)>0 " +
            "ORDER BY date DESC LIMIT ?",
        arrayOf(keyword.trim(), limit),
    ) { c ->
        Checkin(
            date = c.text("date"),
            sessionId = c.optLong("session_id"),
            smoked = c.int("smoked") != 0,
            mood = c.optInt("mood"),
            cravingLevel = c.optInt("craving_level"),
            note = c.text("note"),
            createdAt = c.long("created_at"),
            updatedAt = c.long("updated_at"),
        )
    }

    fun getDayDetail(date: String): DayDetail {
        val d = runCatching { LocalDate.parse(date) }.getOrNull()
            ?: return DayDetail(date, null, emptyList(), emptyList(), emptyList())
        val start = midnight(d)
        val end = midnight(d.plusDays(1))
        return DayDetail(
            date = date,
            checkin = getCheckin(date),
            cravings = db.rowList(
                "SELECT c.*, l.count AS count FROM cravings c LEFT JOIN smoking_logs l ON l.craving_id=c.id " +
                    "WHERE c.local_date=? ORDER BY c.ts DESC",
                arrayOf(date),
            ) { c ->
                CravingItem(
                    id = c.long("id"),
                    sessionId = c.optLong("session_id"),
                    ts = c.long("ts"),
                    date = c.text("local_date"),
                    intensity = c.optInt("intensity"),
                    intensityAfter = c.optInt("intensity_after"),
                    triggers = parseTags(c.text("triggers")),
                    coping = parseTags(c.text("coping")),
                    resisted = c.optInt("resisted"),
                    durationSec = c.int("duration_sec"),
                    mood = c.optInt("mood"),
                    source = c.text("source"),
                    note = c.text("note"),
                    updatedAt = c.long("updated_at"),
                    count = c.optInt("count"),
                )
            },
            breathing = db.rowList(
                "SELECT * FROM breathing_sessions WHERE start_ts>=? AND start_ts<? ORDER BY start_ts DESC",
                arrayOf(start, end),
            ) { c ->
                BreathingItem(
                    id = c.long("id"),
                    sessionId = c.optLong("session_id"),
                    cravingId = c.optLong("craving_id"),
                    startTs = c.long("start_ts"),
                    durationSec = c.int("duration_sec"),
                    cycleCount = c.int("cycle_count"),
                    mode = c.text("mode"),
                    completed = c.int("completed") != 0,
                )
            },
            badges = db.rowList(
                "SELECT id,unlocked_at FROM badges WHERE unlocked_at>=? AND unlocked_at<?",
                arrayOf(start, end),
            ) { UnlockedBadge(it.text("id"), it.long("unlocked_at")) },
        )
    }

    // ---------------------------------------------------------------------
    // Health and goals
    // ---------------------------------------------------------------------

    fun saveHealthRecord(
        date: String,
        breathing: Int?,
        sleep: Int?,
        energy: Int?,
        exercise: Int?,
        cough: Int?,
        taste: Int?,
        note: String,
    ): Result<Unit> = result {
        val d = runCatching { LocalDate.parse(date) }.getOrNull() ?: fail("日期无效")
        if (d > today()) fail("日期无效")
        val values = listOf(breathing, sleep, energy, exercise, cough, taste)
        if (values.any { it != null && it !in 1..5 }) fail("感受评分应为 1 至 5")
        val now = nowSec()
        transaction {
            val created = db.rowOne("SELECT created_at FROM health_records WHERE date=?", arrayOf(date)) {
                it.long("created_at")
            } ?: now
            db.execSQL(
                "INSERT OR REPLACE INTO health_records(date,breathing,sleep,energy,exercise,cough,taste,note," +
                    "created_at,updated_at) VALUES(?,?,?,?,?,?,?,?,?,?)",
                arrayOf<Any?>(date, breathing, sleep, energy, exercise, cough, taste, note, created, now),
            )
        }
    }

    fun getHealthRecords(days: Int = 120): List<HealthRecord> {
        val from = today().minusDays((days - 1).coerceAtLeast(0).toLong()).toString()
        return db.rowList("SELECT * FROM health_records WHERE date>=? ORDER BY date DESC", arrayOf(from)) { c ->
            HealthRecord(
                date = c.text("date"),
                breathing = c.optInt("breathing"),
                sleep = c.optInt("sleep"),
                energy = c.optInt("energy"),
                exercise = c.optInt("exercise"),
                cough = c.optInt("cough"),
                taste = c.optInt("taste"),
                note = c.text("note"),
                createdAt = c.long("created_at"),
                updatedAt = c.long("updated_at"),
            )
        }
    }

    fun getGoals(now: Long = nowSec()): List<GoalItem> {
        val overview = engine.overview(now)
        var remaining = overview.moneySaved
        val dailySaving = overview.dailySaving
        return db.rowList("SELECT * FROM goals ORDER BY status DESC,priority ASC,id ASC") { c ->
            val id = c.long("id")
            val title = c.text("title")
            val icon = c.text("icon")
            val cents = c.long("target_amount")
            val target = cents / 100.0
            val status = c.text("status")
            val done = status == "done"
            val saved = if (done) target else max(0.0, min(target, remaining))
            remaining -= target
            GoalItem(
                id = id,
                title = title,
                icon = icon,
                targetAmountCents = cents,
                priority = c.int("priority"),
                status = status,
                createdAt = c.long("created_at"),
                completedAt = c.optLong("completed_at"),
                note = c.optText("note").orEmpty(),
                amount = target,
                saved = saved,
                progress = if (target > 0) (saved / target).toFloat().coerceIn(0f, 1f) else 0f,
                daysNeeded = when {
                    done -> 0
                    dailySaving > 0 -> ceil(max(0.0, -remaining) / dailySaving).toInt()
                    else -> -1
                },
            )
        }
    }

    fun saveGoal(id: Long, title: String, icon: String, amount: Double, priority: Int, note: String): Result<Unit> = result {
        val trimmed = title.trim()
        if (trimmed.isEmpty() || !amount.isFinite() || amount < 0.01 || amount > 1e8) fail("请输入心愿和有效金额")
        val cents = (amount * 100.0).roundToLong()
        transaction {
            if (id > 0) {
                val values = ContentValues().apply {
                    put("title", trimmed)
                    put("icon", icon)
                    put("target_amount", cents)
                    put("priority", priority.coerceAtLeast(0))
                    put("note", note)
                }
                val changed = db.update("goals", values, "id=? AND status='active'", arrayOf(id.toString()))
                if (changed == 0) fail("找不到这个心愿")
            } else {
                db.insertOrThrow(
                    "goals",
                    null,
                    ContentValues().apply {
                        put("title", trimmed)
                        put("icon", icon)
                        put("target_amount", cents)
                        put("priority", priority.coerceAtLeast(0))
                        put("note", note)
                        put("status", "active")
                        put("created_at", nowSec())
                    },
                )
            }
        }
    }

    fun completeGoal(id: Long): Result<Unit> = result {
        val goal = getGoals().firstOrNull { it.id == id } ?: fail("找不到这个心愿")
        if (goal.isDone || goal.progress < 1f) fail("还没达到目标金额")
        db.execSQL(
            "UPDATE goals SET status='done',completed_at=? WHERE id=?",
            arrayOf(nowSec(), id),
        )
    }

    fun deleteGoal(id: Long): Result<Unit> = result {
        val removed = db.delete("goals", "id=? AND status='active'", arrayOf(id.toString()))
        if (removed == 0) fail("只能移除尚未完成的心愿")
    }

    // ---------------------------------------------------------------------
    // Reports
    // ---------------------------------------------------------------------

    fun getStats(days: Int, now: Long = nowSec()): RangeStats {
        if (days !in 1..73050) return RangeStats()
        val d = today(now)
        return engine.range(d.minusDays((days - 1).toLong()), d, now)
    }

    fun getStatsRange(from: String, to: String, now: Long = nowSec()): RangeStats? {
        val f = runCatching { LocalDate.parse(from) }.getOrNull() ?: return null
        val t = runCatching { LocalDate.parse(to) }.getOrNull() ?: return null
        if (f > t) return null
        return engine.range(f, t, now)
    }

    fun getWeeklyReport(date: String, now: Long = nowSec()): RangeStats? {
        val anchor = runCatching { LocalDate.parse(date) }.getOrNull() ?: return null
        val start = anchor.minusDays((anchor.dayOfWeek.value - 1).toLong())
        val end = minOf(start.plusDays(6), today(now))
        return engine.range(start, end, now)
    }

    fun getMonthlyReport(year: Int, month: Int, now: Long = nowSec()): RangeStats? {
        if (month !in 1..12) return null
        val start = LocalDate.of(year, month, 1)
        val end = minOf(start.withDayOfMonth(start.lengthOfMonth()), today(now))
        if (start > end) return RangeStats()
        return engine.range(start, end, now)
    }

    fun getAnnualReport(year: Int, now: Long = nowSec()): RangeStats? {
        if (year !in 1900..2200) return null
        val start = LocalDate.of(year, 1, 1)
        val end = minOf(LocalDate.of(year, 12, 31), today(now))
        if (start > end) return RangeStats()
        return engine.range(start, end, now)
    }

    // ---------------------------------------------------------------------
    // Backup, restore and reset
    // ---------------------------------------------------------------------

    private fun backupRoot(now: Long): LinkedHashMap<String, Any?> {
        val data = LinkedHashMap<String, Any?>()
        for (table in QuitDatabase.TABLES) {
            data[table] = db.rawQuery("SELECT * FROM $table ORDER BY rowid", null).use { cursor ->
                val records = ArrayList<LinkedHashMap<String, Any?>>()
                while (cursor.moveToNext()) {
                    val row = LinkedHashMap<String, Any?>()
                    for (i in 0 until cursor.columnCount) {
                        val key = cursor.getColumnName(i)
                        row[key] = when (cursor.getType(i)) {
                            Cursor.FIELD_TYPE_NULL -> null
                            Cursor.FIELD_TYPE_INTEGER -> cursor.getLong(i)
                            Cursor.FIELD_TYPE_FLOAT -> cursor.getDouble(i)
                            Cursor.FIELD_TYPE_STRING -> cursor.getString(i)
                            else -> fail("不支持的字段类型")
                        }
                    }
                    records.add(row)
                }
                records
            }
        }
        val digest = BackupCodec.sha256Hex(BackupCodec.canonical(data))
        return linkedMapOf(
            "app" to "QuitSmook",
            "version" to 1L,
            "schema" to 1L,
            "created" to now,
            "data" to data,
            "sha256" to digest,
        )
    }

    fun exportBackupJson(now: Long = nowSec()): String = BackupCodec.canonical(backupRoot(now))

    private fun snapshotDir(): File = File(appContext.filesDir, "snapshots").apply { mkdirs() }

    fun listSnapshots(): List<File> =
        snapshotDir().listFiles { file -> file.isFile && file.name.startsWith("QuitSmook_") && file.name.endsWith(".json") }
            ?.sortedByDescending { it.lastModified() } ?: emptyList()

    fun createSnapshot(now: Long = nowSec()): File? = runCatching {
        val stamp = DateTimeFormatter.ofPattern("yyyy-MM-dd_HHmmss_SSS", Locale.US)
            .format(Instant.ofEpochMilli(now * 1000L).atZone(zone))
        val file = File(snapshotDir(), "QuitSmook_$stamp.json")
        file.writeText(exportBackupJson(now), Charsets.UTF_8)
        listSnapshots().drop(5).forEach { it.delete() }
        file
    }.getOrNull()

    fun createWeeklySnapshotIfNeeded(now: Long = nowSec()) {
        val prefs = readPrefs()
        if (prefs["onboardingCompleted"] != "1") return
        val latest = listSnapshots().firstOrNull()
        if (latest != null && now * 1000L - latest.lastModified() < 7L * 86400L * 1000L) return
        createSnapshot(now)
    }

    private fun jsonValue(value: Any?): Any? = when (value) {
        null, JSONObject.NULL -> null
        is JSONObject -> value.keys().asSequence().associateWith { jsonValue(value.get(it)) }
        is JSONArray -> (0 until value.length()).map { jsonValue(value.get(it)) }
        is Number -> {
            val d = value.toDouble()
            if (d.isFinite() && d == d.toLong().toDouble()) value.toLong() else d
        }
        else -> value
    }

    fun importBackup(raw: String): Result<Unit> = result {
        if (raw.toByteArray(Charsets.UTF_8).size > 128 * 1024 * 1024) fail("无法读取文件或超过 128 MB")
        val root = try {
            JSONObject(raw)
        } catch (_: Exception) {
            fail("备份文件不是有效的 JSON")
        }
        if (root.optString("app") != "QuitSmook" || root.optInt("version") != 1 || root.optInt("schema") != 1) {
            fail("备份版本或完整性校验失败，原始数据未变动")
        }
        val dataObj = root.optJSONObject("data") ?: fail("备份版本或完整性校验失败，原始数据未变动")
        if (dataObj.length() != QuitDatabase.TABLES.size) fail("备份缺少必要的数据表")
        val converted = linkedMapOf<String, Any?>()
        for (table in QuitDatabase.TABLES) {
            if (!dataObj.has(table) || dataObj.optJSONArray(table) == null) fail("备份缺少 $table")
            converted[table] = jsonValue(dataObj.getJSONArray(table))
        }
        val expected = BackupCodec.sha256Hex(BackupCodec.canonical(converted))
        if (root.optString("sha256").lowercase(Locale.US) != expected) {
            fail("备份版本或完整性校验失败，原始数据未变动")
        }
        createSnapshot() ?: fail("无法创建导入前快照，原始数据未变动")
        try {
            transaction {
                for (table in QuitDatabase.TABLES.reversed()) db.execSQL("DELETE FROM $table")
                runCatching { db.execSQL("DELETE FROM sqlite_sequence") }
                for (table in QuitDatabase.TABLES) {
                    @Suppress("UNCHECKED_CAST")
                    val records = converted[table] as? List<Map<String, Any?>> ?: fail("备份缺少 $table")
                    val columns = db.rowList("PRAGMA table_info($table)") { it.text("name") }
                    for (record in records) {
                        if (record.size != columns.size) fail("记录字段数量异常")
                        val values = ContentValues()
                        for (column in columns) {
                            if (!record.containsKey(column)) fail("无效字段 $column")
                            val value = record[column]
                            if ((column == "date" || column == "local_date") && value != null) {
                                val date = value.toString()
                                if (date.length != 10 || runCatching { LocalDate.parse(date) }.isFailure) fail("无效日期")
                            }
                            if ((column == "triggers" || column == "coping") && value != null) {
                                if (runCatching { JSONArray(value.toString()) }.isFailure) fail("标签损坏")
                            }
                            when (value) {
                                null -> values.putNull(column)
                                is Long -> values.put(column, value)
                                is Int -> values.put(column, value.toLong())
                                is Double -> {
                                    if (!value.isFinite() || kotlin.math.abs(value) > 9e15 ||
                                        value != kotlin.math.floor(value)
                                    ) fail("数值错误")
                                    values.put(column, value.toLong())
                                }
                                else -> values.put(column, value.toString())
                            }
                        }
                        try {
                            db.insertOrThrow(table, null, values)
                        } catch (_: Exception) {
                            fail("备份数据不满足完整性约束")
                        }
                    }
                }
                val current = readPrefs()
                val d = current["dailyCigarettes"]?.toIntOrNull() ?: 0
                val per = current["cigarettesPerPack"]?.toIntOrNull() ?: 0
                val price = current["pricePerPack"]?.toDoubleOrNull() ?: -1.0
                if (d !in 1..500 || per !in 1..500 || price < 0) fail("备份中的设置无效")
                if (current["onboardingCompleted"] == "1") {
                    val active = db.longValue("SELECT COUNT(*) FROM quit_sessions WHERE end_ts IS NULL")
                    val activeStart = db.longValue("SELECT start_ts FROM quit_sessions WHERE end_ts IS NULL ORDER BY id DESC LIMIT 1")
                    if (active != 1L || activeStart != (current["quitDateTime"]?.toLongOrNull() ?: 0L) ||
                        db.longValue("SELECT COUNT(*) FROM smoking_profiles") == 0L
                    ) fail("缺少完整的戒烟计划")
                }
            }
        } catch (error: Exception) {
            fail(error.message ?: "备份恢复失败，原始数据未变动")
        }
    }

    fun resetAll(): Result<Unit> = result {
        transaction {
            for (table in QuitDatabase.TABLES.reversed()) db.execSQL("DELETE FROM $table")
            runCatching { db.execSQL("DELETE FROM sqlite_sequence") }
            for ((key, value) in QuitDatabase.DEFAULTS) putSetting(key, value)
        }
        listSnapshots().forEach { it.delete() }
    }

    fun getDatabaseInfo(): DatabaseInfo {
        fun count(table: String): Int = db.longValue("SELECT COUNT(*) FROM $table").toInt()
        return DatabaseInfo(
            checkins = count("checkins"),
            cravings = count("cravings"),
            breathingSessions = count("breathing_sessions"),
            goals = count("goals"),
            healthRecords = count("health_records"),
            badges = count("badges"),
            snapshots = listSnapshots().map { it.name },
        )
    }

    // ---------------------------------------------------------------------
    // v3.2 local extras (stored in the existing settings table so the
    // legacy JSON backup keeps carrying them without a schema change)
    // ---------------------------------------------------------------------

    fun v3Get(key: String, fallback: String = ""): String = readPrefs()[key] ?: fallback

    fun v3Put(key: String, value: String): Result<Unit> = result { putSetting(key, value) }

    fun setBreathingEnabled(enabled: Boolean): Result<Unit> =
        result { putSetting("breathingEnabled", if (enabled) "1" else "0") }

    /**
     * Growth never decreases on a slip. Peak is based on the larger of the
     * lifetime recorded smoke-free days and the current uninterrupted clock;
     * the largest value ever reached is persisted.
     */
    fun updateGrowthPeak(now: Long = nowSec()): Int {
        val prefs = readPrefs()
        val old = prefs["growthPeakDays"]?.toIntOrNull()?.coerceAtLeast(0) ?: 0
        val ov = engine.overview(now)
        val elapsedDays = if (ov.anchor > 0 && now > ov.anchor) ((now - ov.anchor) / 86400L).toInt() else 0
        val achieved = maxOf(old, ov.totalDays, elapsedDays, 0)
        if (achieved != old) putSetting("growthPeakDays", achieved.toString())
        return achieved
    }

    fun daySmokingTotal(date: String): Int = countLogs(date)

    /** Cigarettes recorded from smoking events; daily check-in can only raise the total above this. */
    fun dayLockedSmoking(date: String): Int = db.longValue(
        "SELECT COALESCE(SUM(count),0) FROM smoking_logs WHERE local_date=? AND source!='checkin'",
        arrayOf(date),
    ).toInt()

    fun setCurrentGoal(id: Long): Result<Unit> = result {
        val goal = getGoals().firstOrNull { it.id == id } ?: fail("找不到这个心愿")
        if (goal.isDone) fail("这个心愿已经完成了")
        transaction {
            db.execSQL("UPDATE goals SET priority=1 WHERE status='active'")
            db.execSQL("UPDATE goals SET priority=0 WHERE id=? AND status='active'", arrayOf(id))
        }
    }

    fun hasActivePlan(): Boolean {
        val prefs = readPrefs()
        return prefs["onboardingCompleted"] == "1" &&
            db.longValue("SELECT COUNT(*) FROM quit_sessions WHERE end_ts IS NULL") > 0
    }

    fun reminderNextWeekday(date: LocalDate, weekdays: String): Boolean {
        if (weekdays.isBlank()) return true
        val names = "日一二三四五六"
        val dayChar = names[date.dayOfWeek.value % 7]
        return weekdays.contains(dayChar)
    }

    /**
     * Data needed by the notification receiver. Kept synchronous and small.
     */
    fun reminderData(now: Long = nowSec()): ReminderData {
        val prefs = readPrefs()
        val active = prefs["onboardingCompleted"] == "1" && hasActivePlan()
        val ov = if (active) engine.overview(now) else Overview()
        val todayStr = today(now).toString()
        val checked = active && getCheckin(todayStr) != null
        return ReminderData(prefs, active, ov, todayStr, checked)
    }
}

data class ReminderData(
    val prefs: Map<String, String>,
    val active: Boolean,
    val overview: Overview,
    val today: String,
    val checked: Boolean,
)
