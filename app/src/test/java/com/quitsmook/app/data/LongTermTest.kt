package com.quitsmook.app.data

import com.quitsmook.app.system.ReminderScheduler
import org.junit.Assert.*
import org.junit.Test
import java.time.*

class LongTermTest {
    private val zone = ZoneId.of("Asia/Shanghai")
    private fun at(date: String) = LocalDate.parse(date).atTime(16, 30).atZone(zone).toEpochSecond()
    private val now = at("2026-05-01")
    private val snapshot = AppSnapshot(ready = true, overview = Overview(anchor = now - 30 * 86400L))

    @Test fun autoChangesAtThirtyDaysAndAfterTwoQuietWeeks() {
        assertFalse(snapshot.quietHome(now - 1))
        assertTrue(snapshot.quietHome(now))
        val recent = snapshot.copy(latestCraving = now)
        assertFalse(recent.quietHome(now + 14 * 86400 - 1))
        assertTrue(recent.quietHome(now + 14 * 86400))
        assertFalse(snapshot.copy(overview = Overview(anchor = now - 1)).quietHome(now))
    }

    @Test fun overridesDoNotBypassPlanning() {
        val quiet = snapshot.copy(prefs = mapOf("homeRhythm" to "quiet"), latestCraving = now)
        assertTrue(quiet.quietHome(now))
        assertFalse(quiet.quietHome(quiet.overview.anchor - 1))
        assertFalse(snapshot.copy(prefs = mapOf("homeRhythm" to "support")).quietHome(now))
    }

    @Test fun monthEndsDoNotDrift() {
        val start = at("2025-01-31")
        val feb = nextAnniversary(start, at("2025-02-28") - 1, zone)
        assertEquals(at("2025-02-28"), feb.at)
        val march = nextAnniversary(start, feb.at, zone)
        assertEquals(at("2025-03-31"), march.at)
        assertEquals(0f, march.progress(feb.at), 0f)
    }

    @Test fun leapDayAndAnniversariesBeyondBadgeCollection() {
        val start = at("2020-02-29")
        val eighth = nextAnniversary(start, at("2027-02-28"), zone, annual = true)
        assertEquals(at("2028-02-29"), eighth.at)
        assertEquals("8 周年", eighth.label)
        assertEquals("8 年 1 个月", nextAnniversary(start, eighth.at, zone).label)
    }

    @Test fun twoYearsOfLocalSchedulesAcrossDst() {
        var cursor = ZonedDateTime.parse("2026-01-01T00:00:00-05:00[America/New_York]")
        val time = LocalTime.of(2, 30)
        repeat(730) {
            val next = requireNotNull(ReminderScheduler.nextTime(cursor,time,"一二三四五六日"))
            assertTrue(next.isAfter(cursor))
            if (it > 0) assertEquals(cursor.toLocalDate().plusDays(1),next.toLocalDate())
            assertEquals(next.toLocalDate().atTime(time).atZone(cursor.zone),next)
            cursor = next
        }
    }

    @Test fun weeklyRemindersStayOnSunday() {
        var cursor = Instant.ofEpochSecond(now).atZone(zone)
        repeat(110) {
            cursor = requireNotNull(ReminderScheduler.nextTime(cursor,LocalTime.NOON,"日"))
            assertEquals(DayOfWeek.SUNDAY,cursor.dayOfWeek)
            assertEquals(LocalTime.NOON,cursor.toLocalTime())
        }
        assertNull(ReminderScheduler.nextTime(cursor,LocalTime.NOON,"?"))
    }
}
