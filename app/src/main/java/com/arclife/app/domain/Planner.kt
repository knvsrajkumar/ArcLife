package com.arclife.app.domain

import java.time.DayOfWeek
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.YearMonth

/** Days of week stored as a bit mask: Monday = bit 0 ... Sunday = bit 6. */
object DayMask {
    const val NONE = 0
    const val ALL = 0x7F
    const val WEEKDAYS = 0x1F
    const val WEEKEND = 0x60

    fun bit(day: DayOfWeek): Int = 1 shl (day.value - 1)
    fun has(mask: Int, day: DayOfWeek): Boolean = mask and bit(day) != 0
    fun toggle(mask: Int, day: DayOfWeek): Int = mask xor bit(day)

    fun describe(mask: Int): String = when (mask) {
        ALL -> "Every day"
        WEEKDAYS -> "Weekdays"
        WEEKEND -> "Weekends"
        NONE -> "No days"
        else -> DayOfWeek.entries.filter { has(mask, it) }.joinToString(", ") { shortName(it) }
    }

    fun shortName(day: DayOfWeek): String = day.name.substring(0, 1) + day.name.substring(1, 3).lowercase()
}

/** A block in the weekly timetable. Minutes are from midnight; blocks never cross midnight. */
data class TimeBlock(val id: String, val dayOfWeek: Int, val startMinutes: Int, val endMinutes: Int)

object TimetableRules {
    fun isValid(start: Int, end: Int): Boolean = start in 0 until 24 * 60 && end in 1..24 * 60 && end > start

    fun overlaps(a: TimeBlock, b: TimeBlock): Boolean =
        a.dayOfWeek == b.dayOfWeek && a.startMinutes < b.endMinutes && b.startMinutes < a.endMinutes

    /** Existing blocks that clash with [candidate] (ignoring the candidate's own id when editing). */
    fun conflicts(candidate: TimeBlock, existing: List<TimeBlock>): List<TimeBlock> =
        existing.filter { it.id != candidate.id && overlaps(candidate, it) }

    /** The block running at [minute], or null. */
    fun current(blocks: List<TimeBlock>, dayOfWeek: Int, minute: Int): TimeBlock? =
        blocks.filter { it.dayOfWeek == dayOfWeek }.firstOrNull { minute >= it.startMinutes && minute < it.endMinutes }

    /** The next block starting after [minute] on the same day, or null. */
    fun next(blocks: List<TimeBlock>, dayOfWeek: Int, minute: Int): TimeBlock? =
        blocks.filter { it.dayOfWeek == dayOfWeek && it.startMinutes > minute }.minByOrNull { it.startMinutes }
}

object CalendarRules {
    /**
     * Cells for a month view starting on Monday: leading nulls pad the first week,
     * trailing nulls complete the last week. Values are epoch days.
     */
    fun monthGrid(month: YearMonth): List<Long?> {
        val first = month.atDay(1)
        val lead = first.dayOfWeek.value - 1
        val cells = ArrayList<Long?>()
        repeat(lead) { cells.add(null) }
        for (d in 1..month.lengthOfMonth()) cells.add(month.atDay(d).toEpochDay())
        while (cells.size % 7 != 0) cells.add(null)
        return cells
    }
}

enum class ReminderKind(val label: String) {
    CUSTOM("General"),
    WATER("Drink water"),
    MEDICINE("Medicine"),
    WORKOUT("Workout"),
    MEAL("Meal"),
    SLEEP("Bedtime");

    companion object {
        fun from(name: String?): ReminderKind = entries.firstOrNull { it.name == name } ?: CUSTOM
    }
}

/** What a reminder repeats on. [onceEpochDay] set = one-time reminder (mask ignored). */
data class ReminderSpec(
    val timeMinutes: Int,
    val daysMask: Int,
    val onceEpochDay: Long?,
    /** 0 = fires once at [timeMinutes]; otherwise repeats every N minutes until [endMinutes]. */
    val intervalMinutes: Int = 0,
    val endMinutes: Int? = null
)

object ReminderRules {
    const val MIN_INTERVAL = 30
    const val MAX_INTERVAL = 12 * 60

    fun validate(spec: ReminderSpec): String? = when {
        spec.timeMinutes !in 0 until 24 * 60 -> "Choose a time"
        spec.onceEpochDay == null && spec.daysMask and DayMask.ALL == 0 -> "Pick at least one day"
        spec.intervalMinutes != 0 && spec.intervalMinutes !in MIN_INTERVAL..MAX_INTERVAL ->
            "Repeat interval must be 30 minutes to 12 hours"
        spec.intervalMinutes != 0 && (spec.endMinutes == null || spec.endMinutes <= spec.timeMinutes) ->
            "The end time must be after the start time"
        else -> null
    }

    /** All times (minutes from midnight) a reminder fires on one active day. */
    fun timesOfDay(spec: ReminderSpec): List<Int> {
        val end = spec.endMinutes
        if (spec.intervalMinutes <= 0 || end == null || spec.onceEpochDay != null) return listOf(spec.timeMinutes)
        val out = ArrayList<Int>()
        var m = spec.timeMinutes
        while (m <= end && m < 24 * 60) {
            out.add(m)
            m += spec.intervalMinutes
        }
        return out
    }

    /** Next moment strictly after [now] the reminder should fire, or null if it never will again. */
    fun nextTrigger(now: LocalDateTime, spec: ReminderSpec): LocalDateTime? {
        if (validate(spec) != null) return null
        val once = spec.onceEpochDay
        if (once != null) {
            val t = LocalDate.ofEpochDay(once).atStartOfDay().plusMinutes(spec.timeMinutes.toLong())
            return if (t.isAfter(now)) t else null
        }
        val times = timesOfDay(spec)
        for (offset in 0L..7L) {
            val date = now.toLocalDate().plusDays(offset)
            if (!DayMask.has(spec.daysMask, date.dayOfWeek)) continue
            for (m in times) {
                val t = date.atStartOfDay().plusMinutes(m.toLong())
                if (t.isAfter(now)) return t
            }
        }
        return null
    }
}

object ChecklistRules {
    /**
     * Consecutive days completed ending today. If today is not done yet the streak
     * still counts up to yesterday (so it does not "break" during the day).
     */
    fun streak(doneDays: Set<Long>, today: Long): Int {
        var day = if (today in doneDays) today else today - 1
        var count = 0
        while (day in doneDays) {
            count++
            day--
        }
        return count
    }

    fun completion(done: Int, total: Int): Float = if (total <= 0) 0f else (done.toFloat() / total).coerceIn(0f, 1f)
}
