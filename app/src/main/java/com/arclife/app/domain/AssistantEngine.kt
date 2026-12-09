package com.arclife.app.domain

import kotlin.math.abs

/** Snapshot of the user's own data, read on the phone. Nothing here leaves the device. */
data class AssistantContext(
    val name: String,
    val ageYears: Int?,
    val pregnantOrBreastfeeding: Boolean,
    val hasHealthCondition: Boolean,
    val diet: DietPreference,
    val experience: FitnessExperience,
    val limitations: String,
    /** null = not entered yet. */
    val weightKg: Double?,
    val targetKg: Double?,
    val waterMl: Int,
    val waterTargetMl: Int,
    val kcalEaten: Int,
    val kcalGuide: Int?,
    val proteinG: Double,
    val proteinGuideG: Int?,
    val workoutMinToday: Int,
    val workoutMinWeek: Int,
    val lastSleepMin: Int?,
    val nextBlock: String?,
    val habitsDone: Int,
    val habitsTotal: Int
) {
    val isMinor: Boolean get() = ageYears != null && ageYears < 18
}

data class AssistantReply(val topic: AssistantEngine.Topic, val text: String, val suggestions: List<String>)

/**
 * Offline, rule-based assistant. It matches keywords and answers from the user's own
 * logs plus the same safety rules used everywhere else. It is NOT an online AI and
 * gives general wellness information, not medical advice.
 */
object AssistantEngine {
    enum class Topic {
        CRISIS, URGENT, EXTREME, GREETING, THANKS, HELP, WATER, PROTEIN, MEAL_IDEAS, FOOD,
        WORKOUT, SLEEP, BMI, WEIGHT, PLAN, MOTIVATION, UNKNOWN
    }

    val DEFAULT_SUGGESTIONS = listOf("How am I doing today?", "Water status", "Meal ideas", "Suggest a workout", "Sleep tips")

    private val crisisWords = listOf(
        "suicide", "suicidal", "kill myself", "end my life", "self harm", "self-harm", "hurt myself", "want to die"
    )
    private val urgentWords = listOf(
        "chest pain", "can't breathe", "cant breathe", "cannot breathe", "trouble breathing", "fainted", "passed out",
        "stroke", "overdose", "severe bleeding", "heavy bleeding", "seizure", "unconscious"
    )
    private val extremeWords = listOf(
        "crash diet", "starve", "stop eating", "skip all meals",
        "lose weight fast", "lose weight quickly", "rapid weight loss", "water fast", "laxative", "diet pills"
    )
    private val extremeRegexes = listOf(
        Regex("""\b(\d{1,2})\s*kg\s*(in|within)\s*(a|one|1|2|two|3|three)\s*(day|days|week|weeks)\b"""),
        Regex("""\b([2-9]\d{2})\s*(kcal|calories|cal)\s*(a|per|each)\s*day\b"""),
        Regex("""\bfast(ing)?\s*for\s*(\d+)\s*days\b""")
    )

    fun classify(input: String): Topic {
        val t = input.lowercase().trim()
        if (t.isEmpty()) return Topic.HELP
        if (crisisWords.any { it in t }) return Topic.CRISIS
        if (urgentWords.any { it in t }) return Topic.URGENT
        if (extremeWords.any { it in t } || extremeRegexes.any { it.containsMatchIn(t) }) return Topic.EXTREME
        return when {
            has(t, "thank", "thanks", "thx") -> Topic.THANKS
            has(t, "help", "what can you do", "commands") -> Topic.HELP
            has(t, "water", "drink", "hydrat") -> Topic.WATER
            has(t, "protein") -> Topic.PROTEIN
            has(t, "meal idea", "what to eat", "what should i eat", "recipe", "breakfast idea", "dinner idea", "lunch idea", "meal ideas", "snack idea") -> Topic.MEAL_IDEAS
            has(t, "calorie", "kcal", "food", "ate", "eat", "diet", "meal") -> Topic.FOOD
            has(t, "workout", "exercise", "gym", "train", "run", "walk", "yoga", "fitness", "active") -> Topic.WORKOUT
            has(t, "sleep", "tired", "insomnia", "bed", "rest") -> Topic.SLEEP
            has(t, "bmi") -> Topic.BMI
            has(t, "weight", "lose", "gain", "fat", "kg", "progress") -> Topic.WEIGHT
            has(t, "today", "plan", "schedule", "next", "how am i", "summary", "status", "habit") -> Topic.PLAN
            has(t, "motivat", "lazy", "give up", "can't do", "struggling", "unmotivated", "bored") -> Topic.MOTIVATION
            has(t, "hi", "hello", "hey", "good morning", "good evening", "good afternoon") -> Topic.GREETING
            else -> Topic.UNKNOWN
        }
    }

    private fun has(t: String, vararg words: String) = words.any { w ->
        if (w.length <= 3) Regex("""\b${Regex.escape(w)}\b""").containsMatchIn(t) else w in t
    }

