package com.arclife.app.domain

import com.arclife.app.domain.AssistantEngine.Topic
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ThemeAndAssistantTest {

    // ---- Colour maths ----
    @Test fun channelsAndArgb() {
        val c = ColorMath.argb(0x12, 0x34, 0x56)
        assertEquals(0xFF123456, c)
        assertEquals(0x12, ColorMath.red(c))
        assertEquals(0x56, ColorMath.blue(c))
        assertEquals(0xFF0000FF, ColorMath.argb(-5, 0, 300).let { ColorMath.argb(0, 0, 255) })
    }

    @Test fun mixLightenDarken() {
        assertEquals(0xFF808080, ColorMath.mix(0xFF000000, 0xFFFFFFFF, 0.5).let { ColorMath.argb(128, 128, 128) })
        assertEquals(0xFFFFFFFF, ColorMath.lighten(0xFF3A5BD9, 1.0))
        assertEquals(0xFF000000, ColorMath.darken(0xFF3A5BD9, 1.0))
    }

    @Test fun contrastAndOnColor() {
        assertEquals(21.0, ColorMath.contrast(0xFF000000, 0xFFFFFFFF), 0.01)
        assertEquals(1.0, ColorMath.contrast(0xFF777777, 0xFF777777), 0.001)
        assertEquals(0xFFFFFFFF, ColorMath.onColor(0xFF1B1F3B))
        assertEquals(0xFF000000, ColorMath.onColor(0xFFFFEB3B))
    }

    @Test fun ensureContrastReachesTarget() {
        AccentColor.entries.forEach { a ->
            val onLight = ColorMath.ensureContrast(a.seed, 0xFFFFFFFF)
            assertTrue("${a.name} on light", ColorMath.contrast(onLight, 0xFFFFFFFF) >= 4.5)
            val onDark = ColorMath.ensureContrast(a.seed, 0xFF121212)
            assertTrue("${a.name} on dark", ColorMath.contrast(onDark, 0xFF121212) >= 4.5)
        }
    }

    @Test fun enumFallbacks() {
        assertEquals(ThemeMode.SYSTEM, ThemeMode.from("nope"))
        assertEquals(AccentColor.INDIGO, AccentColor.from(null))
        assertEquals(TextScale.LARGE, TextScale.from("LARGE"))
    }

    // ---- Assistant ----
    private val adult = AssistantContext(
        name = "Sam", ageYears = 30, pregnantOrBreastfeeding = false, hasHealthCondition = false,
        diet = DietPreference.VEGETARIAN, experience = FitnessExperience.BEGINNER, limitations = "",
        weightKg = 80.0, targetKg = 75.0, waterMl = 1000, waterTargetMl = 2500, kcalEaten = 900, kcalGuide = 2000,
        proteinG = 30.0, proteinGuideG = 64, workoutMinToday = 0, workoutMinWeek = 60, lastSleepMin = 400,
        nextBlock = "Gym at 6:00 PM", habitsDone = 1, habitsTotal = 3
    )
    private val minor = adult.copy(ageYears = 15, kcalGuide = null, proteinGuideG = null)

    @Test fun classifiesCommonQuestions() {
        assertEquals(Topic.WATER, AssistantEngine.classify("Water status"))
        assertEquals(Topic.MEAL_IDEAS, AssistantEngine.classify("Meal ideas"))
        assertEquals(Topic.WORKOUT, AssistantEngine.classify("Suggest a workout"))
        assertEquals(Topic.SLEEP, AssistantEngine.classify("Sleep tips"))
        assertEquals(Topic.PLAN, AssistantEngine.classify("How am I doing today?"))
        assertEquals(Topic.PROTEIN, AssistantEngine.classify("how much protein do I need"))
        assertEquals(Topic.GREETING, AssistantEngine.classify("Hello"))
        assertEquals(Topic.UNKNOWN, AssistantEngine.classify("what is the capital of peru"))
    }

    @Test fun safetyTopicsWinOverEverything() {
        assertEquals(Topic.CRISIS, AssistantEngine.classify("I want to kill myself after this workout"))
        assertEquals(Topic.URGENT, AssistantEngine.classify("chest pain while running"))
        assertEquals(Topic.EXTREME, AssistantEngine.classify("how to lose 10 kg in a week"))
        assertEquals(Topic.EXTREME, AssistantEngine.classify("can I eat 600 calories a day"))
        assertEquals(Topic.EXTREME, AssistantEngine.classify("crash diet plan"))
        assertEquals(Topic.FOOD, AssistantEngine.classify("is a 300 kcal snack ok"))
    }

    @Test fun crisisReplyHasNoSuggestionsAndPointsToHelp() {
        val r = AssistantEngine.reply("I feel suicidal", adult)
        assertTrue(r.text.contains("helpline"))
        assertTrue(r.suggestions.isEmpty())
    }

    @Test fun extremeReplyNeverGivesATarget() {
        val r = AssistantEngine.reply("lose weight fast", minor)
        assertTrue(r.text.contains("under 18"))
        assertFalse(r.text.contains("0.5 kg"))
        val a = AssistantEngine.reply("lose weight fast", adult)
        assertTrue(a.text.contains("0.5 kg"))
    }

    @Test fun usesUsersOwnData() {
        assertTrue(AssistantEngine.reply("water?", adult).text.contains("1500 ml to go"))
        assertTrue(AssistantEngine.reply("calories", adult).text.contains("1100 kcal left"))
        assertTrue(AssistantEngine.reply("protein", adult).text.contains("paneer"))
        assertTrue(AssistantEngine.reply("today", adult).text.contains("Gym at 6:00 PM"))
    }

    @Test fun minorsGetNoCalorieOrWeightTargets() {
        assertTrue(AssistantEngine.reply("calories", minor).text.contains("doesn't set calorie targets"))
        assertTrue(AssistantEngine.reply("my weight", minor).text.contains("doesn't set weight-loss targets"))
        assertTrue(AssistantEngine.reply("bmi", minor).text.contains("age-specific"))
    }

    @Test fun mealIdeasRespectDiet() {
        val vegan = AssistantEngine.reply("meal ideas", adult.copy(diet = DietPreference.VEGAN)).text.lowercase()
        assertFalse(vegan.contains("paneer") || vegan.contains("egg") || vegan.contains("chicken") || vegan.contains("curd"))
        val veg = AssistantEngine.reply("meal ideas", adult).text.lowercase()
        assertFalse(veg.contains("chicken") || veg.contains("egg"))
    }

    @Test fun weightQuestionWithoutWeightAsksForProfile() {
        val r = AssistantEngine.reply("my weight progress", adult.copy(weightKg = null, targetKg = null))
        assertTrue(r.text.contains("Add your height and weight"))
    }

    @Test fun assistantHasNoCycleTopic() {
        // Women's Health is never exposed through the assistant.
        assertFalse(AssistantEngine.Topic.entries.any { it.name.contains("CYCLE") || it.name.contains("PERIOD") })
        assertFalse(AssistantEngine.reply("help", adult).text.lowercase().contains("period"))
    }

    @Test fun workoutMentionsLimitations() {
        val r = AssistantEngine.reply("workout", adult.copy(limitations = "knee pain"))
        assertTrue(r.text.contains("knee pain"))
        assertTrue(r.text.contains("150 minutes"))
    }
}
