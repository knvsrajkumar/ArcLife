package com.arclife.app.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class CycleAndAnalyticsTest {

    // ---- Cycle ----
    private fun periods(vararg starts: Long) = starts.map { Period(it, it + 4) }

    @Test fun defaultsWithoutHistory() {
        assertEquals(28, CycleCalculator.averageCycle(emptyList()))
        assertEquals(5, CycleCalculator.averagePeriod(emptyList()))
        val s = CycleCalculator.summary(emptyList(), 1000, false)
        assertNull(s.predictedNextStart)
    }

    @Test fun averageOfRecentCycles() {
        assertEquals(30, CycleCalculator.averageCycle(periods(0, 30, 60, 90)))
        assertEquals(listOf(30, 30, 30), CycleCalculator.cycleLengths(periods(0, 30, 60, 90)))
    }

    @Test fun implausibleGapsIgnored() {
        // A 90-day gap (missed logging) and a 5-day gap (duplicate) are ignored.
        assertEquals(listOf(28), CycleCalculator.cycleLengths(periods(0, 5, 33, 123)))
    }

    @Test fun periodLength() {
        assertEquals(4, CycleCalculator.averagePeriod(listOf(Period(0, 3), Period(28, 31))))
        assertEquals(5, CycleCalculator.averagePeriod(listOf(Period(0, null))))
    }

    @Test fun predictionAndFertileWindow() {
        val s = CycleCalculator.summary(periods(0, 28, 56), today = 60, pregnantOrBreastfeeding = false)
        assertEquals(84L, s.predictedNextStart)
        assertEquals(24, s.daysUntilNext)
        assertEquals(5, s.cycleDay)
        assertEquals(84L - 14 - 5, s.fertileStart)
        assertEquals(84L - 14 + 1, s.fertileEnd)
        assertTrue(s.notes.any { it.contains("contraception") })
    }

    @Test fun latePeriodNote() {
        val s = CycleCalculator.summary(periods(0, 28), today = 66, pregnantOrBreastfeeding = false)
        assertEquals(10, s.lateByDays)
        assertTrue(s.notes.any { it.contains("later than estimated") })
    }

    @Test fun noPredictionDuringPregnancy() {
        val s = CycleCalculator.summary(periods(0, 28), today = 40, pregnantOrBreastfeeding = true)
        assertNull(s.predictedNextStart)
        assertNull(s.fertileStart)
    }

    @Test fun irregularDetection() {
        assertTrue(CycleCalculator.isIrregular(periods(0, 22, 57, 80)))
        assertFalse(CycleCalculator.isIrregular(periods(0, 28, 57, 85)))
    }

    @Test fun validation() {
        assertNotNull(CycleCalculator.validate(10, null, 5))
        assertNotNull(CycleCalculator.validate(10, 8, 20))
        assertNotNull(CycleCalculator.validate(0, 20, 30))
        assertNull(CycleCalculator.validate(0, 4, 30))
    }

    @Test fun symptomCsvRoundTrip() {
        val set = setOf(Symptom.HEADACHE, Symptom.CRAMPS)
        assertEquals("CRAMPS,HEADACHE", Symptom.toCsv(set))
        assertEquals(set, Symptom.parse("CRAMPS,HEADACHE,UNKNOWN"))
        assertTrue(Symptom.parse("").isEmpty())
    }

    // ---- Analytics ----
    @Test fun dailyTotalsFillGaps() {
        val s = Analytics.dailyTotals(10, 13, listOf(DayValue(10, 250.0), DayValue(10, 250.0), DayValue(12, 1000.0), DayValue(20, 5.0)))
        assertEquals(listOf(500.0, 0.0, 1000.0, 0.0), s.map { it.value })
    }

    @Test fun statsAndTargets() {
        val s = listOf(DayValue(1, 2000.0), DayValue(2, 0.0), DayValue(3, 1000.0))
        val st = Analytics.stats(s)
        assertEquals(3000.0, st.total, 0.001)
        assertEquals(1500.0, st.averageLogged!!, 0.001)
        assertEquals(2, st.loggedDays)
        assertEquals(1L, st.bestDay?.day)
        assertEquals(1, Analytics.daysMeetingTarget(s, 1500.0))
        assertEquals(67, Analytics.consistencyPercent(s))
        assertNull(Analytics.stats(emptyList()).averageLogged)
    }

    @Test fun weightChangeAndSmoothing() {
        assertNull(Analytics.weightChange(listOf(DayValue(1, 70.0))))
        assertEquals(-1.5, Analytics.weightChange(listOf(DayValue(5, 68.5), DayValue(1, 70.0)))!!, 0.001)
        assertEquals(listOf(1.0, 1.5, 2.5), Analytics.movingAverage(listOf(1.0, 2.0, 3.0), 2))
    }
}
