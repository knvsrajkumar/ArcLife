package com.arclife.app.ui.sleep

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.DateRange
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Star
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.arclife.app.data.db.SleepEntryEntity
import com.arclife.app.domain.SleepAssessment
import com.arclife.app.domain.SleepCalculator
import com.arclife.app.ui.AppViewModelProvider
import com.arclife.app.ui.common.ArcTopBar
import com.arclife.app.ui.common.BarChart
import com.arclife.app.ui.common.ChoiceDropdown
import com.arclife.app.ui.common.ConfirmDialog
import com.arclife.app.ui.common.InfoCard
import com.arclife.app.ui.common.PickerButtonField
import com.arclife.app.ui.common.SmallNote
import com.arclife.app.ui.common.TextInput
import com.arclife.app.ui.common.ageYears
import com.arclife.app.ui.common.formatDate
import com.arclife.app.ui.common.formatMinutes
import com.arclife.app.ui.common.showDatePicker
import com.arclife.app.ui.common.showTimePicker
import com.arclife.app.ui.design.ArcFab
import com.arclife.app.ui.design.ArcScaffold
import com.arclife.app.ui.design.CardTitle
import com.arclife.app.ui.design.EmptyState
import com.arclife.app.ui.design.GlassCard
import com.arclife.app.ui.design.ProgressRing
import com.arclife.app.ui.design.StatTile
import com.arclife.app.ui.design.arcClickable
import com.arclife.app.ui.theme.Arc
import com.arclife.app.ui.tracking.SleepViewModel
import java.time.LocalDate

private val QUALITY_LABELS = listOf("1 – Poor", "2 – Fair", "3 – OK", "4 – Good", "5 – Great")

@Composable
fun SleepScreen(onBack: () -> Unit, vm: SleepViewModel = viewModel(factory = AppViewModelProvider.Factory)) {
    val recent by vm.recent.collectAsStateWithLifecycle()
    val profile by vm.profile.collectAsStateWithLifecycle()
    var showAdd by remember { mutableStateOf(false) }
    var pendingDelete by remember { mutableStateOf<SleepEntryEntity?>(null) }
    val age = profile?.ageYears()
    val range = SleepCalculator.recommendedHours(age)
    val c = Arc.colors

    ArcScaffold(
        topBar = { ArcTopBar("Sleep", onBack) },
        floatingActionButton = { ArcFab(label = "Log sleep", icon = Icons.Default.Add, onClick = { showAdd = true }) }
    ) { padding ->
        Column(
            Modifier
                .padding(padding)
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            val lastWeek = remember(recent) {
                val weekAgo = LocalDate.now().toEpochDay() - 6
                recent.filter { it.epochDay >= weekAgo }
            }
            val avg = remember(lastWeek) { SleepCalculator.averageMinutes(lastWeek.map { it.durationMin }) }
            val chartValues = remember(lastWeek) { lastWeek.sortedBy { it.epochDay }.map { it.durationMin / 60.0 } }

            // ---- Hero: 7-day average against the low end of the recommended range ----
            GlassCard(highlight = true) {
                CardTitle("Last 7 days")
                Row(
                    Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    val goalMin = range.first * 60
                    val ringProgress = if (avg == null || goalMin <= 0) 0f else avg.toFloat() / goalMin
                    val avgText = avg?.let { SleepCalculator.formatDuration(it) } ?: "–"
                    ProgressRing(
                        progress = ringProgress,
                        size = 148.dp,
                        stroke = 12.dp,
                        center = avgText,
                        label = "average",
                        description = if (avg == null) "No sleep logged in the last 7 days"
                        else "Average sleep $avgText a night over the last 7 days. Recommended ${range.first} to ${range.last} hours",
                        color = c.secondary,
                        colorEnd = c.primary
                    )
                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        if (avg != null) {
                            val assessment = SleepCalculator.assess(avg, age)
                            Text(
                                assessment.label,
                                style = MaterialTheme.typography.titleMedium,
                                color = if (assessment == SleepAssessment.OK) c.success else c.warning
                            )
                        } else {
                            Text("No nights logged this week", style = MaterialTheme.typography.titleMedium, color = c.heading)
                        }
                        SmallNote("General guide for your age: ${range.first}–${range.last} hours a night.")
                    }
                }
            }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                StatTile("Nights logged", "${lastWeek.size}", Modifier.weight(1f), icon = Icons.Default.DateRange, accent = c.secondary)
                StatTile("Recommended", "${range.first}–${range.last} h", Modifier.weight(1f), icon = Icons.Default.Star, accent = c.accent)
            }

            if (chartValues.size >= 2) {
                InfoCard("Hours slept") {
                    BarChart(
                        values = chartValues,
                        description = "Hours slept on the last ${chartValues.size} logged nights this week; " +
                            "guide line at ${range.first} hours",
                        target = range.first.toDouble()
                    )
                }
            }

            InfoCard("Recent nights") {
                if (recent.isEmpty()) {
                    EmptyState(
                        title = "No sleep logged yet",
                        message = "Log a night to see your average and trend.",
                        actionLabel = "Log sleep",
                        onAction = { showAdd = true }
                    )
                }
                recent.forEach { s ->
                    Row(
                        Modifier.fillMaxWidth().heightIn(min = 48.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Box(Modifier.size(10.dp).background(Arc.tokens.accentGradient, CircleShape))
                        Column(Modifier.weight(1f)) {
                            Text(formatDate(s.epochDay), style = MaterialTheme.typography.bodyLarge, color = c.heading)
                            SmallNote(
                                "${formatMinutes(s.bedMinutes)} → ${formatMinutes(s.wakeMinutes)} · quality ${s.quality}/5" +
                                    if (s.note.isNotBlank()) " · ${s.note}" else ""
                            )
                        }
                        Text(
                            SleepCalculator.formatDuration(s.durationMin),
                            style = MaterialTheme.typography.titleSmall,
                            color = c.primary
                        )
                        DeleteButton("Delete sleep entry") { pendingDelete = s }
                    }
                }
            }
            Spacer(Modifier.height(88.dp))
        }
    }

    if (showAdd) {
        AddSleepDialog(
            defaultBed = profile?.bedtimeMinutes ?: (23 * 60),
            defaultWake = profile?.wakeMinutes ?: (7 * 60),
            onDismiss = { showAdd = false },
            onSave = { day, bed, wake, q, note ->
                vm.add(day, bed, wake, q, note)
                showAdd = false
            }
        )
    }
    pendingDelete?.let { s ->
        ConfirmDialog(
            title = "Delete this night?",
            text = "${formatDate(s.epochDay)} — ${SleepCalculator.formatDuration(s.durationMin)}",
            confirmLabel = "Delete",
            onConfirm = { vm.delete(s.id); pendingDelete = null },
            onDismiss = { pendingDelete = null }
        )
    }
}


