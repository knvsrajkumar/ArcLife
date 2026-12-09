package com.arclife.app.domain

import java.time.DayOfWeek
import java.time.LocalDate

/**
 * What the user asked the coach to do. Every destructive or data-changing intent is shown
 * as a preview/action card first; nothing is applied until the user taps Apply.
 */
sealed class ChatIntent {
    /** Plain question answered by [AssistantEngine] (water status, meal ideas, ...). */
    data class Ask(val text: String) : ChatIntent()

    data class CreateTimetable(val plan: TimetablePlan, val replaceExisting: Boolean) : ChatIntent()

    /** Change one slot: "move gym to 7am on monday" / "change study to 8 to 10". */
    data class ChangeBlock(val activity: String, val days: Set<DayOfWeek>, val startMinutes: Int?, val endMinutes: Int?) : ChatIntent()

    /** Remove one activity ("remove gym on friday") or clear a whole day ("clear sunday"). */
    data class RemoveBlocks(val activity: String?, val days: Set<DayOfWeek>) : ChatIntent()

    /** "cancel 12 march" / "cancel tomorrow": removes that date's events and adds a 'Cancelled' all-day note. */
    data class CancelDate(val date: LocalDate) : ChatIntent()

    data class AddMeal(val meal: MealType, val food: FoodItem, val servings: Double, val day: LocalDate) : ChatIntent()

    /** Food words that matched nothing in the catalog; the UI offers search results as chips. */
    data class MealNotFound(val query: String, val meal: MealType) : ChatIntent()

    data class AddWater(val ml: Int, val day: LocalDate) : ChatIntent()

    data class AddWorkout(val type: WorkoutType, val minutes: Int, val intensity: Intensity, val day: LocalDate) : ChatIntent()

    data class AddReminder(val title: String, val timeMinutes: Int, val days: Set<DayOfWeek>) : ChatIntent()

    /** "Water reminder every 30 min": repeats from [startMinutes] to [endMinutes] every day. */
    data class AddIntervalReminder(val title: String, val startMinutes: Int, val endMinutes: Int, val everyMinutes: Int) : ChatIntent()

    data class AddEvent(val title: String, val date: LocalDate, val startMinutes: Int?) : ChatIntent()

    data class AddHabit(val title: String) : ChatIntent()

    object ShowProgress : ChatIntent()
    object ExportData : ChatIntent()
    object ShowTimetable : ChatIntent()

    /** [specText] is the generated theme (ThemeCodec) once a preview card exists. */
    data class ThemePrompt(val prompt: String, val specText: String? = null) : ChatIntent()
    data class RenameApp(val name: String) : ChatIntent()
    object SetLogo : ChatIntent()
    data class TextSize(val delta: Float) : ChatIntent()

    /** "use royal style", "font michroma bigger": preset and/or font (FontCatalog id) with an Apply card. */
    data class TextStyleChange(val preset: String?, val fontId: String?, val forBody: Boolean, val scaleDelta: Float, val requested: String?) : ChatIntent()

    object Undo : ChatIntent()
    object Help : ChatIntent()

    /** Something is missing; [question] is asked with [options] as quick-reply chips. */
    data class Clarify(val question: String, val options: List<String>, val pending: ChatIntent?) : ChatIntent()
}

/** Quick-reply chips the UI shows after a reply. */
object QuickReplies {
    val DEFAULT = listOf("How am I doing today?", "Make me a timetable", "Log 500 ml water", "Show progress", "Change my theme")
    val AFTER_TIMETABLE = listOf("Show my timetable", "Change one day", "Add a reminder", "Undo last action")
    val THEME = listOf("Captain America, more glow", "Dark mode, pure black", "Nature theme, calmer", "Bigger text")
}

