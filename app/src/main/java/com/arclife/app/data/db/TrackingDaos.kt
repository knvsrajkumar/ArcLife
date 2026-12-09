package com.arclife.app.data.db

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface FoodDao {
    @Query("SELECT * FROM food_entries WHERE epochDay = :day ORDER BY createdAt")
    fun observeDay(day: Long): Flow<List<FoodEntryEntity>>

    @Query("SELECT * FROM food_entries WHERE epochDay BETWEEN :from AND :to ORDER BY epochDay, createdAt")
    fun observeRange(from: Long, to: Long): Flow<List<FoodEntryEntity>>

    @Query("SELECT * FROM food_entries")
    suspend fun all(): List<FoodEntryEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(e: FoodEntryEntity)

    @Query("DELETE FROM food_entries WHERE id = :id")
    suspend fun delete(id: String)
}

@Dao
interface WorkoutDao {
    @Query("SELECT * FROM workout_entries WHERE epochDay = :day ORDER BY createdAt")
    fun observeDay(day: Long): Flow<List<WorkoutEntryEntity>>

    @Query("SELECT * FROM workout_entries WHERE epochDay BETWEEN :from AND :to ORDER BY epochDay, createdAt")
    fun observeRange(from: Long, to: Long): Flow<List<WorkoutEntryEntity>>

    @Query("SELECT * FROM workout_entries")
    suspend fun all(): List<WorkoutEntryEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(e: WorkoutEntryEntity)

    @Query("DELETE FROM workout_entries WHERE id = :id")
    suspend fun delete(id: String)
}

@Dao
interface WaterDao {
    @Query("SELECT * FROM water_entries WHERE epochDay = :day ORDER BY createdAt")
    fun observeDay(day: Long): Flow<List<WaterEntryEntity>>

    @Query("SELECT * FROM water_entries WHERE epochDay BETWEEN :from AND :to ORDER BY epochDay, createdAt")
    fun observeRange(from: Long, to: Long): Flow<List<WaterEntryEntity>>

    @Query("SELECT COALESCE(SUM(amountMl), 0) FROM water_entries WHERE epochDay = :day")
    suspend fun totalForDay(day: Long): Int

    @Query("SELECT * FROM water_entries")
    suspend fun all(): List<WaterEntryEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(e: WaterEntryEntity)

    @Query("DELETE FROM water_entries WHERE id = :id")
    suspend fun delete(id: String)
}

@Dao
interface SleepDao {
    @Query("SELECT * FROM sleep_entries ORDER BY epochDay DESC, createdAt DESC LIMIT :limit")
    fun observeRecent(limit: Int): Flow<List<SleepEntryEntity>>

    @Query("SELECT * FROM sleep_entries WHERE epochDay BETWEEN :from AND :to ORDER BY epochDay, createdAt")
    fun observeRange(from: Long, to: Long): Flow<List<SleepEntryEntity>>

    @Query("SELECT * FROM sleep_entries")
    suspend fun all(): List<SleepEntryEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(e: SleepEntryEntity)

    @Query("DELETE FROM sleep_entries WHERE id = :id")
    suspend fun delete(id: String)
}
