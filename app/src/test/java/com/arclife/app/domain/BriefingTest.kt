package com.arclife.app.domain

import org.junit.Assert.assertTrue
import org.junit.Test

class BriefingTest {
    @Test fun twoLines() {
        val (a, b) = Briefing.plan(listOf(6 * 60 to "Gym", 9 * 60 to "College"), 2500, "Sai")
        assertTrue(a.startsWith("Good morning, Sai!"))
        assertTrue(a.contains("Gym") && a.contains("College"))
        assertTrue(b.contains("10 glasses"))
        assertTrue(Briefing.plan(emptyList(), 2000, null).first.contains("No timetable"))
    }
}
