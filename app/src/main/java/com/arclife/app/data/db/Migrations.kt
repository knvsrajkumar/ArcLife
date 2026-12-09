package com.arclife.app.data.db

import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

/*
 * Hand-written migrations. Each CREATE statement mirrors the matching @Entity exactly
 * (Kotlin Int/Long/Boolean -> INTEGER, Float/Double -> REAL, String -> TEXT,
 * non-null -> NOT NULL). Room validates the result on first open and crashes loudly
 * if anything differs, so a mistake can never silently lose data.
 */

/** v1 -> v2 (Phase 2): diet, workout, water and sleep logs. */
val MIGRATION_1_2 = object : Migration(1, 2) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL(
            "CREATE TABLE IF NOT EXISTS `food_entries` (`id` TEXT NOT NULL, `epochDay` INTEGER NOT NULL, " +
                "`meal` TEXT NOT NULL, `name` TEXT NOT NULL, `servings` REAL NOT NULL, `kcal` INTEGER NOT NULL, " +
                "`proteinG` REAL NOT NULL, `carbsG` REAL NOT NULL, `fatG` REAL NOT NULL, " +
                "`createdAt` INTEGER NOT NULL, PRIMARY KEY(`id`))"
        )
        db.execSQL("CREATE INDEX IF NOT EXISTS `index_food_entries_epochDay` ON `food_entries` (`epochDay`)")

        db.execSQL(
            "CREATE TABLE IF NOT EXISTS `workout_entries` (`id` TEXT NOT NULL, `epochDay` INTEGER NOT NULL, " +
                "`type` TEXT NOT NULL, `title` TEXT NOT NULL, `durationMin` INTEGER NOT NULL, " +
                "`intensity` TEXT NOT NULL, `kcalEstimate` INTEGER NOT NULL, `note` TEXT NOT NULL, " +
                "`createdAt` INTEGER NOT NULL, PRIMARY KEY(`id`))"
        )
        db.execSQL("CREATE INDEX IF NOT EXISTS `index_workout_entries_epochDay` ON `workout_entries` (`epochDay`)")

        db.execSQL(
            "CREATE TABLE IF NOT EXISTS `water_entries` (`id` TEXT NOT NULL, `epochDay` INTEGER NOT NULL, " +
                "`amountMl` INTEGER NOT NULL, `createdAt` INTEGER NOT NULL, PRIMARY KEY(`id`))"
        )
        db.execSQL("CREATE INDEX IF NOT EXISTS `index_water_entries_epochDay` ON `water_entries` (`epochDay`)")

        db.execSQL(
            "CREATE TABLE IF NOT EXISTS `sleep_entries` (`id` TEXT NOT NULL, `epochDay` INTEGER NOT NULL, " +
                "`bedMinutes` INTEGER NOT NULL, `wakeMinutes` INTEGER NOT NULL, `durationMin` INTEGER NOT NULL, " +
                "`quality` INTEGER NOT NULL, `note` TEXT NOT NULL, `createdAt` INTEGER NOT NULL, PRIMARY KEY(`id`))"
        )
        db.execSQL("CREATE INDEX IF NOT EXISTS `index_sleep_entries_epochDay` ON `sleep_entries` (`epochDay`)")
    }
}

