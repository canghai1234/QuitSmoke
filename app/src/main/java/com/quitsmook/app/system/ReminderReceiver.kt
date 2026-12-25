package com.quitsmook.app.system

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.quitsmook.app.data.QuitRepository

class ReminderReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent?) {
        // Always compute and arm the next occurrence first.
        ReminderScheduler.schedule(context)
        val repository = QuitRepository(context)
        runCatching {
            ReminderScheduler.notifyNow(context, repository.reminderData())
        }
    }
}
