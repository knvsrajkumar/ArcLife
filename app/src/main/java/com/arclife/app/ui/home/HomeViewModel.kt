package com.arclife.app.ui.home

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.arclife.app.data.db.CalendarEventEntity
import com.arclife.app.data.db.FoodEntryEntity
import com.arclife.app.data.db.PeriodEntryEntity
import com.arclife.app.data.prefs.AppSettings
import com.arclife.app.data.prefs.SettingsRepository
import com.arclife.app.data.repo.CycleRepository
import com.arclife.app.data.db.SleepEntryEntity
import com.arclife.app.data.db.TimetableBlockEntity
import com.arclife.app.data.db.WaterEntryEntity
import com.arclife.app.data.db.WorkoutEntryEntity
import com.arclife.app.data.repo.PlannerRepository
import com.arclife.app.data.repo.TrackingRepository
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.time.LocalDate

data class TodayLogs(
    val day: Long,
    val food: List<FoodEntryEntity>,
    val water: List<WaterEntryEntity>,
    val workouts: List<WorkoutEntryEntity>,
    val lastSleep: SleepEntryEntity?
)

data class TodayPlan(
    val blocks: List<TimetableBlockEntity>,
    val events: List<CalendarEventEntity>,
    val habitsDone: Int,
    val habitsTotal: Int
)

@OptIn(ExperimentalCoroutinesApi::class)
class HomeViewModel(
    private val tracking: TrackingRepository,
    planner: PlannerRepository,
    cycleRepo: CycleRepository,
    settingsRepo: SettingsRepository
) : ViewModel() {
    val settings: StateFlow<AppSettings?> =
        settingsRepo.settings.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)
    val periods: StateFlow<List<PeriodEntryEntity>> =
        cycleRepo.periods.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    private val today = MutableStateFlow(LocalDate.now().toEpochDay())

    val logs: StateFlow<TodayLogs?> = today.flatMapLatest { d ->
        combine(
            tracking.foodForDay(d),
            tracking.waterForDay(d),
            tracking.workoutsForDay(d),
            tracking.recentSleep(1)
        ) { f, w, wo, s -> TodayLogs(d, f, w, wo, s.firstOrNull()) }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    val plan: StateFlow<TodayPlan?> = today.flatMapLatest { d ->
        val dow = LocalDate.ofEpochDay(d).dayOfWeek.value
        combine(
            planner.timetable,
            planner.events(d, d),
            planner.checklistItems,
            planner.checks(d, d)
        ) { blocks, events, items, checks ->
            val daily = items.filter { it.daily }
            val doneIds = checks.map { it.itemId }.toSet()
            TodayPlan(
                blocks = blocks.filter { it.dayOfWeek == dow },
                events = events,
                habitsDone = daily.count { it.id in doneIds },
                habitsTotal = daily.size
            )
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    /** Called when the screen resumes so "today" rolls over after midnight. */
    fun refreshDay() {
        today.value = LocalDate.now().toEpochDay()
    }

    fun addWater(ml: Int) {
        val d = today.value
        viewModelScope.launch { tracking.addWater(d, ml) }
    }
}
