package com.arclife.app.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class TrackingRulesTest {

    // ---- Workouts ----
    @Test fun workoutKcalUsesMetFormula() {
        // 8.3 MET × 70 kg × 0.5 h = 290.5 -> 291 (rounded half up by roundToInt)
        assertEquals(291, WorkoutCalculator.estimateKcal(WorkoutType.RUNNING, Intensity.MODERATE, 30, 70.0))
    }

    @Test fun workoutKcalZeroForInvalidInput() {
        assertEquals(0, WorkoutCalculator.estimateKcal(WorkoutType.WALKING, Intensity.LIGHT, 0, 70.0))
        assertEquals(0, WorkoutCalculator.estimateKcal(WorkoutType.WALKING, Intensity.LIGHT, 30, 0.0))
    }

    @Test fun workoutDurationValidation() {
        assertTrue(WorkoutCalculator.isValidDuration(45))
        assertFalse(WorkoutCalculator.isValidDuration(0))
        assertFalse(WorkoutCalculator.isValidDuration(601))
        assertFalse(WorkoutCalculator.isValidDuration(null))
    }

    @Test fun intensityRaisesMet() {
        WorkoutType.entries.forEach {
            assertTrue(it.metLight <= it.metModerate && it.metModerate <= it.metVigorous)
        }
    }

    // ---- Sleep ----
    @Test fun sleepDurationAcrossMidnight() {
        assertEquals(8 * 60, SleepCalculator.durationMinutes(23 * 60, 7 * 60))
    }

    @Test fun sleepDurationSameDay() {
        assertEquals(90, SleepCalculator.durationMinutes(13 * 60, 14 * 60 + 30))
    }

    @Test fun sleepRecommendedByAge() {
        assertEquals(8..10, SleepCalculator.recommendedHours(15))
        assertEquals(7..9, SleepCalculator.recommendedHours(30))
        assertEquals(7..9, SleepCalculator.recommendedHours(null))
        assertEquals(7..8, SleepCalculator.recommendedHours(70))
    }

    @Test fun sleepAssessment() {
        assertEquals(SleepAssessment.SHORT, SleepCalculator.assess(6 * 60, 30))
        assertEquals(SleepAssessment.OK, SleepCalculator.assess(8 * 60, 30))
        assertEquals(SleepAssessment.LONG, SleepCalculator.assess(10 * 60, 30))
        assertEquals(SleepAssessment.SHORT, SleepCalculator.assess(7 * 60 + 30, 15))
    }

    @Test fun sleepValidityAndAverage() {
        assertFalse(SleepCalculator.isValidDuration(30))
        assertTrue(SleepCalculator.isValidDuration(420))
        assertNull(SleepCalculator.averageMinutes(emptyList()))
        assertEquals(450, SleepCalculator.averageMinutes(listOf(420, 480)))
        assertEquals("7h 5m", SleepCalculator.formatDuration(425))
    }

    // ---- Water ----
    @Test fun waterProgressIsClamped() {
        assertEquals(0.5f, WaterCalculator.progress(1000, 2000), 0.0001f)
        assertEquals(1f, WaterCalculator.progress(3000, 2000), 0.0001f)
        assertEquals(0f, WaterCalculator.progress(500, 0), 0.0001f)
        assertEquals(0, WaterCalculator.remainingMl(2500, 2000))
        assertEquals(750, WaterCalculator.remainingMl(1250, 2000))
    }

    @Test fun waterAmountValidation() {
        assertTrue(WaterCalculator.isValidAmount(250))
        assertFalse(WaterCalculator.isValidAmount(0))
        assertFalse(WaterCalculator.isValidAmount(2001))
        assertFalse(WaterCalculator.isValidAmount(null))
    }

    // ---- Nutrition ----
    @Test fun scaleAndTotal() {
        val m = NutritionCalculator.scale(Macros(100, 5.0, 10.0, 2.0), 1.5)
        assertEquals(Macros(150, 7.5, 15.0, 3.0), m)
        val t = NutritionCalculator.total(listOf(m, Macros(50, 1.0, 1.0, 1.0)))
        assertEquals(200, t.kcal)
        assertEquals(8.5, t.proteinG, 0.001)
    }

    @Test fun proteinGuideSafetyRules() {
        assertEquals(56, NutritionCalculator.proteinGuideG(70.0, 30, false))
        assertNull(NutritionCalculator.proteinGuideG(70.0, 16, false))
        assertNull(NutritionCalculator.proteinGuideG(70.0, 30, true))
    }

    @Test fun remainingKcalOnlyWithTarget() {
        assertNull(NutritionCalculator.remainingKcal(null, 900))
        assertEquals(1100, NutritionCalculator.remainingKcal(2000, 900))
    }

    @Test fun servingsAndMacroValidation() {
        assertTrue(NutritionCalculator.isValidServings(1.0))
        assertFalse(NutritionCalculator.isValidServings(0.1))
        assertFalse(NutritionCalculator.isValidServings(25.0))
        assertFalse(NutritionCalculator.isValidMacros(Macros(-1, 0.0, 0.0, 0.0)))
        assertTrue(NutritionCalculator.isValidMacros(Macros(300, 10.0, 40.0, 10.0)))
    }

    @Test fun catalogRespectsDiet() {
        val vegan = FoodCatalog.search("", DietPreference.VEGAN)
        assertTrue(vegan.none { it.animalProduct || it.nonVeg || it.egg })
        val veg = FoodCatalog.search("", DietPreference.VEGETARIAN)
        assertTrue(veg.none { it.nonVeg || it.egg })
        assertTrue(veg.any { it.name.startsWith("Paneer") })
        val egg = FoodCatalog.search("egg", DietPreference.EGGETARIAN)
        assertTrue(egg.isNotEmpty())
        assertTrue(FoodCatalog.search("chicken", DietPreference.NO_PREFERENCE).isNotEmpty())
    }
}
