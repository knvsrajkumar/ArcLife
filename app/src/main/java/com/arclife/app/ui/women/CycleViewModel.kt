package com.arclife.app.ui.women

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.arclife.app.data.db.CycleDayLogEntity
import com.arclife.app.data.db.PeriodEntryEntity
import com.arclife.app.data.db.ProfileEntity
import com.arclife.app.data.prefs.AppSettings
import com.arclife.app.data.prefs.SettingsRepository
import com.arclife.app.data.repo.CycleRepository
import com.arclife.app.data.repo.ProfileRepository
import com.arclife.app.domain.CycleCalculator
import com.arclife.app.domain.PeriodFlow
import com.arclife.app.domain.Symptom
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.time.LocalDate

@OptIn(ExperimentalCoroutinesApi::class)
class CycleViewModel(
    private val cycle: CycleRepository,
    profileRepo: ProfileRepository,
    private val settingsRepo: SettingsRepository
) : ViewModel() {
    /** null until DataStore answers, so the screen never flashes the wrong state. */
    val settings: StateFlow<AppSettings?> =
        settingsRepo.settings.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)
    val periods: StateFlow<List<PeriodEntryEntity>> =
        cycle.periods.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())
    val profile: StateFlow<ProfileEntity?> =
        profileRepo.profile.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    private val _logDay = MutableStateFlow(LocalDate.now().toEpochDay())
    val logDay: StateFlow<Long> = _logDay.asStateFlow()
    val dayLog: StateFlow<CycleDayLogEntity?> = _logDay.flatMapLatest { cycle.dayLog(it) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    fun setLogDay(d: Long) {
        _logDay.value = d
    }

    fun enable() {
        viewModelScope.launch { settingsRepo.setWomensHealthEnabled(true) }
    }

    /** Returns an error message, or null when saved. */
    fun savePeriod(existing: PeriodEntryEntity?, start: Long, end: Long?, note: String): String? {
        val today = LocalDate.now().toEpochDay()
        CycleCalculator.validate(start, end, today)?.let { return it }
        val overlap = periods.value.firstOrNull { p ->
            p.id != existing?.id && start <= (p.endDay ?: p.startDay) && (end ?: start) >= p.startDay
        }
        if (overlap != null) return "These dates overlap another logged period"
        viewModelScope.launch { cycle.savePeriod(existing, start, end, note) }
        return null
    }

    fun deletePeriod(id: String) {
        viewModelScope.launch { cycle.deletePeriod(id) }
    }

    fun saveDayLog(flow: PeriodFlow, symptoms: Set<Symptom>, note: String) {
        val d = _logDay.value
        viewModelScope.launch { cycle.saveDayLog(d, flow, symptoms, note) }
    }
}