object ChatIntentParser {
    private val undoWords = listOf("undo", "undo last", "revert", "take that back", "go back")
    private val helpWords = listOf("help", "what can you do", "commands", "what do you do")
    private val timetableMake = listOf("make a timetable", "create a timetable", "make me a timetable", "build a timetable", "plan my week", "weekly plan", "make a schedule", "create a schedule", "set up a timetable", "new timetable", "timetable for", "schedule for", "routine for")
    private val timetableShow = listOf("show my timetable", "show timetable", "my timetable", "show schedule", "what is my schedule", "show my plan", "what's my plan")
    private val changeWords = listOf("move", "change", "shift", "reschedule", "update")
    private val removeWords = listOf("remove", "delete", "clear", "drop")
    private val cancelWords = listOf("cancel", "cancel everything", "day off", "holiday", "free up")
    private val progressWords = listOf("progress", "stats", "analytics", "how am i doing", "summary", "trend", "trends")
    private val exportWords = listOf("export", "backup", "back up", "download my data", "save my data")
    private val themeWords = listOf("theme", "look", "colour", "color", "glow", "dark mode", "light mode", "background", "style", "appearance", "corners", "animation", "stars", "pure black", "amoled")
    private val renameWords = listOf("rename the app", "rename app", "call the app", "name the app", "change the app name", "app name to", "rename it to", "call it")
    private val logoWords = listOf("my logo", "the logo", "app logo", "as logo", "a logo", "app icon", "use this image", "use this picture", "set logo", "change logo", "new logo")
    private val biggerText = listOf("bigger text", "larger text", "text bigger", "text larger", "increase text", "bigger font", "larger font", "make the text bigger")
    private val smallerText = listOf("smaller text", "text smaller", "decrease text", "smaller font", "make the text smaller")
    private val waterWords = listOf("water", "drank", "drink", "hydration", "glass of water", "glasses of water", "bottle of water")
    private val workoutWords = listOf("workout", "worked out", "exercise", "exercised", "trained", "training", "gym session", "ran", "run", "walked", "walk", "cycled", "cycling", "swam", "swim", "yoga", "hiit")
    private val mealWords = listOf("ate", "eat", "had", "log", "add", "meal", "breakfast", "lunch", "dinner", "snack", "food")
    private val reminderWords = listOf("remind me", "reminder", "alert me", "notify me")
    private val eventWords = listOf("event", "appointment", "meeting", "exam", "add to calendar", "put in calendar", "calendar")
    private val habitWords = listOf("habit", "checklist", "daily task", "add to my list", "to do every day")
    private val logVerbs = listOf("log", "add", "record", "track", "i had", "i drank", "i ate", "i did", "just had", "just drank", "just did", "save")

    private val fontName = Regex("\\bfont\\s+([a-z0-9 ]{2,30})")
    private val fontStop = setOf("bigger", "smaller", "larger", "please", "for", "and", "with", "in", "on", "text", "size", "style", "heading", "headings", "body", "now")

    /** Text presets and fonts. Null when the message is not about text style. */
    fun textStyle(t: String): ChatIntent.TextStyleChange? {
        val preset = TextPreset.find(t)?.takeIf { Fuzzy.containsAny(t, "style", "preset", "font", "fonts") }
        val requested = fontName.find(t)?.groupValues?.get(1)?.split(' ')?.takeWhile { it.isNotBlank() && it !in fontStop }?.joinToString(" ")?.trim()?.takeIf { it.length >= 2 }
        if (preset == null && requested == null) return null
        val font = requested?.let { q -> FontCatalog.search(q).firstOrNull()?.id ?: FontCatalog.search(q.replace(" ", "")).firstOrNull()?.id }
        val delta = when {
            Fuzzy.containsAny(t, "bigger", "larger") -> 0.15f
            Fuzzy.containsAny(t, "smaller") -> -0.1f
            else -> 0f
        }
        return ChatIntent.TextStyleChange(preset?.name, font, Fuzzy.containsPhrase(t, "body"), delta, requested)
    }

    /** "water reminder every 30 min", "remind me to drink water every 2 hours from 9am to 6pm". */
    fun intervalReminder(t: String): ChatIntent.AddIntervalReminder? {
        val m = Regex("""every\s+(\d{1,3})\s*(min|mins|minutes|minute|m|hour|hours|hr|hrs|h)\b""").find(t) ?: return null
        if (!Fuzzy.containsAny(t, "remind", "reminder", "alert", "notify")) return null
        val n = m.groupValues[1].toInt()
        val every = if (m.groupValues[2].startsWith("h")) n * 60 else n
        if (every !in 15..240) return null
        val range = Regex("""from\s+(.+?)\s+(?:to|till|until)\s+(.+)$""").find(t)
        val start = range?.groupValues?.get(1)?.let { TimeParser.parse(it) } ?: (8 * 60)
        val end = range?.groupValues?.get(2)?.let { TimeParser.parse(it, afternoonHint = true) } ?: (21 * 60)
        if (end <= start) return null
        val title = if ("water" in t || "drink" in t) "Drink water" else "Reminder"
        return ChatIntent.AddIntervalReminder(title, start, end, every)
    }

