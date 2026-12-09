@file:OptIn(ExperimentalLayoutApi::class)

package com.arclife.app.ui.women

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.DateRange
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.arclife.app.data.db.PeriodEntryEntity
import com.arclife.app.domain.CycleCalculator
import com.arclife.app.domain.Period
import com.arclife.app.domain.PeriodFlow
import com.arclife.app.domain.Symptom
import com.arclife.app.ui.AppViewModelProvider
import com.arclife.app.ui.common.ArcTopBar
import com.arclife.app.ui.common.ChoiceDropdown
import com.arclife.app.ui.common.ConfirmDialog
import com.arclife.app.ui.common.DaySelector
import com.arclife.app.ui.common.InfoCard
import com.arclife.app.ui.common.PickerButtonField
import com.arclife.app.ui.common.SmallNote
import com.arclife.app.ui.common.Stat
import com.arclife.app.ui.common.TextInput
import com.arclife.app.ui.common.formatDate
import com.arclife.app.ui.common.showDatePicker
import com.arclife.app.ui.common.womensHealthAvailable
import com.arclife.app.ui.design.ArcButton
import com.arclife.app.ui.design.ArcButtonStyle
import com.arclife.app.ui.design.ArcChip
import com.arclife.app.ui.design.ArcScaffold
import com.arclife.app.ui.design.EmptyState
import com.arclife.app.ui.design.GlassCard
import com.arclife.app.ui.design.Hint
import com.arclife.app.ui.design.ProgressRing
import com.arclife.app.ui.design.SkeletonCard
import com.arclife.app.ui.design.arcClickable
import com.arclife.app.ui.design.glow
import com.arclife.app.ui.theme.Arc
import java.time.LocalDate

@Composable
fun CycleScreen(onBack: () -> Unit, vm: CycleViewModel = viewModel(factory = AppViewModelProvider.Factory)) {
    val settings by vm.settings.collectAsStateWithLifecycle()
    val profile by vm.profile.collectAsStateWithLifecycle()
    val s = settings
    ArcScaffold(topBar = { ArcTopBar("Cycle tracking", onBack) }) { padding ->
        Column(
            Modifier
                .padding(padding)
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            when {
                s == null || profile == null -> SkeletonCard(lines = 3)
                !womensHealthAvailable(profile) -> GlassCard {
                    EmptyState(
                        title = "Not available",
                        message = "Women's Health is only available when your profile gender is Female."
                    )
                }
                !s.womensHealthEnabled -> EnableCard(onEnable = vm::enable)
                else -> CycleContent(vm)
            }
            Spacer(Modifier.height(24.dp))
        }
    }
}

@Composable
private fun EnableCard(onEnable: () -> Unit) {
    val t = Arc.tokens
    val c = t.colors
    GlassCard(highlight = true) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                Modifier
                    .size(52.dp)
                    .glow(c.primary, t.glow, 26.dp, 12.dp)
                    .clip(CircleShape)
                    .background(c.primary.copy(alpha = 0.18f)),
                contentAlignment = Alignment.Center
            ) { Icon(Icons.Default.Favorite, contentDescription = null, tint = c.primary) }
            Spacer(Modifier.width(14.dp))
            Text("Cycle tracking is off", style = MaterialTheme.typography.titleLarge, color = c.heading, modifier = Modifier.weight(1f))
        }
        Text("You can log periods and symptoms and see estimated dates for your next period.")
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Default.Lock, contentDescription = null, tint = c.primary, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(8.dp))
            Text("Your privacy:", style = MaterialTheme.typography.titleSmall, color = c.heading)
        }
        PrivacyLine("Stored only on this phone. Never sent anywhere.")
        PrivacyLine("Not shown on the Home screen unless you choose that in Settings.")
        PrivacyLine("Left out of backups unless you tick it when exporting.")
        PrivacyLine("You can delete all cycle data at any time in Settings.")
        ArcButton("Turn on cycle tracking", onClick = onEnable, style = ArcButtonStyle.PRIMARY, modifier = Modifier.fillMaxWidth())
    }
}

@Composable
private fun PrivacyLine(text: String) {
    val c = Arc.colors
    Row(verticalAlignment = Alignment.Top, modifier = Modifier.semantics(mergeDescendants = true) { }) {
        Icon(Icons.Default.Check, contentDescription = null, tint = c.success, modifier = Modifier.padding(top = 2.dp).size(16.dp))
        Spacer(Modifier.width(8.dp))
        Text(text, style = MaterialTheme.typography.bodyMedium)
    }
}

