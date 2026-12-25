package com.quitsmook.app.ui.util

import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.DayOfWeek

class FormattingTest {
    @Test
    fun moneyAndNumberFormattingIsStable() {
        assertEquals("¥3,200.00", formatMoney(3200.0))
        assertEquals("¥0.00", formatMoney(-10.0))
        assertEquals("¥12,345", formatMoney(12345.4, decimals = 0))
        assertEquals("12,345", formatNumber(12345))
    }

    @Test
    fun longDurationUsesDaysHoursMinutes() {
        assertEquals("0分0秒", formatRemainingLong(0))
        assertEquals("5分5秒", formatRemainingLong(305))
        assertEquals("2小时3分", formatRemainingLong(2 * 3600 + 3 * 60 + 20))
        assertEquals("1天1小时", formatRemainingLong(86400 + 3600 + 59))
    }

    @Test
    fun digitalClockAddsHoursOnlyWhenNeeded() {
        assertEquals("01:05", formatDigital(65))
        assertEquals("01:01:01", formatDigital(3661))
    }

    @Test
    fun weekdayAndGreetingHelpers() {
        assertEquals("一", DayOfWeek.MONDAY.chineseShort())
        assertEquals("日", DayOfWeek.SUNDAY.chineseShort())
        assertEquals("早上好", greetingForHour(7))
        assertEquals("晚上好", greetingForHour(20))
        assertEquals("夜深了", greetingForHour(2))
    }
}
