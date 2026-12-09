package com.arclife.app.domain

import java.time.DayOfWeek
import java.time.LocalDate
import kotlin.math.max
import kotlin.math.min

/** Small text utilities shared by the intent parser, timetable and theme generators. */
object Fuzzy {
    /** Levenshtein edit distance. */
    fun distance(a: String, b: String): Int {
        if (a == b) return 0
        if (a.isEmpty()) return b.length
        if (b.isEmpty()) return a.length
        var prev = IntArray(b.length + 1) { it }
        var cur = IntArray(b.length + 1)
        for (i in 1..a.length) {
            cur[0] = i
            for (j in 1..b.length) {
                val cost = if (a[i - 1] == b[j - 1]) 0 else 1
                cur[j] = min(min(cur[j - 1] + 1, prev[j] + 1), prev[j - 1] + cost)
            }
            val t = prev; prev = cur; cur = t
        }
        return prev[b.length]
    }

    /** True when [word] is [target] or a close misspelling (1 edit for short words, 2 for long). */
    fun close(word: String, target: String): Boolean {
        if (word == target) return true
        val allowed = when {
            target.length <= 4 -> 0
            target.length <= 7 -> 1
            else -> 2
        }
        return distance(word, target) <= allowed
    }

    /** Lower-cased words (letters, digits, apostrophes), punctuation removed. */
    fun words(text: String): List<String> =
        text.lowercase().split(Regex("[^a-z0-9':.]+")).map { it.trim('\'', ':', '.') }.filter { it.isNotEmpty() }

    /** Does [text] contain [phrase] allowing close misspellings of each word? */
    fun containsPhrase(text: String, phrase: String): Boolean {
        val ws = words(text)
        val ps = words(phrase)
        if (ps.isEmpty() || ws.size < ps.size) return false
        for (i in 0..ws.size - ps.size) {
            if (ps.indices.all { k -> close(ws[i + k], ps[k]) }) return true
        }
        return false
    }

    fun containsAny(text: String, vararg phrases: String): Boolean = phrases.any { containsPhrase(text, it) }
}

/** Parses clock times such as "6am", "6:30 pm", "18:00", "noon", "6" (with a day-part hint). */
object TimeParser {
    private val RX = Regex("""\b(\d{1,2})(?::(\d{2}))?\s*(am|pm|a\.m\.|p\.m\.)?\b""")

    /** Minutes since midnight, or null. Bare numbers 1–6 without am/pm are read as afternoon/evening when [afternoonHint]. */
    fun parse(text: String, afternoonHint: Boolean = false): Int? {
        val t = text.trim().lowercase()
        if (t == "noon" || t == "midday") return 12 * 60
        if (t == "midnight") return 0
        val m = RX.find(t) ?: return null
        return toMinutes(m, afternoonHint)
    }

    fun toMinutes(m: MatchResult, afternoonHint: Boolean): Int? {
        var h = m.groupValues[1].toIntOrNull() ?: return null
        val min = m.groupValues[2].toIntOrNull() ?: 0
        val ap = m.groupValues[3].replace(".", "")
        if (min !in 0..59) return null
        when {
            ap == "am" -> if (h == 12) h = 0
            ap == "pm" -> if (h < 12) h += 12
            ap.isEmpty() && afternoonHint && h in 1..8 -> h += 12
        }
        if (h !in 0..24) return null
        if (h == 24 && min > 0) return null
        return h * 60 + min
    }

    private const val MONTH = """(?:jan|feb|mar|apr|may|jun|jul|aug|sep|sept|oct|nov|dec)[a-z]*"""
    private val DATE_NUMBERS = Regex("""\b\d{1,2}(?:st|nd|rd|th)?\s+$MONTH\b|\b$MONTH\s+\d{1,2}(?:st|nd|rd|th)?\b|\b\d{4}-\d{2}-\d{2}\b""")

    /** Every time mention in [text], in order. Numbers that belong to a date ("12 march") are skipped. */
    fun all(text: String): List<Int> =
        RX.findAll(DATE_NUMBERS.replace(text.lowercase(), " ")).mapNotNull { toMinutes(it, false) }.toList()

    fun format(minutes: Int): String {
        val m = ((minutes % 1440) + 1440) % 1440
        val h = m / 60
        val mm = m % 60
        val ap = if (h < 12) "AM" else "PM"
        val h12 = if (h % 12 == 0) 12 else h % 12
        return if (mm == 0) "$h12 $ap" else "%d:%02d %s".format(h12, mm, ap)
    }
}

/** Day-of-week words and relative dates. */
object DateWords {
    private val days = mapOf(
        "monday" to DayOfWeek.MONDAY, "mon" to DayOfWeek.MONDAY,
        "tuesday" to DayOfWeek.TUESDAY, "tue" to DayOfWeek.TUESDAY, "tues" to DayOfWeek.TUESDAY,
        "wednesday" to DayOfWeek.WEDNESDAY, "wed" to DayOfWeek.WEDNESDAY,
        "thursday" to DayOfWeek.THURSDAY, "thu" to DayOfWeek.THURSDAY, "thurs" to DayOfWeek.THURSDAY,
        "friday" to DayOfWeek.FRIDAY, "fri" to DayOfWeek.FRIDAY,
        "saturday" to DayOfWeek.SATURDAY, "sat" to DayOfWeek.SATURDAY,
        "sunday" to DayOfWeek.SUNDAY, "sun" to DayOfWeek.SUNDAY
    )

