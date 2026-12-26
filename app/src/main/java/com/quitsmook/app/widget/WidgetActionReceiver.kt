package com.quitsmook.app.widget

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import com.quitsmook.app.data.QuitRepository

class WidgetActionReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent?) {
        val app = context.applicationContext
        val repo = QuitRepository(app)
        when (intent?.action) {
            ACTION_QUICK_CHECKIN -> {
                val state = repo.loadSnapshot()
                if (state.ready && state.overview.start <= repo.nowSec()) {
                    repo.recordDay(repo.today().toString(),0,expected = null).onSuccess { change ->
                        latest = change
                        until = SystemClock.elapsedRealtime()+7000
                        Handler(Looper.getMainLooper()).postDelayed({
                            if (latest === change) {
                                latest = null
                                WidgetUpdater.updateAll(app)
                            }
                        },7100)
                    }
                }
            }
            ACTION_UNDO -> {
                pending()?.undo?.invoke()
                latest = null
            }
        }
        WidgetUpdater.updateAll(app)
    }

    companion object {
        const val ACTION_QUICK_CHECKIN = "com.quitsmook.app.widget.QUICK_CHECKIN"
        const val ACTION_UNDO = "com.quitsmook.app.widget.UNDO"
        const val ACTION_REFRESH = "com.quitsmook.app.widget.REFRESH"
        private var latest: QuitRepository.Change? = null
        private var until = 0L
        fun pending() = latest?.takeIf { SystemClock.elapsedRealtime() < until }
    }
}
