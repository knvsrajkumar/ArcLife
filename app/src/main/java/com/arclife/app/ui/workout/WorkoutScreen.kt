package com.arclife.app.ui.workout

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
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.Warning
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
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.arclife.app.data.db.WorkoutEntryEntity
import com.arclife.app.domain.Intensity
import com.arclife.app.domain.WorkoutCalculator
import com.arclife.app.domain.WorkoutType
import com.arclife.app.ui.AppViewModelProvider
import com.arclife.app.ui.common.ArcTopBar
import com.arclife.app.ui.common.ChoiceDropdown
import com.arclife.app.ui.common.ConfirmDialog
import com.arclife.app.ui.common.DaySelector
import com.arclife.app.ui.common.InfoCard
import com.arclife.app.ui.common.NumberInput
import com.arclife.app.ui.common.SmallNote
import com.arclife.app.ui.common.TextInput
import com.arclife.app.ui.common.parseInt
import com.arclife.app.ui.design.ArcChip
import com.arclife.app.ui.design.ArcFab
import com.arclife.app.ui.design.ArcScaffold
import com.arclife.app.ui.design.EmptyState
import com.arclife.app.ui.design.GlassCard
import com.arclife.app.ui.design.StatTile
import com.arclife.app.ui.design.arcClickable
import com.arclife.app.ui.theme.Arc
import com.arclife.app.ui.tracking.WorkoutViewModel

