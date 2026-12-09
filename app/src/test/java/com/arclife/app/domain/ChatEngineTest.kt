package com.arclife.app.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.DayOfWeek
import java.time.LocalDate

class ChatEngineTest {
    private val today: LocalDate = LocalDate.of(2026, 3, 10) // a Tuesday

    // ---- Fuzzy / time / date helpers ----

    @Test fun fuzzyMatchesCloseMisspellings() {
        assertTrue(Fuzzy.close("timetabel", "timetable"))
        assertTrue(Fuzzy.close("remnd", "remind"))
        assertFalse(Fuzzy.close("cat", "car"))
        assertTrue(Fuzzy.containsPhrase("pls make a timetabel for me", "make a timetable"))
        assertFalse(Fuzzy.containsPhrase("water please", "walker"))
        assertFalse(Fuzzy.close("log", "logo"))
    }

    @Test fun timeParsing() {
        assertEquals(6 * 60, TimeParser.parse("6am"))
        assertEquals(18 * 60 + 30, TimeParser.parse("6:30 pm"))
        assertEquals(18 * 60, TimeParser.parse("18:00"))
        assertEquals(0, TimeParser.parse("12am"))
        assertEquals(12 * 60, TimeParser.parse("12 pm"))
        assertEquals(19 * 60, TimeParser.parse("7", afternoonHint = true))
        assertNull(TimeParser.parse("25:00"))
        assertEquals("6:30 PM", TimeParser.format(18 * 60 + 30))
        assertEquals("12 AM", TimeParser.format(0))
        assertEquals(listOf(9 * 60, 16 * 60), TimeParser.all("college 9am to 4pm"))
    }

    @Test fun dateWords() {
        assertEquals(setOf(DayOfWeek.MONDAY, DayOfWeek.FRIDAY), DateWords.daysIn("on monday and fri"))
        assertEquals(5, DateWords.daysIn("weekdays").size)
        assertEquals(7, DateWords.daysIn("every day").size)
        assertEquals(today.plusDays(1), DateWords.dateIn("cancel tomorrow", today))
        assertEquals(LocalDate.of(2026, 3, 12), DateWords.dateIn("cancel 12 march", today))
        assertEquals(LocalDate.of(2026, 3, 12), DateWords.dateIn("cancel march 12th", today))
        assertEquals(LocalDate.of(2026, 3, 14), DateWords.dateIn("on saturday", today))
        assertEquals(LocalDate.of(2026, 12, 25), DateWords.dateIn("2026-12-25", today))
        assertNull(DateWords.dateIn("nothing here", today))
    }

    @Test fun quantities() {
        assertEquals(500, Quantities.millilitres("drank 500ml"))
        assertEquals(1500, Quantities.millilitres("1.5 litres of water"))
        assertEquals(500, Quantities.millilitres("two glasses of water"))
        assertEquals(45, Quantities.minutes("ran for 45 minutes"))
        assertEquals(90, Quantities.minutes("1.5 hours gym"))
        assertEquals(30, Quantities.minutes("walked half an hour"))
    }

    // ---- Timetable generator ----

    @Test fun studentTimetableFromSentence() {
        val plan = TimetableGenerator.generate("make a timetable for a student: gym 6am, college 9 to 4, study 7 to 9, sleep 11pm")
        assertTrue(plan.unplaced.isEmpty())
        val mon = plan.forDay(DayOfWeek.MONDAY)
        assertEquals(listOf("Gym", "College", "Study", "Sleep"), mon.map { it.title })
        assertEquals(6 * 60, mon[0].startMinutes); assertEquals(7 * 60, mon[0].endMinutes)
        assertEquals(9 * 60, mon[1].startMinutes); assertEquals(16 * 60, mon[1].endMinutes)
        assertEquals(19 * 60, mon[2].startMinutes); assertEquals(21 * 60, mon[2].endMinutes)
        assertEquals(23 * 60, mon[3].startMinutes); assertEquals(24 * 60, mon[3].endMinutes)
        assertTrue(plan.forDay(DayOfWeek.SATURDAY).isEmpty()) // student template = weekdays
        assertTrue(plan.assumptions.any { it.contains("Monday to Friday") })
        mon.forEach { assertTrue(TimetableRules.isValid(it.startMinutes, it.endMinutes)) }
    }

    @Test fun timetableHandlesDaysOverlapsAndMissingTimes() {
        val plan = TimetableGenerator.generate("every day: breakfast 8am, work 9am to 5pm, lunch 1pm, football on saturday 4pm, reading")
        assertEquals(7, plan.blocks.map { it.day }.distinct().size)
        // Lunch overlaps work and gives way (trimmed away entirely since fully inside).
        assertFalse(plan.forDay(DayOfWeek.MONDAY).any { it.title == "Lunch" })
        assertTrue(plan.forDay(DayOfWeek.SATURDAY).any { it.title == "Football" })
        assertFalse(plan.forDay(DayOfWeek.MONDAY).any { it.title == "Football" })
        assertTrue(plan.unplaced.contains("reading"))
        plan.blocks.forEach { assertTrue(TimetableRules.isValid(it.startMinutes, it.endMinutes)) }
        val conflicts = plan.blocks.groupBy { it.day }.values.sumOf { day ->
            day.indices.sumOf { i -> (i + 1 until day.size).count { j -> day[i].startMinutes < day[j].endMinutes && day[j].startMinutes < day[i].endMinutes } }
        }
        assertEquals(0, conflicts)
        assertTrue(TimetableGenerator.summary(plan).contains("Work"))
    }

