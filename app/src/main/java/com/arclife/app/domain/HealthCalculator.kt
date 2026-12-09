package com.arclife.app.domain

import java.time.LocalDate
import java.time.Period
import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.min
import kotlin.math.max
import kotlin.math.roundToInt

enum class BmiCategory(val label: String) {
    UNDERWEIGHT("Below typical range"),
    NORMAL("Typical range"),
    OVERWEIGHT("Above typical range"),
    OBESE("Well above typical range")
}

enum class WeightGoal { NONE, MAINTAIN, LOSE, GAIN }

/**
 * Pure, side-effect-free health maths. Everything here is a general wellness
 * ESTIMATE, not medical advice. Safety rules (minors, pregnancy, underweight,
 * unknown age) are enforced here so every screen shares them.
 */
object HealthCalculator {

    const val MIN_CALORIES = 1200
    private const val ADULT_AGE = 18

    /** Used when weight is unknown (a general adult guide, about 8 glasses). */
    const val DEFAULT_WATER_ML = 2000
    const val MISSING_BODY_NOTE = "Add your height and weight to see BMI and daily targets."

    data class Inputs(
        /** null = not entered yet. Height and weight are optional in the profile. */
        val weightKg: Double?,
        val heightCm: Double?,
        val targetWeightKg: Double?,
        val ageYears: Int?,
        val gender: Gender?,
        val activity: ActivityLevel,
        val pregnantOrBreastfeeding: Boolean,
        val hasHealthCondition: Boolean
    )

    data class Guidance(
        val bmi: Double?,
        val bmiCategory: BmiCategory?,
        /** null when we deliberately give no calorie figure (minors, pregnancy/breastfeeding). */
        val maintenanceCalories: Int?,
        val calorieTarget: Int?,
        val waterTargetMl: Int,
        val goal: WeightGoal,
        val safeWeeklyChangeKg: Double?,
        val estimatedWeeks: Int?,
        val notes: List<String>,
        /** true when height or weight is missing, so BMI and targets can't be estimated yet. */
        val missingBodyData: Boolean = false
    )

    fun bmi(weightKg: Double, heightCm: Double): Double? {
        if (weightKg <= 0.0 || heightCm <= 0.0) return null
        val m = heightCm / 100.0
        return weightKg / (m * m)
    }

    /** Adult screening bands only. Do not use for under-18s. */
    fun bmiCategory(bmi: Double): BmiCategory = when {
        bmi < 18.5 -> BmiCategory.UNDERWEIGHT
        bmi < 25.0 -> BmiCategory.NORMAL
        bmi < 30.0 -> BmiCategory.OVERWEIGHT
        else -> BmiCategory.OBESE
    }

    fun ageYears(dobEpochDay: Long, todayEpochDay: Long): Int =
        Period.between(LocalDate.ofEpochDay(dobEpochDay), LocalDate.ofEpochDay(todayEpochDay))
            .years.coerceAtLeast(0)

    /** Mifflin-St Jeor. Unknown/other gender uses the midpoint of the two offsets. */
    fun bmr(weightKg: Double, heightCm: Double, ageYears: Int, gender: Gender?): Double {
        val offset = when (gender) {
            Gender.MALE -> 5.0
            Gender.FEMALE -> -161.0
            else -> -78.0
        }
        return 10.0 * weightKg + 6.25 * heightCm - 5.0 * ageYears + offset
    }

    fun waterTargetOrDefault(weightKg: Double?): Int = weightKg?.let { waterTargetMl(it) } ?: DEFAULT_WATER_ML

    fun waterTargetMl(weightKg: Double): Int {
        val raw = (32.0 * weightKg / 50.0).roundToInt() * 50
        return raw.coerceIn(1500, 4000)
    }

    fun goalFor(weightKg: Double, targetKg: Double?): WeightGoal = when {
        targetKg == null -> WeightGoal.NONE
        abs(targetKg - weightKg) < 0.5 -> WeightGoal.MAINTAIN
        targetKg < weightKg -> WeightGoal.LOSE
        else -> WeightGoal.GAIN
    }

