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

    fun schedule(context: Context) {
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
            alarm.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, nextMidnight, pending)
        }
    }
}

class WidgetMidnightReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent?) {
        if (intent?.action != WidgetRefreshScheduler.ACTION) return
        WidgetUpdater.updateAll(context)
        WidgetRefreshScheduler.schedule(context)
    }
}
