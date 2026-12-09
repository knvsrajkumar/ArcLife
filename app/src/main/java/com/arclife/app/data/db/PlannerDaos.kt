package com.arclife.app.data.db

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface TimetableDao {
    @Query("SELECT * FROM timetable_blocks ORDER BY dayOfWeek, startMinutes")
    fun observeAll(): Flow<List<TimetableBlockEntity>>

    @Query("SELECT * FROM timetable_blocks")
    suspend fun all(): List<TimetableBlockEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(e: TimetableBlockEntity)

    @Query("DELETE FROM timetable_blocks WHERE id = :id")
    suspend fun delete(id: String)
}

@Dao
interface CalendarEventDao {
    @Query("SELECT * FROM calendar_events WHERE epochDay BETWEEN :from AND :to ORDER BY epochDay, startMinutes")
    fun observeRange(from: Long, to: Long): Flow<List<CalendarEventEntity>>

    @Query("SELECT * FROM calendar_events WHERE id = :id")
    suspend fun get(id: String): CalendarEventEntity?

    @Query("SELECT * FROM calendar_events WHERE notify = 1 AND epochDay >= :fromDay")
    suspend fun upcomingWithNotify(fromDay: Long): List<CalendarEventEntity>

    @Query("SELECT * FROM calendar_events")
    suspend fun all(): List<CalendarEventEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(e: CalendarEventEntity)

    @Query("DELETE FROM calendar_events WHERE id = :id")
    suspend fun delete(id: String)
}

@Dao
interface ReminderDao {
    @Query("SELECT * FROM reminders ORDER BY timeMinutes")
    fun observeAll(): Flow<List<ReminderEntity>>

    @Query("SELECT * FROM reminders WHERE id = :id")
    suspend fun get(id: String): ReminderEntity?

    @Query("SELECT * FROM reminders")
    suspend fun all(): List<ReminderEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(e: ReminderEntity)

    @Query("DELETE FROM reminders WHERE id = :id")
    suspend fun delete(id: String)
}

@Dao
interface ChecklistDao {
    @Query("SELECT * FROM checklist_items ORDER BY listName, sortOrder, createdAt")
    fun observeItems(): Flow<List<ChecklistItemEntity>>

    @Query("SELECT * FROM checklist_checks WHERE epochDay BETWEEN :from AND :to")
    fun observeChecks(from: Long, to: Long): Flow<List<ChecklistCheckEntity>>

    /** Ticks of one-off items, whatever day they were done. */
    @Query("SELECT * FROM checklist_checks WHERE itemId IN (SELECT id FROM checklist_items WHERE daily = 0)")
    fun observeOneOffChecks(): Flow<List<ChecklistCheckEntity>>

    @Query("SELECT * FROM checklist_items")
    suspend fun allItems(): List<ChecklistItemEntity>

    @Query("SELECT * FROM checklist_checks")
    suspend fun allChecks(): List<ChecklistCheckEntity>

    @Query("SELECT COALESCE(MAX(sortOrder), 0) FROM checklist_items WHERE listName = :list")
    suspend fun maxSort(list: String): Int

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertItem(e: ChecklistItemEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertCheck(e: ChecklistCheckEntity)

    @Query("DELETE FROM checklist_checks WHERE itemId = :itemId AND epochDay = :day")
    suspend fun deleteCheck(itemId: String, day: Long)

    @Query("DELETE FROM checklist_checks WHERE itemId = :itemId")
    suspend fun deleteChecksFor(itemId: String)

    @Query("DELETE FROM checklist_items WHERE id = :id")
    suspend fun deleteItem(id: String)
}
