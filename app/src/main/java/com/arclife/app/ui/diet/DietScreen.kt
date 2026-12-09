package com.arclife.app.ui.diet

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
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.HorizontalDivider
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
import com.arclife.app.data.db.FoodEntryEntity
import com.arclife.app.domain.DietPreference
import com.arclife.app.domain.FoodCatalog
import com.arclife.app.domain.Macros
import com.arclife.app.domain.MealType
import com.arclife.app.domain.NutritionCalculator
import com.arclife.app.ui.AppViewModelProvider
import com.arclife.app.ui.common.ArcTopBar
import com.arclife.app.ui.common.ChoiceDropdown
import com.arclife.app.ui.common.ConfirmDialog
import com.arclife.app.ui.common.DaySelector
import com.arclife.app.ui.common.NumberInput
import com.arclife.app.ui.common.SmallNote
import com.arclife.app.ui.common.TextInput
import com.arclife.app.ui.common.ageYears
import com.arclife.app.ui.common.guidance
import com.arclife.app.ui.common.parseDecimal
import com.arclife.app.ui.common.parseInt
import com.arclife.app.ui.design.ArcButton
import com.arclife.app.ui.design.ArcFab
import com.arclife.app.ui.design.ArcIcons
import com.arclife.app.ui.design.ArcScaffold
import com.arclife.app.ui.design.CardTitle
import com.arclife.app.ui.design.GlassCard
import com.arclife.app.ui.design.Hint
import com.arclife.app.ui.design.ProgressRing
import com.arclife.app.ui.design.StatTile
import com.arclife.app.ui.design.arcClickable
import com.arclife.app.ui.theme.Arc
import com.arclife.app.ui.tracking.DietViewModel
import java.time.LocalTime

