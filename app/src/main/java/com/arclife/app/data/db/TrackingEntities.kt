package com.arclife.app.data.db

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

// Added in database version 2. Every table uses a UUID text key so backups can merge safely.
// IMPORTANT: the CREATE TABLE statements in Migrations.kt must match these classes exactly.

@Entity(tableName = "food_entries", indices = [Index("epochDay")])
data class FoodEntryEntity(
    @PrimaryKey val id: String,
    val epochDay: Long,
    /** MealType name. */
    val meal: String,
    val name: String,
    val servings: Double,
    /** Totals for this entry (already multiplied by servings). Estimates. */
    val kcal: Int,
    val proteinG: Double,
    val carbsG: Double,
    val fatG: Double,
    val createdAt: Long
)

@Entity(tableName = "workout_entries", indices = [Index("epochDay")])
data class WorkoutEntryEntity(
    @PrimaryKey val id: String,
    val epochDay: Long,
    /** WorkoutType name. */
    val type: String,
    val title: String,
    val durationMin: Int,
    /** Intensity name. */
    val intensity: String,
    val kcalEstimate: Int,
    val note: String,
    val createdAt: Long
)

@Entity(tableName = "water_entries", indices = [Index("epochDay")])
data class WaterEntryEntity(
    @PrimaryKey val id: String,
    val epochDay: Long,
    val amountMl: Int,
    val createdAt: Long
)

/** epochDay is the date you WOKE UP on. Times are minutes from midnight. */
@Entity(tableName = "sleep_entries", indices = [Index("epochDay")])
data class SleepEntryEntity(
    @PrimaryKey val id: String,
    val epochDay: Long,
    val bedMinutes: Int,
    val wakeMinutes: Int,
    val durationMin: Int,
    /** 1 (poor) .. 5 (great). */
    val quality: Int,
    val note: String,
    val createdAt: Long
)
