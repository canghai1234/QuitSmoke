package com.quitsmook.app.ui.util

import java.time.DayOfWeek
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.math.max

fun formatMoney(value: Double, decimals: Int = 2): String =
    "¥" + String.format(Locale.US, "%,.${decimals.coerceIn(0, 2)}f", max(0.0, value))

fun formatNumber(value: Long): String = String.format(Locale.US, "%,d", value)

fun formatNumber(value: Int): String = formatNumber(value.toLong())

fun formatClockParts(seconds: Long): Triple<Long, Long, Long> {
    val safe = max(0L, seconds)
    return Triple(safe / 3600, safe % 3600 / 60, safe % 60)
}

fun formatDigital(seconds: Long): String {
    val safe = max(0L, seconds)
    val h = safe / 3600
    val m = safe % 3600 / 60
    val s = safe % 60
    return if (h > 0) "%02d:%02d:%02d".format(h, m, s) else "%02d:%02d".format(m, s)
}

fun formatRemainingLong(seconds: Long): String {
    val safe = max(0L, seconds)
    val d = safe / 86400
    val h = safe % 86400 / 3600
    val m = safe % 3600 / 60
    return when {
        d > 0 -> "${d}天${h}小时"
        h > 0 -> "${h}小时${m}分"
        else -> "${m}分${safe % 60}秒"
    }
}

private val chineseDate = DateTimeFormatter.ofPattern("M月d日 EEEE", Locale.CHINA)
private val chineseDateShort = DateTimeFormatter.ofPattern("M月d日", Locale.CHINA)
private val isoDate = DateTimeFormatter.ISO_LOCAL_DATE

fun LocalDate.formatChinese(): String = format(chineseDate)

fun LocalDate.formatShort(): String = format(chineseDateShort)

fun LocalDate.formatIso(): String = format(isoDate)

fun DayOfWeek.chineseShort(): String = when (this) {
    DayOfWeek.MONDAY -> "一"
    DayOfWeek.TUESDAY -> "二"
    DayOfWeek.WEDNESDAY -> "三"
    DayOfWeek.THURSDAY -> "四"
    DayOfWeek.FRIDAY -> "五"
    DayOfWeek.SATURDAY -> "六"
    DayOfWeek.SUNDAY -> "日"
}

fun greetingForHour(hour: Int): String = when (hour) {
    in 5..10 -> "早上好"
    in 11..13 -> "中午好"
    in 14..17 -> "下午好"
    in 18..22 -> "晚上好"
    else -> "夜深了"
}