@Composable
fun DietScreen(onBack: () -> Unit, vm: DietViewModel = viewModel(factory = AppViewModelProvider.Factory)) {
    val day by vm.day.collectAsStateWithLifecycle()
    val entries by vm.entries.collectAsStateWithLifecycle()
    val profile by vm.profile.collectAsStateWithLifecycle()
    var showAdd by remember { mutableStateOf(false) }
    var pendingDelete by remember { mutableStateOf<FoodEntryEntity?>(null) }
    var showScan by remember { mutableStateOf(false) }
    val c = Arc.colors

    if (showScan) {
        FoodScanScreen(day = day, onClose = { showScan = false }, onManual = { showScan = false; showAdd = true })
        return
    }

    ArcScaffold(
        topBar = { ArcTopBar("Food log", onBack) },
        floatingActionButton = { ArcFab(label = "Add food", icon = Icons.Default.Add, onClick = { showAdd = true }) }
    ) { padding ->
        Column(
            Modifier
                .padding(padding)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            DaySelector(day, vm::setDay)
            ArcButton("Scan food: photo, barcode or label", { showScan = true }, icon = ArcIcons.Food, modifier = Modifier.fillMaxWidth())

            val total = remember(entries) {
                NutritionCalculator.total(entries.map { Macros(it.kcal, it.proteinG, it.carbsG, it.fatG) })
            }
            val byMeal = remember(entries) { entries.groupBy { MealType.from(it.meal) } }
            val p = profile
            val guidance = remember(p) { p?.guidance() }
            val target = guidance?.calorieTarget
            val remaining = NutritionCalculator.remainingKcal(target, total.kcal)

            // ---- Hero: energy vs guide ----
            GlassCard(highlight = true) {
                CardTitle("Day total (estimates)")
                Row(
                    Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    val over = remaining != null && remaining < 0
                    ProgressRing(
                        progress = if (target != null && target > 0) total.kcal.toFloat() / target else 0f,
                        size = 148.dp,
                        stroke = 12.dp,
                        center = "${total.kcal}",
                        label = "kcal (est.)",
                        description = if (target != null) "Energy about ${total.kcal} of a $target kcal guide, estimate"
                        else "Energy about ${total.kcal} kcal, estimate",
                        color = if (over) c.warning else c.primary,
                        colorEnd = if (over) c.danger else c.accent
                    )
                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text("Energy", style = MaterialTheme.typography.labelLarge, color = c.primary)
                        Text("${total.kcal} kcal", style = MaterialTheme.typography.titleLarge, color = c.heading)
                        if (p != null) {
                            if (target != null && remaining != null) {
                                Text(
                                    if (remaining >= 0) "About $remaining kcal left of a $target kcal guide"
                                    else "About ${-remaining} kcal over a $target kcal guide",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = if (remaining >= 0) c.onBackground else c.warning
                                )
                            } else if (guidance?.missingBodyData == true) {
                                SmallNote("Add your height and weight in Profile to see a calorie guide.")
                            } else {
                                SmallNote("No calorie guide is shown for your profile. This is a safety rule, not an error.")
                            }
                        }
                    }
                }
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    StatTile("Protein", "${"%.0f".format(total.proteinG)} g", Modifier.weight(1f), accent = c.primary)
                    StatTile("Carbs", "${"%.0f".format(total.carbsG)} g", Modifier.weight(1f), accent = c.secondary)
                    StatTile("Fat", "${"%.0f".format(total.fatG)} g", Modifier.weight(1f), accent = c.accent)
                }
                if (p != null) {
                    p.currentWeightKg?.let { w ->
                        NutritionCalculator.proteinGuideG(w.toDouble(), p.ageYears(), p.pregnantOrBreastfeeding)
                    }?.let { Text("Protein guide: about $it g/day", style = MaterialTheme.typography.bodyMedium) }
                }
                SmallNote("All nutrition values are estimates. Real foods vary by recipe, brand and portion.")
            }

            MealType.entries.forEach { meal ->
                val items = byMeal[meal].orEmpty()
                val mealKcal = remember(items) { items.sumOf { it.kcal } }
                GlassCard {
                    CardTitle(meal.label) {
                        Text("$mealKcal kcal", style = MaterialTheme.typography.titleSmall, color = c.primary)
                    }
                    if (items.isEmpty()) Hint("Nothing logged")
                    items.forEach { e ->
                        Row(
                            Modifier.fillMaxWidth().heightIn(min = 48.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Box(Modifier.size(10.dp).background(Arc.tokens.primaryGradient, CircleShape))
                            Column(Modifier.weight(1f)) {
                                Text(e.name, style = MaterialTheme.typography.bodyLarge, color = c.heading)
                                SmallNote(
                                    "${trimServings(e.servings)} serving(s) · P ${"%.0f".format(e.proteinG)} g · " +
                                        "C ${"%.0f".format(e.carbsG)} g · F ${"%.0f".format(e.fatG)} g"
                                )
                            }
                            Text("${e.kcal} kcal", style = MaterialTheme.typography.titleSmall, color = c.heading)
                            DeleteButton("Delete ${e.name}") { pendingDelete = e }
                        }
                    }
                }
            }
            Spacer(Modifier.height(88.dp))
        }
    }

    if (showAdd) {
        AddFoodDialog(
            diet = DietPreference.from(profile?.dietPreference),
            onDismiss = { showAdd = false },
            onSave = { meal, name, servings, totalMacros ->
                vm.add(meal, name, servings, totalMacros)
                showAdd = false
            }
        )
    }
    pendingDelete?.let { e ->
        ConfirmDialog(
            title = "Delete ${e.name}?",
            text = "This food entry will be removed.",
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

private fun trimServings(s: Double): String = if (s % 1.0 == 0.0) s.toInt().toString() else s.toString()

internal fun defaultMeal(): MealType {
    val h = LocalTime.now().hour
    return when {
        h < 11 -> MealType.BREAKFAST
        h < 16 -> MealType.LUNCH
        h >= 19 -> MealType.DINNER
        else -> MealType.SNACK
    }
}

@Composable
private fun AddFoodDialog(
    diet: DietPreference,
    onDismiss: () -> Unit,
    onSave: (MealType, String, Double, Macros) -> Unit
) {
    val t = Arc.tokens
    var meal by remember { mutableStateOf(defaultMeal()) }
    var query by remember { mutableStateOf("") }
    var name by remember { mutableStateOf("") }
    var kcal by remember { mutableStateOf("") }
    var protein by remember { mutableStateOf("") }
    var carbs by remember { mutableStateOf("") }
    var fat by remember { mutableStateOf("") }
    var servings by remember { mutableStateOf("1") }
    var error by remember { mutableStateOf<String?>(null) }

    val per = Macros(
        parseInt(kcal) ?: 0,
        parseDecimal(protein) ?: 0.0,
        parseDecimal(carbs) ?: 0.0,
        parseDecimal(fat) ?: 0.0
    )
    val s = parseDecimal(servings)

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Add food") },
        shape = t.shape,
        containerColor = t.colors.surfaceHigh,
        titleContentColor = t.colors.heading,
        textContentColor = t.colors.onBackground,
        text = {
            Column(
                Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                ChoiceDropdown("Meal", meal.label, MealType.entries.toList(), { it.label }, { meal = it })
                TextInput("Search common foods", query, { query = it })
                if (query.isNotBlank()) {
                    val results = remember(query, diet) { FoodCatalog.search(query, diet).take(6) }
                    if (results.isEmpty()) SmallNote("No match. Enter your own values below.")
                    results.forEach { item ->
                        Column(
                            Modifier
                                .fillMaxWidth()
                                .heightIn(min = 48.dp)
                                .arcClickable(
                                    onClick = {
                                        name = item.name
                                        kcal = item.per.kcal.toString()
                                        protein = item.per.proteinG.toString()
                                        carbs = item.per.carbsG.toString()
                                        fat = item.per.fatG.toString()
                                        query = ""
                                        error = null
                                    },
                                    corner = t.cornerSmall,
                                    onClickLabel = "Use ${item.name}"
                                )
                                .padding(horizontal = 8.dp, vertical = 6.dp)
                        ) {
                            Text(item.name, style = MaterialTheme.typography.bodyLarge, color = t.colors.heading)
                            SmallNote("${item.serving} · ${item.per.kcal} kcal")
                        }
                        HorizontalDivider(color = t.colors.outline)
                    }
                }
                TextInput("Food name", name, { name = it; error = null })
                SmallNote("Values per serving:")
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    NumberInput("kcal", kcal, { kcal = it; error = null }, Modifier.weight(1f))
                    NumberInput("Protein g", protein, { protein = it; error = null }, Modifier.weight(1f), decimal = true)
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    NumberInput("Carbs g", carbs, { carbs = it; error = null }, Modifier.weight(1f), decimal = true)
                    NumberInput("Fat g", fat, { fat = it; error = null }, Modifier.weight(1f), decimal = true)
                }
                NumberInput("Servings", servings, { servings = it; error = null }, Modifier.fillMaxWidth(), decimal = true)
                if (s != null && NutritionCalculator.isValidServings(s)) {
                    Text(
                        "Total: about ${NutritionCalculator.scale(per, s).kcal} kcal (estimate)",
                        style = MaterialTheme.typography.titleSmall,
                        color = t.colors.primary
                    )
                }
                error?.let { Text(it, color = t.colors.danger, style = MaterialTheme.typography.bodyMedium) }
            }
        },
        confirmButton = {
            TextButton(onClick = {
                error = when {
                    name.isBlank() -> "Enter a food name"
                    parseInt(kcal) == null -> "Enter the calories per serving (a whole number)"
                    !NutritionCalculator.isValidMacros(per) -> "Please check the values (they look too high or negative)"
                    !NutritionCalculator.isValidServings(s) -> "Servings must be between 0.25 and 20"
                    else -> null
                }
                if (error == null && s != null) onSave(meal, name, s, NutritionCalculator.scale(per, s))
            }) { Text("Save", color = t.colors.primary) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel", color = t.colors.muted) } }
    )
}
