package com.arclife.app.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.YearMonth

class PlannerRulesTest {

    // ---- Day mask ----
    @Test fun dayMaskBasics() {
        assertTrue(DayMask.has(DayMask.WEEKDAYS, DayOfWeek.MONDAY))
        assertFalse(DayMask.has(DayMask.WEEKDAYS, DayOfWeek.SUNDAY))
        assertEquals(DayMask.ALL, DayMask.WEEKDAYS or DayMask.WEEKEND)
        val m = DayMask.toggle(DayMask.NONE, DayOfWeek.WEDNESDAY)
        assertTrue(DayMask.has(m, DayOfWeek.WEDNESDAY))
        assertEquals("Wed", DayMask.describe(m))
        assertEquals("Every day", DayMask.describe(DayMask.ALL))
    }

    // ---- Timetable ----
    private fun block(id: String, day: Int, s: Int, e: Int) = TimeBlock(id, day, s, e)

    @Test fun timetableValidity() {
        assertTrue(TimetableRules.isValid(9 * 60, 10 * 60))
        assertFalse(TimetableRules.isValid(10 * 60, 9 * 60))
        assertFalse(TimetableRules.isValid(600, 600))
    }

    @Test fun overlapDetection() {
        val a = block("a", 1, 540, 600)
        assertTrue(TimetableRules.overlaps(a, block("b", 1, 570, 630)))
        assertFalse(TimetableRules.overlaps(a, block("c", 1, 600, 660))) // touching is fine
        assertFalse(TimetableRules.overlaps(a, block("d", 2, 540, 600))) // other day
    }

    @Test fun conflictsIgnoreSelfWhenEditing() {
        val a = block("a", 1, 540, 600)
        assertTrue(TimetableRules.conflicts(a.copy(endMinutes = 620), listOf(a)).isEmpty())
        assertEquals(1, TimetableRules.conflicts(block("n", 1, 590, 620), listOf(a)).size)
    }

    @Test fun currentAndNextBlock() {
        val blocks = listOf(block("a", 1, 540, 600), block("b", 1, 720, 780), block("c", 2, 500, 560))
        assertEquals("a", TimetableRules.current(blocks, 1, 550)?.id)
        assertNull(TimetableRules.current(blocks, 1, 600))
        assertEquals("b", TimetableRules.next(blocks, 1, 600)?.id)
        assertNull(TimetableRules.next(blocks, 1, 800))
    }

    // ---- Calendar ----
    @Test fun monthGridStartsOnMonday() {
        // 1 June 2025 is a Sunday -> 6 leading blanks
        val grid = CalendarRules.monthGrid(YearMonth.of(2025, 6))
        assertEquals(0, grid.size % 7)
        assertNull(grid[5])
        assertEquals(LocalDate.of(2025, 6, 1).toEpochDay(), grid[6])
        assertEquals(30, grid.count { it != null })
    }

    // ---- Reminders ----
    private val mon9am = LocalDateTime.of(2025, 6, 2, 9, 0) // Monday

    @Test fun dailyReminderLaterToday() {
        val t = ReminderRules.nextTrigger(mon9am, ReminderSpec(10 * 60, DayMask.ALL, null))
        assertEquals(LocalDateTime.of(2025, 6, 2, 10, 0), t)
    }

    @Test fun dailyReminderTomorrowWhenPassed() {
        val t = ReminderRules.nextTrigger(mon9am, ReminderSpec(8 * 60, DayMask.ALL, null))
        assertEquals(LocalDateTime.of(2025, 6, 3, 8, 0), t)
    }

    @Test fun exactNowIsNotFiredAgain() {
        val t = ReminderRules.nextTrigger(mon9am, ReminderSpec(9 * 60, DayMask.ALL, null))
        assertEquals(LocalDateTime.of(2025, 6, 3, 9, 0), t)
    }

    @Test fun weekendReminderSkipsToSaturday() {
        val t = ReminderRules.nextTrigger(mon9am, ReminderSpec(8 * 60, DayMask.WEEKEND, null))
        assertEquals(LocalDateTime.of(2025, 6, 7, 8, 0), t)
    }

    @Test fun onceReminderFiresOnceOnly() {
        val day = LocalDate.of(2025, 6, 5).toEpochDay()
        assertEquals(LocalDateTime.of(2025, 6, 5, 7, 30), ReminderRules.nextTrigger(mon9am, ReminderSpec(450, 0, day)))
        val past = LocalDate.of(2025, 6, 1).toEpochDay()
        assertNull(ReminderRules.nextTrigger(mon9am, ReminderSpec(450, 0, past)))
    }

    @Test fun intervalReminderWithinWindow() {
        val spec = ReminderSpec(8 * 60, DayMask.ALL, null, intervalMinutes = 120, endMinutes = 20 * 60)
        assertEquals(listOf(480, 600, 720, 840, 960, 1080, 1200), ReminderRules.timesOfDay(spec))
        assertEquals(LocalDateTime.of(2025, 6, 2, 10, 0), ReminderRules.nextTrigger(mon9am, spec))
        val late = LocalDateTime.of(2025, 6, 2, 20, 30)
        assertEquals(LocalDateTime.of(2025, 6, 3, 8, 0), ReminderRules.nextTrigger(late, spec))
    }

    @Test fun reminderValidation() {
        assertNotNull(ReminderRules.validate(ReminderSpec(600, DayMask.NONE, null)))
        assertNull(ReminderRules.validate(ReminderSpec(600, DayMask.NONE, 20000L)))
        assertNotNull(ReminderRules.validate(ReminderSpec(600, DayMask.ALL, null, 10, 900)))
        assertNotNull(ReminderRules.validate(ReminderSpec(600, DayMask.ALL, null, 60, 500)))
        assertNull(ReminderRules.validate(ReminderSpec(600, DayMask.ALL, null, 60, 900)))
        assertNull(ReminderRules.nextTrigger(mon9am, ReminderSpec(600, DayMask.NONE, null)))
    }

    // ---- Checklists ----
    @Test fun streakCounting() {
        val today = 100L
        assertEquals(3, ChecklistRules.streak(setOf(98L, 99L, 100L), today))
        assertEquals(2, ChecklistRules.streak(setOf(98L, 99L), today)) // today not done yet
        assertEquals(0, ChecklistRules.streak(setOf(97L), today))
        assertEquals(1, ChecklistRules.streak(setOf(100L, 98L), today))
    }

    @Test fun completionRatio() {
        assertEquals(0.5f, ChecklistRules.completion(2, 4), 0.0001f)
        assertEquals(0f, ChecklistRules.completion(1, 0), 0.0001f)
    }
}
