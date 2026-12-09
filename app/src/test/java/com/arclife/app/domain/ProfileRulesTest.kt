package com.arclife.app.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ProfileRulesTest {

    // ---- Onboarding ----
    @Test fun nameRequiredAndLimited() {
        assertNotNull(OnboardingRules.validateName("   "))
        assertNull(OnboardingRules.validateName("Sam"))
        assertNotNull(OnboardingRules.validateName("x".repeat(41)))
    }

    @Test fun everyGenderOptionIsValidButNoneIsNot() {
        Gender.entries.forEach { assertNull(OnboardingRules.validateGender(it)) }
        assertNotNull(OnboardingRules.validateGender(null))
        assertEquals(4, Gender.entries.size)
    }

    // ---- Body data ----
    @Test fun heightAndWeightOptionalButPlausible() {
        assertNull(BodyRules.heightError(null))
        assertNull(BodyRules.weightError(null))
        assertNull(BodyRules.heightError(170f))
        assertNotNull(BodyRules.heightError(10f))
        assertNotNull(BodyRules.weightError(500f))
        assertTrue(BodyRules.hasBodyData(170f, 70f))
        assertFalse(BodyRules.hasBodyData(170f, null))
        assertFalse(BodyRules.hasBodyData(null, 70f))
    }

    // ---- Women's health ----
    @Test fun onlyFemaleWithSwitchOnSeesWomensHealth() {
        assertTrue(WomensHealthRules.isVisible(Gender.FEMALE, true))
        assertFalse(WomensHealthRules.isVisible(Gender.FEMALE, false))
        assertFalse(WomensHealthRules.isVisible(Gender.MALE, true))
        assertFalse(WomensHealthRules.isVisible(Gender.OTHER, true))
        assertFalse(WomensHealthRules.isVisible(Gender.PREFER_NOT, true))
        assertFalse(WomensHealthRules.isVisible(null, true))
        assertTrue(WomensHealthRules.isAvailable(Gender.FEMALE))
        assertFalse(WomensHealthRules.isAvailable(Gender.MALE))
    }

    @Test fun askBeforeHidingCycleData() {
        assertTrue(WomensHealthRules.mustAskAboutCycleData(Gender.FEMALE, Gender.MALE, hasCycleData = true))
        assertFalse(WomensHealthRules.mustAskAboutCycleData(Gender.FEMALE, Gender.MALE, hasCycleData = false))
        assertFalse(WomensHealthRules.mustAskAboutCycleData(Gender.FEMALE, Gender.FEMALE, true))
        assertFalse(WomensHealthRules.mustAskAboutCycleData(Gender.MALE, Gender.FEMALE, true))
    }

    // ---- Uninstall gate ----
    private val now = 10_000_000L

    @Test fun uninstallNeedsRecentVerifiedExport() {
        assertTrue(UninstallRules.canUninstall(now - 60_000, now, true, 1200))
        assertTrue(UninstallRules.canUninstall(now - UninstallRules.EXPORT_VALID_MS, now, true, 1200))
        assertFalse(UninstallRules.canUninstall(now - UninstallRules.EXPORT_VALID_MS - 1, now, true, 1200))
        assertFalse(UninstallRules.canUninstall(0, now, true, 1200))
        assertFalse(UninstallRules.canUninstall(now - 1000, now, false, 1200))
        assertFalse(UninstallRules.canUninstall(now - 1000, now, true, 0))
        assertFalse(UninstallRules.canUninstall(now + 60_000, now, true, 1200)) // clock moved back
    }

    @Test fun secondsLeftCountsDown() {
        assertEquals(300L, UninstallRules.secondsLeft(now, now))
        assertEquals(240L, UninstallRules.secondsLeft(now - 60_000, now))
        assertEquals(0L, UninstallRules.secondsLeft(now - 400_000, now))
        assertEquals(0L, UninstallRules.secondsLeft(0, now))
    }

    // ---- Health maths without height/weight ----
    private fun inputs(weight: Double?, height: Double?, age: Int? = 30) = HealthCalculator.Inputs(
        weight, height, null, age, Gender.FEMALE, ActivityLevel.LIGHT, false, false
    )

    @Test fun missingBodyDataGivesNoTargetsButDefaultWater() {
        listOf(inputs(null, null), inputs(70.0, null), inputs(null, 170.0)).forEach {
            val g = HealthCalculator.guidance(it)
            assertTrue(g.missingBodyData)
            assertNull(g.bmi)
            assertNull(g.calorieTarget)
            assertNull(g.maintenanceCalories)
            assertTrue(g.notes.contains(HealthCalculator.MISSING_BODY_NOTE))
        }
        assertEquals(HealthCalculator.DEFAULT_WATER_ML, HealthCalculator.guidance(inputs(null, 170.0)).waterTargetMl)
        // Weight alone is enough for a weight-based water target.
        assertEquals(HealthCalculator.waterTargetMl(70.0), HealthCalculator.guidance(inputs(70.0, null)).waterTargetMl)
    }

    @Test fun completeBodyDataStillGivesTargets() {
        val g = HealthCalculator.guidance(inputs(70.0, 170.0))
        assertFalse(g.missingBodyData)
        assertNotNull(g.bmi)
        assertNotNull(g.calorieTarget)
    }

    @Test fun waterDefaultHelper() {
        assertEquals(2000, HealthCalculator.waterTargetOrDefault(null))
        assertEquals(HealthCalculator.waterTargetMl(80.0), HealthCalculator.waterTargetOrDefault(80.0))
    }
}
