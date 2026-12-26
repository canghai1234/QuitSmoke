package com.quitsmook.app.widget

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import java.time.LocalDate
import java.time.ZoneId

/**
 * One local, inexact alarm at the next local midnight refreshes every widget
 * that is visible today. No exact-alarm permission is required. Widgets also
 * refresh on app data changes, widget interaction and the system's periodic
 * AppWidget update.
 */
object WidgetRefreshScheduler {
    const val ACTION = "com.quitsmook.app.widget.MIDNIGHT_REFRESH"
    private const val REQUEST_CODE = 0x51A7
    private const val SLACK_MILLIS = 1500L

    fun schedule(context: Context, anchor: Long = 0) {
        runCatching {
            val alarm = context.getSystemService(AlarmManager::class.java) ?: return
            val intent = Intent(context, WidgetMidnightReceiver::class.java).setAction(ACTION)
            val pending = PendingIntent.getBroadcast(
                context,
                REQUEST_CODE,
                intent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
            )
            val zone = ZoneId.systemDefault()
            val nextMidnight = LocalDate.now(zone).plusDays(1).atStartOfDay(zone).toInstant().toEpochMilli() + SLACK_MILLIS
            val now = System.currentTimeMillis()
            val base = anchor*1000
            val day = 86400000L
            val nextDay = when {
                anchor <= 0L -> nextMidnight
                base > now -> now + ((base-now-1)%day)+1
                else -> now + day - (now-base)%day
            }
            val milestone = com.quitsmook.app.data.CoastContent.get(context).timeline
                .firstOrNull { base + it.start*1000 > now }?.let { base + it.start*1000 } ?: nextMidnight
            alarm.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, minOf(nextMidnight,nextDay+SLACK_MILLIS,milestone+SLACK_MILLIS),pending)
        }
    }
}

class WidgetMidnightReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent?) {
        if (intent?.action != WidgetRefreshScheduler.ACTION) return
        WidgetUpdater.updateAll(context)
    }
}