    fun guidance(i: Inputs): Guidance {
        val notes = mutableListOf<String>()
        val isMinor = i.ageYears != null && i.ageYears < ADULT_AGE

        if (i.hasHealthCondition) {
            notes += "You mentioned a health condition. Please check any diet or exercise changes with your doctor."
        }

        val weightKg = i.weightKg
        val heightCm = i.heightCm
        if (weightKg == null || heightCm == null || weightKg <= 0.0 || heightCm <= 0.0) {
            if (isMinor) notes += "For people under 18, ARC LIFE does not set calorie or weight-loss targets."
            if (i.pregnantOrBreastfeeding) notes += "During pregnancy or breastfeeding, ARC LIFE does not give calorie or weight-loss targets."
            notes += MISSING_BODY_NOTE
            return Guidance(
                bmi = null, bmiCategory = null, maintenanceCalories = null, calorieTarget = null,
                waterTargetMl = waterTargetOrDefault(weightKg), goal = WeightGoal.NONE,
                safeWeeklyChangeKg = null, estimatedWeeks = null, notes = notes, missingBodyData = true
            )
        }

        val bmi = bmi(weightKg, heightCm)
        val category = if (bmi != null && !isMinor) bmiCategory(bmi) else null
        val water = waterTargetMl(weightKg)
        val goal = goalFor(weightKg, i.targetWeightKg)

        if (isMinor) {
            notes += "For people under 18, ARC LIFE does not set calorie or weight-loss targets, and BMI categories are not shown (they need age-specific charts). A doctor or dietitian can advise on healthy growth."
            return Guidance(bmi, null, null, null, water, goal, null, null, notes)
        }

        if (i.pregnantOrBreastfeeding) {
            notes += "Energy needs change during pregnancy and breastfeeding, so ARC LIFE does not give calorie or weight-loss targets. Please follow your doctor or midwife's advice."
            return Guidance(bmi, category, null, null, water, goal, null, null, notes)
        }

        val ageForEstimate = i.ageYears ?: 30
        if (i.ageYears == null) {
            notes += "Add your date of birth for more accurate estimates and age-appropriate guidance."
        }
        val maintenance =
            (bmr(weightKg, heightCm, ageForEstimate, i.gender) * i.activity.multiplier).roundToInt()

        val targetBmi = i.targetWeightKg?.let { bmi(it, heightCm) }
        var calorieTarget = maintenance
        var weekly: Double? = null
        var weeks: Int? = null

        when (goal) {
            WeightGoal.LOSE -> {
                val blockers = mutableListOf<String>()
                if (i.ageYears == null) blockers += "Add your date of birth to unlock weight-loss guidance."
                if (bmi != null && bmi < 18.5) blockers += "Your BMI is below the typical range, so ARC LIFE won't suggest a weight-loss plan. Please talk to a doctor."
                if (targetBmi != null && targetBmi < 18.5) blockers += "Your target weight would be below the typical BMI range (under 18.5). Please choose a higher target or ask a doctor."
                if (blockers.isEmpty()) {
                    weekly = min(0.5, weightKg * 0.01)
                    val deficit = min(500.0, maintenance * 0.2)
                    calorieTarget = max((maintenance - deficit).roundToInt(), MIN_CALORIES)
                    weeks = ceil(abs(weightKg - i.targetWeightKg!!) / weekly).toInt()
                    notes += "Gradual loss of up to about ${"%.1f".format(weekly)} kg per week is a safer pace than crash dieting."
                } else {
                    notes += blockers
                }
            }
            WeightGoal.GAIN -> {
                if (i.ageYears == null) {
                    notes += "Add your date of birth to unlock weight-gain guidance."
                } else {
                    weekly = 0.25
                    calorieTarget = maintenance + 250
                    weeks = ceil(abs(weightKg - i.targetWeightKg!!) / weekly).toInt()
                    if (targetBmi != null && targetBmi >= 30.0) {
                        notes += "Your target weight would be well above the typical BMI range. Consider discussing it with a doctor."
                    }
                }
            }
            else -> Unit
        }

        return Guidance(bmi, category, maintenance, calorieTarget, water, goal, weekly, weeks, notes)
    }
}
