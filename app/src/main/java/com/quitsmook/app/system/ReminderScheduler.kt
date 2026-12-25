package com.quitsmook.app.system

import android.Manifest
import android.app.AlarmManager
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import com.quitsmook.app.MainActivity
import com.quitsmook.app.R
import com.quitsmook.app.data.QuitRepository
import com.quitsmook.app.data.growthStageFor
import java.time.DayOfWeek
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import java.time.ZonedDateTime
import java.time.format.DateTimeFormatter
import java.util.Locale

object ReminderScheduler {
    const val CHANNEL_ID = "daily"
    const val NOTIFICATION_ID = 104
    const val REQUEST_CODE = 104
    private const val PREFS = "reminder_state"
    private const val KEY_LAST = "last_notified_date"

    private val timeFormatter = DateTimeFormatter.ofPattern("HH:mm", Locale.US)

    fun ensureChannel(context: Context) {
        val manager = context.getSystemService(NotificationManager::class.java)
        val channel = NotificationChannel(
            CHANNEL_ID,
            context.getString(R.string.notification_channel_name),
            NotificationManager.IMPORTANCE_DEFAULT,
        ).apply {
            description = context.getString(R.string.notification_channel_description)
            setShowBadge(true)
        }
        manager.createNotificationChannel(channel)
    }

    fun enabledDay(day: DayOfWeek, weekdays: String): Boolean {
        if (weekdays.isBlank()) return true
        val names = "日一二三四五六"
        return weekdays.contains(names[day.value % 7])
    }

    private fun minutes(time: String, fallback: Int): Int {
        val parsed = runCatching { LocalTime.parse(time, timeFormatter) }.getOrNull() ?: return fallback
        return parsed.hour * 60 + parsed.minute
    }

    private fun pendingIntent(context: Context): PendingIntent {
        val flags = PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        return PendingIntent.getBroadcast(
            context,
            REQUEST_CODE,
            Intent(context, ReminderReceiver::class.java),
            flags,
        )
    }