    fun parse(input: String, today: LocalDate = LocalDate.now()): ChatIntent {
        val raw = input.trim()
        if (raw.isEmpty()) return ChatIntent.Help
        val t = raw.lowercase()
        if (Fuzzy.containsAny(t, *undoWords.toTypedArray())) return ChatIntent.Undo
        if (helpWords.any { Fuzzy.containsPhrase(t, it) } && Fuzzy.words(t).size <= 6) return ChatIntent.Help
        intervalReminder(t)?.let { return it }

        // --- branding & theme (checked early: "rename the app to Fit Hub" must not become a meal) ---
        renameWords.firstOrNull { Fuzzy.containsPhrase(t, it) }?.let {
            val name = nameAfter(raw, listOf(" to ", " as ", "call it ", "call the app ", "name the app "))
            return if (name.isNullOrBlank()) ChatIntent.Clarify("What should the app be called?", listOf("arc life", "My Life", "Daily Hub"), null)
            else ChatIntent.RenameApp(BrandingRules.cleanName(name).take(BrandingRules.MAX_NAME))
        }
        if (Fuzzy.containsAny(t, *logoWords.toTypedArray())) return ChatIntent.SetLogo
        textStyle(t)?.let { return it }
        if (Fuzzy.containsAny(t, *biggerText.toTypedArray()) && !Fuzzy.containsAny(t, *themeWords.toTypedArray())) return ChatIntent.TextSize(0.15f)
        if (Fuzzy.containsAny(t, *smallerText.toTypedArray()) && !Fuzzy.containsAny(t, *themeWords.toTypedArray())) return ChatIntent.TextSize(-0.1f)
        val packNamed = listOf("captain america", "iron man", "thor", "spider man", "spiderman", "doctor strange", "black panther", "avengers", "anime", "nature theme", "minimal").any { Fuzzy.containsPhrase(t, it) }
        if (packNamed || Fuzzy.containsAny(t, *themeWords.toTypedArray()) && !Fuzzy.containsAny(t, "water", "meal", "workout", "timetable")) {
            return ChatIntent.ThemePrompt(raw)
        }

        // --- timetable ---
        if (Fuzzy.containsAny(t, *timetableShow.toTypedArray())) return ChatIntent.ShowTimetable
        if (Fuzzy.containsAny(t, *timetableMake.toTypedArray()) || (Fuzzy.containsAny(t, "timetable", "schedule", "routine") && TimeParser.all(t).size >= 2)) {
            val plan = TimetableGenerator.generate(raw)
            if (plan.isEmpty) {
                return ChatIntent.Clarify(
                    "Tell me the activities with times, for example: gym 6am, college 9 to 4, study 7 to 9, sleep 11pm.",
                    listOf("Student: gym 6am, college 9 to 4, study 7 to 9, sleep 11pm", "Work: gym 7am, work 9 to 6, dinner 8pm, sleep 11pm"),
                    null
                )
            }
            return ChatIntent.CreateTimetable(plan, replaceExisting = Fuzzy.containsAny(t, "replace", "new timetable", "start over", "from scratch"))
        }
        if (Fuzzy.containsAny(t, *cancelWords.toTypedArray()) && !Fuzzy.containsAny(t, "reminder", "habit")) {
            val date = DateWords.dateIn(t, today)
            return if (date == null) ChatIntent.Clarify("Which date should I cancel?", listOf("Today", "Tomorrow", "Saturday", "Sunday"), null)
            else ChatIntent.CancelDate(date)
        }
        if (Fuzzy.containsAny(t, *removeWords.toTypedArray()) && Fuzzy.containsAny(t, "block", "slot", "timetable", "from my", "monday", "tuesday", "wednesday", "thursday", "friday", "saturday", "sunday", "weekend", "weekdays", "gym", "study", "college", "work", "school") && !Fuzzy.containsAny(t, "reminder", "habit", "event")) {
            val days = DateWords.daysIn(t)
            val activity = activityIn(t, removeWords + listOf("block", "slot", "from", "my", "timetable", "the", "on", "please"))
            if (days.isEmpty() && activity.isNullOrBlank()) return ChatIntent.Clarify("Remove what, and on which day?", listOf("Clear Sunday", "Remove gym on Friday"), null)
            if (days.isEmpty()) return ChatIntent.Clarify("Remove \"$activity\" on which days?", listOf("Every day", "Weekdays", "Weekend", "Monday"), ChatIntent.RemoveBlocks(activity, emptySet()))
            return ChatIntent.RemoveBlocks(activity?.takeIf { it.isNotBlank() }, days)
        }
        if (Fuzzy.containsAny(t, *changeWords.toTypedArray()) && Fuzzy.containsAny(t, "block", "slot", "timetable", "gym", "study", "college", "work", "school", "sleep", "lunch", "dinner", "breakfast", "class", "to") && !Fuzzy.containsAny(t, "reminder", "theme", "name")) {
            val times = TimeParser.all(t)
            val days = DateWords.daysIn(t)
            val activity = activityIn(t, changeWords + listOf("block", "slot", "my", "timetable", "the", "to", "on", "from", "at", "please", "for"))
            if (activity.isNullOrBlank()) return ChatIntent.Clarify("Which activity should I change?", listOf("Gym", "Study", "College", "Work"), null)
            if (times.isEmpty()) return ChatIntent.Clarify("What time should \"$activity\" be?", listOf("6am", "7am", "6 to 7pm", "8 to 10pm"), ChatIntent.ChangeBlock(activity, days, null, null))
            var start = times[0]
            var end = times.getOrNull(1)
            val evening = Fuzzy.containsAny(activity, "study", "dinner", "sleep", "read")
            if (evening && start < 12 * 60 && !t.contains("am")) start += 12 * 60
            if (end != null && end <= start) end += 12 * 60
            return ChatIntent.ChangeBlock(activity, days, start, end)
        }

        // --- logging ---
        if (Fuzzy.containsAny(t, *reminderWords.toTypedArray())) {
            val time = TimeParser.all(t).firstOrNull()
            val days = DateWords.daysIn(t)
            val title = activityIn(t, listOf("remind", "me", "reminder", "alert", "notify", "to", "at", "every", "day", "daily", "on", "set", "a", "an", "the", "please", "for")) ?: ""
            if (time == null) return ChatIntent.Clarify("What time should I remind you?", listOf("7am", "12pm", "6pm", "9pm"), ChatIntent.AddReminder(title.ifBlank { "Reminder" }, 0, days))
            return ChatIntent.AddReminder(title.ifBlank { "Reminder" }.replaceFirstChar { it.uppercase() }, time, days)
        }
        if (Fuzzy.containsAny(t, *eventWords.toTypedArray()) && !Fuzzy.containsAny(t, "timetable")) {
            val date = DateWords.dateIn(t, today)
            val time = TimeParser.all(t).firstOrNull()
            val title = activityIn(t, listOf("add", "event", "appointment", "meeting", "to", "calendar", "on", "at", "put", "in", "my", "the", "a", "an", "an", "tomorrow", "today", "for", "please")) ?: ""
            if (date == null) return ChatIntent.Clarify("Which date is \"${title.ifBlank { "the event" }}\"?", listOf("Today", "Tomorrow", "Next Monday", "Saturday"), ChatIntent.AddEvent(title.ifBlank { "Event" }, today, time))
            return ChatIntent.AddEvent(title.ifBlank { "Event" }.replaceFirstChar { it.uppercase() }, date, time)
        }
        if (Fuzzy.containsAny(t, *habitWords.toTypedArray()) && Fuzzy.containsAny(t, "add", "new", "create", "start")) {
            val title = activityIn(t, listOf("add", "new", "create", "start", "habit", "checklist", "daily", "task", "to", "my", "list", "a", "an", "the", "every", "day", "please")) ?: ""
            if (title.isBlank()) return ChatIntent.Clarify("What is the habit?", listOf("Drink water", "Walk 20 min", "Read 10 pages", "Meditate"), null)
            return ChatIntent.AddHabit(title.replaceFirstChar { it.uppercase() })
        }
        val day = DateWords.dateIn(t, today) ?: today
        if (Fuzzy.containsAny(t, *waterWords.toTypedArray()) && (Fuzzy.containsAny(t, *logVerbs.toTypedArray()) || Quantities.millilitres(t) != null)) {
            val ml = Quantities.millilitres(t)
            return if (ml == null) ChatIntent.Clarify("How much water?", listOf("250 ml", "500 ml", "750 ml", "1 litre"), ChatIntent.AddWater(0, day))
            else if (ml !in 10..5000) ChatIntent.Clarify("That amount looks unusual. How much water?", listOf("250 ml", "500 ml", "1 litre"), ChatIntent.AddWater(0, day))
            else ChatIntent.AddWater(ml, day)
        }
        if (Fuzzy.containsAny(t, *workoutWords.toTypedArray()) && !Fuzzy.containsAny(t, "suggest", "idea", "ideas", "should i", "what workout", "recommend", "plan a workout")) {
            val type = workoutTypeIn(t)
            val minutes = Quantities.minutes(t)
            val intensity = when {
                Fuzzy.containsAny(t, "light", "easy", "gentle", "slow") -> Intensity.LIGHT
                Fuzzy.containsAny(t, "hard", "intense", "vigorous", "heavy", "fast", "tough") -> Intensity.VIGOROUS
                else -> Intensity.MODERATE
            }
            if (minutes == null) return ChatIntent.Clarify("How long was the ${type.label.lowercase()}?", listOf("20 min", "30 min", "45 min", "1 hour"), ChatIntent.AddWorkout(type, 0, intensity, day))
            if (!WorkoutCalculator.isValidDuration(minutes)) return ChatIntent.Clarify("That length looks unusual. How long was it?", listOf("20 min", "45 min", "1 hour", "2 hours"), ChatIntent.AddWorkout(type, 0, intensity, day))
            return ChatIntent.AddWorkout(type, minutes, intensity, day)
        }
        if (Fuzzy.containsAny(t, *mealWords.toTypedArray()) && Fuzzy.containsAny(t, *logVerbs.toTypedArray() + arrayOf("for breakfast", "for lunch", "for dinner", "snack")) && !Fuzzy.containsAny(t, "idea", "ideas", "suggest", "what should", "what to eat", "recipe")) {
            val meal = mealTypeIn(t, today)
            val query = foodQuery(t)
            if (query.isBlank()) return ChatIntent.Clarify("What did you eat?", listOf("Oats", "Rice and dal", "Chicken", "Salad"), null)
            val hits = FoodCatalog.search(query)
            val servings = Quantities.firstNumber(query.replace(Regex("""\d+\s*(ml|g|kg)"""), "")) ?: 1.0
            if (hits.isEmpty()) {
                // Try each word so "2 boiled eggs" still finds "Egg".
                val byWord = Fuzzy.words(query).filter { it.length >= 3 && it.toDoubleOrNull() == null }.flatMap { w -> FoodCatalog.search(w) }.distinct()
                if (byWord.isEmpty()) return ChatIntent.MealNotFound(query, meal)
                if (byWord.size == 1) return ChatIntent.AddMeal(meal, byWord.first(), servings.coerceIn(0.25, 20.0), day)
                return ChatIntent.Clarify("Which one?", byWord.take(6).map { it.name }, ChatIntent.MealNotFound(query, meal))
            }
            if (hits.size == 1) return ChatIntent.AddMeal(meal, hits.first(), servings.coerceIn(0.25, 20.0), day)
            val exact = hits.firstOrNull { it.name.equals(query.trim(), ignoreCase = true) }
            if (exact != null) return ChatIntent.AddMeal(meal, exact, servings.coerceIn(0.25, 20.0), day)
            return ChatIntent.Clarify("Which one?", hits.take(6).map { it.name }, ChatIntent.MealNotFound(query, meal))
        }
        if (Fuzzy.containsAny(t, *exportWords.toTypedArray())) return ChatIntent.ExportData
        if (Fuzzy.containsAny(t, *progressWords.toTypedArray()) && !Fuzzy.containsAny(t, "water", "food", "sleep", "weight")) return ChatIntent.ShowProgress
        return ChatIntent.Ask(raw)
    }

