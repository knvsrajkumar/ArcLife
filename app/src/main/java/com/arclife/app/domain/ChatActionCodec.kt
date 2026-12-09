package com.arclife.app.domain

import java.time.DayOfWeek
import java.time.LocalDate

/**
 * Serialises the intents that action cards hold ("key=value" lines) so a pending card
 * still works after the app restarts. Only data-changing intents are encoded.
 */
object ChatActionCodec {
    private const val SEP = "\u001E"

    fun encode(i: ChatIntent): String? {
        val m = LinkedHashMap<String, String>()
        when (i) {
            is ChatIntent.CreateTimetable -> {
                m["t"] = "timetable"; m["replace"] = i.replaceExisting.toString()
                m["blocks"] = i.plan.blocks.joinToString(SEP) { "${it.day.value}|${it.startMinutes}|${it.endMinutes}|${clean(it.title)}" }
                m["assumptions"] = i.plan.assumptions.joinToString(SEP) { clean(it) }
                m["unplaced"] = i.plan.unplaced.joinToString(SEP) { clean(it) }
            }
            is ChatIntent.ChangeBlock -> { m["t"] = "change"; m["activity"] = clean(i.activity); m["days"] = days(i.days); m["start"] = i.startMinutes?.toString() ?: ""; m["end"] = i.endMinutes?.toString() ?: "" }
            is ChatIntent.RemoveBlocks -> { m["t"] = "remove"; m["activity"] = i.activity?.let { clean(it) } ?: ""; m["days"] = days(i.days) }
            is ChatIntent.CancelDate -> { m["t"] = "cancel"; m["date"] = i.date.toString() }
            is ChatIntent.AddMeal -> { m["t"] = "meal"; m["meal"] = i.meal.name; m["food"] = clean(i.food.name); m["servings"] = i.servings.toString(); m["day"] = i.day.toString() }
            is ChatIntent.AddWater -> { m["t"] = "water"; m["ml"] = i.ml.toString(); m["day"] = i.day.toString() }
            is ChatIntent.AddWorkout -> { m["t"] = "workout"; m["type"] = i.type.name; m["minutes"] = i.minutes.toString(); m["intensity"] = i.intensity.name; m["day"] = i.day.toString() }
            is ChatIntent.AddIntervalReminder -> { m["t"] = "interval"; m["title"] = clean(i.title); m["start"] = i.startMinutes.toString(); m["end"] = i.endMinutes.toString(); m["every"] = i.everyMinutes.toString() }
            is ChatIntent.AddReminder -> { m["t"] = "reminder"; m["title"] = clean(i.title); m["time"] = i.timeMinutes.toString(); m["days"] = days(i.days) }
            is ChatIntent.AddEvent -> { m["t"] = "event"; m["title"] = clean(i.title); m["date"] = i.date.toString(); m["start"] = i.startMinutes?.toString() ?: "" }
            is ChatIntent.AddHabit -> { m["t"] = "habit"; m["title"] = clean(i.title) }
            is ChatIntent.ThemePrompt -> { m["t"] = "theme"; m["prompt"] = clean(i.prompt); m["spec"] = i.specText?.replace("\n", SEP) ?: "" }
            is ChatIntent.RenameApp -> { m["t"] = "rename"; m["name"] = clean(i.name) }
            is ChatIntent.TextSize -> { m["t"] = "textsize"; m["delta"] = i.delta.toString() }
            is ChatIntent.TextStyleChange -> { m["t"] = "textstyle"; m["preset"] = i.preset.orEmpty(); m["font"] = i.fontId.orEmpty(); m["body"] = i.forBody.toString(); m["delta"] = i.scaleDelta.toString(); m["req"] = clean(i.requested.orEmpty()) }
            ChatIntent.ExportData -> m["t"] = "export"
            else -> return null
        }
        return m.entries.joinToString("\n") { "${it.key}=${it.value}" }
    }

