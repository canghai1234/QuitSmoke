package com.quitsmook.app.widget

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.quitsmook.app.data.QuitRepository

/** Local-only widget actions. No activity is started and no network is possible. */
class WidgetActionReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val pending = goAsync()
        try {
            val repo = QuitRepository(context)
            when (intent.action) {
                ACTION_QUICK_CHECKIN -> {
                    val today = repo.today().toString()
                    if (repo.getCheckin(today) == null) repo.quickCheckin()
                }
                ACTION_REFRESH -> Unit
            }
            WidgetUpdater.updateAll(context)
        } finally {
            pending.finish()
        }
    }

    companion object {
        const val ACTION_QUICK_CHECKIN = "com.quitsmook.app.widget.QUICK_CHECKIN"
        const val ACTION_REFRESH = "com.quitsmook.app.widget.REFRESH"
    }
}