    @Test fun emptyTimetable() {
        val plan = TimetableGenerator.generate("make a timetable")
        assertTrue(plan.isEmpty)
    }

    // ---- Theme generator ----

    @Test fun themeFromPrompt() {
        val r = ThemeGenerator.generate("Captain America theme, darker steel, more glow, bigger text", ThemePacks.byId(ThemePacks.NATURE)!!)
        assertEquals(ThemePacks.CAPTAIN, r.spec.packId)
        assertTrue(r.spec.glow > ThemePacks.captain.glow)
        assertTrue(ColorMath.luminance(r.spec.steel) < ColorMath.luminance(ThemePacks.captain.steel))
        assertEquals(0.15f, r.textScaleDelta)
        assertTrue(r.changes.size >= 4)
    }

    @Test fun themeColoursMoodsAndModes() {
        val base = ThemePacks.captain
        val r = ThemeGenerator.generate("make the buttons purple with a cyan glow, dark mode, pure black, no stars, sharper corners", base)
        assertEquals(0xFF8E54E9, r.spec.primary)
        assertEquals(0xFF4FE3FF, r.spec.accent)
        assertEquals(ModePref.DARK, r.spec.mode)
        assertTrue(r.spec.pureBlack)
        assertFalse(r.spec.starfield)
        assertTrue(r.spec.cornerDp < base.cornerDp)
        val none = ThemeGenerator.generate("hello there", base)
        assertFalse(none.changedAnything)
        assertEquals(base, none.spec)
        val still = ThemeGenerator.generate("no animation", base)
        assertEquals(0f, still.spec.motion)
    }

    // ---- Intent parser ----

    @Test fun parsesTimetableCommands() {
        val i = ChatIntentParser.parse("make a timetable for a student: gym 6am, college 9 to 4, study 7 to 9, sleep 11pm", today)
        assertTrue(i is ChatIntent.CreateTimetable)
        assertTrue(ChatIntentParser.parse("show my timetable", today) is ChatIntent.ShowTimetable)
        val ch = ChatIntentParser.parse("move gym to 7am on monday", today) as ChatIntent.ChangeBlock
        assertEquals("gym", ch.activity); assertEquals(7 * 60, ch.startMinutes); assertEquals(setOf(DayOfWeek.MONDAY), ch.days)
        val ch2 = ChatIntentParser.parse("change study to 8 to 10", today) as ChatIntent.ChangeBlock
        assertEquals(20 * 60, ch2.startMinutes); assertEquals(22 * 60, ch2.endMinutes)
        val rm = ChatIntentParser.parse("remove gym on friday", today) as ChatIntent.RemoveBlocks
        assertEquals("gym", rm.activity); assertEquals(setOf(DayOfWeek.FRIDAY), rm.days)
        val clr = ChatIntentParser.parse("clear sunday", today) as ChatIntent.RemoveBlocks
        assertNull(clr.activity); assertEquals(setOf(DayOfWeek.SUNDAY), clr.days)
        val c = ChatIntentParser.parse("cancel 12 march", today) as ChatIntent.CancelDate
        assertEquals(LocalDate.of(2026, 3, 12), c.date)
        assertTrue(ChatIntentParser.parse("make a timetable", today) is ChatIntent.Clarify)
    }

    @Test fun parsesLoggingCommands() {
        val w = ChatIntentParser.parse("log 500 ml water", today) as ChatIntent.AddWater
        assertEquals(500, w.ml); assertEquals(today, w.day)
        assertTrue(ChatIntentParser.parse("I drank some water", today) is ChatIntent.Clarify)
        val wo = ChatIntentParser.parse("I ran for 30 minutes, it was hard", today) as ChatIntent.AddWorkout
        assertEquals(WorkoutType.RUNNING, wo.type); assertEquals(30, wo.minutes); assertEquals(Intensity.VIGOROUS, wo.intensity)
        val m = ChatIntentParser.parse("add 2 boiled eggs for breakfast", today)
        assertTrue(m.toString(), m is ChatIntent.AddMeal || m is ChatIntent.Clarify)
        if (m is ChatIntent.AddMeal) { assertEquals(MealType.BREAKFAST, m.meal); assertEquals(2.0, m.servings, 0.01) }
        assertTrue(ChatIntentParser.parse("log zorblax for lunch", today) is ChatIntent.MealNotFound)
        assertTrue(ChatIntentParser.parse("meal ideas", today) is ChatIntent.Ask)
        val r = ChatIntentParser.parse("remind me to drink water at 3pm every day", today) as ChatIntent.AddReminder
        assertEquals(15 * 60, r.timeMinutes); assertEquals(7, r.days.size); assertTrue(r.title.lowercase().contains("drink water"))
        val e = ChatIntentParser.parse("add exam on 12 march at 9am to calendar", today) as ChatIntent.AddEvent
        assertEquals(LocalDate.of(2026, 3, 12), e.date); assertEquals(9 * 60, e.startMinutes); assertTrue(e.title.lowercase().contains("exam"))
        val h = ChatIntentParser.parse("add a habit: read 10 pages", today) as ChatIntent.AddHabit
        assertTrue(h.title.lowercase().contains("read"))
    }

