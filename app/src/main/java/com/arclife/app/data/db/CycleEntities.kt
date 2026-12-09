package com.arclife.app.data.db

import androidx.room.Dao
import androidx.room.Entity
import androidx.room.Index
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.PrimaryKey
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

// Added in database version 4 (women's health). PRIVATE data: hidden unless the user
// turns the feature on, and left out of backups unless the user ticks it.

@Entity(tableName = "period_entries", indices = [Index("startDay")])
data class PeriodEntryEntity(
    @PrimaryKey val id: String,
    val startDay: Long,
    /** null = ongoing / end not recorded. */
    val endDay: Long?,
    val note: String,
    val createdAt: Long
)

/** One row per day (the day is the key). */
@Entity(tableName = "cycle_day_logs")
data class CycleDayLogEntity(
    @PrimaryKey val epochDay: Long,
    /** PeriodFlow name. */
    val flow: String,
    /** Comma-separated Symptom names. */
    val symptoms: String,
    val note: String,
    val updatedAt: Long
)

@Dao
interface CycleDao {
    @Query("SELECT * FROM period_entries ORDER BY startDay DESC")
    fun observePeriods(): Flow<List<PeriodEntryEntity>>

    @Query("SELECT * FROM period_entries")
    suspend fun allPeriods(): List<PeriodEntryEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertPeriod(e: PeriodEntryEntity)

    @Query("DELETE FROM period_entries WHERE id = :id")
    suspend fun deletePeriod(id: String)

    @Query("SELECT * FROM cycle_day_logs WHERE epochDay = :day")
    fun observeDayLog(day: Long): Flow<CycleDayLogEntity?>

    @Query("SELECT * FROM cycle_day_logs")
    suspend fun allDayLogs(): List<CycleDayLogEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertDayLog(e: CycleDayLogEntity)

    @Query("DELETE FROM cycle_day_logs WHERE epochDay = :day")
    suspend fun deleteDayLog(day: Long)

    @Query("SELECT (SELECT COUNT(*) FROM period_entries) + (SELECT COUNT(*) FROM cycle_day_logs)")
    suspend fun countAll(): Int

    @Query("DELETE FROM period_entries")
    suspend fun deleteAllPeriods()

    @Query("DELETE FROM cycle_day_logs")
    suspend fun deleteAllDayLogs()
}
