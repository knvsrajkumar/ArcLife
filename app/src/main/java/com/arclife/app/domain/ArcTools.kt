package com.arclife.app.domain

import java.time.DayOfWeek
import java.time.LocalDate

/** What the app does with one ARC tool call (pure mapping, unit tested). */
sealed interface ArcToolAction {
    /** A change: shown as an Apply / Edit / Cancel card first. */
    data class Card(val intent: ChatIntent) : ArcToolAction
    /** Read-only: the app answers at once and sends the result back to ARC. */
    data class Query(val kind: QueryKind, val days: Int = 1) : ArcToolAction
    /** Open a screen. */
    data class Open(val screen: String) : ArcToolAction
    /** The call can't be used; [reason] goes back to ARC so it can ask the user. */
    data class Invalid(val reason: String) : ArcToolAction
}

enum class QueryKind { TODAY, PROGRESS }

object ArcTools {
    val NAMES = setOf(
        "get_today_summary", "log_water", "log_food", "log_workout", "set_alarm", "set_water_reminder",
        "create_timetable", "edit_timetable_slot", "cancel_date", "set_theme", "set_font", "set_app_name",
        "get_progress", "start_food_scan", "export_data"
    )

    fun map(name: String, argumentsJson: String, today: LocalDate = LocalDate.now()): ArcToolAction {
        if (name !in NAMES) return ArcToolAction.Invalid("Unknown tool $name.")
        @Suppress("UNCHECKED_CAST")
        val a: Map<String, Any?> = try {
            (MiniJson.parse(argumentsJson.ifBlank { "{}" }) as? Map<String, Any?>) ?: emptyMap()
        } catch (e: Exception) {
            return ArcToolAction.Invalid("The arguments were not valid JSON.")
        }
        fun str(k: String): String? = (a[k] as? String)?.trim()?.takeIf { it.isNotEmpty() }
        fun num(k: String): Double? = when (val v = a[k]) {
            is Number -> v.toDouble()
            is String -> v.trim().toDoubleOrNull()
            else -> null
        }

        return when (name) {
            "get_today_summary" -> ArcToolAction.Query(QueryKind.TODAY)
            "get_progress" -> ArcToolAction.Query(QueryKind.PROGRESS, (num("days")?.toInt() ?: 7).coerceIn(1, 90))
            "start_food_scan" -> ArcToolAction.Open("food_scan")
            "export_data" -> ArcToolAction.Card(ChatIntent.ExportData)
            "log_water" -> {
                val ml = num("ml")?.toInt() ?: return ArcToolAction.Invalid("ml is required.")
                if (ml !in 50..2000) ArcToolAction.Invalid("Water must be 50 to 2000 ml at a time.")
                else ArcToolAction.Card(ChatIntent.AddWater(ml, today))
            }
            "log_food" -> {
                val food = str("name") ?: return ArcToolAction.Invalid("name is required.")
                val meal = mealOf(str("meal"), today)
                val item = FoodCatalog.search(food).firstOrNull()
                    ?: return ArcToolAction.Card(ChatIntent.MealNotFound(food, meal))
                val servings = num("servings")
                    ?: num("grams")?.let { g -> servingGrams(item.serving)?.let { g / it } }
                    ?: 1.0
                ArcToolAction.Card(ChatIntent.AddMeal(meal, item, servings.coerceIn(NutritionCalculator.MIN_SERVINGS, 20.0), today))
            }
            "log_workout" -> {
                val minutes = num("minutes")?.toInt() ?: return ArcToolAction.Invalid("minutes is required.")
                if (minutes !in 1..300) return ArcToolAction.Invalid("Minutes must be 1 to 300.")
                ArcToolAction.Card(ChatIntent.AddWorkout(workoutOf(str("type")), minutes, intensityOf(str("intensity")), today))
            }
            "set_alarm" -> {
                val t = str("time")?.let { clock(it) } ?: return ArcToolAction.Invalid("time must be HH:mm.")
                ArcToolAction.Card(ChatIntent.AddReminder(str("label") ?: "Reminder", t, daysOf(str("days"))))
            }
            "set_water_reminder" -> {
                val every = num("every_minutes")?.toInt() ?: return ArcToolAction.Invalid("every_minutes is required.")
                if (every !in 15..240) return ArcToolAction.Invalid("every_minutes must be 15 to 240.")
                val start = str("start")?.let { clock(it) } ?: 8 * 60
                val end = str("end")?.let { clock(it) } ?: 21 * 60
                if (end <= start) return ArcToolAction.Invalid("end must be after start.")
                ArcToolAction.Card(ChatIntent.AddIntervalReminder("Drink water", start, end, every))
            }
            "create_timetable" -> {
                val d = str("description") ?: return ArcToolAction.Invalid("description is required.")
                val parsed = ChatIntentParser.parse("make a timetable: $d", today)
                if (parsed is ChatIntent.CreateTimetable) ArcToolAction.Card(parsed)
                else ArcToolAction.Invalid("Couldn't build a timetable from that. Ask the user for activities with times, e.g. 'gym 6am, college 9 to 4'.")
            }
            "edit_timetable_slot" -> {
                val activity = str("activity") ?: return ArcToolAction.Invalid("activity is required.")
                val days = daysOf(str("days")).let { if (it.size == 7) emptySet() else it }
                if (a["remove"] == true) ArcToolAction.Card(ChatIntent.RemoveBlocks(activity, days))
                else {
                    val s = str("start")?.let { clock(it) }
                    val e = str("end")?.let { clock(it) }
                    if (s == null && e == null) ArcToolAction.Invalid("Give a new start or end time.")
                    else ArcToolAction.Card(ChatIntent.ChangeBlock(activity, days, s, e))
                }
            }
            "cancel_date" -> {
                val d = str("date")?.let { runCatching { LocalDate.parse(it) }.getOrNull() }
                    ?: return ArcToolAction.Invalid("date must be YYYY-MM-DD.")
                ArcToolAction.Card(ChatIntent.CancelDate(d))
            }
            "set_theme" -> ArcToolAction.Card(ChatIntent.ThemePrompt(str("name") ?: return ArcToolAction.Invalid("name is required.")))
            "set_font" -> {
                val q = str("name") ?: return ArcToolAction.Invalid("name is required.")
                val f = FontCatalog.search(q).firstOrNull() ?: return ArcToolAction.Invalid("No bundled font matches \"$q\".")
                ArcToolAction.Card(ChatIntent.TextStyleChange(null, f.id, forBody = true, scaleDelta = 0f, requested = q))
            }
            "set_app_name" -> {
                val n = str("name") ?: return ArcToolAction.Invalid("name is required.")
                ArcToolAction.Card(ChatIntent.RenameApp(n.take(30)))
            }
            else -> ArcToolAction.Invalid("Unknown tool $name.")
        }
    }

