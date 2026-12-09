package com.arclife.app.domain

import java.time.DayOfWeek

/** One generated timetable block (not yet saved). */
data class PlannedBlock(val day: DayOfWeek, val startMinutes: Int, val endMinutes: Int, val title: String) {
    val label: String get() = "${TimeParser.format(startMinutes)}–${TimeParser.format(endMinutes)} $title"
}

data class TimetablePlan(
    val blocks: List<PlannedBlock>,
    /** Things the generator assumed, shown to the user before applying. */
    val assumptions: List<String>,
    /** Activities it could not place (no time found). */
    val unplaced: List<String>
) {
    val isEmpty: Boolean get() = blocks.isEmpty()
    fun forDay(day: DayOfWeek): List<PlannedBlock> = blocks.filter { it.day == day }.sortedBy { it.startMinutes }
}

/**
 * Builds a weekly timetable from a sentence such as
 * "make a timetable for a student: gym 6am, college 9 to 4, study 7 to 9, sleep 11pm".
 *
 * Rules: each comma/"and"-separated part names an activity and a time or range. Single
 * times get a default length by activity (gym 1 h, meals 30 min, sleep until a 7 am wake).
 * Parts that name days apply to those days only; everything else applies to the
 * template's days (weekdays for student/work templates, every day otherwise). Overlaps
 * are trimmed so the result is always valid for the timetable screen.
 */
object TimetableGenerator {
    private val defaultLengths = listOf(
        "gym" to 60, "workout" to 60, "exercise" to 60, "run" to 45, "walk" to 30, "yoga" to 45, "swim" to 45,
        "breakfast" to 30, "lunch" to 45, "dinner" to 45, "snack" to 15, "meal" to 30,
        "study" to 120, "revision" to 90, "homework" to 60, "reading" to 45, "read" to 45,
        "college" to 420, "school" to 420, "work" to 540, "office" to 540, "class" to 60, "lecture" to 60,
        "commute" to 45, "travel" to 45, "meditation" to 20, "meditate" to 20, "prayer" to 20,
        "nap" to 30, "sleep" to 480, "bed" to 480, "break" to 15, "rest" to 30, "family" to 60, "chores" to 45, "cooking" to 45
    )

    private val eveningWords = setOf("study", "dinner", "sleep", "bed", "read", "reading", "family", "homework", "revision", "tv", "relax")