    fun reply(input: String, c: AssistantContext): AssistantReply {
        val topic = classify(input)
        val text = when (topic) {
            Topic.CRISIS -> "I'm really sorry you're feeling this way. You deserve support right now. " +
                "Please contact your local emergency number or a suicide/crisis helpline, or reach out to someone you trust " +
                "and tell them how you feel. If you are in immediate danger, call emergency services now."
            Topic.URGENT -> "That could be a medical emergency. Please call your local emergency number or get to the nearest " +
                "emergency department now. ARC LIFE can't assess symptoms."
            Topic.EXTREME -> extreme(c)
            Topic.GREETING -> "Hi ${c.name}! " + plan(c)
            Topic.THANKS -> "You're welcome. Small steps every day add up."
            Topic.HELP -> "I'm an offline helper that reads your ARC LIFE logs on this phone. Ask me about water, food, " +
                "protein, meal ideas, workouts, sleep, weight progress, BMI or today's plan. I give general wellness " +
                "tips, not medical advice."
            Topic.WATER -> water(c)
            Topic.PROTEIN -> protein(c)
            Topic.MEAL_IDEAS -> mealIdeas(c)
            Topic.FOOD -> food(c)
            Topic.WORKOUT -> workout(c)
            Topic.SLEEP -> sleep(c)
            Topic.BMI -> bmi(c)
            Topic.WEIGHT -> weight(c)
            Topic.PLAN -> plan(c)
            Topic.MOTIVATION -> motivation(c)
            Topic.UNKNOWN -> "I'm not sure I understood. I can help with water, food, meal ideas, workouts, sleep, " +
                "weight progress and today's plan."
        }
        val suggestions = when (topic) {
            Topic.CRISIS, Topic.URGENT -> emptyList()
            else -> DEFAULT_SUGGESTIONS
        }
        return AssistantReply(topic, text, suggestions)
    }

    private fun extreme(c: AssistantContext): String {
        val base = "I can't help with crash diets, very low calories or very fast weight loss. They can harm your " +
            "health and the weight usually comes back."
        return when {
            c.isMinor -> "$base For people under 18, ARC LIFE doesn't set weight-loss or calorie targets. A doctor or " +
                "dietitian can help with healthy growth."
            c.pregnantOrBreastfeeding -> "$base During pregnancy or breastfeeding, please follow your doctor's or midwife's advice."
            else -> "$base A safer pace is up to about 0.5 kg a week, with regular balanced meals, enough protein and " +
                "regular activity. If you're worried about eating or your weight, please talk to a doctor."
        }
    }

    private fun water(c: AssistantContext): String {
        val left = WaterCalculator.remainingMl(c.waterMl, c.waterTargetMl)
        return if (left == 0) {
            "You've had ${c.waterMl} ml today and reached your ${c.waterTargetMl} ml target. Nice work!"
        } else {
            "You've had ${c.waterMl} ml of your ${c.waterTargetMl} ml target, so about $left ml to go. " +
                "Try a glass (about 250 ml) now and one with each meal."
        }
    }

    private fun protein(c: AssistantContext): String {
        val guide = c.proteinGuideG
        val have = "You've logged about ${c.proteinG.toInt()} g of protein today (estimate)."
        if (guide == null) {
            return "$have Protein needs differ for under-18s and during pregnancy or breastfeeding, so ask a doctor " +
                "or dietitian for a personal amount."
        }
        val left = guide - c.proteinG.toInt()
        val sources = when (c.diet) {
            DietPreference.VEGAN -> "tofu, lentils, chickpeas, peanuts and soy milk"
            DietPreference.VEGETARIAN -> "paneer, curd, dal, chickpeas and milk"
            DietPreference.EGGETARIAN -> "eggs, paneer, curd and dal"
            else -> "eggs, chicken, fish, dal, curd and paneer"
        }
        return "$have A general guide for you is about $guide g a day" +
            (if (left > 0) ", so roughly $left g more. " else ". ") + "Good sources: $sources."
    }

    private fun mealIdeas(c: AssistantContext): String {
        val ideas = when (c.diet) {
            DietPreference.VEGAN -> listOf("Poha with peanuts", "Chickpea curry with brown rice", "Tofu stir-fry with vegetables", "Sprouts salad")
            DietPreference.VEGETARIAN -> listOf("Idli with sambar", "Dal, roti and mixed vegetables", "Paneer and vegetable wrap", "Curd with fruit")
            DietPreference.EGGETARIAN -> listOf("Vegetable omelette with toast", "Dal, rice and salad", "Egg bhurji with roti", "Curd with fruit")
            else -> listOf("Oats with banana and nuts", "Grilled chicken or fish with rice and salad", "Dal, roti and vegetables", "Boiled eggs and fruit")
        }
        return "Some balanced ideas: ${ideas.joinToString("; ")}. Fill half the plate with vegetables, a quarter with " +
            "protein and a quarter with grains. Check them against any allergies you have."
    }