    @Test fun parsesAppCommands() {
        assertTrue(ChatIntentParser.parse("show progress", today) is ChatIntent.ShowProgress)
        assertTrue(ChatIntentParser.parse("export my data", today) is ChatIntent.ExportData)
        assertTrue(ChatIntentParser.parse("Captain America theme, darker steel, more glow", today) is ChatIntent.ThemePrompt)
        assertTrue(ChatIntentParser.parse("dark mode please", today) is ChatIntent.ThemePrompt)
        assertEquals("Fit Hub", (ChatIntentParser.parse("rename the app to Fit Hub", today) as ChatIntent.RenameApp).name)
        assertTrue(ChatIntentParser.parse("use this image as my logo", today) is ChatIntent.SetLogo)
        assertEquals(0.15f, (ChatIntentParser.parse("make the text bigger", today) as ChatIntent.TextSize).delta)
        assertTrue(ChatIntentParser.parse("undo last action", today) is ChatIntent.Undo)
        assertTrue(ChatIntentParser.parse("help", today) is ChatIntent.Help)
        assertTrue(ChatIntentParser.parse("how am I doing today?", today) is ChatIntent.ShowProgress || ChatIntentParser.parse("how am I doing today?", today) is ChatIntent.Ask)
        assertTrue(ChatIntentParser.parse("water status", today) is ChatIntent.Ask)
    }

    @Test fun clarificationsResolve() {
        val pending = (ChatIntentParser.parse("I drank some water", today) as ChatIntent.Clarify).pending
        val w = ChatIntentParser.resolve(pending, "500 ml", today) as ChatIntent.AddWater
        assertEquals(500, w.ml)
        val p2 = (ChatIntentParser.parse("remind me to stretch", today) as ChatIntent.Clarify).pending
        val r = ChatIntentParser.resolve(p2, "6pm", today) as ChatIntent.AddReminder
        assertEquals(18 * 60, r.timeMinutes)
        // An unrelated answer is parsed fresh.
        assertTrue(ChatIntentParser.resolve(pending, "show progress", today) is ChatIntent.ShowProgress)
    }

    @Test fun neverMentionsCycleTopics() {
        assertNotNull(ChatIntentParser.parse("period tracker", today))
        assertTrue(ChatIntentParser.parse("period tracker", today) is ChatIntent.Ask)
    }
}

class ChatActionCodecTest {
    @Test fun roundTripsEveryEncodableIntent() {
        val today = LocalDate.of(2026, 3, 10)
        val plan = TimetableGenerator.generate("make a timetable for a student: gym 6am, college 9 to 4, study 7 to 9, sleep 11pm")
        val intents = listOf(
            ChatIntent.CreateTimetable(plan, true),
            ChatIntent.ChangeBlock("gym", setOf(DayOfWeek.MONDAY), 420, 480),
            ChatIntent.RemoveBlocks(null, setOf(DayOfWeek.SUNDAY)),
            ChatIntent.CancelDate(today),
            ChatIntent.AddMeal(MealType.LUNCH, FoodCatalog.search("rice").first(), 1.5, today),
            ChatIntent.AddWater(500, today),
            ChatIntent.AddWorkout(WorkoutType.RUNNING, 30, Intensity.VIGOROUS, today),
            ChatIntent.AddReminder("Drink water", 900, DayOfWeek.entries.toSet()),
            ChatIntent.AddEvent("Exam | maths", today, 540),
            ChatIntent.AddHabit("Read"),
            ChatIntent.ThemePrompt("more glow"),
            ChatIntent.RenameApp("Fit Hub"),
            ChatIntent.TextSize(0.15f),
            ChatIntent.ExportData
        )
        intents.forEach { i ->
            val enc = ChatActionCodec.encode(i)
            assertNotNull(i.toString(), enc)
            val back = ChatActionCodec.decode(enc)
            if (i is ChatIntent.AddEvent) assertEquals("Exam / maths", (back as ChatIntent.AddEvent).title)
            else assertEquals(i, back)
        }
        assertNull(ChatActionCodec.encode(ChatIntent.Help))
        assertNull(ChatActionCodec.decode("garbage"))
        assertNull(ChatActionCodec.decode("t=water\nml=abc\nday=2026-03-10"))
    }
}