@Composable
private fun DeleteButton(description: String, onClick: () -> Unit) {
    Box(
        Modifier.size(48.dp).arcClickable(onClick = onClick, corner = 24.dp, onClickLabel = description),
        contentAlignment = Alignment.Center
    ) {
        Icon(Icons.Default.Delete, contentDescription = description, tint = Arc.colors.muted)
    }
}

@Composable
private fun AddSleepDialog(
    defaultBed: Int,
    defaultWake: Int,
    onDismiss: () -> Unit,
    onSave: (Long, Int, Int, Int, String) -> Unit
) {
    val context = LocalContext.current
    val t = Arc.tokens
    var day by remember { mutableStateOf(LocalDate.now().toEpochDay()) }
    var bed by remember { mutableStateOf(defaultBed) }
    var wake by remember { mutableStateOf(defaultWake) }
    var quality by remember { mutableStateOf(3) }
    var note by remember { mutableStateOf("") }
    val duration = SleepCalculator.durationMinutes(bed, wake)
    val valid = SleepCalculator.isValidDuration(duration)

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Log sleep") },
        shape = t.shape,
        containerColor = t.colors.surfaceHigh,
        titleContentColor = t.colors.heading,
        textContentColor = t.colors.onBackground,
        text = {
            Column(
                Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                PickerButtonField("Woke up on", formatDate(day), { showDatePicker(context, day) { day = it } })
                PickerButtonField("Went to bed", formatMinutes(bed), { showTimePicker(context, bed) { bed = it } })
                PickerButtonField("Woke up", formatMinutes(wake), { showTimePicker(context, wake) { wake = it } })
                ChoiceDropdown("Quality", QUALITY_LABELS[quality - 1], (1..5).toList(), { QUALITY_LABELS[it - 1] }, { quality = it })
                TextInput("Note (optional)", note, { note = it })
                Text(
                    if (valid) "Sleep: ${SleepCalculator.formatDuration(duration)}"
                    else "Sleep must be between 1 and 16 hours",
                    style = MaterialTheme.typography.titleSmall,
                    color = if (valid) t.colors.primary else t.colors.danger
                )
            }
        },
        confirmButton = {
            TextButton(onClick = { if (valid) onSave(day, bed, wake, quality, note) }, enabled = valid) {
                Text("Save", color = if (valid) t.colors.primary else t.colors.muted)
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel", color = t.colors.muted) } }
    )
}