    /** Fills the slot a clarification asked for with the option/text the user chose. */
    fun resolve(pending: ChatIntent?, answer: String, today: LocalDate = LocalDate.now()): ChatIntent {
        val a = answer.trim()
        return when (pending) {
            is ChatIntent.AddWater -> Quantities.millilitres(a)?.let { pending.copy(ml = it) } ?: parse(a, today)
            is ChatIntent.AddWorkout -> Quantities.minutes(a)?.let { pending.copy(minutes = it) } ?: parse(a, today)
            is ChatIntent.AddReminder -> TimeParser.parse(a, afternoonHint = true)?.let { pending.copy(timeMinutes = it) } ?: parse(a, today)
            is ChatIntent.AddEvent -> DateWords.dateIn(a, today)?.let { pending.copy(date = it) } ?: parse(a, today)
            is ChatIntent.ChangeBlock -> {
                val times = TimeParser.all(a)
                if (times.isEmpty()) parse(a, today) else {
                    var s = times[0]; var e = times.getOrNull(1)
                    if (e != null && e <= s) e += 12 * 60
                    pending.copy(startMinutes = s, endMinutes = e)
                }
            }
            is ChatIntent.RemoveBlocks -> DateWords.daysIn(a).takeIf { it.isNotEmpty() }?.let { pending.copy(days = it) } ?: parse(a, today)
            is ChatIntent.MealNotFound -> FoodCatalog.search(a).firstOrNull { it.name.equals(a, true) }?.let { ChatIntent.AddMeal(pending.meal, it, 1.0, today) }
                ?: FoodCatalog.search(a).singleOrNull()?.let { ChatIntent.AddMeal(pending.meal, it, 1.0, today) }
                ?: parse("log $a", today)
            else -> parse(a, today)
        }
    }

