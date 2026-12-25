package com.quitsmook.app.system

import android.content.Context
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.quitsmook.app.data.QuitRepository
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeTrue
import org.junit.Test
import org.junit.runner.RunWith
import java.time.ZoneId
import java.time.ZonedDateTime
import java.time.format.DateTimeFormatter
import java.util.Locale

/**
 * Opt-in helper for the end-to-end AlarmManager check:
 *   -e class com.quitsmook.app.system.ReminderFixtureTest#scheduleNextMinute
 *   -e setupReminder true
 */
@RunWith(AndroidJUnit4::class)
class ReminderFixtureTest {
    @Test
    fun scheduleNextMinute() {
        val args = InstrumentationRegistry.getArguments()
        assumeTrue("Only run when -e setupReminder true is supplied", args.getString("setupReminder") == "true")
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val repository = QuitRepository(context)
        assertTrue(repository.hasActivePlan())
        val now = ZonedDateTime.now(ZoneId.systemDefault())
        val next = now.plusMinutes(1).withSecond(0).withNano(0)
        val formatter = DateTimeFormatter.ofPattern("HH:mm", Locale.US)
        assertTrue(
            repository.saveSettings(
                mapOf(
                    "reminderEnabled" to "1",
                    "reminderTime" to next.format(formatter),
                    "reminderDays" to "一二三四五六日",
                    "quietStart" to "00:00",
                    "quietEnd" to "00:00",
                    "notifyProgress" to "0",
                    "notifyWeekly" to "0",
                    "notifyGoals" to "0",
                    "reminderText" to "今天也照顾好自己。",
                    "reminderPrivate" to "0",
                ),
            ).isSuccess,
        )
        ReminderScheduler.schedule(context)
    }
}
