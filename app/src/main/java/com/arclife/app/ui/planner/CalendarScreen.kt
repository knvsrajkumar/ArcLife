package com.arclife.app.ui.planner

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.arclife.app.data.alarm.Notifier
import com.arclife.app.data.db.CalendarEventEntity
import com.arclife.app.domain.CalendarRules
import com.arclife.app.ui.AppViewModelProvider
import com.arclife.app.ui.common.ArcTopBar
import com.arclife.app.ui.common.CheckLine
import com.arclife.app.ui.common.ConfirmDialog
import com.arclife.app.ui.common.PickerButtonField
import com.arclife.app.ui.common.TextInput
import com.arclife.app.ui.common.formatDate
import com.arclife.app.ui.common.formatMinutes
import com.arclife.app.ui.common.showDatePicker
import com.arclife.app.ui.common.showTimePicker
import com.arclife.app.ui.design.ArcButton
import com.arclife.app.ui.design.ArcButtonStyle
import com.arclife.app.ui.design.ArcFab
import com.arclife.app.ui.design.ArcScaffold
import com.arclife.app.ui.design.CardTitle
import com.arclife.app.ui.design.EmptyState
import com.arclife.app.ui.design.GlassCard
import com.arclife.app.ui.design.StatTile
import com.arclife.app.ui.design.arcClickable
import com.arclife.app.ui.design.glow
import com.arclife.app.ui.theme.Arc
import java.time.LocalDate
import java.time.format.TextStyle
import java.util.Locale

