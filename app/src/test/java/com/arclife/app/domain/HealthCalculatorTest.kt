package com.arclife.app.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class HealthCalculatorTest {

    private fun inputs(
        weight: Double = 70.0,
        height: Double = 175.0,
        target: Double? = null,
        age: Int? = 30,
        gender: Gender? = Gender.MALE,
        activity: ActivityLevel = ActivityLevel.MODERATE,
        pregnant: Boolean = false,
        condition: Boolean = false
    ) = HealthCalculator.Inputs(weight, height, target, age, gender, activity, pregnant, condition)

    @Test
    fun bmi_isComputed() {
        assertEquals(22.86, HealthCalculator.bmi(70.0, 175.0)!!, 0.01)
    }

    @Test
    fun bmi_invalidInputGivesNull() {
        assertNull(HealthCalculator.bmi(0.0, 175.0))
        assertNull(HealthCalculator.bmi(70.0, 0.0))
    }

    @Test
    fun bmiCategories() {
        assertEquals(BmiCategory.UNDERWEIGHT, HealthCalculator.bmiCategory(17.0))
        assertEquals(BmiCategory.NORMAL, HealthCalculator.bmiCategory(22.0))
        assertEquals(BmiCategory.OVERWEIGHT, HealthCalculator.bmiCategory(27.0))
        assertEquals(BmiCategory.OBESE, HealthCalculator.bmiCategory(31.0))
    }

    @Test
    fun age_countsFullYearsOnly() {
        val dob = LocalDate.of(2000, 6, 15).toEpochDay()
        assertEquals(25, HealthCalculator.ageYears(dob, LocalDate.of(2026, 6, 14).toEpochDay()))
        assertEquals(26, HealthCalculator.ageYears(dob, LocalDate.of(2026, 6, 15).toEpochDay()))
    }

    @Test
    fun bmr_mifflinStJeor_male() {
        // 10*70 + 6.25*175 - 5*30 + 5 = 1648.75
        assertEquals(1648.75, HealthCalculator.bmr(70.0, 175.0, 30, Gender.MALE), 0.001)
    }

    @Test
    fun bmr_unknownGenderUsesMidpoint() {
        val male = HealthCalculator.bmr(70.0, 175.0, 30, Gender.MALE)
        val female = HealthCalculator.bmr(70.0, 175.0, 30, Gender.FEMALE)
        val other = HealthCalculator.bmr(70.0, 175.0, 30, null)
        assertEquals((male + female) / 2, other, 0.001)
    }

    @Test
    fun minor_getsNoCalorieOrLossGuidance() {
        val g = HealthCalculator.guidance(inputs(age = 16, target = 60.0))
        assertNull(g.calorieTarget)
        assertNull(g.maintenanceCalories)
        assertNull(g.safeWeeklyChangeKg)
        assertNull(g.bmiCategory)
        assertTrue(g.notes.isNotEmpty())
    }

    @Test
    fun pregnantOrBreastfeeding_getsNoTargets() {
        val g = HealthCalculator.guidance(inputs(target = 60.0, pregnant = true, gender = Gender.FEMALE))
        assertNull(g.calorieTarget)
        assertNull(g.safeWeeklyChangeKg)
        assertTrue(g.notes.isNotEmpty())
    }

    @Test
    fun unknownAge_blocksWeightLossPlan() {
        val g = HealthCalculator.guidance(inputs(age = null, target = 60.0))
        assertNull(g.safeWeeklyChangeKg)
        assertEquals(g.maintenanceCalories, g.calorieTarget)
    }

    @Test
    fun underweightTarget_blocksWeightLossPlan() {
        // 175 cm, target 50 kg -> BMI 16.3
        val g = HealthCalculator.guidance(inputs(weight = 70.0, target = 50.0))
        assertNull(g.safeWeeklyChangeKg)
        assertEquals(g.maintenanceCalories, g.calorieTarget)
    }

    @Test
    fun underweightCurrent_blocksWeightLossPlan() {
        val g = HealthCalculator.guidance(inputs(weight = 52.0, target = 50.0))
        assertNull(g.safeWeeklyChangeKg)
    }

    @Test
    fun healthyLoss_isGradual() {
        val g = HealthCalculator.guidance(inputs(weight = 85.0, target = 75.0))
        assertEquals(0.5, g.safeWeeklyChangeKg!!, 0.001)
        assertEquals(20, g.estimatedWeeks)
        assertNotNull(g.calorieTarget)
        assertTrue(g.calorieTarget!! < g.maintenanceCalories!!)
        assertTrue(g.calorieTarget!! >= HealthCalculator.MIN_CALORIES)
    }

    @Test
    fun calorieTarget_neverBelowFloor() {
        val g = HealthCalculator.guidance(
            inputs(
                weight = 60.0, height = 160.0, target = 50.0, age = 60,
                gender = Gender.FEMALE, activity = ActivityLevel.SEDENTARY
            )
        )
        assertEquals(HealthCalculator.MIN_CALORIES, g.calorieTarget)
    }

    @Test
    fun gain_isGradual() {
        val g = HealthCalculator.guidance(inputs(weight = 60.0, target = 66.0))
        assertEquals(0.25, g.safeWeeklyChangeKg!!, 0.001)
        assertEquals(24, g.estimatedWeeks)
        assertEquals(g.maintenanceCalories!! + 250, g.calorieTarget)
    }

    @Test
    fun waterTarget_isRoundedAndClamped() {
        assertEquals(1500, HealthCalculator.waterTargetMl(40.0))
        assertEquals(2250, HealthCalculator.waterTargetMl(70.0))
        assertEquals(4000, HealthCalculator.waterTargetMl(150.0))
    }

    @Test
    fun goalDetection() {
        assertEquals(WeightGoal.NONE, HealthCalculator.goalFor(70.0, null))
        assertEquals(WeightGoal.MAINTAIN, HealthCalculator.goalFor(70.0, 70.3))
        assertEquals(WeightGoal.LOSE, HealthCalculator.goalFor(70.0, 65.0))
        assertEquals(WeightGoal.GAIN, HealthCalculator.goalFor(70.0, 75.0))
    }
}
