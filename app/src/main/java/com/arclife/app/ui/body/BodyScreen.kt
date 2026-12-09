package com.arclife.app.ui.body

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
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Person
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
import com.arclife.app.data.db.ProfileEntity
import com.arclife.app.data.db.WeightEntryEntity
import com.arclife.app.domain.WeightGoal
import com.arclife.app.ui.common.ArcTopBar
import com.arclife.app.ui.common.ConfirmDialog
import com.arclife.app.ui.common.InfoCard
import com.arclife.app.ui.common.LineChart
import com.arclife.app.ui.common.NumberInput
import com.arclife.app.ui.common.PickerButtonField
import com.arclife.app.ui.common.SmallNote
import com.arclife.app.ui.common.TextInput
import com.arclife.app.ui.common.formatDate
import com.arclife.app.ui.common.formatKg
import com.arclife.app.ui.common.formatMinutes
import com.arclife.app.ui.common.guidance
import com.arclife.app.ui.common.showDatePicker
import com.arclife.app.ui.common.waterTarget
import com.arclife.app.ui.design.ArcButton
import com.arclife.app.ui.design.ArcButtonStyle
import com.arclife.app.ui.design.ArcFab
import com.arclife.app.ui.design.ArcScaffold
import com.arclife.app.ui.design.CardTitle
import com.arclife.app.ui.design.EmptyState
import com.arclife.app.ui.design.GlassCard
import com.arclife.app.ui.design.ProgressRing
import com.arclife.app.ui.design.StatTile
import com.arclife.app.ui.design.arcClickable
import com.arclife.app.ui.theme.Arc
import java.time.LocalDate
import kotlin.math.abs

