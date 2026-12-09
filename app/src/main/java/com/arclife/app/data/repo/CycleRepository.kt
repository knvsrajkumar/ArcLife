package com.arclife.app.data.repo

import androidx.room.withTransaction
import com.arclife.app.data.db.ArcDatabase
import com.arclife.app.data.db.CycleDayLogEntity
import com.arclife.app.data.db.PeriodEntryEntity
import com.arclife.app.domain.PeriodFlow
import com.arclife.app.domain.Symptom
import kotlinx.coroutines.flow.Flow
import java.util.UUID

/** Private women's health data. Never leaves the phone unless the user exports it. */
class CycleRepository(private val db: ArcDatabase) {
    private val dao = db.cycleDao()

    val periods: Flow<List<PeriodEntryEntity>> = dao.observePeriods()
    fun dayLog(day: Long): Flow<CycleDayLogEntity?> = dao.observeDayLog(day)

    suspend fun savePeriod(existing: PeriodEntryEntity?, start: Long, end: Long?, note: String) {
        dao.upsertPeriod(
            PeriodEntryEntity(
                id = existing?.id ?: UUID.randomUUID().toString(),
                startDay = start,
                endDay = end,
                note = note.trim(),
                createdAt = existing?.createdAt ?: System.currentTimeMillis()
            )
        )
    }

    suspend fun deletePeriod(id: String) = dao.deletePeriod(id)

    suspend fun saveDayLog(day: Long, flow: PeriodFlow, symptoms: Set<Symptom>, note: String) {
        if (flow == PeriodFlow.NONE && symptoms.isEmpty() && note.isBlank()) {
            dao.deleteDayLog(day)
        } else {
            dao.upsertDayLog(CycleDayLogEntity(day, flow.name, Symptom.toCsv(symptoms), note.trim(), System.currentTimeMillis()))
        }
    }

    suspend fun hasData(): Boolean = dao.countAll() > 0

    suspend fun deleteAll() = db.withTransaction {
        dao.deleteAllPeriods()
        dao.deleteAllDayLogs()
    }
}
