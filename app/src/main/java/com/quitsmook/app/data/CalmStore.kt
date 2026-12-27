package com.quitsmook.app.data

import android.content.Context
import android.os.SystemClock
import android.provider.Settings

/** Ephemeral state only. Never exported with the user's history. */
class CalmStore(private val context: Context) {
    private val prefs = context.getSharedPreferences("calm_round", Context.MODE_PRIVATE)
    private fun boot() = Settings.Global.getInt(context.contentResolver, Settings.Global.BOOT_COUNT, -1)

    fun save(round: CalmRound?, overview: Overview) {
        val edit = prefs.edit().clear()
        if (round != null) {
            edit.putLong("session", round.session).putLong("anchor", overview.anchor)
                .putLong("started", round.started).putLong("deadline", round.deadline)
                .putInt("tip", round.tip).putInt("boot", boot())
                .putLong("offset", System.currentTimeMillis() - SystemClock.elapsedRealtime())
        }
        edit.apply()
    }

    fun restore(snapshot: AppSnapshot): CalmRound? {
        if (!prefs.contains("deadline")) return null
        val overview = snapshot.overview
        val elapsed = SystemClock.elapsedRealtime()
        val round = CalmRound(prefs.getLong("session", 0), prefs.getLong("started", 0),
            prefs.getLong("deadline", 0), prefs.getInt("tip", 0))
        val offset = System.currentTimeMillis() - elapsed
        if (snapshot.ready && round.canResume(overview.sessionId, elapsed) &&
            prefs.getLong("anchor", 0) == overview.anchor && prefs.getInt("boot", -2) == boot() &&
            kotlin.math.abs(offset - prefs.getLong("offset", 0)) < 5000L &&
            snapshot.updatedAt - round.started in 0L..86400L && round.tip in 0..4) return round
        save(null, overview)
        return null
    }
}