/** v2 -> v3 (Phase 3): timetable, calendar events, reminders, checklists. */
val MIGRATION_2_3 = object : Migration(2, 3) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL(
            "CREATE TABLE IF NOT EXISTS `timetable_blocks` (`id` TEXT NOT NULL, `dayOfWeek` INTEGER NOT NULL, " +
                "`startMinutes` INTEGER NOT NULL, `endMinutes` INTEGER NOT NULL, `title` TEXT NOT NULL, " +
                "`note` TEXT NOT NULL, `createdAt` INTEGER NOT NULL, PRIMARY KEY(`id`))"
        )
        db.execSQL("CREATE INDEX IF NOT EXISTS `index_timetable_blocks_dayOfWeek` ON `timetable_blocks` (`dayOfWeek`)")

        db.execSQL(
            "CREATE TABLE IF NOT EXISTS `calendar_events` (`id` TEXT NOT NULL, `epochDay` INTEGER NOT NULL, " +
                "`startMinutes` INTEGER, `endMinutes` INTEGER, `title` TEXT NOT NULL, `note` TEXT NOT NULL, " +
                "`notify` INTEGER NOT NULL, `createdAt` INTEGER NOT NULL, PRIMARY KEY(`id`))"
        )
        db.execSQL("CREATE INDEX IF NOT EXISTS `index_calendar_events_epochDay` ON `calendar_events` (`epochDay`)")

        db.execSQL(
            "CREATE TABLE IF NOT EXISTS `reminders` (`id` TEXT NOT NULL, `title` TEXT NOT NULL, " +
                "`message` TEXT NOT NULL, `kind` TEXT NOT NULL, `timeMinutes` INTEGER NOT NULL, " +
                "`daysMask` INTEGER NOT NULL, `onceEpochDay` INTEGER, `intervalMinutes` INTEGER NOT NULL, " +
                "`endMinutes` INTEGER, `enabled` INTEGER NOT NULL, `createdAt` INTEGER NOT NULL, PRIMARY KEY(`id`))"
        )

        db.execSQL(
            "CREATE TABLE IF NOT EXISTS `checklist_items` (`id` TEXT NOT NULL, `listName` TEXT NOT NULL, " +
                "`title` TEXT NOT NULL, `daily` INTEGER NOT NULL, `sortOrder` INTEGER NOT NULL, " +
                "`createdAt` INTEGER NOT NULL, PRIMARY KEY(`id`))"
        )

        db.execSQL(
            "CREATE TABLE IF NOT EXISTS `checklist_checks` (`itemId` TEXT NOT NULL, `epochDay` INTEGER NOT NULL, " +
                "`checkedAt` INTEGER NOT NULL, PRIMARY KEY(`itemId`, `epochDay`))"
        )
        db.execSQL("CREATE INDEX IF NOT EXISTS `index_checklist_checks_epochDay` ON `checklist_checks` (`epochDay`)")
    }
}

/** v3 -> v4 (Phase 4): private women's health logs. */
val MIGRATION_3_4 = object : Migration(3, 4) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL(
            "CREATE TABLE IF NOT EXISTS `period_entries` (`id` TEXT NOT NULL, `startDay` INTEGER NOT NULL, " +
                "`endDay` INTEGER, `note` TEXT NOT NULL, `createdAt` INTEGER NOT NULL, PRIMARY KEY(`id`))"
        )
        db.execSQL("CREATE INDEX IF NOT EXISTS `index_period_entries_startDay` ON `period_entries` (`startDay`)")

        db.execSQL(
            "CREATE TABLE IF NOT EXISTS `cycle_day_logs` (`epochDay` INTEGER NOT NULL, `flow` TEXT NOT NULL, " +
                "`symptoms` TEXT NOT NULL, `note` TEXT NOT NULL, `updatedAt` INTEGER NOT NULL, PRIMARY KEY(`epochDay`))"
        )
    }
}

/**
 * v4 -> v5 (minimal onboarding): profile.heightCm and profile.currentWeightKg become
 * nullable. SQLite can't drop NOT NULL in place, so: create the new table, copy every
 * row, drop the old table, rename. Runs inside Room's migration transaction, so a
 * failure leaves the old table untouched.
 */
