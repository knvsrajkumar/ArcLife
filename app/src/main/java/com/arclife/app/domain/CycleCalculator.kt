package com.arclife.app.domain

import kotlin.math.roundToInt

/** A logged period. endDay null = still ongoing (or end not recorded). Epoch days. */
data class Period(val startDay: Long, val endDay: Long?)

enum class PeriodFlow(val label: String) {
    NONE("None"), SPOTTING("Spotting"), LIGHT("Light"), MEDIUM("Medium"), HEAVY("Heavy");

    companion object {
        fun from(name: String?): PeriodFlow = entries.firstOrNull { it.name == name } ?: NONE
    }
}

enum class Symptom(val label: String) {
    CRAMPS("Cramps"), HEADACHE("Headache"), BLOATING("Bloating"), BACK_PAIN("Back pain"),
    TENDER_BREASTS("Tender breasts"), ACNE("Acne"), FATIGUE("Tiredness"), NAUSEA("Nausea"),
    MOOD_LOW("Low mood"), MOOD_IRRITABLE("Irritable"), CRAVINGS("Cravings"), INSOMNIA("Poor sleep");

    companion object {
        fun parse(csv: String): Set<Symptom> =
            csv.split(',').mapNotNull { s -> entries.firstOrNull { it.name == s.trim() } }.toSet()

        fun toCsv(set: Set<Symptom>): String = set.sortedBy { it.ordinal }.joinToString(",") { it.name }
    }
}

data class CycleSummary(
    val averageCycleDays: Int,
    val averagePeriodDays: Int,
    val cycleDay: Int?,
    val predictedNextStart: Long?,
    val daysUntilNext: Int?,
    val fertileStart: Long?,
    val fertileEnd: Long?,
    val irregular: Boolean,
    val lateByDays: Int,
    val basedOnCycles: Int,
    val notes: List<String>
)

/**
 * Menstrual-cycle ESTIMATES from logged periods. Predictions are averages and are not
 * reliable for contraception or diagnosis.
 */
object CycleCalculator {
    const val DEFAULT_CYCLE = 28
    const val DEFAULT_PERIOD = 5
    const val MIN_PLAUSIBLE_CYCLE = 15
    const val MAX_PLAUSIBLE_CYCLE = 60
    const val MAX_PERIOD_DAYS = 15
    private const val HISTORY = 6

    fun validate(start: Long, end: Long?, today: Long): String? = when {
        start > today -> "The start date can't be in the future"
        end != null && end < start -> "The end date must be on or after the start date"
        end != null && end > today -> "The end date can't be in the future"
        end != null && end - start + 1 > MAX_PERIOD_DAYS -> "A period longer than $MAX_PERIOD_DAYS days is unusual. Please check the dates, or speak to a doctor."
        else -> null
    }

    /** Gaps between consecutive starts, ignoring implausible gaps (missed logs etc.). */
    fun cycleLengths(periods: List<Period>): List<Int> {
        val starts = periods.map { it.startDay }.distinct().sorted()
        return starts.zipWithNext { a, b -> (b - a).toInt() }
            .filter { it in MIN_PLAUSIBLE_CYCLE..MAX_PLAUSIBLE_CYCLE }
    }

    fun averageCycle(periods: List<Period>): Int {
        val recent = cycleLengths(periods).takeLast(HISTORY)
        return if (recent.isEmpty()) DEFAULT_CYCLE else recent.average().roundToInt()
    }

    fun averagePeriod(periods: List<Period>): Int {
        val lengths = periods.mapNotNull { p -> p.endDay?.let { (it - p.startDay + 1).toInt() } }
            .filter { it in 1..MAX_PERIOD_DAYS }
            .takeLast(HISTORY)
        return if (lengths.isEmpty()) DEFAULT_PERIOD else lengths.average().roundToInt()
    }

    /** Cycles that vary by more than 7 days are treated as irregular (general guide). */
    fun isIrregular(periods: List<Period>): Boolean {
        val recent = cycleLengths(periods).takeLast(HISTORY)
        if (recent.size < 3) return false
        return (recent.max() - recent.min()) > 7
    }

    fun summary(periods: List<Period>, today: Long, pregnantOrBreastfeeding: Boolean): CycleSummary {
        val avgCycle = averageCycle(periods)
        val avgPeriod = averagePeriod(periods)
        val lastStart = periods.maxOfOrNull { it.startDay }
        val notes = mutableListOf<String>()
        val basedOn = cycleLengths(periods).takeLast(HISTORY).size

        if (pregnantOrBreastfeeding) {
            notes += "Your profile says you are pregnant or breastfeeding, so ARC LIFE does not predict periods. You can still keep a log."
            return CycleSummary(avgCycle, avgPeriod, lastStart?.let { (today - it + 1).toInt() }, null, null, null, null,
                false, 0, basedOn, notes)
        }
        if (lastStart == null) {
            notes += "Log your last period to see estimates."
            return CycleSummary(avgCycle, avgPeriod, null, null, null, null, null, false, 0, 0, notes)
        }

        val cycleDay = (today - lastStart + 1).toInt()
        // Roll the prediction forward if several cycles were not logged.
        var next = lastStart + avgCycle
        while (next + avgCycle <= today - 7) next += avgCycle
        val late = if (today > next) (today - next).toInt() else 0
        val ovulation = next - 14
        val irregular = isIrregular(periods)

        if (basedOn < 2) notes += "Estimates improve after you log 3 or more periods."
        if (irregular) notes += "Your cycle length varies quite a bit, so predictions are less reliable."
        if (late >= 7) {
            notes += "Your period looks about $late days later than estimated. Stress, illness, travel and other things can cause this. If you could be pregnant or are worried, consider a test or speak to a doctor."
        }
        notes += "Predictions are estimates only. Do not use them as contraception."

        return CycleSummary(
            averageCycleDays = avgCycle,
            averagePeriodDays = avgPeriod,
            cycleDay = cycleDay,
            predictedNextStart = next,
            daysUntilNext = (next - today).toInt(),
            fertileStart = ovulation - 5,
            fertileEnd = ovulation + 1,
            irregular = irregular,
            lateByDays = late,
            basedOnCycles = basedOn,
            notes = notes
        )
    }
}
