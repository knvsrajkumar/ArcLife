package com.arclife.app.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class BackupRulesTest {
    private fun header(format: String = BackupRules.FORMAT, fv: Int = 1, db: Int = 4) =
        BackupHeader(format, fv, db, 6, 0L, false)

    @Test fun validHeaderAccepted() {
        assertNull(BackupRules.validate(header(), 4))
        assertNull(BackupRules.validate(header(db = 2), 4)) // older backups are fine
    }

    @Test fun badHeadersRejected() {
        assertNotNull(BackupRules.validate(header(format = "something-else"), 4))
        assertNotNull(BackupRules.validate(header(fv = 2), 4))
        assertNotNull(BackupRules.validate(header(db = 5), 4))
        assertNotNull(BackupRules.validate(header(db = 0), 4))
    }

    @Test fun mergeSkipsExisting() {
        val p = BackupRules.plan(setOf("a", "b"), listOf("a", "c", "d", "c"), RestoreMode.MERGE)
        assertEquals(listOf("c", "d"), p.toInsert)
        assertEquals(2, p.skipped)
    }

    @Test fun replaceInsertsAll() {
        val p = BackupRules.plan(setOf("a"), listOf("a", "b"), RestoreMode.REPLACE)
        assertEquals(listOf("a", "b"), p.toInsert)
        assertEquals(0, p.skipped)
    }

    @Test fun fileNames() {
        val d = LocalDate.of(2025, 3, 7)
        assertEquals("arclife-backup-2025-03-07.json", BackupRules.manualFileName(d))
        assertEquals("arclife-auto-2025-03-07.json", BackupRules.autoFileName(d))
        assertEquals("arclife-daily-summary-2025-03-07.csv", BackupRules.csvFileName(d))
    }

    @Test fun keepsNewestAutoBackups() {
        val names = (1..8).map { "arclife-auto-2025-01-0$it.json" } + "my-notes.json"
        val delete = BackupRules.autoBackupsToDelete(names, keep = 5)
        assertEquals(listOf("arclife-auto-2025-01-03.json", "arclife-auto-2025-01-02.json", "arclife-auto-2025-01-01.json"), delete)
    }

    @Test fun csvEscaping() {
        assertEquals("plain", CsvRules.escape("plain"))
        assertEquals("\"a,b\"", CsvRules.escape("a,b"))
        assertEquals("\"say \"\"hi\"\"\"", CsvRules.escape("say \"hi\""))
        assertEquals("'=SUM(A1)", CsvRules.escape("=SUM(A1)"))
        assertEquals("-5", CsvRules.escape("-5")) // negative numbers stay numbers
    }

    @Test fun csvDocument() {
        val rows = listOf(
            DailySummaryRow(LocalDate.of(2025, 1, 2).toEpochDay(), 2000, 1800, 60.0, 30, 200, 450, 70.5),
            DailySummaryRow(LocalDate.of(2025, 1, 1).toEpochDay(), 500, 0, 0.0, 0, 0, null, null)
        )
        val lines = CsvRules.document(rows).trimEnd().split("\r\n")
        assertEquals(3, lines.size)
        assertTrue(lines[0].startsWith("date,water_ml"))
        assertEquals("2025-01-01,500,0,0.0,0,0,,", lines[1])
        assertEquals("2025-01-02,2000,1800,60.0,30,200,7.50,70.5", lines[2])
    }
}