@Composable
private fun CycleContent(vm: CycleViewModel) {
    val context = LocalContext.current
    val periods by vm.periods.collectAsStateWithLifecycle()
    val profile by vm.profile.collectAsStateWithLifecycle()
    val logDay by vm.logDay.collectAsStateWithLifecycle()
    val dayLog by vm.dayLog.collectAsStateWithLifecycle()
    var editing by remember { mutableStateOf<PeriodEntryEntity?>(null) }
    var showEditor by remember { mutableStateOf(false) }
    var pendingDelete by remember { mutableStateOf<PeriodEntryEntity?>(null) }
    val today = LocalDate.now().toEpochDay()
    var quickError by remember { mutableStateOf<String?>(null) }
    val t = Arc.tokens
    val c = t.colors

    val summary = CycleCalculator.summary(
        periods.map { Period(it.startDay, it.endDay) }, today, profile?.pregnantOrBreastfeeding == true
    )
    val ongoing = periods.firstOrNull { it.endDay == null }

    InfoCard("Overview (estimates)") {
        Row(verticalAlignment = Alignment.CenterVertically) {
            val day = summary.cycleDay
            val avg = summary.averageCycleDays.coerceAtLeast(1)
            ProgressRing(
                progress = if (day != null) day.toFloat() / avg else 0f,
                size = 112.dp,
                center = day?.let { "Day $it" } ?: "–",
                description = if (day != null) "Cycle day $day of about $avg" else "Cycle day not known yet"
            )
            Spacer(Modifier.width(16.dp))
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Stat("Cycle day", summary.cycleDay?.toString() ?: "–")
                Stat(
                    "Next period",
                    summary.daysUntilNext?.let { if (it >= 0) "in $it day(s)" else "${-it} day(s) late" } ?: "–"
                )
            }
        }
        summary.predictedNextStart?.let { Text("Expected around ${formatDate(it)}") }
        val fs = summary.fertileStart
        val fe = summary.fertileEnd
        if (fs != null && fe != null) {
            Text("Estimated fertile window: ${formatDate(fs)} – ${formatDate(fe)}")
        }
        SmallNote(
            "Average cycle ${summary.averageCycleDays} days · average period ${summary.averagePeriodDays} days" +
                " · based on ${summary.basedOnCycles} cycle(s)"
        )
        summary.notes.forEach { SmallNote(it) }
    }

    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        if (ongoing == null) {
            ArcButton(
                "Period started…",
                onClick = { showDatePicker(context, today) { d -> quickError = vm.savePeriod(null, d, null, "") } },
                style = ArcButtonStyle.PRIMARY,
                icon = Icons.Default.DateRange,
                compact = true,
                modifier = Modifier.weight(1f)
            )
        } else {
            ArcButton(
                "Period ended…",
                onClick = {
                    showDatePicker(context, today) { d ->
                        quickError = vm.savePeriod(ongoing, ongoing.startDay, d, ongoing.note)
                    }
                },
                style = ArcButtonStyle.PRIMARY,
                icon = Icons.Default.DateRange,
                compact = true,
                modifier = Modifier.weight(1f)
            )
        }
        ArcButton(
            "Add past period",
            onClick = { editing = null; showEditor = true },
            style = ArcButtonStyle.SECONDARY,
            icon = Icons.Default.Add,
            compact = true,
            modifier = Modifier.weight(1f)
        )
    }
    quickError?.let { Text(it, color = c.danger) }

    DayLogCard(
        day = logDay,
        onDayChange = vm::setLogDay,
        flow = PeriodFlow.from(dayLog?.flow),
        symptoms = Symptom.parse(dayLog?.symptoms ?: ""),
        note = dayLog?.note ?: "",
        onSave = vm::saveDayLog
    )

    InfoCard("Period history") {
        if (periods.isEmpty()) {
            EmptyState(
                title = "No periods logged yet",
                message = "Log a period to see estimates for your next one.",
                actionLabel = "Add past period",
                onAction = { editing = null; showEditor = true }
            )
        }
        periods.forEach { p ->
            PeriodRow(
                p = p,
                onOpen = { editing = p; showEditor = true },
                onDelete = { pendingDelete = p }
            )
        }
    }
    Hint("Severe pain, very heavy bleeding, or periods that stop for months are worth discussing with a doctor.")

    if (showEditor) {
        PeriodDialog(
            editing = editing,
            onDismiss = { showEditor = false },
            onSave = { start, end, note -> vm.savePeriod(editing, start, end, note) },
            onSaved = { showEditor = false }
        )
    }
    pendingDelete?.let { p ->
        ConfirmDialog(
            title = "Delete this period?",
            text = "Started ${formatDate(p.startDay)}. This cannot be undone.",
            confirmLabel = "Delete",
            onConfirm = { vm.deletePeriod(p.id); pendingDelete = null },
            onDismiss = { pendingDelete = null }
        )
    }
}