val MIGRATION_4_5 = object : Migration(4, 5) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL(
            "CREATE TABLE IF NOT EXISTS `profile_new` (`id` INTEGER NOT NULL, `name` TEXT NOT NULL, " +
                "`dobEpochDay` INTEGER, `gender` TEXT, `heightCm` REAL, `currentWeightKg` REAL, " +
                "`targetWeightKg` REAL, `activityLevel` TEXT NOT NULL, `fitnessExperience` TEXT NOT NULL, " +
                "`dietPreference` TEXT NOT NULL, `restrictions` TEXT NOT NULL, `workoutLimitations` TEXT NOT NULL, " +
                "`lifestyleGoals` TEXT NOT NULL, `notes` TEXT NOT NULL, `bedtimeMinutes` INTEGER, " +
                "`wakeMinutes` INTEGER, `waterTargetMl` INTEGER, `pregnantOrBreastfeeding` INTEGER NOT NULL, " +
                "`hasHealthCondition` INTEGER NOT NULL, `createdAt` INTEGER NOT NULL, `updatedAt` INTEGER NOT NULL, " +
                "PRIMARY KEY(`id`))"
        )
        db.execSQL(
            "INSERT INTO `profile_new` (`id`, `name`, `dobEpochDay`, `gender`, `heightCm`, `currentWeightKg`, " +
                "`targetWeightKg`, `activityLevel`, `fitnessExperience`, `dietPreference`, `restrictions`, " +
                "`workoutLimitations`, `lifestyleGoals`, `notes`, `bedtimeMinutes`, `wakeMinutes`, `waterTargetMl`, " +
                "`pregnantOrBreastfeeding`, `hasHealthCondition`, `createdAt`, `updatedAt`) " +
                "SELECT `id`, `name`, `dobEpochDay`, `gender`, `heightCm`, `currentWeightKg`, " +
                "`targetWeightKg`, `activityLevel`, `fitnessExperience`, `dietPreference`, `restrictions`, " +
                "`workoutLimitations`, `lifestyleGoals`, `notes`, `bedtimeMinutes`, `wakeMinutes`, `waterTargetMl`, " +
                "`pregnantOrBreastfeeding`, `hasHealthCondition`, `createdAt`, `updatedAt` FROM `profile`"
        )
        db.execSQL("DROP TABLE `profile`")
        db.execSQL("ALTER TABLE `profile_new` RENAME TO `profile`")
    }
}

/** v5 -> v6 (design engine): themes saved in Theme Studio. */
val MIGRATION_5_6 = object : Migration(5, 6) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL(
            "CREATE TABLE IF NOT EXISTS `saved_themes` (`id` TEXT NOT NULL, `name` TEXT NOT NULL, " +
                "`spec` TEXT NOT NULL, `createdAt` INTEGER NOT NULL, `updatedAt` INTEGER NOT NULL, PRIMARY KEY(`id`))"
        )
    }
}

/** v6 -> v7 (coach chat): message history with action cards. */
val MIGRATION_6_7 = object : Migration(6, 7) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL(
            "CREATE TABLE IF NOT EXISTS `chat_messages` (`id` TEXT NOT NULL, `fromUser` INTEGER NOT NULL, " +
                "`text` TEXT NOT NULL, `cardTitle` TEXT, `cardBody` TEXT, `cardState` TEXT, `cardPayload` TEXT, " +
                "`options` TEXT NOT NULL, `online` INTEGER NOT NULL, `createdAt` INTEGER NOT NULL, PRIMARY KEY(`id`))"
        )
        db.execSQL("CREATE INDEX IF NOT EXISTS `index_chat_messages_createdAt` ON `chat_messages` (`createdAt`)")
    }
}

/** v7 -> v8 (web theme search): cache of AI theme lookups. */
val MIGRATION_7_8 = object : Migration(7, 8) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL(
            "CREATE TABLE IF NOT EXISTS `theme_lookups` (`query` TEXT NOT NULL, `json` TEXT NOT NULL, `source` TEXT NOT NULL, " +
                "`model` TEXT NOT NULL, `createdAt` INTEGER NOT NULL, PRIMARY KEY(`query`))"
        )
    }
}

val ALL_MIGRATIONS: Array<Migration> =
    arrayOf(MIGRATION_1_2, MIGRATION_2_3, MIGRATION_3_4, MIGRATION_4_5, MIGRATION_5_6, MIGRATION_6_7, MIGRATION_7_8)
