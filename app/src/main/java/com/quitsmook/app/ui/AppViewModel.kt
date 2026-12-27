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

    val content by lazy { com.quitsmook.app.data.CoastContent.get(getApplication<Application>()) }
    private val calmStore = com.quitsmook.app.data.CalmStore(application)
    var pausedRound by mutableStateOf(calmStore.restore(snapshot))
        private set

    fun saveRound(round: com.quitsmook.app.data.CalmRound?) {
        if (pausedRound == round) return
        pausedRound = round
        calmStore.save(round, snapshot.overview)
    }
    var selectedDate: String? = null
    var notice by mutableStateOf<Notice?>(null)
    data class Notice(val text: String, val change: QuitRepository.Change? = null, val ends: Long, val reward: String? = null)

    fun notifyUser(message: String, change: QuitRepository.Change? = null, reward: String? = null) {
        notice = Notice(message, change, android.os.SystemClock.elapsedRealtime() + (if (change == null) 3500 else 7000), reward)
    }

    fun finishDay(result: Result<QuitRepository.Change>, message: (AppSnapshot) -> String): Boolean {
        val change = result.getOrElse { notifyUser(it.message ?: "记录未保存"); return false }
        refresh()
        val award = badgeToast
        badgeToast = null
        val reward = award?.let {
            if (snapshot.freshBadges.size > 1) "解锁 ${snapshot.freshBadges.size} 枚徽章"
            else "新徽章 · ${it.def.title}"
        }
        notifyUser(message(snapshot), change, reward)
        return true
    }

    fun toggleFavorite(id: String) {
        val ids = snapshot["coastFavorites"].split(',').filter(String::isNotBlank).toMutableSet()
        if (!ids.add(id)) ids.remove(id)
        putExtra("coastFavorites", ids.joinToString(","))
    }

    var requestDayEditor by mutableStateOf(false)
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
        val crossed = snapshot.badges.any { it.def.key == "elapsed" && !it.unlocked && current - snapshot.overview.anchor >= it.target }
        if (crossed || current < old || current - old >= 60L || anchorNowReached || dateChanged) refresh()
    }

    private fun currentRoundExpired() = pausedRound?.canResume(snapshot.overview.sessionId, android.os.SystemClock.elapsedRealtime()) == false

    fun refresh(showBadgeToast: Boolean = true) {
        now = repository.nowSec()
        val previous = snapshot
        runCatching { growthPeakDays = repository.updateGrowthPeak(now) }
        val next = repository.loadSnapshot(now)
        if (!next.ready || next.overview.sessionId != previous.overview.sessionId || next.overview.start != previous.overview.start ||
            next.overview.anchor != previous.overview.anchor || currentRoundExpired()) saveRound(null)
        if (!next.ready) { badgeToast = null; notice = null; requestDayEditor = false }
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

    fun importBackup(raw: String): Result<Unit> = apply(repository.importBackup(raw), rescheduleReminder = true).onSuccess { saveRound(null) }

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