@Composable
private fun PeriodRow(p: PeriodEntryEntity, onOpen: () -> Unit, onDelete: () -> Unit) {
    val t = Arc.tokens
    val c = t.colors
    val end = p.endDay
    Row(
        Modifier
            .fillMaxWidth()
            .heightIn(min = 56.dp)
            .clip(t.shapeSmall)
            .background(t.glassFillHigh),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Row(
            Modifier
                .weight(1f)
                .heightIn(min = 56.dp)
                .arcClickable(onClick = onOpen, corner = t.cornerSmall, onClickLabel = "Edit period")
                .semantics(mergeDescendants = true) { }
                .padding(horizontal = 12.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                Modifier
                    .size(10.dp)
                    .then(if (end == null) Modifier.glow(c.accent, t.glow, 5.dp, 6.dp) else Modifier)
                    .clip(CircleShape)
                    .background(if (end == null) c.accent else c.primary)
            )
            Spacer(Modifier.width(12.dp))
            Column {
                Text(
                    formatDate(p.startDay) + if (end != null) " – ${formatDate(end)}" else " (ongoing)",
                    style = MaterialTheme.typography.bodyLarge,
                    color = c.heading
                )
                val len = end?.let { (it - p.startDay + 1).toInt() }
                SmallNote((len?.let { "$it day(s)" } ?: "End not logged") + if (p.note.isNotBlank()) " · ${p.note}" else "")
            }
        }
        Box(
            Modifier
                .size(48.dp)
                .arcClickable(onClick = onDelete, corner = 24.dp, onClickLabel = "Delete period"),
            contentAlignment = Alignment.Center
        ) {
            Icon(Icons.Default.Delete, contentDescription = "Delete period", tint = c.muted)
        }
    }
}

@Composable
private fun DayLogCard(
    day: Long,
    onDayChange: (Long) -> Unit,
    flow: PeriodFlow,
    symptoms: Set<Symptom>,
    note: String,
    onSave: (PeriodFlow, Set<Symptom>, String) -> Unit
) {
    var f by remember { mutableStateOf(flow) }
    var sym by remember { mutableStateOf(symptoms) }
    var n by remember { mutableStateOf(note) }
    // Reload the form whenever another day (or saved data) arrives.
    LaunchedEffect(day, flow, symptoms, note) {
        f = flow
        sym = symptoms
        n = note
    }
    InfoCard("Daily log") {
        DaySelector(day, onDayChange)
        ChoiceDropdown("Flow", f.label, PeriodFlow.entries.toList(), { it.label }, { f = it })
        Text("Symptoms", style = MaterialTheme.typography.labelLarge, color = Arc.colors.heading)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Symptom.entries.forEach { sy ->
                ArcChip(
                    sy.label,
                    selected = sy in sym,
                    onClick = { sym = if (sy in sym) sym - sy else sym + sy }
                )
            }
        }
        TextInput("Note (optional)", n, { n = it })
        ArcButton("Save day", onClick = { onSave(f, sym, n) }, style = ArcButtonStyle.PRIMARY, icon = Icons.Default.Check, modifier = Modifier.fillMaxWidth())
    }
}

@Composable
private fun PeriodDialog(
    editing: PeriodEntryEntity?,
    onDismiss: () -> Unit,
    onSave: (Long, Long?, String) -> String?,
    onSaved: () -> Unit
) {
    val context = LocalContext.current
    val today = LocalDate.now().toEpochDay()
    var start by remember { mutableStateOf(editing?.startDay ?: today) }
    var end by remember { mutableStateOf(editing?.endDay) }
    var note by remember { mutableStateOf(editing?.note ?: "") }
    var error by remember { mutableStateOf<String?>(null) }
    val t = Arc.tokens

    AlertDialog(
        onDismissRequest = onDismiss,
        shape = t.shape,
        containerColor = t.colors.surfaceHigh,
        titleContentColor = t.colors.heading,
        textContentColor = t.colors.onBackground,
        title = { Text(if (editing == null) "Add period" else "Edit period") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                PickerButtonField("Start date", formatDate(start), {
                    showDatePicker(context, start) { start = it; error = null }
                })
                PickerButtonField("End date (optional)", end?.let { formatDate(it) } ?: "", {
                    showDatePicker(context, end ?: start) { end = it; error = null }
                })
                if (end != null) TextButton(onClick = { end = null }) { Text("Clear end date", color = t.colors.primary) }
                TextInput("Note (optional)", note, { note = it })
                error?.let { Text(it, color = t.colors.danger) }
            }
        },
        confirmButton = {
            TextButton(onClick = {
                val result = onSave(start, end, note)
                if (result == null) onSaved() else error = result
            }) { Text("Save", color = t.colors.primary) }
        },
        dismissButton = { TextButton(onClick = { onDismiss() }) { Text("Cancel", color = t.colors.muted) } }
    )
}