@Composable
fun BodyScreen(
    profile: ProfileEntity,
    weights: List<WeightEntryEntity>,
    onBack: () -> Unit,
    onEditProfile: () -> Unit,
    onAddWeight: (Float, Long, String) -> Unit,
    onDeleteWeight: (String) -> Unit
) {
    val guidance = remember(profile) { profile.guidance() }
    var showAdd by remember { mutableStateOf(false) }
    var pendingDelete by remember { mutableStateOf<WeightEntryEntity?>(null) }
    val c = Arc.colors
    // Oldest → newest, at most the latest 30 entries, for the trend line.
    val trend = remember(weights) { weights.take(30).reversed().map { it.weightKg.toDouble() } }

    ArcScaffold(
        topBar = {
            ArcTopBar(title = "Weight & body", onBack = onBack) {
                Box(
                    Modifier.size(48.dp).arcClickable(onClick = onEditProfile, corner = 24.dp, onClickLabel = "Edit profile"),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(Icons.Default.Edit, contentDescription = "Edit profile")
                }
            }
        },
        floatingActionButton = { ArcFab(label = "Log weight", icon = Icons.Default.Add, onClick = { showAdd = true }) }
    ) { padding ->
        Column(
            modifier = Modifier
                .padding(padding)
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // ---- Hero: weight ----
            val current = profile.currentWeightKg
            val target = profile.targetWeightKg
            val start = weights.lastOrNull()?.weightKg
            val journey: Float? =
                if (target != null && current != null && start != null && abs(target - start) > 0.01f) {
                    ((current - start) / (target - start)).coerceIn(0f, 1f)
                } else null
            GlassCard(highlight = true) {
                CardTitle("Weight")
                Row(
                    Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    val currentText = current?.let { formatKg(it) } ?: "Not set"
                    ProgressRing(
                        progress = journey ?: if (current != null && target != null && abs(target - current) < 0.05f) 1f else 0f,
                        size = 148.dp,
                        stroke = 12.dp,
                        center = currentText,
                        label = "current",
                        description = buildString {
                            append("Current weight $currentText")
                            if (target != null) append(", target ${formatKg(target)}")
                            if (journey != null) append(", ${(journey * 100).toInt()} percent of the way")
                        }
                    )
                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        if (target != null && current != null) {
                            val delta = target - current
                            Text(
                                when {
                                    abs(delta) < 0.05f -> "You're at your target weight."
                                    delta < 0 -> "${"%.1f".format(abs(delta))} kg to lose"
                                    else -> "${"%.1f".format(delta)} kg to gain"
                                },
                                style = MaterialTheme.typography.titleMedium,
                                color = if (abs(delta) < 0.05f) c.success else c.heading
                            )
                            if (journey != null && start != null) {
                                SmallNote("${(journey * 100).toInt()}% of the way from ${formatKg(start)}")
                            }
                        }
                        if (current == null) {
                            SmallNote("Log your weight (button below) or add it in your profile.")
                        }
                    }
                }
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    StatTile(
                        "Current", current?.let { formatKg(it) } ?: "Not set", Modifier.weight(1f),
                        icon = Icons.Default.Person, accent = c.primary
                    )
                    StatTile(
                        "Target", target?.let { formatKg(it) } ?: "Not set", Modifier.weight(1f),
                        icon = Icons.Default.Star, accent = c.accent
                    )
                }
            }

            // ---- BMI ----
            InfoCard("BMI (screening only)") {
                val bmi = guidance.bmi
                if (guidance.missingBodyData) {
                    Text("Add your height and weight to see BMI and daily targets.", style = MaterialTheme.typography.bodyMedium)
                    ArcButton("Open profile", onEditProfile, style = ArcButtonStyle.SECONDARY, compact = true)
                } else if (bmi == null) {
                    Text("Not available", style = MaterialTheme.typography.bodyMedium)
                } else {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        Text("%.1f".format(bmi), style = MaterialTheme.typography.headlineMedium, color = c.heading)
                        Text(
                            guidance.bmiCategory?.label ?: "Category not shown for under-18s",
                            style = MaterialTheme.typography.titleMedium,
                            color = c.primary,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
                SmallNote("BMI is a general screening tool. It is not a diagnosis and ignores muscle mass, age and body shape.")
            }

            // ---- Daily targets ----
            InfoCard("Daily targets (estimates)") {
                Text(
                    "Water: ${profile.waterTarget()} ml" + if (profile.waterTargetMl == null) " (automatic)" else "",
                    style = MaterialTheme.typography.bodyLarge
                )
                guidance.calorieTarget?.let { kcal ->
                    val label = when (guidance.goal) {
                        WeightGoal.LOSE -> if (guidance.safeWeeklyChangeKg != null) "to lose weight gradually" else "to maintain"
                        WeightGoal.GAIN -> if (guidance.safeWeeklyChangeKg != null) "to gain weight gradually" else "to maintain"
                        else -> "to maintain"
                    }
                    Text("Energy: about $kcal kcal/day $label", style = MaterialTheme.typography.bodyLarge)
                }
                val weekly = guidance.safeWeeklyChangeKg
                val weeks = guidance.estimatedWeeks
                if (weekly != null && weeks != null) {
                    Text(
                        "Safe pace: up to ${"%.2f".format(weekly)} kg/week — roughly $weeks weeks to reach your target.",
                        style = MaterialTheme.typography.bodyMedium
                    )
                }
                SmallNote("These are rough estimates, not exact or medical figures.")
            }

            if (guidance.notes.isNotEmpty()) {
                InfoCard("Good to know") {
                    guidance.notes.forEach { note ->
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            Icon(Icons.Default.Info, contentDescription = null, tint = c.primary, modifier = Modifier.size(18.dp))
                            Text(note, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
                        }
                    }
                }
            }

            if (profile.bedtimeMinutes != null || profile.wakeMinutes != null) {
                InfoCard("Sleep schedule") {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        profile.bedtimeMinutes?.let {
                            StatTile("Bedtime", formatMinutes(it), Modifier.weight(1f), icon = Icons.Default.DateRange, accent = c.secondary)
                        }
                        profile.wakeMinutes?.let {
                            StatTile("Wake-up", formatMinutes(it), Modifier.weight(1f), icon = Icons.Default.DateRange, accent = c.accent)
                        }
                    }
                }
            }

            // ---- History ----
            InfoCard("Weight history") {
                if (weights.isEmpty()) {
                    EmptyState(
                        title = "No entries yet",
                        message = "Log your weight to start a history and trend line.",
                        actionLabel = "Log weight",
                        onAction = { showAdd = true }
                    )
                }
                if (trend.size >= 2) {
                    LineChart(trend, description = "Weight trend over the last ${trend.size} entries, in kilograms")
                }
                weights.take(10).forEach { w ->
                    Row(
                        Modifier.fillMaxWidth().heightIn(min = 48.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Box(Modifier.size(10.dp).background(Arc.tokens.primaryGradient, CircleShape))
                        Column(Modifier.weight(1f)) {
                            Text(formatDate(w.epochDay), style = MaterialTheme.typography.bodyMedium, color = c.heading)
                            if (w.note.isNotBlank()) SmallNote(w.note)
                        }
                        Text(formatKg(w.weightKg), style = MaterialTheme.typography.titleSmall, color = c.primary)
                        Box(
                            Modifier.size(48.dp).arcClickable(onClick = { pendingDelete = w }, corner = 24.dp, onClickLabel = "Delete entry"),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(Icons.Default.Delete, contentDescription = "Delete entry", tint = c.muted)
                        }
                    }
                }
                if (weights.size > 10) {
                    SmallNote("Showing the latest 10 of ${weights.size} entries.")
                }
            }

            Spacer(Modifier.height(80.dp)) // room for the floating button
        }
    }

    if (showAdd) {
        AddWeightDialog(
            onDismiss = { showAdd = false },
            onConfirm = { kg, day, note ->
                onAddWeight(kg, day, note)
                showAdd = false
            }
        )
    }

    pendingDelete?.let { entry ->
        ConfirmDialog(
            title = "Delete this entry?",
            text = "${formatDate(entry.epochDay)} — ${formatKg(entry.weightKg)}. This cannot be undone.",
            confirmLabel = "Delete",
            onConfirm = {
                onDeleteWeight(entry.id)
                pendingDelete = null
            },
            onDismiss = { pendingDelete = null }
        )
    }
}

@Composable
private fun AddWeightDialog(onDismiss: () -> Unit, onConfirm: (Float, Long, String) -> Unit) {
    val context = LocalContext.current
    val t = Arc.tokens
    var weightText by remember { mutableStateOf("") }
    var epochDay by remember { mutableStateOf(LocalDate.now().toEpochDay()) }
    var note by remember { mutableStateOf("") }
    var error by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Log weight") },
        shape = t.shape,
        containerColor = t.colors.surfaceHigh,
        titleContentColor = t.colors.heading,
        textContentColor = t.colors.onBackground,
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                NumberInput(
                    "Weight (kg)", weightText, { weightText = it; error = null },
                    Modifier.fillMaxWidth(), error, decimal = true
                )
                PickerButtonField("Date", formatDate(epochDay), { showDatePicker(context, epochDay) { epochDay = it } })
                TextInput("Note (optional)", note, { note = it }, singleLine = false)
            }
        },
        confirmButton = {
            TextButton(onClick = {
                val kg = weightText.trim().replace(',', '.').toFloatOrNull()
                if (kg == null || kg !in 20f..400f) {
                    error = "Enter a weight between 20 and 400 kg"
                } else {
                    onConfirm(kg, epochDay, note)
                }
            }) { Text("Save", color = t.colors.primary) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel", color = t.colors.muted) } }
    )
}