@Composable
fun CalendarScreen(onBack: () -> Unit, vm: CalendarViewModel = viewModel(factory = AppViewModelProvider.Factory)) {
    val month by vm.month.collectAsStateWithLifecycle()
    val selected by vm.selected.collectAsStateWithLifecycle()
    val monthEvents by vm.monthEvents.collectAsStateWithLifecycle()
    val dayEvents by vm.dayEvents.collectAsStateWithLifecycle()
    val dayLogs by vm.dayLogs.collectAsStateWithLifecycle()
    var editing by remember { mutableStateOf<CalendarEventEntity?>(null) }
    var showEditor by remember { mutableStateOf(false) }
    var pendingDelete by remember { mutableStateOf<CalendarEventEntity?>(null) }
    val today = LocalDate.now().toEpochDay()
    val eventDays = remember(monthEvents) { monthEvents.map { it.epochDay }.toSet() }
    val weeks = remember(month) { CalendarRules.monthGrid(month).chunked(7) }
    val addEvent = { editing = null; showEditor = true }
    val t = Arc.tokens
    val c = t.colors

    ArcScaffold(
        topBar = { ArcTopBar("Calendar", onBack) },
        floatingActionButton = { ArcFab("Add event", Icons.Default.Add, addEvent) }
    ) { padding ->
        Column(
            Modifier
                .padding(padding)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            GlassCard(contentPadding = 12.dp) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        Modifier.size(48.dp).arcClickable(onClick = { vm.shiftMonth(-1) }, corner = 24.dp, onClickLabel = "Previous month"),
                        contentAlignment = Alignment.Center
                    ) { Icon(Icons.AutoMirrored.Filled.KeyboardArrowLeft, contentDescription = "Previous month", tint = c.onBackground) }
                    Text(
                        month.month.getDisplayName(TextStyle.FULL, Locale.getDefault()) + " " + month.year,
                        modifier = Modifier.weight(1f).semantics { heading() },
                        textAlign = TextAlign.Center,
                        style = MaterialTheme.typography.titleLarge,
                        color = c.heading
                    )
                    Box(
                        Modifier.size(48.dp).arcClickable(onClick = { vm.shiftMonth(1) }, corner = 24.dp, onClickLabel = "Next month"),
                        contentAlignment = Alignment.Center
                    ) { Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = "Next month", tint = c.onBackground) }
                }
                Row(Modifier.clearAndSetSemantics { }) {
                    listOf("Mon", "Tue", "Wed", "Thu", "Fri", "Sat", "Sun").forEach {
                        Text(
                            it, Modifier.weight(1f), textAlign = TextAlign.Center,
                            style = MaterialTheme.typography.labelMedium, color = c.muted
                        )
                    }
                }
                weeks.forEach { week ->
                    Row {
                        week.forEach { day ->
                            Box(Modifier.weight(1f).aspectRatio(1f), contentAlignment = Alignment.Center) {
                                if (day != null) {
                                    DayCell(
                                        day = day,
                                        isToday = day == today,
                                        isSelected = day == selected,
                                        hasEvent = day in eventDays,
                                        onClick = { vm.select(day) }
                                    )
                                }
                            }
                        }
                    }
                }
            }

            GlassCard {
                CardTitle(formatDate(selected) + if (selected == today) " · Today" else "")
                if (dayEvents.isEmpty()) {
                    EmptyState(
                        title = "No events",
                        message = "Nothing scheduled on this day.",
                        actionLabel = "Add event",
                        onAction = addEvent
                    )
                }
                dayEvents.forEach { e ->
                    Row(
                        Modifier
                            .fillMaxWidth()
                            .heightIn(min = 56.dp)
                            .arcClickable(onClick = { editing = e; showEditor = true }, corner = t.cornerSmall, onClickLabel = "Edit ${e.title}")
                            .background(t.glassFillHigh)
                            .padding(start = 12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            Modifier
                                .width(4.dp)
                                .height(36.dp)
                                .clip(RoundedCornerShape(2.dp))
                                .background(t.primaryGradient)
                        )
                        Spacer(Modifier.width(12.dp))
                        Column(Modifier.weight(1f).padding(vertical = 8.dp)) {
                            Text(e.title, style = MaterialTheme.typography.titleMedium, color = c.heading)
                            Text(
                                eventTimeText(e) + if (e.note.isNotBlank()) " · ${e.note}" else "",
                                style = MaterialTheme.typography.bodySmall,
                                color = c.muted
                            )
                        }
                        if (e.notify) {
                            Icon(Icons.Default.Notifications, contentDescription = "Has reminder", tint = c.accent, modifier = Modifier.size(20.dp))
                        }
                        Box(
                            Modifier.size(48.dp).arcClickable(onClick = { pendingDelete = e }, corner = 24.dp, onClickLabel = "Delete ${e.title}"),
                            contentAlignment = Alignment.Center
                        ) { Icon(Icons.Default.Delete, contentDescription = "Delete ${e.title}", tint = c.muted) }
                    }
                }
                val logs = dayLogs
                if (logs != null && selected <= today) {
                    Text("Logged that day", style = MaterialTheme.typography.labelLarge, color = c.primary)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        StatTile("ml water", "${logs.waterMl}", Modifier.weight(1f), accent = c.secondary)
                        StatTile("kcal food (est.)", "${logs.kcal}", Modifier.weight(1f), accent = c.warning)
                        StatTile("min exercise", "${logs.workoutMin}", Modifier.weight(1f), accent = c.success)
                    }
                }
            }
            Spacer(Modifier.height(88.dp))
        }
    }

    if (showEditor) {
        EventDialog(
            editing = editing,
            defaultDay = selected,
            newId = vm::newId,
            onDismiss = { showEditor = false },
            onSave = { vm.save(it); showEditor = false }
        )
    }
    pendingDelete?.let { e ->
        ConfirmDialog(
            title = "Delete \"${e.title}\"?",
            text = "The event and its reminder will be removed.",
            confirmLabel = "Delete",
            onConfirm = { vm.delete(e.id); pendingDelete = null },
            onDismiss = { pendingDelete = null }
        )
    }
}

private fun eventTimeText(e: CalendarEventEntity): String {
    val s = e.startMinutes ?: return "All day"
    val end = e.endMinutes
    return if (end != null) "${formatMinutes(s)} – ${formatMinutes(end)}" else formatMinutes(s)
}

