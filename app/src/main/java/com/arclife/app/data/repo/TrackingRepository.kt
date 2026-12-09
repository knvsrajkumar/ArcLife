package com.arclife.app.data.repo

import com.arclife.app.data.db.ArcDatabase
import com.arclife.app.data.db.FoodEntryEntity
import com.arclife.app.data.db.SleepEntryEntity
import com.arclife.app.data.db.WaterEntryEntity
import com.arclife.app.data.db.WorkoutEntryEntity
import com.arclife.app.domain.Intensity
import com.arclife.app.domain.Macros
import com.arclife.app.domain.MealType
import com.arclife.app.domain.SleepCalculator
import com.arclife.app.domain.WorkoutType
import kotlinx.coroutines.flow.Flow
import java.util.UUID

/** Daily logs: food, workouts, water and sleep. */
class TrackingRepository(db: ArcDatabase) {
    private val foodDao = db.foodDao()
    private val workoutDao = db.workoutDao()
    private val waterDao = db.waterDao()
    private val sleepDao = db.sleepDao()

    private fun newId() = UUID.randomUUID().toString()
    private fun now() = System.currentTimeMillis()

    // ---- Food ----
    fun foodForDay(day: Long): Flow<List<FoodEntryEntity>> = foodDao.observeDay(day)
    fun foodRange(from: Long, to: Long): Flow<List<FoodEntryEntity>> = foodDao.observeRange(from, to)

    suspend fun addFood(day: Long, meal: MealType, name: String, servings: Double, total: Macros) {
        foodDao.upsert(
            FoodEntryEntity(
                id = newId(), epochDay = day, meal = meal.name, name = name.trim(), servings = servings,
                kcal = total.kcal, proteinG = total.proteinG, carbsG = total.carbsG, fatG = total.fatG,
                createdAt = now()
            )
        )
    }

    suspend fun deleteFood(id: String) = foodDao.delete(id)

    // ---- Workouts ----
    fun workoutsForDay(day: Long): Flow<List<WorkoutEntryEntity>> = workoutDao.observeDay(day)
    fun workoutRange(from: Long, to: Long): Flow<List<WorkoutEntryEntity>> = workoutDao.observeRange(from, to)

    suspend fun addWorkout(
        day: Long, type: WorkoutType, title: String, minutes: Int, intensity: Intensity, kcal: Int, note: String
    ) {
        workoutDao.upsert(
            WorkoutEntryEntity(
                id = newId(), epochDay = day, type = type.name, title = title.trim(), durationMin = minutes,
                intensity = intensity.name, kcalEstimate = kcal, note = note.trim(), createdAt = now()
            )
        )
    }

    suspend fun deleteWorkout(id: String) = workoutDao.delete(id)

    // ---- Water ----
    fun waterForDay(day: Long): Flow<List<WaterEntryEntity>> = waterDao.observeDay(day)
    fun waterRange(from: Long, to: Long): Flow<List<WaterEntryEntity>> = waterDao.observeRange(from, to)
    suspend fun waterTotal(day: Long): Int = waterDao.totalForDay(day)

    suspend fun addWater(day: Long, ml: Int) {
        waterDao.upsert(WaterEntryEntity(newId(), day, ml, now()))
    }

    suspend fun deleteWater(id: String) = waterDao.delete(id)

    // ---- Sleep ----
    fun recentSleep(limit: Int): Flow<List<SleepEntryEntity>> = sleepDao.observeRecent(limit)
    fun sleepRange(from: Long, to: Long): Flow<List<SleepEntryEntity>> = sleepDao.observeRange(from, to)

    suspend fun addSleep(wakeDay: Long, bedMinutes: Int, wakeMinutes: Int, quality: Int, note: String) {
        val duration = SleepCalculator.durationMinutes(bedMinutes, wakeMinutes)
        sleepDao.upsert(
            SleepEntryEntity(
                id = newId(), epochDay = wakeDay, bedMinutes = bedMinutes, wakeMinutes = wakeMinutes,
                durationMin = duration, quality = quality.coerceIn(1, 5), note = note.trim(), createdAt = now()
            )
        )
    }

    suspend fun deleteSleep(id: String) = sleepDao.delete(id)
}
