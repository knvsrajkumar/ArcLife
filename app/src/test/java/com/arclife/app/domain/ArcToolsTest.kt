package com.arclife.app.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.DayOfWeek
import java.time.LocalDate

class ArcToolsTest {
    private val today = LocalDate.of(2026, 3, 10)

    @Test fun waterIsACardAndValidated() {
        val a = ArcTools.map("log_water", """{"ml":500}""", today)
        assertEquals(ArcToolAction.Card(ChatIntent.AddWater(500, today)), a)
        assertTrue(ArcTools.map("log_water", """{"ml":5000}""", today) is ArcToolAction.Invalid)
        assertTrue(ArcTools.map("log_water", "not json", today) is ArcToolAction.Invalid)
    }

    @Test fun waterReminderInterval() {
        val a = ArcTools.map("set_water_reminder", """{"every_minutes":30,"start":"09:00","end":"18:00"}""", today) as ArcToolAction.Card
        assertEquals(ChatIntent.AddIntervalReminder("Drink water", 540, 1080, 30), a.intent)
        assertTrue(ArcTools.map("set_water_reminder", """{"every_minutes":5}""", today) is ArcToolAction.Invalid)
    }

    @Test fun alarmDays() {
        val a = ArcTools.map("set_alarm", """{"time":"06:30","label":"Gym","days":"weekdays"}""", today) as ArcToolAction.Card
        val r = a.intent as ChatIntent.AddReminder
        assertEquals(390, r.timeMinutes)
        assertEquals(5, r.days.size)
        assertTrue(DayOfWeek.SATURDAY !in r.days)
    }

    @Test fun queriesAndScreens() {
        assertEquals(ArcToolAction.Query(QueryKind.TODAY), ArcTools.map("get_today_summary", "{}", today))
        assertEquals(ArcToolAction.Query(QueryKind.PROGRESS, 30), ArcTools.map("get_progress", """{"days":30}""", today))
        assertEquals(ArcToolAction.Open("food_scan"), ArcTools.map("start_food_scan", "", today))
        assertEquals(ArcToolAction.Card(ChatIntent.ExportData), ArcTools.map("export_data", "{}", today))
        assertTrue(ArcTools.map("delete_everything", "{}", today) is ArcToolAction.Invalid)
    }

    @Test fun workoutMapping() {
        val a = ArcTools.map("log_workout", """{"type":"morning jog","minutes":25,"intensity":"high"}""", today) as ArcToolAction.Card
        assertEquals(ChatIntent.AddWorkout(WorkoutType.RUNNING, 25, Intensity.VIGOROUS, today), a.intent)
    }

    @Test fun cancelDateAndRename() {
        assertEquals(ArcToolAction.Card(ChatIntent.CancelDate(LocalDate.of(2026, 3, 12))), ArcTools.map("cancel_date", """{"date":"2026-03-12"}""", today))
        assertTrue(ArcTools.map("cancel_date", """{"date":"12 March"}""", today) is ArcToolAction.Invalid)
        assertEquals(ArcToolAction.Card(ChatIntent.RenameApp("Fit Hub")), ArcTools.map("set_app_name", """{"name":"Fit Hub"}""", today))
    }

    @Test fun localParserHandlesWaterReminderChip() {
        val i = ChatIntentParser.parse("Water reminder every 30 min", today)
        assertEquals(ChatIntent.AddIntervalReminder("Drink water", 480, 1260, 30), i)
    }

    @Test fun servingGrams() {
        assertEquals(160.0, ArcTools.servingGrams("1 cup (160 g)")!!, 0.01)
        assertEquals(null, ArcTools.servingGrams("1 piece"))
    }
}
