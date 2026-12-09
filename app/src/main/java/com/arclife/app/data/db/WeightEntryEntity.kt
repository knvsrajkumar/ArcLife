package com.arclife.app.data.db

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

/** UUID primary key = stable ID, so backup/merge/restore can detect duplicates (Phase 6). */
@Entity(tableName = "weight_entries", indices = [Index("epochDay")])
data class WeightEntryEntity(
    @PrimaryKey val id: String,
    val epochDay: Long,
    val weightKg: Float,
    val note: String,
    val createdAt: Long
)
