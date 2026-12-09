package com.arclife.app.ui.profile

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.arclife.app.domain.ActivityLevel
import com.arclife.app.domain.DietPreference
import com.arclife.app.domain.FitnessExperience
import com.arclife.app.domain.Gender
import com.arclife.app.ui.AppViewModelProvider
import com.arclife.app.ui.common.ArcTopBar
import com.arclife.app.ui.common.CheckLine
import com.arclife.app.ui.common.ChoiceDropdown
import com.arclife.app.ui.common.NumberInput
import com.arclife.app.ui.common.SmallNote
import com.arclife.app.ui.common.TextInput
import com.arclife.app.ui.common.arcFieldColors
import com.arclife.app.ui.common.errorText
import com.arclife.app.ui.common.formatDate
import com.arclife.app.ui.common.formatMinutes
import com.arclife.app.ui.common.showDatePicker
import com.arclife.app.ui.common.showTimePicker
import com.arclife.app.ui.design.ArcButton
import com.arclife.app.ui.design.ArcButtonStyle
import com.arclife.app.ui.design.ArcChip
import com.arclife.app.ui.design.ArcScaffold
import com.arclife.app.ui.design.BrandLogo
import com.arclife.app.ui.design.CardTitle
import com.arclife.app.ui.design.GlassCard
import com.arclife.app.ui.design.Hint
import com.arclife.app.ui.design.arcClickable
import com.arclife.app.ui.design.glow
import com.arclife.app.ui.theme.Arc

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ProfileScreen(
    isSetup: Boolean,
    onDone: () -> Unit,
    onBack: (() -> Unit)?,
    vm: ProfileFormViewModel = viewModel(factory = AppViewModelProvider.Factory)
) {
    val form = vm.form
    val errors = vm.errors
    val context = LocalContext.current
    val t = Arc.tokens

    ArcScaffold(topBar = { ArcTopBar(if (isSetup) "Set up your profile" else "Edit profile", onBack) }) { padding ->
        Column(
            modifier = Modifier
                .padding(padding)
                .verticalScroll(rememberScrollState())
                .padding(16.dp)
                .imePadding(),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            ProfileHero(form.name)

            Section("About you") {
                TextInput(
                    "Name or nickname *", form.name, { v -> vm.update { it.copy(name = v) } },
                    error = errors.name
                )
                PickerField(
                    label = "Date of birth (optional)",
                    value = form.dobEpochDay?.let { formatDate(it) } ?: "",
                    error = errors.dob,
                    onClick = { showDatePicker(context, form.dobEpochDay) { d -> vm.update { it.copy(dobEpochDay = d) } } },
                    onClear = { vm.update { it.copy(dobEpochDay = null) } }
                )
                Text("Gender", style = MaterialTheme.typography.labelLarge, color = t.colors.heading)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Gender.entries.forEach { g ->
                        ArcChip(g.label, selected = form.gender == g, onClick = { vm.update { it.copy(gender = g) } })
                    }
                }
                Hint("Used for the calorie formula and Women's Health.")
            }

            Section("Body") {
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    NumberInput("Height (cm)", form.height, { v -> vm.update { it.copy(height = v) } }, Modifier.weight(1f), errors.height, decimal = true)
                    NumberInput("Weight (kg)", form.weight, { v -> vm.update { it.copy(weight = v) } }, Modifier.weight(1f), errors.weight, decimal = true)
                }
                NumberInput(
                    "Target weight (kg, optional)", form.target, { v -> vm.update { it.copy(target = v) } },
                    Modifier.fillMaxWidth(), errors.target, decimal = true
                )
                Hint("Add your height and weight to see BMI and daily targets.")
            }

            Section("Lifestyle") {
                ChoiceDropdown("Activity level", form.activity.label, ActivityLevel.entries.toList(), { it.label }, { a ->
                    vm.update { it.copy(activity = a) }
                })
                ChoiceDropdown("Fitness experience", form.experience.label, FitnessExperience.entries.toList(), { it.label }, { e ->
                    vm.update { it.copy(experience = e) }
                })
                ChoiceDropdown("Diet preference", form.diet.label, DietPreference.entries.toList(), { it.label }, { d ->
                    vm.update { it.copy(diet = d) }
                })
            }

            Section("Notes & limits") {
                TextBlock("Food allergies / dietary restrictions (optional)", form.restrictions) { v ->
                    vm.update { it.copy(restrictions = v) }
                }
                TextBlock("Workout limitations, e.g. knee pain (optional)", form.limitations) { v ->
                    vm.update { it.copy(limitations = v) }
                }
                TextBlock("Lifestyle goals (optional)", form.goals) { v ->
                    vm.update { it.copy(goals = v) }
                }
                TextBlock("Personal notes (optional)", form.notes) { v ->
                    vm.update { it.copy(notes = v) }
                }
            }

            Section("Sleep & water") {
                PickerField(
                    label = "Usual bedtime (optional)",
                    value = form.bedtimeMinutes?.let { formatMinutes(it) } ?: "",
                    error = null,
                    onClick = { showTimePicker(context, form.bedtimeMinutes) { m -> vm.update { it.copy(bedtimeMinutes = m) } } },
                    onClear = { vm.update { it.copy(bedtimeMinutes = null) } }
                )
                PickerField(
                    label = "Usual wake-up time (optional)",
                    value = form.wakeMinutes?.let { formatMinutes(it) } ?: "",
                    error = null,
                    onClick = { showTimePicker(context, form.wakeMinutes) { m -> vm.update { it.copy(wakeMinutes = m) } } },
                    onClear = { vm.update { it.copy(wakeMinutes = null) } }
                )
                NumberInput(
                    "Daily water target in ml (leave blank for automatic)",
                    form.water, { v -> vm.update { it.copy(water = v) } }, Modifier.fillMaxWidth(), errors.water
                )
            }

            Section("Safety") {
                CheckLine("I am pregnant or breastfeeding", form.pregnantOrBreastfeeding, { c ->
                    vm.update { it.copy(pregnantOrBreastfeeding = c) }
                })
                CheckLine("I have a health condition that affects diet or exercise", form.hasHealthCondition, { c ->
                    vm.update { it.copy(hasHealthCondition = c) }
                })
                SmallNote(
                    "These two boxes only make ARC LIFE more careful — it will skip calorie and weight-loss " +
                        "targets where that is the safer choice. Your data is saved on this phone and synced to your private account."
                )
            }

            ArcButton(
                if (isSetup) "Save and continue" else "Save changes",
                onClick = { vm.save(onDone) },
                style = ArcButtonStyle.PRIMARY,
                enabled = !vm.saving,
                modifier = Modifier.fillMaxWidth()
            )

            SmallNote("ARC LIFE gives general wellness guidance and estimates. It is not medical advice.")

            if (!isSetup) {
                DataSafetySection()
            }
            Spacer(Modifier.height(24.dp))
        }
    }

    vm.pendingCycleQuestion?.let {
        AlertDialog(
            onDismissRequest = vm::cancelCycleQuestion,
            shape = t.shape,
            containerColor = t.colors.surfaceHigh,
            titleContentColor = t.colors.heading,
            textContentColor = t.colors.onBackground,
            title = { Text("Your cycle data") },
            text = {
                Text(
                    "Women's Health is only shown when your gender is Female, so it will be hidden. " +
                        "Do you want to keep your existing cycle data (hidden, still on this phone) or delete it?"
                )
            },
            confirmButton = {
                TextButton(onClick = { vm.answerCycleQuestion(keepData = true, onDone = onDone) }) {
                    Text("Keep it hidden", color = t.colors.primary)
                }
            },
            dismissButton = {
                Row {
                    TextButton(onClick = vm::cancelCycleQuestion) { Text("Cancel", color = t.colors.muted) }
                    TextButton(onClick = { vm.answerCycleQuestion(keepData = false, onDone = onDone) }) {
                        Text("Delete it", color = t.colors.danger)
                    }
                }
            }
        )
    }
}

