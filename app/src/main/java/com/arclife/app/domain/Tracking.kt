package com.arclife.app.domain

import kotlin.math.roundToInt

enum class MealType(val label: String) {
    BREAKFAST("Breakfast"),
    LUNCH("Lunch"),
    DINNER("Dinner"),
    SNACK("Snack");

    companion object {
        fun from(name: String?): MealType = entries.firstOrNull { it.name == name } ?: SNACK
    }
}

enum class Intensity(val label: String) {
    LIGHT("Light"),
    MODERATE("Moderate"),
    VIGOROUS("Vigorous");

    companion object {
        fun from(name: String?): Intensity = entries.firstOrNull { it.name == name } ?: MODERATE
    }
}

/**
 * MET values (metabolic equivalents) per intensity, from the Compendium of Physical
 * Activities (rounded). Used only for rough calorie-burn ESTIMATES.
 */
enum class WorkoutType(val label: String, val metLight: Double, val metModerate: Double, val metVigorous: Double) {
    WALKING("Walking", 2.8, 3.5, 5.0),
    RUNNING("Running", 6.0, 8.3, 11.0),
    CYCLING("Cycling", 4.0, 6.8, 10.0),
    SWIMMING("Swimming", 5.0, 7.0, 9.8),
    STRENGTH("Strength training", 3.5, 5.0, 6.0),
    YOGA("Yoga / stretching", 2.0, 2.5, 4.0),
    HIIT("HIIT / circuit", 6.0, 8.0, 10.0),
    SPORTS("Sports", 4.0, 6.0, 8.0),
    DANCE("Dance", 3.0, 5.0, 7.3),
    OTHER("Other", 3.0, 4.5, 6.0);

    fun met(intensity: Intensity): Double = when (intensity) {
        Intensity.LIGHT -> metLight
        Intensity.MODERATE -> metModerate
        Intensity.VIGOROUS -> metVigorous
    }

    companion object {
        fun from(name: String?): WorkoutType = entries.firstOrNull { it.name == name } ?: OTHER
    }
}

object WorkoutCalculator {
    const val MIN_MINUTES = 1
    const val MAX_MINUTES = 600

    /** kcal ≈ MET × weight(kg) × hours. An estimate only. */
    fun estimateKcal(type: WorkoutType, intensity: Intensity, minutes: Int, weightKg: Double): Int {
        if (minutes <= 0 || weightKg <= 0.0) return 0
        return (type.met(intensity) * weightKg * minutes / 60.0).roundToInt()
    }

    fun isValidDuration(minutes: Int?): Boolean = minutes != null && minutes in MIN_MINUTES..MAX_MINUTES
}

enum class SleepAssessment(val label: String) {
    SHORT("Less than recommended"),
    OK("Within the recommended range"),
    LONG("More than the usual range")
}

object SleepCalculator {
    private const val DAY_MINUTES = 24 * 60
    const val MIN_VALID_MINUTES = 60
    const val MAX_VALID_MINUTES = 16 * 60

    /** Minutes asleep from bedtime to wake time; crossing midnight is handled. */
    fun durationMinutes(bedMinutes: Int, wakeMinutes: Int): Int {
        val bed = Math.floorMod(bedMinutes, DAY_MINUTES)
        val wake = Math.floorMod(wakeMinutes, DAY_MINUTES)
        return if (wake >= bed) wake - bed else wake + DAY_MINUTES - bed
    }

    fun isValidDuration(minutes: Int): Boolean = minutes in MIN_VALID_MINUTES..MAX_VALID_MINUTES

    /** Recommended hours per night by age (general sleep-foundation ranges). */
    fun recommendedHours(ageYears: Int?): IntRange = when {
        ageYears == null -> 7..9
        ageYears < 6 -> 10..13
        ageYears < 13 -> 9..12
        ageYears < 18 -> 8..10
        ageYears < 65 -> 7..9
        else -> 7..8
    }

    fun assess(minutes: Int, ageYears: Int?): SleepAssessment {
        val range = recommendedHours(ageYears)
        return when {
            minutes < range.first * 60 -> SleepAssessment.SHORT
            minutes > range.last * 60 -> SleepAssessment.LONG
            else -> SleepAssessment.OK
        }
    }

    fun averageMinutes(durations: List<Int>): Int? =
        if (durations.isEmpty()) null else durations.average().roundToInt()

    fun formatDuration(minutes: Int): String = "${minutes / 60}h ${minutes % 60}m"
}

object WaterCalculator {
    val QUICK_AMOUNTS_ML = listOf(150, 250, 500)
    const val MAX_SINGLE_ML = 2000

    fun progress(totalMl: Int, targetMl: Int): Float =
        if (targetMl <= 0) 0f else (totalMl.toFloat() / targetMl).coerceIn(0f, 1f)

    fun remainingMl(totalMl: Int, targetMl: Int): Int = (targetMl - totalMl).coerceAtLeast(0)

    fun isValidAmount(ml: Int?): Boolean = ml != null && ml in 1..MAX_SINGLE_ML
}
