package com.quitsmook.app.data

import org.junit.Assert.*
import org.junit.Test

class CalmRoundTest {
    private val round = CalmRound(session = 7, started = 100, deadline = 200_000, tip = 2)

    @Test fun countdownUsesElapsedTimeIncludingBackground() {
        assertEquals(180, round.remaining(20_000))
        assertEquals(165, round.remaining(35_000))
        assertEquals(1, round.remaining(199_999))
        assertEquals(0, round.remaining(200_000))
    }

    @Test fun noResumeAfterExpiryRestartOrClockReset() {
        assertTrue(round.canResume(7, 35_000))
        assertFalse(round.canResume(8, 35_000))
        assertFalse(round.canResume(7, 200_000))
        assertFalse(round.canResume(7, 1))
    }
}