@Composable
private fun DayCell(day: Long, isToday: Boolean, isSelected: Boolean, hasEvent: Boolean, onClick: () -> Unit) {
    val t = Arc.tokens
    val c = t.colors
    val fg = when {
        isSelected -> c.onPrimary
        isToday -> c.primary
        else -> c.onBackground
    }
    val label = formatDate(day) + (if (isToday) ", today" else "") + if (hasEvent) ", has events" else ""
    Column(
        Modifier
            .padding(2.dp)
            .fillMaxSize()
            .then(if (isSelected) Modifier.glow(c.primary, t.glow * 0.8f, 100.dp, 8.dp) else Modifier)
            .arcClickable(onClick = onClick, corner = 100.dp)
            .then(
                when {
                    isSelected -> Modifier.background(t.primaryGradient)
                    isToday -> Modifier.border(1.5.dp, c.primary, CircleShape)
                    else -> Modifier
                }
            )
            .clearAndSetSemantics {
                contentDescription = label
                selected = isSelected
            },
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Text("${LocalDate.ofEpochDay(day).dayOfMonth}", color = fg, style = MaterialTheme.typography.bodyMedium)
        Box(
            Modifier
                .padding(top = 2.dp)
                .size(5.dp)
                .clip(CircleShape)
                .then(if (hasEvent) Modifier.background(if (isSelected) c.onPrimary else c.accent) else Modifier)
        )
    }
}

@Composable
private fun EventDialog(
    editing: CalendarEventEntity?,
    defaultDay: Long,
    newId: () -> String,
    onDismiss: () -> Unit,
    onSave: (CalendarEventEntity) -> Unit
) {
    val context = LocalContext.current
    var title by remember { mutableStateOf(editing?.title ?: "") }
    var note by remember { mutableStateOf(editing?.note ?: "") }
    var day by remember { mutableStateOf(editing?.epochDay ?: defaultDay) }
    var allDay by remember { mutableStateOf(editing != null && editing.startMinutes == null) }
    var start by remember { mutableStateOf(editing?.startMinutes ?: (9 * 60)) }
    var end by remember { mutableStateOf(editing?.endMinutes) }
    var notify by remember { mutableStateOf(editing?.notify ?: false) }
    var error by remember { mutableStateOf<String?>(null) }
    val t = Arc.tokens

    AlertDialog(
        onDismissRequest = onDismiss,
        shape = t.shape,
        containerColor = t.colors.surfaceHigh,
        titleContentColor = t.colors.heading,
        textContentColor = t.colors.onBackground,
        title = { Text(if (editing == null) "Add event" else "Edit event") },
        text = {
            Column(
                Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                TextInput("Title", title, { title = it; error = null })
                PickerButtonField("Date", formatDate(day), {
                    showDatePicker(context, day, allowFuture = true) { day = it }
                })
                CheckLine("All day", allDay, { allDay = it; if (it) notify = false })
                if (!allDay) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        PickerButtonField("Start", formatMinutes(start), {
                            showTimePicker(context, start) { start = it; error = null }
                        }, Modifier.weight(1f))
                        PickerButtonField("End (optional)", end?.let { formatMinutes(it) } ?: "", {
                            showTimePicker(context, end ?: (start + 60).coerceAtMost(23 * 60 + 59)) { end = it; error = null }
                        }, Modifier.weight(1f))
                    }
                    if (end != null) ArcButton("Clear end time", { end = null }, style = ArcButtonStyle.GHOST, compact = true)
                    CheckLine("Notify me at the start time", notify, { notify = it })
                    if (notify && !Notifier.canPost(context)) {
                        Text(
                            "Notifications are off for ARC LIFE, so this alert can't be shown. " +
                                "Turn them on from Reminders → Allow notifications.",
                            color = t.colors.danger,
                            style = MaterialTheme.typography.bodySmall
                        )
                    }
                }
                TextInput("Note (optional)", note, { note = it }, singleLine = false)
                error?.let { Text(it, color = t.colors.danger, style = MaterialTheme.typography.bodyMedium) }
            }
        },
        confirmButton = {
            TextButton(onClick = {
                val endValue = end
                error = when {
                    title.isBlank() -> "Enter a title"
                    !allDay && endValue != null && endValue <= start -> "End time must be after the start time"
                    else -> null
                }
                if (error == null) {
                    onSave(
                        CalendarEventEntity(
                            id = editing?.id ?: newId(),
                            epochDay = day,
                            startMinutes = if (allDay) null else start,
                            endMinutes = if (allDay) null else endValue,
                            title = title.trim(),
                            note = note.trim(),
                            notify = !allDay && notify,
                            createdAt = editing?.createdAt ?: System.currentTimeMillis()
                        )
                    )
                }
            }) { Text("Save", color = t.colors.primary) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel", color = t.colors.muted) } }
    )
}
