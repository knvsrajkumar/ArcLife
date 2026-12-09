package com.arclife.app.domain

enum class ActivityLevel(val label: String, val multiplier: Double) {
    SEDENTARY("Sedentary (little or no exercise)", 1.2),
    LIGHT("Lightly active (1–3 days/week)", 1.375),
    MODERATE("Moderately active (3–5 days/week)", 1.55),
    ACTIVE("Very active (6–7 days/week)", 1.725),
    ATHLETE("Extra active (hard training or physical job)", 1.9);

    companion object {
        fun from(name: String?): ActivityLevel = entries.firstOrNull { it.name == name } ?: LIGHT
    }
}

enum class FitnessExperience(val label: String) {
    BEGINNER("Beginner"),
    INTERMEDIATE("Intermediate"),
    ADVANCED("Advanced");

    companion object {
        fun from(name: String?): FitnessExperience =
            entries.firstOrNull { it.name == name } ?: BEGINNER
    }
}

enum class DietPreference(val label: String) {
    NO_PREFERENCE("No preference"),
    VEGETARIAN("Vegetarian"),
    EGGETARIAN("Eggetarian"),
    NON_VEGETARIAN("Non-vegetarian"),
    VEGAN("Vegan");

    companion object {
        fun from(name: String?): DietPreference =
            entries.firstOrNull { it.name == name } ?: NO_PREFERENCE
    }
}

/** Optional. Used ONLY to pick a calorie-estimate formula, never to assume health needs. */
enum class Gender(val label: String) {
    FEMALE("Female"),
    MALE("Male"),
    OTHER("Other"),
    PREFER_NOT("Prefer not to say");

    companion object {
        fun from(name: String?): Gender? = entries.firstOrNull { it.name == name }
    }
}