/** Header: the logo (or emblem) with a halo, the name and a one-line explanation. */
@Composable
private fun ProfileHero(name: String) {
    val t = Arc.tokens
    val c = t.colors
    GlassCard(highlight = true) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                Modifier
                    .size(64.dp)
                    .glow(c.primary, t.glow * 0.8f, 32.dp, 12.dp)
                    .clip(CircleShape)
                    .border(1.dp, t.accentGradient, CircleShape),
                contentAlignment = Alignment.Center
            ) { BrandLogo(size = 48.dp) }
            Spacer(Modifier.width(14.dp))
            Column(Modifier.weight(1f)) {
                Text(
                    name.ifBlank { "Your profile" },
                    style = MaterialTheme.typography.titleLarge,
                    color = c.heading,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                Hint("Only your name is required. Everything else is optional — leave it blank to skip.")
            }
        }
    }
}

@Composable
private fun Section(title: String, content: @Composable ColumnScope.() -> Unit) {
    GlassCard {
        CardTitle(title)
        content()
    }
}

@Composable
private fun TextBlock(label: String, value: String, onChange: (String) -> Unit) {
    OutlinedTextField(
        value = value,
        onValueChange = onChange,
        label = { Text(label) },
        minLines = 2,
        shape = Arc.tokens.shapeSmall,
        colors = arcFieldColors(),
        modifier = Modifier.fillMaxWidth()
    )
}

@Composable
private fun PickerField(
    label: String,
    value: String,
    error: String?,
    onClick: () -> Unit,
    onClear: (() -> Unit)?
) {
    val t = Arc.tokens
    val clearable = onClear != null && value.isNotEmpty()
    Box(Modifier.fillMaxWidth()) {
        OutlinedTextField(
            value = value,
            onValueChange = {},
            readOnly = true,
            label = { Text(label) },
            isError = error != null,
            supportingText = errorText(error),
            shape = t.shapeSmall,
            colors = arcFieldColors(),
            modifier = Modifier.fillMaxWidth(),
            trailingIcon = {
                if (clearable) {
                    Box(
                        Modifier
                            .size(48.dp)
                            .arcClickable(onClick = { onClear?.invoke() }, corner = 24.dp, onClickLabel = "Clear $label"),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(Icons.Default.Clear, contentDescription = "Clear $label")
                    }
                }
            }
        )
        // Transparent overlay opens the picker; leaves room on the right for the clear button.
        Box(
            Modifier
                .matchParentSize()
                .padding(top = 8.dp, end = if (clearable) 56.dp else 0.dp, bottom = if (error != null) 24.dp else 0.dp)
                .arcClickable(onClick = onClick, corner = t.cornerSmall, haptic = false, onClickLabel = "Change $label")
                .semantics { contentDescription = "$label: ${value.ifEmpty { "not set" }}" }
        )
    }
}