@Composable
fun WorkoutScreen(onBack: () -> Unit, vm: WorkoutViewModel = viewModel(factory = AppViewModelProvider.Factory)) {
    val day by vm.day.collectAsStateWithLifecycle()
    val entries by vm.entries.collectAsStateWithLifecycle()
    val profile by vm.profile.collectAsStateWithLifecycle()
    var showAdd by remember { mutableStateOf(false) }
    var pendingDelete by remember { mutableStateOf<WorkoutEntryEntity?>(null) }
    val c = Arc.colors

    ArcScaffold(
        topBar = { ArcTopBar("Workouts", onBack) },
        floatingActionButton = { ArcFab(label = "Log workout", icon = Icons.Default.Add, onClick = { showAdd = true }) }
    ) { padding ->
        Column(
            Modifier
                .padding(padding)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            DaySelector(day, vm::setDay)
            val activeMin = remember(entries) { entries.sumOf { it.durationMin } }
            val burned = remember(entries) { entries.sumOf { it.kcalEstimate } }

            // ---- Hero: day totals ----
            GlassCard(highlight = true) {
                Text("Day total", style = MaterialTheme.typography.labelLarge, color = c.primary)
                Row(verticalAlignment = Alignment.Bottom, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("$activeMin", style = MaterialTheme.typography.displaySmall, color = c.heading)
                    Text(
                        "active min",
                        style = MaterialTheme.typography.titleMedium,
                        color = c.muted,
                        modifier = Modifier.padding(bottom = 6.dp)
                    )
                }
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    StatTile("Burned (est.)", "$burned kcal", Modifier.weight(1f), icon = Icons.Default.Favorite, accent = c.accent)
                    StatTile("Sessions", "${entries.size}", Modifier.weight(1f), icon = Icons.Default.Star, accent = c.primary)
                }
                SmallNote("Calorie burn is a rough estimate based on activity type, intensity, time and your weight.")
                val limits = profile?.workoutLimitations.orEmpty()
                if (limits.isNotBlank()) SmallNote("Your noted limitations: $limits")
            }

            InfoCard("Sessions") {
                if (entries.isEmpty()) {
                    EmptyState(
                        title = "No workouts yet",
                        message = "No workouts logged for this day.",
                        actionLabel = "Log workout",
                        onAction = { showAdd = true }
                    )
                }
                entries.forEach { e ->
                    Row(
                        Modifier.fillMaxWidth().heightIn(min = 48.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Box(Modifier.size(10.dp).background(Arc.tokens.primaryGradient, CircleShape))
                        Column(Modifier.weight(1f)) {
                            Text(
                                e.title.ifBlank { WorkoutType.from(e.type).label },
                                style = MaterialTheme.typography.bodyLarge,
                                color = c.heading
                            )
                            SmallNote(
                                "${WorkoutType.from(e.type).label} · ${Intensity.from(e.intensity).label} · ${e.durationMin} min" +
                                    if (e.note.isNotBlank()) " · ${e.note}" else ""
                            )
                        }
                        Text("${e.kcalEstimate} kcal", style = MaterialTheme.typography.titleSmall, color = c.primary)
                        DeleteButton("Delete workout") { pendingDelete = e }
                    }
                }
            }
            if (profile?.hasHealthCondition == true) {
                GlassCard {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        Icon(Icons.Default.Warning, contentDescription = null, tint = c.warning)
                        SmallNote("You noted a health condition. Check new or harder exercise with your doctor first.")
                    }
                }
            }
            Spacer(Modifier.height(88.dp))
        }
    }

    if (showAdd) {
        AddWorkoutDialog(
            weightKg = profile?.currentWeightKg?.toDouble() ?: 0.0,
            onDismiss = { showAdd = false },
            onSave = { type, title, minutes, intensity, kcal, note ->
                vm.add(type, title, minutes, intensity, kcal, note)
                showAdd = false
            }
        )
    }
    pendingDelete?.let { e ->
        ConfirmDialog(
            title = "Delete this workout?",
            text = "${e.durationMin} min ${WorkoutType.from(e.type).label} will be removed.",
            confirmLabel = "Delete",
            onConfirm = { vm.delete(e.id); pendingDelete = null },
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
private fun AddWorkoutDialog(
    weightKg: Double,
    onDismiss: () -> Unit,
    onSave: (WorkoutType, String, Int, Intensity, Int, String) -> Unit
) {
    val t = Arc.tokens
    var type by remember { mutableStateOf(WorkoutType.WALKING) }
    var intensity by remember { mutableStateOf(Intensity.MODERATE) }
    var minutes by remember { mutableStateOf("30") }
    var title by remember { mutableStateOf("") }
    var note by remember { mutableStateOf("") }
    var error by remember { mutableStateOf<String?>(null) }

    val mins = parseInt(minutes)
    val kcal = if (WorkoutCalculator.isValidDuration(mins)) {
        WorkoutCalculator.estimateKcal(type, intensity, mins ?: 0, weightKg)
    } else 0

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Log workout") },
        shape = t.shape,
        containerColor = t.colors.surfaceHigh,
        titleContentColor = t.colors.heading,
        textContentColor = t.colors.onBackground,
        text = {
            Column(
                Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                ChoiceDropdown("Activity", type.label, WorkoutType.entries.toList(), { it.label }, { type = it })
                Text("Intensity", style = MaterialTheme.typography.labelLarge, color = t.colors.muted)
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Intensity.entries.forEach { option ->
                        ArcChip(
                            text = option.label,
                            selected = intensity == option,
                            onClick = { intensity = option },
                            modifier = Modifier.weight(1f).heightIn(min = 48.dp)
                        )
                    }
                }
                NumberInput("Duration (minutes)", minutes, { minutes = it; error = null }, Modifier.fillMaxWidth(), error)
                TextInput("Title (optional)", title, { title = it })
                TextInput("Note (optional)", note, { note = it })
                if (weightKg > 0.0) {
                    Text(
                        "Estimated burn: about $kcal kcal",
                        style = MaterialTheme.typography.titleSmall,
                        color = t.colors.primary
                    )
                } else {
                    SmallNote("Add your weight in Profile to see an estimated calorie burn.")
                }
            }
        },
        confirmButton = {
            TextButton(onClick = {
                if (!WorkoutCalculator.isValidDuration(mins)) {
                    error = "Enter 1 to 600 minutes"
                } else {
                    onSave(type, title, mins ?: 0, intensity, kcal, note)
                }
            }) { Text("Save", color = t.colors.primary) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel", color = t.colors.muted) } }
    )
}
