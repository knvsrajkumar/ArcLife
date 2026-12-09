package com.arclife.app.data.db

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

@Database(
    entities = [
        ProfileEntity::class, WeightEntryEntity::class,
        FoodEntryEntity::class, WorkoutEntryEntity::class, WaterEntryEntity::class, SleepEntryEntity::class,
        TimetableBlockEntity::class, CalendarEventEntity::class, ReminderEntity::class,
        ChecklistItemEntity::class, ChecklistCheckEntity::class,
        PeriodEntryEntity::class, CycleDayLogEntity::class,
        SavedThemeEntity::class, ChatMessageEntity::class, ThemeLookupEntity::class
    ],
    version = 8,
    exportSchema = true
)
abstract class ArcDatabase : RoomDatabase() {
    abstract fun profileDao(): ProfileDao
    abstract fun weightDao(): WeightDao
    abstract fun foodDao(): FoodDao
    abstract fun workoutDao(): WorkoutDao
    abstract fun waterDao(): WaterDao
    abstract fun sleepDao(): SleepDao
    abstract fun timetableDao(): TimetableDao
    abstract fun calendarEventDao(): CalendarEventDao
    abstract fun reminderDao(): ReminderDao
    abstract fun checklistDao(): ChecklistDao
    abstract fun cycleDao(): CycleDao
    abstract fun savedThemeDao(): SavedThemeDao
    abstract fun chatDao(): ChatDao
    abstract fun themeLookupDao(): ThemeLookupDao

    companion object {
        const val NAME = "arclife.db"

        // DELIBERATELY no fallbackToDestructiveMigration(): a schema change without a
        // written Migration must fail loudly in testing, never silently wipe user data.
        fun build(context: Context): ArcDatabase =
            Room.databaseBuilder(context.applicationContext, ArcDatabase::class.java, NAME)
                .addMigrations(*ALL_MIGRATIONS)
                .build()
    }
}
