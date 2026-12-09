package com.arclife.app.data.repo

import androidx.room.withTransaction
import com.arclife.app.data.alarm.ReminderScheduler
import com.arclife.app.data.db.ArcDatabase
import com.arclife.app.data.db.CalendarEventEntity
import com.arclife.app.data.db.ChecklistCheckEntity
import com.arclife.app.data.db.ChecklistItemEntity
import com.arclife.app.data.db.ReminderEntity
import com.arclife.app.data.db.TimetableBlockEntity
import kotlinx.coroutines.flow.Flow
import java.util.UUID

/** Timetable, calendar events, reminders and checklists. Alarm changes go through [scheduler]. */
class PlannerRepository(private val db: ArcDatabase, private val scheduler: ReminderScheduler) {
    private val timetableDao = db.timetableDao()
    private val eventDao = db.calendarEventDao()
    private val reminderDao = db.reminderDao()
    private val checklistDao = db.checklistDao()

    fun newId(): String = UUID.randomUUID().toString()
    private fun now() = System.currentTimeMillis()

    // ---- Timetable ----
    val timetable: Flow<List<TimetableBlockEntity>> = timetableDao.observeAll()

    suspend fun saveBlocks(blocks: List<TimetableBlockEntity>) = db.withTransaction {
        blocks.forEach { timetableDao.upsert(it) }
    }

    suspend fun deleteBlock(id: String) = timetableDao.delete(id)

    // ---- Calendar events ----
    fun events(from: Long, to: Long): Flow<List<CalendarEventEntity>> = eventDao.observeRange(from, to)

    suspend fun saveEvent(e: CalendarEventEntity) {
        eventDao.upsert(e)
        scheduler.scheduleEvent(e)
    }

    suspend fun deleteEvent(id: String) {
        eventDao.delete(id)
        scheduler.cancelEvent(id)
    }

    // ---- Reminders ----
    val reminders: Flow<List<ReminderEntity>> = reminderDao.observeAll()

    suspend fun saveReminder(r: ReminderEntity) {
        reminderDao.upsert(r)
        scheduler.schedule(r)
    }

    suspend fun setReminderEnabled(r: ReminderEntity, enabled: Boolean) = saveReminder(r.copy(enabled = enabled))

    suspend fun deleteReminder(id: String) {
        reminderDao.delete(id)
        scheduler.cancelReminder(id)
    }

    fun canScheduleExact(): Boolean = scheduler.canScheduleExact()

    // ---- Checklists ----
    val checklistItems: Flow<List<ChecklistItemEntity>> = checklistDao.observeItems()
    fun checks(from: Long, to: Long): Flow<List<ChecklistCheckEntity>> = checklistDao.observeChecks(from, to)
    val oneOffChecks: Flow<List<ChecklistCheckEntity>> = checklistDao.observeOneOffChecks()

    suspend fun addChecklistItem(listName: String, title: String, daily: Boolean) {
        val list = listName.trim().ifBlank { DEFAULT_LIST }
        val order = checklistDao.maxSort(list) + 1
        checklistDao.upsertItem(ChecklistItemEntity(newId(), list, title.trim(), daily, order, now()))
    }

    suspend fun renameChecklistItem(item: ChecklistItemEntity, title: String) =
        checklistDao.upsertItem(item.copy(title = title.trim()))

    suspend fun deleteChecklistItem(id: String) = db.withTransaction {
        checklistDao.deleteChecksFor(id)
        checklistDao.deleteItem(id)
    }

    /** Daily items are ticked per day; one-off items are done once (untick clears them). */
    suspend fun setChecked(item: ChecklistItemEntity, day: Long, checked: Boolean) {
        if (checked) {
            checklistDao.upsertCheck(ChecklistCheckEntity(item.id, day, now()))
        } else if (item.daily) {
            checklistDao.deleteCheck(item.id, day)
        } else {
            checklistDao.deleteChecksFor(item.id)
        }
    }

    companion object {
        const val DEFAULT_LIST = "Daily habits"
    }
}
