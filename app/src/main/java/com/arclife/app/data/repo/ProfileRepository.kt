package com.arclife.app.data.repo

import androidx.room.withTransaction
import com.arclife.app.data.db.ArcDatabase
import com.arclife.app.data.db.ProfileEntity
import com.arclife.app.data.db.WeightEntryEntity
import com.arclife.app.domain.ActivityLevel
import com.arclife.app.domain.DietPreference
import com.arclife.app.domain.FitnessExperience
import com.arclife.app.domain.Gender
import kotlinx.coroutines.flow.Flow
import java.time.LocalDate
import java.util.UUID
import kotlin.math.abs

class ProfileRepository(private val db: ArcDatabase) {
    private val profileDao = db.profileDao()
    private val weightDao = db.weightDao()

    val profile: Flow<ProfileEntity?> = profileDao.observe()
    val weights: Flow<List<WeightEntryEntity>> = weightDao.observeAll()

    suspend fun getProfile(): ProfileEntity? = profileDao.get()

    /** Saves the profile; logs a weight entry for today if a weight is given and it changed. */
    suspend fun saveProfile(p: ProfileEntity) = db.withTransaction {
        val existing = profileDao.get()
        val now = System.currentTimeMillis()
        profileDao.upsert(p.copy(id = 1, createdAt = existing?.createdAt ?: now, updatedAt = now))
        val weight = p.currentWeightKg
        if (weight != null) {
            val latest = weightDao.latest()
            if (latest == null || abs(latest.weightKg - weight) > 0.001f) {
                weightDao.upsert(newEntry(weight, LocalDate.now().toEpochDay(), "", now))
            }
        }
    }

    /** First launch: only a name and a gender option. Everything else is filled in later in Profile. */
    suspend fun createMinimalProfile(name: String, gender: Gender) {
        val now = System.currentTimeMillis()
        profileDao.upsert(
            ProfileEntity(
                id = 1, name = name.trim(), dobEpochDay = null, gender = gender.name,
                heightCm = null, currentWeightKg = null, targetWeightKg = null,
                activityLevel = ActivityLevel.LIGHT.name, fitnessExperience = FitnessExperience.BEGINNER.name,
                dietPreference = DietPreference.NO_PREFERENCE.name, restrictions = "", workoutLimitations = "",
                lifestyleGoals = "", notes = "", bedtimeMinutes = null, wakeMinutes = null, waterTargetMl = null,
                pregnantOrBreastfeeding = false, hasHealthCondition = false, createdAt = now, updatedAt = now
            )
        )
    }

    suspend fun addWeight(weightKg: Float, epochDay: Long, note: String) = db.withTransaction {
        weightDao.upsert(newEntry(weightKg, epochDay, note.trim(), System.currentTimeMillis()))
        syncCurrentWeight()
    }

    suspend fun deleteWeight(id: String) = db.withTransaction {
        weightDao.delete(id)
        syncCurrentWeight()
    }

    /** Keeps profile.currentWeightKg equal to the most recent dated entry. */
    private suspend fun syncCurrentWeight() {
        val latest = weightDao.latest() ?: return
        val p = profileDao.get() ?: return
        if (p.currentWeightKg != latest.weightKg) {
            profileDao.upsert(p.copy(currentWeightKg = latest.weightKg, updatedAt = System.currentTimeMillis()))
        }
    }

    private fun newEntry(kg: Float, day: Long, note: String, now: Long) =
        WeightEntryEntity(UUID.randomUUID().toString(), day, kg, note, now)
}
