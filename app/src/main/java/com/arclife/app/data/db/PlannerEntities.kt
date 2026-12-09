package com.arclife.app.data.db

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

// Added in database version 3. CREATE statements in Migrations.kt must match exactly.

/** One block of the weekly timetable. dayOfWeek: 1 = Monday ... 7 = Sunday. */
@Entity(tableName = "timetable_blocks", indices = [Index("dayOfWeek")])
data class TimetableBlockEntity(
    @PrimaryKey val id: String,
    val dayOfWeek: Int,
    val startMinutes: Int,
    val endMinutes: Int,
    val title: String,
    val note: String,
    val createdAt: Long
)

/** startMinutes null = all-day event. notify = remind at startMinutes. */
@Entity(tableName = "calendar_events", indices = [Index("epochDay")])
data class CalendarEventEntity(
    @PrimaryKey val id: String,
    val epochDay: Long,
    val startMinutes: Int?,
    val endMinutes: Int?,
    val title: String,
    val note: String,
    val notify: Boolean,
    val createdAt: Long
)

@Entity(tableName = "reminders")
data class ReminderEntity(
    @PrimaryKey val id: String,
    val title: String,
    val message: String,
    /** ReminderKind name. */
    val kind: String,
    val timeMinutes: Int,
    val daysMask: Int,
    /** Set = one-time reminder on this day. */
    val onceEpochDay: Long?,
    /** 0 = once per active day; otherwise every N minutes until endMinutes. */
    val intervalMinutes: Int,
    val endMinutes: Int?,
    val enabled: Boolean,
    val createdAt: Long
)

@Entity(tableName = "checklist_items")
data class ChecklistItemEntity(
    @PrimaryKey val id: String,
    val listName: String,
    val title: String,
    /** true = a habit that resets every day; false = a one-off to-do. */
    val daily: Boolean,
    val sortOrder: Int,
    val createdAt: Long
)

/** A tick. Daily items get one row per day; one-off items get one row (the day it was done). */
@Entity(tableName = "checklist_checks", primaryKeys = ["itemId", "epochDay"], indices = [Index("epochDay")])
data class ChecklistCheckEntity(
    val itemId: String,
    val epochDay: Long,
    val checkedAt: Long
)