    // ---- helpers ----

    private fun nameAfter(raw: String, markers: List<String>): String? {
        val lower = raw.lowercase()
        for (m in markers) {
            val i = lower.lastIndexOf(m)
            if (i >= 0) return raw.substring(i + m.length).trim().trim('"', '\'', '.', '!')
        }
        return null
    }

    /** The words left after removing command words, times and day names. */
    private fun activityIn(t: String, stop: List<String>): String? {
        val cleaned = t
            .replace(Regex("""\b\d{1,2}(:\d{2})?\s*(am|pm)?\b"""), " ")
            .replace(Regex("""\b(every|each)\s+(day|week)\b"""), " ")
            .replace(Regex("""\b(mon|tue|tues|wed|thu|thurs|fri|sat|sun)[a-z]*\b"""), " ")
            .replace(Regex("""\b(weekdays?|weekends?|daily|everyday|tomorrow|today|next|this)\b"""), " ")
        val words = Fuzzy.words(cleaned).filter { w -> stop.none { it == w } && w != "i" && w != "and" && w != "at" }
        return words.joinToString(" ").trim().takeIf { it.isNotBlank() }
    }

    private fun workoutTypeIn(t: String): WorkoutType = when {
        Fuzzy.containsAny(t, "run", "ran", "running", "jog", "jogging") -> WorkoutType.RUNNING
        Fuzzy.containsAny(t, "walk", "walked", "walking", "steps") -> WorkoutType.WALKING
        Fuzzy.containsAny(t, "cycle", "cycled", "cycling", "bike", "biking") -> WorkoutType.CYCLING
        Fuzzy.containsAny(t, "swim", "swam", "swimming") -> WorkoutType.SWIMMING
        Fuzzy.containsAny(t, "gym", "weights", "strength", "lifting", "lifted") -> WorkoutType.STRENGTH
        Fuzzy.containsAny(t, "yoga", "stretch", "stretching", "pilates") -> WorkoutType.YOGA
        Fuzzy.containsAny(t, "hiit", "circuit", "crossfit") -> WorkoutType.HIIT
        Fuzzy.containsAny(t, "football", "cricket", "tennis", "badminton", "basketball", "sport", "sports") -> WorkoutType.SPORTS
        Fuzzy.containsAny(t, "dance", "danced", "dancing", "zumba") -> WorkoutType.DANCE
        else -> WorkoutType.OTHER
    }

    private fun mealTypeIn(t: String, today: LocalDate): MealType = when {
        Fuzzy.containsPhrase(t, "breakfast") -> MealType.BREAKFAST
        Fuzzy.containsPhrase(t, "lunch") -> MealType.LUNCH
        Fuzzy.containsPhrase(t, "dinner") -> MealType.DINNER
        Fuzzy.containsPhrase(t, "snack") -> MealType.SNACK
        else -> MealType.SNACK
    }

    private fun foodQuery(t: String): String {
        val stop = listOf("i", "ate", "eat", "had", "log", "add", "record", "track", "just", "a", "an", "the", "some", "my", "for", "breakfast", "lunch", "dinner", "snack", "meal", "food", "today", "tomorrow", "yesterday", "please", "of", "this", "morning", "evening", "afternoon", "tonight", "with", "and", "plate", "bowl", "cup", "glass", "serving", "servings", "portion", "portions")
        return Fuzzy.words(t.replace(Regex("""\b(at|around)\s+\d{1,2}(:\d{2})?\s*(am|pm)?"""), " "))
            .filter { w -> stop.none { it == w } }
            .joinToString(" ")
            .trim()
    }
}