    fun generate(text: String): TimetablePlan {
        val assumptions = ArrayList<String>()
        val unplaced = ArrayList<String>()
        val lower = text.lowercase()
        val templateDays: Set<DayOfWeek> = when {
            Fuzzy.containsAny(lower, "every day", "everyday", "daily", "all days", "whole week") -> {
                assumptions += "Applied to every day of the week."
                DayOfWeek.entries.toSet()
            }
            Fuzzy.containsAny(lower, "weekend") -> setOf(DayOfWeek.SATURDAY, DayOfWeek.SUNDAY)
            Fuzzy.containsAny(lower, "student", "college", "school", "work", "office", "job", "weekday", "weekdays") -> {
                assumptions += "Applied Monday to Friday (say \"every day\" or name days to change it)."
                DayOfWeek.entries.filter { it.value <= 5 }.toSet()
            }
            else -> {
                assumptions += "Applied to every day of the week."
                DayOfWeek.entries.toSet()
            }
        }
        // Keep only the part after ":" / "with" / "for ..." when there is an obvious list.
        val body = lower.substringAfter(':', lower)
        val parts = body.split(Regex("""\s*(?:,|;|\band\b|\bthen\b)\s*""")).map { it.trim() }.filter { it.isNotEmpty() }
        val blocks = ArrayList<PlannedBlock>()
        // Parts that name their own days ("football on saturday 4pm") win over template-wide ones.
        val dayBlocks = ArrayList<PlannedBlock>()
        for (raw in parts) {
            val ownDays = DateWords.daysIn(raw)
            val days = ownDays.ifEmpty { templateDays }
            val part = raw.replace(Regex("""\b(every|each|on|at|from|to|till|until|the|my|a|an|do|go|have)\b"""), " ")
            val activity = part.replace(Regex("""\d{1,2}(:\d{2})?\s*(am|pm)?"""), " ")
                .replace(Regex("""\b(mon|tue|tues|wed|thu|thurs|fri|sat|sun)[a-z]*\b"""), " ")
                .replace(Regex("""\b(weekdays?|weekends?|daily|everyday|-|–)\b"""), " ")
                .replace(Regex("\\s+"), " ").trim().ifBlank { "Activity" }
            val times = Regex("""\b(\d{1,2})(?::(\d{2}))?\s*(am|pm)?\b""").findAll(raw).toList()
            if (times.isEmpty()) { unplaced += activity; continue }
            val isEvening = eveningWords.any { Fuzzy.containsPhrase(activity, it) }
            val defLen = defaultLengths.firstOrNull { Fuzzy.containsPhrase(activity, it.first) }?.second ?: 60
            val start = TimeParser.toMinutes(times[0], afternoonHint = isEvening)
            if (start == null) { unplaced += activity; continue }
            var end: Int
            if (times.size >= 2) {
                val rawEnd = TimeParser.toMinutes(times[1], afternoonHint = false) ?: start + defLen
                // "9 to 4" with no am/pm: the end is after the start, so roll it into the afternoon.
                end = rawEnd
                if (times[1].groupValues[3].isEmpty() && end <= start) end += 12 * 60
                if (end <= start) end = start + defLen
            } else {
                end = start + defLen
                if (Fuzzy.containsAny(activity, "sleep", "bed")) {
                    end = 24 * 60 // sleep runs to midnight; the night is not split across days
                    assumptions += "Sleep is shown until midnight (set a wake-up time in Profile for sleep logging)."
                } else if (times.size == 1 && defLen != 60) {
                    assumptions += "$activity: assumed ${defLen / 60}h ${defLen % 60}m long.".replace(" 0h", "").replace(" 0m", "").replace("  ", " ")
                }
            }
            end = end.coerceAtMost(24 * 60)
            if (end <= start) { unplaced += activity; continue }
            val title = activity.replaceFirstChar { it.uppercase() }
            days.forEach { d -> (if (ownDays.isEmpty()) blocks else dayBlocks) += PlannedBlock(d, start, end, title) }
        }
        return TimetablePlan(resolveOverlaps(dayBlocks + blocks, assumptions), assumptions.distinct(), unplaced.distinct())
    }

    /** Later-listed blocks give way to earlier ones; shorter overlaps are trimmed, full overlaps dropped. */
    private fun resolveOverlaps(blocks: List<PlannedBlock>, assumptions: MutableList<String>): List<PlannedBlock> {
        val out = ArrayList<PlannedBlock>()
        for (b in blocks) {
            var cur = b
            var dropped = false
            for (o in out.filter { it.day == b.day }) {
                if (cur.endMinutes <= o.startMinutes || cur.startMinutes >= o.endMinutes) continue
                cur = when {
                    cur.startMinutes >= o.startMinutes && cur.endMinutes <= o.endMinutes -> { dropped = true; break }
                    cur.startMinutes < o.startMinutes -> cur.copy(endMinutes = o.startMinutes)
                    else -> cur.copy(startMinutes = o.endMinutes)
                }
                if (cur.endMinutes - cur.startMinutes < 10) { dropped = true; break }
            }
            if (!dropped) out += cur else assumptions += "${b.title} on ${DayMask.shortName(b.day)} overlapped another block and was trimmed or skipped."
        }
        return out.sortedWith(compareBy({ it.day.value }, { it.startMinutes }))
    }

    /** Human summary used in the preview card. */
    fun summary(plan: TimetablePlan): String {
        if (plan.isEmpty) return "No blocks could be planned."
        val byDay = plan.blocks.groupBy { it.day }
        val sameEveryDay = byDay.values.map { v -> v.map { it.label } }.distinct().size == 1
        return if (sameEveryDay) {
            val days = byDay.keys.sortedBy { it.value }.joinToString(", ") { DayMask.shortName(it) }
            "$days:\n" + byDay.values.first().sortedBy { it.startMinutes }.joinToString("\n") { "• ${it.label}" }
        } else {
            byDay.keys.sortedBy { it.value }.joinToString("\n") { d ->
                "${DayMask.shortName(d)}: " + byDay.getValue(d).sortedBy { it.startMinutes }.joinToString("; ") { it.label }
            }
        }
    }
}
