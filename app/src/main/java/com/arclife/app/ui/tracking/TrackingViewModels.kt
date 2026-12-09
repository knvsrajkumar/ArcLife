package com.arclife.app.ui.tracking

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.arclife.app.data.db.FoodEntryEntity
import com.arclife.app.data.db.ProfileEntity
import com.arclife.app.data.db.SleepEntryEntity
import com.arclife.app.data.db.WaterEntryEntity
import com.arclife.app.data.db.WorkoutEntryEntity
import com.arclife.app.data.repo.ProfileRepository
import com.arclife.app.data.repo.TrackingRepository
import com.arclife.app.domain.Intensity
import com.arclife.app.domain.Macros
import com.arclife.app.domain.MealType
import com.arclife.app.domain.WorkoutType
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.time.LocalDate

/** Base for screens that show one selected day. */
@OptIn(ExperimentalCoroutinesApi::class)
abstract class DayViewModel(profileRepo: ProfileRepository) : ViewModel() {
    private val _day = MutableStateFlow(LocalDate.now().toEpochDay())
    val day: StateFlow<Long> = _day.asStateFlow()

    val profile: StateFlow<ProfileEntity?> =
        profileRepo.profile.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    fun setDay(d: Long) {
        _day.value = d
    }

    protected fun <T> perDay(initial: T, source: (Long) -> Flow<T>): StateFlow<T> =
        _day.flatMapLatest { source(it) }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), initial)
}

class DietViewModel(private val tracking: TrackingRepository, profileRepo: ProfileRepository) : DayViewModel(profileRepo) {
    val entries: StateFlow<List<FoodEntryEntity>> = perDay(emptyList()) { tracking.foodForDay(it) }

    fun add(meal: MealType, name: String, servings: Double, total: Macros) {
        val d = day.value
        viewModelScope.launch { tracking.addFood(d, meal, name, servings, total) }
    }

    fun delete(id: String) {
        viewModelScope.launch { tracking.deleteFood(id) }
    }
}

class WorkoutViewModel(private val tracking: TrackingRepository, profileRepo: ProfileRepository) : DayViewModel(profileRepo) {
    val entries: StateFlow<List<WorkoutEntryEntity>> = perDay(emptyList()) { tracking.workoutsForDay(it) }

    fun add(type: WorkoutType, title: String, minutes: Int, intensity: Intensity, kcal: Int, note: String) {
        val d = day.value
        viewModelScope.launch { tracking.addWorkout(d, type, title, minutes, intensity, kcal, note) }
    }

    fun delete(id: String) {
        viewModelScope.launch { tracking.deleteWorkout(id) }
    }
}

class WaterViewModel(private val tracking: TrackingRepository, profileRepo: ProfileRepository) : DayViewModel(profileRepo) {
    val entries: StateFlow<List<WaterEntryEntity>> = perDay(emptyList()) { tracking.waterForDay(it) }

    fun add(ml: Int) {
        val d = day.value
        viewModelScope.launch { tracking.addWater(d, ml) }
    }

    fun delete(id: String) {
        viewModelScope.launch { tracking.deleteWater(id) }
    }
}

class SleepViewModel(private val tracking: TrackingRepository, profileRepo: ProfileRepository) : DayViewModel(profileRepo) {
    val recent: StateFlow<List<SleepEntryEntity>> =
        tracking.recentSleep(30).stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    fun add(wakeDay: Long, bed: Int, wake: Int, quality: Int, note: String) {
        viewModelScope.launch { tracking.addSleep(wakeDay, bed, wake, quality, note) }
    }

    fun delete(id: String) {
        viewModelScope.launch { tracking.deleteSleep(id) }
    }
}
