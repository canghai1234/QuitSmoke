package com.quitsmook.app.data

import java.time.DayOfWeek
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.temporal.TemporalAdjusters

data class SceneCount(val scene: String, val count: Int, val known: Int, val wins: Int) {
    val resistRate: Double get() = if (known > 0) wins.toDouble() / known else 0.0
}

data class MethodCount(val name: String, val count: Int, val known: Int, val wins: Int) {
    val resistRate: Double get() = if (known > 0) wins.toDouble() / known else 0.0
}

data class HeatCell(val weekday: Int, val hour: Int, val count: Int, val known: Int = 0, val wins: Int = 0, val smoked: Int = 0)

data class EpisodeSummary(val n: Int, val total: Int, val one: Int, val two: Int, val threePlus: Int) {
    val average: Double get() = if (n > 0) total.toDouble() / n else 0.0
}

data class WeekResist(val label: String, val known: Int, val wins: Int) {
    val resistRate: Double get() = if (known > 0) wins.toDouble() / known else 0.0
}

data class DayCountBuckets(val zero: Int, val one: Int, val twoToThree: Int, val fourToFive: Int, val sixPlus: Int, val unknown: Int, val n: Int) {
    val median: Int? get() = null // exact median is computed by the screen if needed; buckets are intentionally factual
}

object CravingAnalytics {
    fun filter(items: List<CravingItem>, days: Int?, today: LocalDate): List<CravingItem> {
        if (days == null) return items
        val from = today.minusDays((days - 1).coerceAtLeast(0).toLong()).toString()
        return items.filter { it.date >= from }
    }

    /** mainScene for v3.2 records; legacy records fall back to their first trigger for display. */
    fun primaryScene(item: CravingItem): String? =
        item.mainScene?.takeIf { it.isNotBlank() } ?: item.triggers.firstOrNull { it.isNotBlank() }

    fun sceneStats(items: List<CravingItem>): List<SceneCount> {
        val grouped = LinkedHashMap<String, MutableList<CravingItem>>()
        items.forEach { item ->
            val scene = primaryScene(item) ?: return@forEach
            grouped.getOrPut(scene) { ArrayList() }.add(item)
        }
        return grouped.map { (scene, list) ->
            SceneCount(scene, list.size, list.count { it.resisted == 0 || it.resisted == 1 }, list.count { it.resisted == 1 })
        }.sortedWith(compareByDescending<SceneCount> { it.count }.thenBy { it.scene })
    }

    fun methodStats(items: List<CravingItem>): List<MethodCount> {
        val grouped = LinkedHashMap<String, MutableList<CravingItem>>()
        items.forEach { item ->
            item.coping.filter { it.isNotBlank() }.distinct().forEach { method ->
                grouped.getOrPut(method) { ArrayList() }.add(item)
            }
        }
        return grouped.map { (name, list) ->
            MethodCount(name, list.size, list.count { it.resisted == 0 || it.resisted == 1 }, list.count { it.resisted == 1 })
        }.sortedWith(compareByDescending<MethodCount> { it.count }.thenBy { it.name })
    }

    fun hours(items: List<CravingItem>): List<Pair<Int, Int>> {
        val counts = IntArray(24)
        val zone = ZoneId.systemDefault()
        items.forEach { item -> counts[Instant.ofEpochSecond(item.ts).atZone(zone).hour]++ }
        return counts.mapIndexed { hour, n -> hour to n }.sortedWith(compareByDescending<Pair<Int, Int>> { it.second }.thenBy { it.first }).filter { it.second > 0 }
    }

    fun heat(items: List<CravingItem>): List<HeatCell> {
        val zone = ZoneId.systemDefault()
        val result = ArrayList<HeatCell>(168)
        for (dow in 1..7) for (h in 0..23) {
            val list = items.filter {
                val z = Instant.ofEpochSecond(it.ts).atZone(zone)
                z.dayOfWeek.value == dow && z.hour == h
            }
            result += HeatCell(dow, h, list.size, list.count { it.resisted == 0 || it.resisted == 1 }, list.count { it.resisted == 1 }, list.count { it.resisted == 0 })
        }
        return result
    }

    fun episodeSummary(items: List<CravingItem>): EpisodeSummary {
        val smoked = items.filter { it.resisted == 0 && (it.count ?: 0) > 0 }
        val counts = smoked.map { it.count ?: 0 }
        return EpisodeSummary(
            n = smoked.size,
            total = counts.sum(),
            one = counts.count { it == 1 },
            two = counts.count { it == 2 },
            threePlus = counts.count { it >= 3 },
        )
    }

    fun dayCountBuckets(items: List<CravingItem>): DayCountBuckets {
        val withCount = items.mapNotNull { it.todayCount?.takeIf { n -> n >= 0 } }
        return DayCountBuckets(
            zero = withCount.count { it == 0 },
            one = withCount.count { it == 1 },
            twoToThree = withCount.count { it in 2..3 },
            fourToFive = withCount.count { it in 4..5 },
            sixPlus = withCount.count { it >= 6 },
            unknown = items.size - withCount.size,
            n = withCount.size,
        )
    }

    fun dayCountMedian(items: List<CravingItem>): Double? {
        val values = items.mapNotNull { it.todayCount?.takeIf { n -> n >= 0 } }.sorted()
        if (values.isEmpty()) return null
        val mid = values.size / 2
        return if (values.size % 2 == 1) values[mid].toDouble() else (values[mid - 1] + values[mid]) / 2.0
    }

    fun weeklyResist(items: List<CravingItem>, today: LocalDate, weeks: Int = 8): List<WeekResist> {
        val zone = ZoneId.systemDefault()
        val thisMonday = today.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))
        val result = ArrayList<WeekResist>()
        for (i in weeks - 1 downTo 0) {
            val start = thisMonday.minusWeeks(i.toLong())
            val end = start.plusDays(6)
            val list = items.filter {
                val d = Instant.ofEpochSecond(it.ts).atZone(zone).toLocalDate()
                !d.isBefore(start) && !d.isAfter(end)
            }
            result += WeekResist("${start.monthValue}/${start.dayOfMonth}", list.count { it.resisted == 0 || it.resisted == 1 }, list.count { it.resisted == 1 })
        }
        return result
    }

    fun median(values: List<Int>): Double? {
        if (values.isEmpty()) return null
        val sorted = values.sorted()
        val mid = sorted.size / 2
        return if (sorted.size % 2 == 1) sorted[mid].toDouble() else (sorted[mid - 1] + sorted[mid]) / 2.0
    }
}