    fun schedule(context: Context) {
        ensureChannel(context)
        val alarm = context.getSystemService(AlarmManager::class.java)
        val pending = pendingIntent(context)
        alarm.cancel(pending)
        val prefs = QuitRepository(context).readPrefs()
        if (prefs["onboardingCompleted"] != "1" || prefs["reminderEnabled"] != "1") return
        val time = prefs["reminderTime"].orEmpty().ifBlank { "20:00" }
        val localTime = runCatching { LocalTime.parse(time, timeFormatter) }.getOrNull() ?: return
        val weekdays = prefs["reminderDays"].orEmpty()
        val zone = ZoneId.systemDefault()
        var next = ZonedDateTime.now(zone).withHour(localTime.hour).withMinute(localTime.minute)
            .withSecond(0).withNano(0)
        if (!next.isAfter(ZonedDateTime.now(zone))) next = next.plusDays(1)
        var guard = 0
        while (!enabledDay(next.dayOfWeek, weekdays) && guard < 8) {
            next = next.plusDays(1)
            guard++
        }
        if (guard >= 8) return
        alarm.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, next.toInstant().toEpochMilli(), pending)
    }

    fun notifyNow(context: Context, data: com.quitsmook.app.data.ReminderData, nowMillis: Long = System.currentTimeMillis()) {
        val prefs = data.prefs
        if (!data.active || prefs["reminderEnabled"] != "1") return
        val zone = ZoneId.systemDefault()
        val nowTime = Instant.ofEpochMilli(nowMillis).atZone(zone)
        if (!enabledDay(nowTime.dayOfWeek, prefs["reminderDays"].orEmpty())) return
        val minute = nowTime.hour * 60 + nowTime.minute
        val quietStart = minutes(prefs["quietStart"].orEmpty().ifBlank { "22:00" }, 22 * 60)
        val quietEnd = minutes(prefs["quietEnd"].orEmpty().ifBlank { "08:00" }, 8 * 60)
        val quiet = if (quietStart < quietEnd) minute in quietStart until quietEnd
        else if (quietStart > quietEnd) minute >= quietStart || minute < quietEnd else false
        if (quiet) return
        if (Build.VERSION.SDK_INT >= 33 &&
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) return
        val lastNotified = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getString(KEY_LAST, null)
        if (lastNotified == data.today) return

        var title = "QuitSmoke"
        var message = prefs["reminderText"].orEmpty().ifBlank { "今天过得怎么样？" }
        var route = "home"
        var eventTitle: String? = null
        var eventMessage: String? = null
        var eventRoute: String? = null
        val privacy = prefs["reminderPrivate"] != "0"
        val ov = data.overview

        if (prefs["notifyWeekly"] == "1" && nowTime.dayOfWeek == DayOfWeek.SUNDAY) {
            eventTitle = "一周回顾"
            eventMessage = "这一周的记录已经可以回顾了。"
            eventRoute = "journal"
        }
        if (prefs["notifyProgress"] == "1" && ov.anchor > 0) {
            val elapsed = (ov.savedAt - ov.anchor).coerceAtLeast(0)
            val days = (elapsed / 86400).toInt()
            if (days in listOf(1, 3, 7, 14, 30, 60, 90, 100, 180, 270, 500, 1000)) {
                eventTitle = "无烟里程碑"
                eventMessage = "无烟 $days 天，给自己一点肯定吧。"
                eventRoute = "home"
            }
            val anchor = Instant.ofEpochSecond(ov.anchor).atZone(zone)
            var years = nowTime.year - anchor.year
            var anniversary = anchor.plusYears(years.toLong())
            if (anniversary.isAfter(nowTime)) {
                years -= 1
                anniversary = anchor.plusYears(years.toLong())
            }
            if (years > 0 && anniversary.month == nowTime.month && anniversary.dayOfMonth == nowTime.dayOfMonth) {
                eventTitle = "无烟周年"
                eventMessage = "今天是无烟 $years 周年，回看一路走来的进步。"
                eventRoute = "home"
            }
        }
        if (prefs["notifyGoals"] == "1") {
            val goals = QuitRepository(context).getGoals()
            var budget = 0.0
            var targetId: Long? = null
            for (goal in goals) {
                budget += goal.amount
                if (!goal.isDone) {
                    targetId = goal.id
                    break
                }
            }
            if (targetId != null && ov.moneySaved >= budget) {
                eventTitle = "心愿近了"
                eventMessage = "预计节省已经达到心愿金额。"
                eventRoute = "goals"
            }
        }

        // Stage celebration is opt-in and merges into the same single daily
        // notification. The first enabled run records the current stage as
        // the baseline instead of announcing old progress.
        if (prefs["notifyStage"] == "1") {
            val repo = QuitRepository(context)
            val stage = growthStageFor(repo.updateGrowthPeak(nowMillis / 1000L))
            val lastIndex = repo.v3Get("stageLastNotified", "").toIntOrNull()
            if (lastIndex == null) {
                repo.v3Put("stageLastNotified", stage.index.toString())
            } else if (stage.index > lastIndex) {
                eventTitle = "成长新阶段"
                eventMessage = "你走到了「${stage.name}」。这只是给自己的肯定，不是健康评分。"
                eventRoute = "change"
                repo.v3Put("stageLastNotified", stage.index.toString())
            }
        }

        val hasEvent = eventTitle != null
        // The ordinary daily nudge is skipped once today is recorded. An
        // explicitly enabled event is allowed on a recorded day, but the
        // daily KEY_LAST guard above still limits everything to one per day.
        if (data.checked && !hasEvent) return
        if (hasEvent) {
            title = eventTitle!!
            message = eventMessage!!
            route = eventRoute!!
        }

        val finalTitle = if (privacy) "每日提醒" else title
        val finalText = if (privacy) "今天过得怎么样？" else message
        val flags = PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        val open = PendingIntent.getActivity(
            context,
            route.hashCode(),
            Intent(context, MainActivity::class.java).apply {
                this.flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
                putExtra("route", route)
            },
            flags,
        )
        val notification = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle(finalTitle)
            .setContentText(finalText)
            .setStyle(NotificationCompat.BigTextStyle().bigText(finalText))
            .setAutoCancel(true)
            .setVisibility(NotificationCompat.VISIBILITY_PRIVATE)
            .setContentIntent(open)
            .setPriority(NotificationCompat.PRIORITY_DEFAULT)
            .build()
        context.getSystemService(NotificationManager::class.java).notify(NOTIFICATION_ID, notification)
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit()
            .putString(KEY_LAST, data.today).apply()
    }

    fun cancel(context: Context) {
        context.getSystemService(AlarmManager::class.java).cancel(pendingIntent(context))
        context.getSystemService(NotificationManager::class.java).cancel(NOTIFICATION_ID)
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().remove(KEY_LAST).apply()
    }
}
