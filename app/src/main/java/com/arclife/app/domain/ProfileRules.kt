package com.arclife.app.domain

/** First-launch setup asks only for a name and a gender option. */
object OnboardingRules {
    const val MAX_NAME = 40

    fun validateName(name: String): String? {
        val n = name.trim()
        return when {
            n.isEmpty() -> "Please enter a name or nickname"
            n.length > MAX_NAME -> "Please use $MAX_NAME characters or fewer"
            else -> null
        }
    }

    /** "Prefer not to say" is a valid answer; only "nothing chosen" is not. */
    fun validateGender(gender: Gender?): String? = if (gender == null) "Please choose one option" else null
}

/** Height and weight are optional; when given they must be plausible. */
object BodyRules {
    val HEIGHT_RANGE_CM = 50f..260f
    val WEIGHT_RANGE_KG = 20f..400f

    fun heightError(value: Float?): String? =
        if (value != null && value !in HEIGHT_RANGE_CM) "Enter height in cm (50–260) or leave blank" else null

    fun weightError(value: Float?): String? =
        if (value != null && value !in WEIGHT_RANGE_KG) "Enter weight in kg (20–400) or leave blank" else null

    fun hasBodyData(heightCm: Float?, weightKg: Float?): Boolean = heightCm != null && weightKg != null
}

/** Women's Health is only for people who chose "Female", and only when its own switch is on. */
object WomensHealthRules {
    fun isAvailable(gender: Gender?): Boolean = gender == Gender.FEMALE

    fun isVisible(gender: Gender?, switchOn: Boolean): Boolean = isAvailable(gender) && switchOn

    /**
     * True when a gender change would hide existing cycle data, so the app must ask
     * the user whether to keep it (hidden) or delete it. Data is never deleted silently.
     */
    fun mustAskAboutCycleData(oldGender: Gender?, newGender: Gender?, hasCycleData: Boolean): Boolean =
        hasCycleData && isAvailable(oldGender) && !isAvailable(newGender)
}

/**
 * Android can't block uninstalling from its own settings or home screen, so the in-app
 * "Uninstall ARC LIFE" button is only enabled shortly after a verified full export.
 */
object UninstallRules {
    const val EXPORT_VALID_MS = 5 * 60 * 1000L

    fun canUninstall(lastExportAtMs: Long, nowMs: Long, exportFileExists: Boolean, exportFileBytes: Long): Boolean {
        if (lastExportAtMs <= 0L || !exportFileExists || exportFileBytes <= 0L) return false
        val age = nowMs - lastExportAtMs
        return age in 0..EXPORT_VALID_MS
    }

    /** Seconds the export stays valid for (0 when expired). */
    fun secondsLeft(lastExportAtMs: Long, nowMs: Long): Long {
        if (lastExportAtMs <= 0L) return 0L
        val left = EXPORT_VALID_MS - (nowMs - lastExportAtMs)
        return if (left <= 0L || nowMs < lastExportAtMs) 0L else (left + 999) / 1000
    }
}
