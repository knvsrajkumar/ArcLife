package com.arclife.app.data.db

import androidx.room.Entity
import androidx.room.PrimaryKey

/** Single-row table (id is always 1). Enums are stored as their names. */
@Entity(tableName = "profile")
data class ProfileEntity(
    @PrimaryKey val id: Int = 1,
    val name: String,
    val dobEpochDay: Long?,
    val gender: String?,
    /** null until the user adds it in Profile (optional since database version 5). */
    val heightCm: Float?,
    /** null until the user adds it in Profile (optional since database version 5). */
    val currentWeightKg: Float?,
    val targetWeightKg: Float?,
    val activityLevel: String,
    val fitnessExperience: String,
    val dietPreference: String,
    val restrictions: String,
    val workoutLimitations: String,
    val lifestyleGoals: String,
    val notes: String,
    val bedtimeMinutes: Int?,
    val wakeMinutes: Int?,
    /** null = automatic (calculated from weight). */
    val waterTargetMl: Int?,
    val pregnantOrBreastfeeding: Boolean,
    val hasHealthCondition: Boolean,
    val createdAt: Long,
    val updatedAt: Long
)