    /** "HH:mm" (24 h) or anything [TimeParser] understands ("7am", "6:30 pm"). */
    fun clock(s: String): Int? {
        val m = Regex("""^(\d{1,2}):(\d{2})$""").find(s.trim())
        if (m != null) {
            val h = m.groupValues[1].toInt()
            val min = m.groupValues[2].toInt()
            return if (h in 0..23 && min in 0..59) h * 60 + min else null
        }
        return TimeParser.parse(s.lowercase())
    }

    fun daysOf(s: String?): Set<DayOfWeek> {
        val t = s?.lowercase()?.trim().orEmpty()
        return when {
            t.isEmpty() || t == "daily" || t == "once" || t == "every day" -> DayOfWeek.entries.toSet()
            t == "weekdays" -> DayOfWeek.entries.filter { it.value <= 5 }.toSet()
            t == "weekends" -> setOf(DayOfWeek.SATURDAY, DayOfWeek.SUNDAY)
            else -> t.split(',', ' ', ';').mapNotNull { w ->
                val k = w.trim().take(3)
                DayOfWeek.entries.firstOrNull { it.name.lowercase().startsWith(k) && k.length == 3 }
            }.toSet().ifEmpty { DayOfWeek.entries.toSet() }
        }
    }

    fun mealOf(s: String?, today: LocalDate): MealType = when (s?.lowercase()) {
        "breakfast" -> MealType.BREAKFAST
        "lunch" -> MealType.LUNCH
        "dinner" -> MealType.DINNER
        "snack" -> MealType.SNACK
        else -> java.time.LocalTime.now().hour.let { h ->
            when (h) {
                in 5..10 -> MealType.BREAKFAST
                in 11..15 -> MealType.LUNCH
                in 19..23 -> MealType.DINNER
                else -> MealType.SNACK
            }
        }
    }

    fun workoutOf(s: String?): WorkoutType {
        val t = s?.lowercase().orEmpty()
        return when {
            t.isEmpty() -> WorkoutType.OTHER
            "walk" in t -> WorkoutType.WALKING
            "run" in t || "jog" in t -> WorkoutType.RUNNING
            "cycl" in t || "bike" in t -> WorkoutType.CYCLING
            "swim" in t -> WorkoutType.SWIMMING
            "gym" in t || "strength" in t || "weight" in t || "lift" in t -> WorkoutType.STRENGTH
            "yoga" in t || "stretch" in t -> WorkoutType.YOGA
            "hiit" in t || "circuit" in t -> WorkoutType.HIIT
            "sport" in t || "cricket" in t || "football" in t || "badminton" in t -> WorkoutType.SPORTS
            "danc" in t || "zumba" in t -> WorkoutType.DANCE
            else -> WorkoutType.OTHER
        }
    }

    fun intensityOf(s: String?): Intensity = when (s?.lowercase()) {
        "low", "light", "easy" -> Intensity.LIGHT
        "high", "hard", "vigorous" -> Intensity.VIGOROUS
        else -> Intensity.MODERATE
    }

    /** Grams in a serving text like "1 cup (160 g)" or "100 g". */
    fun servingGrams(serving: String): Double? =
        Regex("""(\d+(?:\.\d+)?)\s*(?:g|ml)\b""").find(serving)?.groupValues?.get(1)?.toDoubleOrNull()?.takeIf { it > 0 }
}