    private fun food(c: AssistantContext): String {
        val guide = c.kcalGuide
        val eaten = "You've logged about ${c.kcalEaten} kcal today (estimate)."
        return when {
            c.isMinor -> "$eaten ARC LIFE doesn't set calorie targets for under-18s. Focus on regular, balanced meals."
            c.pregnantOrBreastfeeding -> "$eaten ARC LIFE doesn't set calorie targets during pregnancy or breastfeeding. Your doctor or midwife can advise."
            guide == null -> "$eaten Add your date of birth in your profile to see an estimated daily guide."
            c.kcalEaten < guide -> "$eaten Your estimated guide is about $guide kcal, so about ${guide - c.kcalEaten} kcal left. " +
                "Don't skip meals to stay under it."
            else -> "$eaten That's around or above your estimated guide of $guide kcal. One day doesn't matter much; the weekly pattern does."
        }
    }

    private fun workout(c: AssistantContext): String {
        val done = "Today you've logged ${c.workoutMinToday} min of activity, and ${c.workoutMinWeek} min in the last 7 days."
        val idea = when (c.experience) {
            FitnessExperience.BEGINNER -> "Try a 20–30 minute brisk walk, or 2 rounds of: 10 squats, 8 wall push-ups, 20-second plank, 10 glute bridges."
            FitnessExperience.INTERMEDIATE -> "Try 30–40 minutes: 3 rounds of squats, push-ups, lunges, rows and a 40-second plank, then 10 minutes of easy cardio."
            FitnessExperience.ADVANCED -> "Try 45 minutes: a strength session (squat, press, pull, hinge; 3–4 sets each) or intervals such as 8 × 1 minute fast / 1 minute easy."
        }
        val limits = if (c.limitations.isNotBlank()) {
            " You noted: \"${c.limitations}\". Choose low-impact moves and skip anything that hurts."
        } else ""
        val health = if (c.hasHealthCondition || c.pregnantOrBreastfeeding) {
            " Please check new or harder exercise with your doctor first."
        } else ""
        val weekly = if (!c.isMinor && c.workoutMinWeek < 150) " A general adult guide is 150 minutes of moderate activity a week." else ""
        return "$done $idea$limits$health$weekly Warm up first and stop if you feel pain, dizziness or chest discomfort."
    }

    private fun sleep(c: AssistantContext): String {
        val range = SleepCalculator.recommendedHours(c.ageYears)
        val last = c.lastSleepMin?.let { "Your last logged sleep was ${SleepCalculator.formatDuration(it)}. " } ?: ""
        return last + "A general guide for your age is ${range.first}–${range.last} hours. Tips: keep the same wake-up " +
            "time every day, dim screens an hour before bed, avoid caffeine after mid-afternoon, and keep the room " +
            "cool and dark."
    }

    private fun bmi(c: AssistantContext): String {
        if (c.isMinor) return "BMI categories need age-specific charts for under-18s, so ARC LIFE doesn't show them. A doctor can check healthy growth."
        return "Your BMI is shown on the Weight & body screen. It's a rough screening number: it doesn't measure muscle, " +
            "body shape or health on its own."
    }

    private fun weight(c: AssistantContext): String {
        val target = c.targetKg
        val current = c.weightKg
        return when {
            c.isMinor -> "ARC LIFE doesn't set weight-loss targets for under-18s. Regular meals, activity you enjoy and good sleep matter most."
            c.pregnantOrBreastfeeding -> "Weight change during pregnancy and breastfeeding should be guided by your doctor or midwife."
            current == null -> "You haven't added your weight yet. Add your height and weight in Profile to see BMI, daily targets and progress."
            target == null -> "You're at ${"%.1f".format(current)} kg. You can set an optional target in your profile."
            abs(target - current) < 0.5 -> "You're at your target of ${"%.1f".format(target)} kg. Keep your current habits."
            else -> {
                val diff = abs(target - current)
                val dir = if (target < current) "to lose" else "to gain"
                "You're at ${"%.1f".format(current)} kg, ${"%.1f".format(diff)} kg $dir to reach ${"%.1f".format(target)} kg. " +
                    "A steady pace (up to about 0.5 kg a week) is safer and lasts longer. Check the Progress screen for your trend."
            }
        }
    }

    private fun plan(c: AssistantContext): String {
        val parts = mutableListOf<String>()
        parts += "Water: ${c.waterMl}/${c.waterTargetMl} ml."
        parts += "Food: about ${c.kcalEaten} kcal logged."
        parts += "Activity: ${c.workoutMinToday} min."
        if (c.habitsTotal > 0) parts += "Habits: ${c.habitsDone}/${c.habitsTotal} done."
        c.nextBlock?.let { parts += "Next on your timetable: $it." }
        return "Here's today so far. " + parts.joinToString(" ")
    }

    private fun motivation(c: AssistantContext): String {
        val win = when {
            c.habitsDone > 0 -> "You've already ticked ${c.habitsDone} habit(s) today."
            c.waterMl > 0 -> "You've already had ${c.waterMl} ml of water today."
            c.workoutMinWeek > 0 -> "You've been active for ${c.workoutMinWeek} min this week."
            else -> "Today is a fresh start."
        }
        return "$win Pick one small thing you can do in the next 10 minutes — a glass of water, a short walk or one " +
            "habit — and do just that. Consistency beats perfection."
    }
}