    fun decode(text: String?): ChatIntent? {
        if (text.isNullOrBlank()) return null
        val m = HashMap<String, String>()
        text.split('\n').forEach { line ->
            val i = line.indexOf('=')
            if (i > 0) m[line.substring(0, i)] = line.substring(i + 1)
        }
        return try {
            when (m["t"]) {
                "timetable" -> {
                    val blocks = m["blocks"].orEmpty().split(SEP).filter { it.isNotBlank() }.mapNotNull { b ->
                        val p = b.split('|')
                        if (p.size < 4) null else PlannedBlock(DayOfWeek.of(p[0].toInt()), p[1].toInt(), p[2].toInt(), p[3])
                    }
                    ChatIntent.CreateTimetable(TimetablePlan(blocks, list(m["assumptions"]), list(m["unplaced"])), m["replace"] == "true")
                }
                "change" -> ChatIntent.ChangeBlock(m["activity"].orEmpty(), daysOf(m["days"]), m["start"]?.toIntOrNull(), m["end"]?.toIntOrNull())
                "remove" -> ChatIntent.RemoveBlocks(m["activity"]?.takeIf { it.isNotBlank() }, daysOf(m["days"]))
                "cancel" -> ChatIntent.CancelDate(LocalDate.parse(m.getValue("date")))
                "meal" -> {
                    val food = FoodCatalog.search(m.getValue("food")).firstOrNull { it.name == m["food"] } ?: return null
                    ChatIntent.AddMeal(MealType.from(m["meal"]), food, m["servings"]?.toDoubleOrNull() ?: 1.0, LocalDate.parse(m.getValue("day")))
                }
                "water" -> ChatIntent.AddWater(m.getValue("ml").toInt(), LocalDate.parse(m.getValue("day")))
                "workout" -> ChatIntent.AddWorkout(WorkoutType.from(m["type"]), m.getValue("minutes").toInt(), Intensity.from(m["intensity"]), LocalDate.parse(m.getValue("day")))
                "interval" -> ChatIntent.AddIntervalReminder(m["title"].orEmpty(), m.getValue("start").toInt(), m.getValue("end").toInt(), m.getValue("every").toInt())
                "reminder" -> ChatIntent.AddReminder(m["title"].orEmpty(), m.getValue("time").toInt(), daysOf(m["days"]))
                "event" -> ChatIntent.AddEvent(m["title"].orEmpty(), LocalDate.parse(m.getValue("date")), m["start"]?.toIntOrNull())
                "habit" -> ChatIntent.AddHabit(m["title"].orEmpty())
                "theme" -> ChatIntent.ThemePrompt(m["prompt"].orEmpty(), m["spec"]?.takeIf { it.isNotBlank() }?.replace(SEP, "\n"))
                "rename" -> ChatIntent.RenameApp(m["name"].orEmpty())
                "textsize" -> ChatIntent.TextSize(m["delta"]?.toFloatOrNull() ?: 0f)
                "textstyle" -> ChatIntent.TextStyleChange(
                    m["preset"]?.takeIf { it.isNotBlank() }, m["font"]?.takeIf { it.isNotBlank() }, m["body"] == "true",
                    m["delta"]?.toFloatOrNull() ?: 0f, m["req"]?.takeIf { it.isNotBlank() }
                )
                "export" -> ChatIntent.ExportData
                else -> null
            }
        } catch (e: Exception) {
            null
        }
    }

    private fun clean(s: String) = s.replace('\n', ' ').replace(SEP, " ").replace("|", "/")
    private fun days(d: Set<DayOfWeek>) = d.joinToString(",") { it.value.toString() }
    private fun daysOf(s: String?): Set<DayOfWeek> = s.orEmpty().split(',').mapNotNull { it.toIntOrNull()?.let { v -> DayOfWeek.of(v) } }.toSet()
    private fun list(s: String?): List<String> = s.orEmpty().split(SEP).filter { it.isNotBlank() }
}
