package com.quitsmook.app.data

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class RestartPlanInstrumentedTest {
    private lateinit var context: Context
    private lateinit var repository: QuitRepository

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        repository = QuitRepository(context)
        assertTrue(repository.resetAll().isSuccess)
    }

    @After
    fun tearDown() {
        repository.resetAll()
    }

    private fun onboard(start: Long): Long {
        val result = repository.completeOnboarding(
            mapOf(
                "quitDateTime" to start,
                "dailyCigarettes" to 20,
                "pricePerPack" to 25.0,
                "cigarettesPerPack" to 20,
            ),
        )
        assertTrue(result.exceptionOrNull()?.message, result.isSuccess)
        return start
    }

    @Test
    fun restartMovesRecordsAfterNewStartAndKeepsHistory() {
        val now = repository.nowSec()
        onboard(now - 5 * 86400L)
        assertTrue(repository.quickCheckin().isSuccess)
        val eventTs = now - 5
        val newStart = now - 10
        val eventId = repository.saveCraving(
            CravingDraft(ts = eventTs, intensity = 3, resisted = 0, count = 2, triggers = listOf("饭后"), source = "test"),
        ).getOrThrow()
        val oldCheckin = repository.getCheckin(repository.today().toString())
        assertNotNull(oldCheckin)

        val result = repository.restartQuitSession(newStart)
        assertTrue(result.exceptionOrNull()?.message, result.isSuccess)

        val sessions = repository.getQuitSessions()
        assertEquals(2, sessions.size)
        val current = sessions.first { it.endTs == null }
        val old = sessions.first { it.id != current.id }
        assertEquals(newStart, current.startTs)
        assertEquals("active", current.status)
        assertEquals(newStart, old.endTs)
        assertEquals("ended", old.status)

        // The event after the new start belongs to the new attempt. The old
        // implementation left it on the ended attempt and lost the anchor.
        val movedEvent = repository.getCravings(100).firstOrNull { it.id == eventId }
        assertEquals(current.id, movedEvent?.sessionId)
        val todayCheckin = repository.getCheckin(repository.today().toString())
        assertEquals(current.id, todayCheckin?.sessionId)

        val overview = repository.loadSnapshot().overview
        assertEquals(current.id, overview.sessionId)
        assertEquals(eventTs, overview.anchor)
        assertEquals(1, overview.totalCravings)
        assertEquals(0, overview.resistedCount)
        assertTrue(repository.getQuitSessions().size >= 2)
    }

    @Test
    fun restartFromPlannedPlanStartsNowInsteadOfFailing() {
        val now = repository.nowSec()
        val plannedStart = now + 2 * 86400L
        onboard(plannedStart)
        assertTrue(repository.loadSnapshot(now).overview.anchor > now)

        val result = repository.restartQuitSession(now)
        assertTrue(result.exceptionOrNull()?.message, result.isSuccess)

        val sessions = repository.getQuitSessions()
        val current = sessions.first { it.endTs == null }
        assertEquals(now, current.startTs)
        assertEquals("active", current.status)
        val old = sessions.first { it.id != current.id }
        assertEquals("ended", old.status)
        assertNotNull(old.endReason)
        assertTrue(repository.loadSnapshot().overview.anchor <= repository.nowSec())
    }

    @Test
    fun restartRejectsFutureAndEarlierThanCurrentAttempt() {
        val now = repository.nowSec()
        val start = onboard(now - 86400L)
        assertTrue(repository.restartQuitSession(now + 60).isFailure)
        assertTrue(repository.restartQuitSession(start - 60).isFailure)
        assertEquals(1, repository.getQuitSessions().count { it.endTs == null })
        assertEquals(start, repository.getQuitSessions().first { it.endTs == null }.startTs)
    }
}