    /** Days named in [text]; "weekdays"/"weekend"/"every day" expand. */
    fun daysIn(text: String): Set<DayOfWeek> {
        val out = LinkedHashSet<DayOfWeek>()
        val ws = Fuzzy.words(text)
        if (Fuzzy.containsAny(text, "weekdays", "week days", "working days")) out += DayOfWeek.entries.filter { it.value <= 5 }
        if (Fuzzy.containsAny(text, "weekend", "weekends")) { out += DayOfWeek.SATURDAY; out += DayOfWeek.SUNDAY }
        if (Fuzzy.containsAny(text, "every day", "everyday", "daily", "all days", "whole week", "every week")) out += DayOfWeek.entries
        ws.forEach { w -> days[w]?.let { out += it } ?: days.keys.firstOrNull { it.length > 3 && Fuzzy.close(w, it) }?.let { out += days.getValue(it) } }
        return out
    }

    /** A single date from "today", "tomorrow", a weekday name (next occurrence) or "12 march"/"march 12"/"2026-03-12". */
    fun dateIn(text: String, today: LocalDate): LocalDate? {
        val t = text.lowercase()
        if (Fuzzy.containsPhrase(t, "day after tomorrow")) return today.plusDays(2)
        if (Fuzzy.containsPhrase(t, "tomorrow")) return today.plusDays(1)
        if (Fuzzy.containsPhrase(t, "today") || Fuzzy.containsPhrase(t, "tonight")) return today
        Regex("""\b(\d{4})-(\d{2})-(\d{2})\b""").find(t)?.let { m ->
            return try { LocalDate.of(m.groupValues[1].toInt(), m.groupValues[2].toInt(), m.groupValues[3].toInt()) } catch (e: Exception) { null }
        }
        val months = listOf("january", "february", "march", "april", "may", "june", "july", "august", "september", "october", "november", "december")
        val ws = Fuzzy.words(t)
        for (i in ws.indices) {
            val mi = months.indexOfFirst { it.startsWith(ws[i]) && ws[i].length >= 3 }
            if (mi >= 0) {
                val dayNum = listOfNotNull(ws.getOrNull(i - 1), ws.getOrNull(i + 1)).mapNotNull { it.removeSuffix("st").removeSuffix("nd").removeSuffix("rd").removeSuffix("th").toIntOrNull() }.firstOrNull { it in 1..31 }
                if (dayNum != null) {
                    var d = try { LocalDate.of(today.year, mi + 1, dayNum) } catch (e: Exception) { return null }
                    if (d.isBefore(today.minusDays(1))) d = d.plusYears(1)
                    return d
                }
            }
        }
        val dow = daysIn(t).firstOrNull() ?: return null
        var d = today
        if (Fuzzy.containsPhrase(t, "next $dow".lowercase())) d = d.plusWeeks(1)
        while (d.dayOfWeek != dow) d = d.plusDays(1)
        return d
    }
}

/** Number words and quantities ("two", "500ml", "1.5 litres", "a glass"). */
object Quantities {
    private val numberWords = mapOf(
        "a" to 1, "an" to 1, "one" to 1, "two" to 2, "three" to 3, "four" to 4, "five" to 5, "six" to 6,
        "seven" to 7, "eight" to 8, "nine" to 9, "ten" to 10, "half" to 0, "couple" to 2
    )

    /** First number in [text] (digits or a number word), or null. */
    fun firstNumber(text: String): Double? {
        Regex("""(\d+(?:[.,]\d+)?)""").find(text)?.let { return it.groupValues[1].replace(',', '.').toDoubleOrNull() }
        Fuzzy.words(text).forEach { w -> numberWords[w]?.let { if (it > 0) return it.toDouble() } }
        if (Fuzzy.containsPhrase(text, "half")) return 0.5
        return null
    }

    /** Millilitres mentioned in [text]: "500 ml", "1.5 l", "2 glasses" (250 ml), "a bottle" (500 ml). */
    fun millilitres(text: String): Int? {
        val t = text.lowercase()
        Regex("""(\d+(?:[.,]\d+)?)\s*(ml|millilit\w*)""").find(t)?.let { return it.groupValues[1].replace(',', '.').toDouble().toInt() }
        Regex("""(\d+(?:[.,]\d+)?)\s*(l|litre|liter|litres|liters)\b""").find(t)?.let { return (it.groupValues[1].replace(',', '.').toDouble() * 1000).toInt() }
        val n = firstNumber(t) ?: 1.0
        if (Fuzzy.containsAny(t, "glass", "glasses", "cup", "cups")) return (n * 250).toInt()
        if (Fuzzy.containsAny(t, "bottle", "bottles")) return (n * 500).toInt()
        return null
    }

    fun minutes(text: String): Int? {
        val t = text.lowercase()
        Regex("""(\d+(?:[.,]\d+)?)\s*(h|hr|hrs|hour|hours)\b""").find(t)?.let { return (it.groupValues[1].replace(',', '.').toDouble() * 60).toInt() }
        Regex("""(\d+)\s*(m|min|mins|minute|minutes)\b""").find(t)?.let { return it.groupValues[1].toInt() }
        if (Fuzzy.containsAny(t, "half an hour", "half hour")) return 30
        if (Fuzzy.containsAny(t, "an hour", "one hour")) return 60
        return null
    }

    fun clampInt(v: Int, lo: Int, hi: Int) = max(lo, min(hi, v))
}
