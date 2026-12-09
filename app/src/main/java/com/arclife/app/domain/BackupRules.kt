package com.arclife.app.domain

import java.time.LocalDate
import java.time.format.DateTimeFormatter

enum class RestoreMode(val label: String) {
    /** Add records that are not on the phone yet; keep everything already here. */
    MERGE("Merge (keep my current data, add missing records)"),
    /** Delete the current data in the backed-up tables, then load the backup. */
    REPLACE("Replace (current data is deleted first)")
}

data class BackupHeader(
    val format: String,
    val formatVersion: Int,
    val dbVersion: Int,
    val appVersionCode: Int,
    val createdAt: Long,
    val includesCycleData: Boolean
)

data class MergePlan<K>(val toInsert: List<K>, val skipped: Int)

object BackupRules {
    const val FORMAT = "arclife-backup"
    const val FORMAT_VERSION = 1
    const val MAX_FILE_BYTES = 50L * 1024 * 1024
    const val AUTO_PREFIX = "arclife-auto-"
    const val KEEP_AUTO_BACKUPS = 5

    /** Returns a message explaining why the file can't be restored, or null if it can. */
    fun validate(header: BackupHeader, currentDbVersion: Int): String? = when {
        header.format != FORMAT -> "This is not an ARC LIFE backup file."
        header.formatVersion > FORMAT_VERSION -> "This backup was made by a newer ARC LIFE. Please update the app first."
        header.dbVersion > currentDbVersion -> "This backup was made by a newer ARC LIFE. Please update the app first."
        header.formatVersion < 1 || header.dbVersion < 1 -> "The backup file is damaged (bad version)."
        else -> null
    }

    /** MERGE inserts only keys that are not already present; REPLACE inserts everything. */
    fun <K> plan(existing: Set<K>, incoming: List<K>, mode: RestoreMode): MergePlan<K> {
        val unique = incoming.distinct()
        return if (mode == RestoreMode.REPLACE) {
            MergePlan(unique, incoming.size - unique.size)
        } else {
            val insert = unique.filter { it !in existing }
            MergePlan(insert, incoming.size - insert.size)
        }
    }

    fun manualFileName(date: LocalDate): String = "arclife-backup-${date.format(DateTimeFormatter.ISO_LOCAL_DATE)}.json"
    fun autoFileName(date: LocalDate): String = "$AUTO_PREFIX${date.format(DateTimeFormatter.ISO_LOCAL_DATE)}.json"
    fun csvFileName(date: LocalDate): String = "arclife-daily-summary-${date.format(DateTimeFormatter.ISO_LOCAL_DATE)}.csv"

    /** Names of automatic backups to delete, keeping the newest [keep] (names sort by date). */
    fun autoBackupsToDelete(names: List<String>, keep: Int = KEEP_AUTO_BACKUPS): List<String> =
        names.filter { it.startsWith(AUTO_PREFIX) && it.endsWith(".json") }.sortedDescending().drop(keep)
}

/** One spreadsheet row per day. */
data class DailySummaryRow(
    val day: Long,
    val waterMl: Int,
    val kcal: Int,
    val proteinG: Double,
    val workoutMin: Int,
    val kcalBurned: Int,
    val sleepMin: Int?,
    val weightKg: Double?
)

object CsvRules {
    val HEADER = listOf(
        "date", "water_ml", "food_kcal_estimate", "protein_g_estimate", "workout_min",
        "burned_kcal_estimate", "sleep_hours", "weight_kg"
    )

    /** RFC 4180 escaping; also neutralises spreadsheet formulas (=, +, -, @). */
    fun escape(value: String): String {
        val safe = if (value.isNotEmpty() && value[0] in "=+-@" && value.toDoubleOrNull() == null) "'$value" else value
        val needsQuotes = safe.any { it == ',' || it == '"' || it == '\n' || it == '\r' }
        return if (needsQuotes) "\"" + safe.replace("\"", "\"\"") + "\"" else safe
    }

    fun line(values: List<String>): String = values.joinToString(",") { escape(it) }

    fun row(r: DailySummaryRow): List<String> = listOf(
        LocalDate.ofEpochDay(r.day).toString(),
        r.waterMl.toString(),
        r.kcal.toString(),
        "%.1f".format(java.util.Locale.ROOT, r.proteinG),
        r.workoutMin.toString(),
        r.kcalBurned.toString(),
        r.sleepMin?.let { "%.2f".format(java.util.Locale.ROOT, it / 60.0) } ?: "",
        r.weightKg?.let { "%.1f".format(java.util.Locale.ROOT, it) } ?: ""
    )

    /** Days that have any data, oldest first. */
    fun document(rows: List<DailySummaryRow>): String {
        val sb = StringBuilder()
        sb.append(line(HEADER)).append("\r\n")
        rows.sortedBy { it.day }.forEach { sb.append(line(row(it))).append("\r\n") }
        return sb.toString()
    }
}
