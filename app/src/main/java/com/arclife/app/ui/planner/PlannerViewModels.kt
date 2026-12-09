package com.arclife.app.ui.planner

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.arclife.app.data.db.CalendarEventEntity
import com.arclife.app.data.db.ChecklistCheckEntity
import com.arclife.app.data.db.ChecklistItemEntity
import com.arclife.app.data.db.ReminderEntity
import com.arclife.app.data.db.TimetableBlockEntity
import com.arclife.app.data.repo.PlannerRepository
import com.arclife.app.data.repo.TrackingRepository
import com.arclife.app.domain.DayMask
import com.arclife.app.domain.TimeBlock
import com.arclife.app.domain.TimetableRules
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.YearMonth

private fun TimetableBlockEntity.toBlock() = TimeBlock(id, dayOfWeek, startMinutes, endMinutes)

class TimetableViewModel(private val planner: PlannerRepository) : ViewModel() {
    val blocks: StateFlow<List<TimetableBlockEntity>> =
        planner.timetable.stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    private val _selectedDay = MutableStateFlow(LocalDate.now().dayOfWeek.value)
    val selectedDay: StateFlow<Int> = _selectedDay.asStateFlow()

    fun selectDay(d: Int) {
        _selectedDay.value = d
    }

    /**
     * Saves a block on each chosen day (or updates [editing]). Returns an error message
     * when the times are invalid or clash with an existing block; null on success.
     */
    fun save(editing: TimetableBlockEntity?, title: String, note: String, start: Int, end: Int, days: Set<Int>): String? {
        if (title.isBlank()) return "Enter a title"
        if (!TimetableRules.isValid(start, end)) return "End time must be after start time (same day)"
        if (days.isEmpty()) return "Pick at least one day"
        val now = System.currentTimeMillis()
        val toSave = if (editing != null) {
            listOf(editing.copy(title = title.trim(), note = note.trim(), startMinutes = start, endMinutes = end))
        } else {
            days.sorted().map { d -> TimetableBlockEntity(planner.newId(), d, start, end, title.trim(), note.trim(), now) }
        }
        val existing = blocks.value.map { it.toBlock() }
        for (b in toSave) {
            val clash = TimetableRules.conflicts(b.toBlock(), existing).firstOrNull()
            if (clash != null) {
                val other = blocks.value.first { it.id == clash.id }
                return "Overlaps with \"${other.title}\" on ${DayMask.shortName(DayOfWeek.of(other.dayOfWeek))}"
            }
        }
        viewModelScope.launch { planner.saveBlocks(toSave) }
        return null
    }

    fun delete(id: String) {
        viewModelScope.launch { planner.deleteBlock(id) }
    }
}

data class DayLogSummary(val waterMl: Int, val kcal: Int, val workoutMin: Int)

@OptIn(ExperimentalCoroutinesApi::class)
class CalendarViewModel(private val planner: PlannerRepository, tracking: TrackingRepository) : ViewModel() {
    private val _month = MutableStateFlow(YearMonth.now())
    val month: StateFlow<YearMonth> = _month.asStateFlow()
    private val _selected = MutableStateFlow(LocalDate.now().toEpochDay())
    val selected: StateFlow<Long> = _selected.asStateFlow()

    val monthEvents: StateFlow<List<CalendarEventEntity>> = _month.flatMapLatest { m ->
        planner.events(m.atDay(1).toEpochDay(), m.atEndOfMonth().toEpochDay())
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val dayEvents: StateFlow<List<CalendarEventEntity>> = _selected.flatMapLatest { d ->
        planner.events(d, d)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val dayLogs: StateFlow<DayLogSummary?> = _selected.flatMapLatest { d ->
        combine(tracking.waterForDay(d), tracking.foodForDay(d), tracking.workoutsForDay(d)) { w, f, wo ->
            DayLogSummary(w.sumOf { it.amountMl }, f.sumOf { it.kcal }, wo.sumOf { it.durationMin })
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    fun shiftMonth(by: Long) {
        _month.value = _month.value.plusMonths(by)
    }

    fun select(day: Long) {
        _selected.value = day
        val m = YearMonth.from(LocalDate.ofEpochDay(day))
        if (m != _month.value) _month.value = m
    }

    fun save(e: CalendarEventEntity) {
        viewModelScope.launch { planner.saveEvent(e) }
    }

    fun delete(id: String) {
        viewModelScope.launch { planner.deleteEvent(id) }
    }

    fun newId() = planner.newId()
}

class RemindersViewModel(private val planner: PlannerRepository) : ViewModel() {
    val reminders: StateFlow<List<ReminderEntity>> =
        planner.reminders.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    fun canScheduleExact(): Boolean = planner.canScheduleExact()

    fun save(r: ReminderEntity) {
        viewModelScope.launch { planner.saveReminder(r) }
    }

    fun setEnabled(r: ReminderEntity, enabled: Boolean) {
        viewModelScope.launch { planner.setReminderEnabled(r, enabled) }
    }

    fun delete(id: String) {
        viewModelScope.launch { planner.deleteReminder(id) }
    }

    fun newId() = planner.newId()
}

@OptIn(ExperimentalCoroutinesApi::class)
class ChecklistViewModel(private val planner: PlannerRepository) : ViewModel() {
    private val _day = MutableStateFlow(LocalDate.now().toEpochDay())
    val day: StateFlow<Long> = _day.asStateFlow()

    val items: StateFlow<List<ChecklistItemEntity>> =
        planner.checklistItems.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    /** Daily ticks for the 400 days up to the selected day (enough for streaks). */
    val dailyChecks: StateFlow<List<ChecklistCheckEntity>> = _day.flatMapLatest { d ->
        planner.checks(d - 400, maxOf(d, LocalDate.now().toEpochDay()))
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val oneOffChecks: StateFlow<List<ChecklistCheckEntity>> =
        planner.oneOffChecks.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    fun setDay(d: Long) {
        _day.value = d
    }

    fun add(list: String, title: String, daily: Boolean) {
        viewModelScope.launch { planner.addChecklistItem(list, title, daily) }
    }

    fun rename(item: ChecklistItemEntity, title: String) {
        viewModelScope.launch { planner.renameChecklistItem(item, title) }
    }

    fun setChecked(item: ChecklistItemEntity, checked: Boolean) {
        val d = _day.value
        viewModelScope.launch { planner.setChecked(item, d, checked) }
    }

    fun delete(id: String) {
        viewModelScope.launch { planner.deleteChecklistItem(id) }
    }
}
