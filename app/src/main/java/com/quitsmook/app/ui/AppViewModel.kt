package com.quitsmook.app.ui

import android.app.Application
import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.AndroidViewModel
import com.quitsmook.app.data.AppSnapshot
import com.quitsmook.app.data.BadgeStatus
import com.quitsmook.app.data.CravingDraft
import com.quitsmook.app.data.QuitRepository
import com.quitsmook.app.system.ReminderScheduler
import com.quitsmook.app.widget.WidgetUpdater

class AppViewModel(application: Application) : AndroidViewModel(application) {
    val repository = QuitRepository(application)

    var snapshot by mutableStateOf(repository.loadSnapshot())
        private set

    var now by mutableLongStateOf(repository.nowSec())
        private set

    var dataRevision by mutableIntStateOf(0)
        private set

    var badgeToast by mutableStateOf<BadgeStatus?>(null)

    var pendingRoute by mutableStateOf<String?>(null)

    var growthPeakDays by mutableIntStateOf(0)
        private set

    val breathingEnabled: Boolean
        get() = snapshot.pref("breathingEnabled", "0") == "1"

    init {
        runCatching { repository.createWeeklySnapshotIfNeeded() }
        runCatching { growthPeakDays = repository.updateGrowthPeak(now) }
        runCatching { WidgetUpdater.updateAll(application, snapshot) }
        runCatching { ReminderScheduler.schedule(application) }
    }

    fun tick() {
        val current = repository.nowSec()
        now = current
        val old = snapshot.updatedAt
        val anchorNowReached = snapshot.overview.anchor > old && current >= snapshot.overview.anchor
        val dateChanged = repository.today(current) != repository.today(old)
        if (current - old >= 20L || anchorNowReached || dateChanged) refresh()
    }

    fun refresh(showBadgeToast: Boolean = true) {
        now = repository.nowSec()
        val previous = snapshot
        runCatching { growthPeakDays = repository.updateGrowthPeak(now) }
        val next = repository.loadSnapshot(now)
        if (showBadgeToast && previous.ready && next.ready && next.freshBadges.isNotEmpty()) {
            badgeToast = next.freshBadges.first()
        }
        snapshot = next
        dataRevision++
        runCatching { WidgetUpdater.updateAll(getApplication(), next) }
    }

    fun dismissBadgeToast() {
        badgeToast = null
    }

    private fun apply(result: Result<Unit>, rescheduleReminder: Boolean = false): Result<Unit> {
        if (result.isSuccess) {
            refresh()
            if (rescheduleReminder) ReminderScheduler.schedule(getApplication())
        }
        return result
    }

    fun completeOnboarding(data: Map<String, Any?>): Result<Unit> =
        apply(repository.completeOnboarding(data), rescheduleReminder = true)

    fun saveSettings(data: Map<String, Any?>): Result<Unit> =
        apply(repository.saveSettings(data), rescheduleReminder = true)

    fun setBreathingEnabled(enabled: Boolean): Result<Unit> =
        apply(repository.setBreathingEnabled(enabled))

    fun putExtra(key: String, value: String): Result<Unit> =
        apply(repository.v3Put(key, value))

    fun setDailyStepState(date: String, state: String): Result<Unit> =
        putExtra("dailyStep.$date", state)

    fun dailyStepState(date: String): String =
        repository.v3Get("dailyStep.$date")

    fun setCurrentGoal(id: Long): Result<Unit> = apply(repository.setCurrentGoal(id))

    fun restartQuitSession(startTs: Long): Result<Unit> = apply(repository.restartQuitSession(startTs))

    fun saveCraving(draft: CravingDraft): Result<Long> {
        val result = repository.saveCraving(draft)
        if (result.isSuccess) refresh()
        return result
    }

    fun deleteCraving(id: Long): Result<Unit> = apply(repository.deleteCraving(id))

    fun saveCheckin(
        date: String,
        smoked: Boolean,
        count: Int,
        mood: Int?,
        cravingLevel: Int?,
        note: String,
    ): Result<Unit> = apply(repository.saveCheckin(date, smoked, count, mood, cravingLevel, note))

    fun quickCheckin(): Result<Unit> = apply(repository.quickCheckin())

    fun deleteCheckin(date: String): Result<Unit> = apply(repository.deleteCheckin(date))

    fun saveBreathingSession(
        startTs: Long,
        durationSec: Int,
        cycleCount: Int,
        mode: String,
        cravingId: Long? = null,
    ): Result<Long> {
        val result = repository.saveBreathingSession(startTs, durationSec, cycleCount, mode, cravingId)
        if (result.isSuccess) refresh()
        return result
    }

    fun saveHealthRecord(
        date: String,
        breathing: Int?,
        sleep: Int?,
        energy: Int?,
        exercise: Int?,
        cough: Int?,
        taste: Int?,
        note: String,
    ): Result<Unit> = apply(repository.saveHealthRecord(date, breathing, sleep, energy, exercise, cough, taste, note))

    fun saveGoal(id: Long, title: String, icon: String, amount: Double, priority: Int, note: String): Result<Unit> =
        apply(repository.saveGoal(id, title, icon, amount, priority, note))

    fun completeGoal(id: Long): Result<Unit> = apply(repository.completeGoal(id))

    fun deleteGoal(id: Long): Result<Unit> = apply(repository.deleteGoal(id))

    fun importBackup(raw: String): Result<Unit> = apply(repository.importBackup(raw), rescheduleReminder = true)

    fun resetAll(): Result<Unit> {
        val result = apply(repository.resetAll())
        if (result.isSuccess) {
            val app = getApplication<Application>()
            ReminderScheduler.cancel(app)
            app.getSharedPreferences("widget_instance_config", Context.MODE_PRIVATE).edit().clear().apply()
            WidgetUpdater.updateAll(app, snapshot)
        }
        return result
    }
}
