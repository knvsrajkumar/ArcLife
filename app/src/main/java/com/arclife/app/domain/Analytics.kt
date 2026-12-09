package com.arclife.app.domain

import kotlin.math.roundToInt

/** A value for one day (epoch day). */
data class DayValue(val day: Long, val value: Double)

data class SeriesStats(
    val total: Double,
    /** Average over days that have data. */
    val averageLogged: Double?,
    val loggedDays: Int,
    val bestDay: DayValue?
)

object Analytics {
    /** Sums values per day over [from]..[to] (inclusive); days without data are 0. */
    fun dailyTotals(from: Long, to: Long, points: List<DayValue>): List<DayValue> {
        if (to < from) return emptyList()
        val byDay = points.filter { it.day in from..to }.groupBy { it.day }.mapValues { e -> e.value.sumOf { it.value } }
        return (from..to).map { d -> DayValue(d, byDay[d] ?: 0.0) }
    }

    fun stats(series: List<DayValue>): SeriesStats {
        val logged = series.filter { it.value > 0.0 }
        return SeriesStats(
            total = series.sumOf { it.value },
            averageLogged = if (logged.isEmpty()) null else logged.sumOf { it.value } / logged.size,
            loggedDays = logged.size,
            bestDay = logged.maxByOrNull { it.value }
        )
    }

    /** Days on which [series] reached [target]. */
    fun daysMeetingTarget(series: List<DayValue>, target: Double): Int =
        if (target <= 0.0) 0 else series.count { it.value >= target }

    /** Percentage (0..100) of days with any activity. */
    fun consistencyPercent(series: List<DayValue>): Int =
        if (series.isEmpty()) 0 else (series.count { it.value > 0.0 } * 100.0 / series.size).roundToInt()

    /**
     * Weight change over the range: last reading minus first reading (by day).
     * Null with fewer than two readings.
     */
    fun weightChange(readings: List<DayValue>): Double? {
        if (readings.size < 2) return null
        val sorted = readings.sortedBy { it.day }
        return sorted.last().value - sorted.first().value
    }

    /** Simple moving average used to smooth the weight line. */
    fun movingAverage(values: List<Double>, window: Int): List<Double> {
        if (window <= 1 || values.isEmpty()) return values
        return values.indices.map { i ->
            val from = maxOf(0, i - window + 1)
            values.subList(from, i + 1).average()
        }
    }
}
