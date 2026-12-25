package com.quitsmook.app

import android.app.Application
import com.quitsmook.app.system.ReminderScheduler

class QuitSmokeApp : Application() {
    override fun onCreate() {
        super.onCreate()
        ReminderScheduler.ensureChannel(this)
    }
}
