package com.arclife.app.ui.analytics

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.arclife.app.data.db.ProfileEntity
import com.arclife.app.data.repo.ProfileRepository
import com.arclife.app.data.repo.TrackingRepository
import com.arclife.app.domain.Analytics
import com.arclife.app.domain.DayValue
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.stateIn
import java.time.LocalDate

data class AnalyticsData(
    val from: Long,
    val to: Long,
    val waterMl: List<DayValue>,
    val kcal: List<DayValue>,
    val workoutMin: List<DayValue>,
    val sleepHours: List<DayValue>,
    val weights: List<DayValue>
)

@OptIn(ExperimentalCoroutinesApi::class)
class AnalyticsViewModel(profileRepo: ProfileRepository, tracking: TrackingRepository) : ViewModel() {
    private val _rangeDays = MutableStateFlow(7)
    val rangeDays: StateFlow<Int> = _rangeDays.asStateFlow()

    val profile: StateFlow<ProfileEntity?> =
        profileRepo.profile.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    val data: StateFlow<AnalyticsData?> = _rangeDays.flatMapLatest { days ->
        val to = LocalDate.now().toEpochDay()
        val from = to - days + 1
        combine(
            tracking.waterRange(from, to),
            tracking.foodRange(from, to),
            tracking.workoutRange(from, to),
            tracking.sleepRange(from, to),
            profileRepo.weights
        ) { water, food, workouts, sleep, weights ->
            AnalyticsData(
                from = from,
                to = to,
                waterMl = Analytics.dailyTotals(from, to, water.map { DayValue(it.epochDay, it.amountMl.toDouble()) }),
                kcal = Analytics.dailyTotals(from, to, food.map { DayValue(it.epochDay, it.kcal.toDouble()) }),
                workoutMin = Analytics.dailyTotals(from, to, workouts.map { DayValue(it.epochDay, it.durationMin.toDouble()) }),
                sleepHours = Analytics.dailyTotals(from, to, sleep.map { DayValue(it.epochDay, it.durationMin / 60.0) }),
                // One reading per day (the latest entered), oldest first.
                weights = weights.filter { it.epochDay in from..to }
                    .groupBy { it.epochDay }
                    .map { (day, list) -> DayValue(day, list.maxByOrNull { it.createdAt }!!.weightKg.toDouble()) }
                    .sortedBy { it.day }
            )
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    fun setRange(days: Int) {
        _rangeDays.value = days
    }
}
