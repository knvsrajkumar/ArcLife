package com.arclife.app.ui.water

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
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.automirrored.filled.List
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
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
import com.arclife.app.domain.WaterCalculator
import com.arclife.app.ui.AppViewModelProvider
import com.arclife.app.ui.common.ArcTopBar
import com.arclife.app.ui.common.DaySelector
import com.arclife.app.ui.common.InfoCard
import com.arclife.app.ui.common.NumberInput
import com.arclife.app.ui.common.SmallNote
import com.arclife.app.ui.common.parseInt
import com.arclife.app.ui.common.waterTarget
import com.arclife.app.ui.design.ArcButton
import com.arclife.app.ui.design.ArcButtonStyle
import com.arclife.app.ui.design.ArcScaffold
import com.arclife.app.ui.design.EmptyState
import com.arclife.app.ui.design.GlassCard
import com.arclife.app.ui.design.ProgressRing
import com.arclife.app.ui.design.StatTile
import com.arclife.app.ui.design.arcClickable
import com.arclife.app.ui.theme.Arc
import com.arclife.app.ui.tracking.WaterViewModel
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter

@Composable
fun WaterScreen(onBack: () -> Unit, vm: WaterViewModel = viewModel(factory = AppViewModelProvider.Factory)) {
    val day by vm.day.collectAsStateWithLifecycle()
    val entries by vm.entries.collectAsStateWithLifecycle()
    val profile by vm.profile.collectAsStateWithLifecycle()
    var custom by remember { mutableStateOf("") }
    var customError by remember { mutableStateOf<String?>(null) }
    val timeFmt = remember { DateTimeFormatter.ofPattern("h:mm a") }
    val c = Arc.colors

    ArcScaffold(topBar = { ArcTopBar("Water", onBack) }) { padding ->
        Column(
            Modifier
                .padding(padding)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            DaySelector(day, vm::setDay)
            val target = profile?.waterTarget() ?: 2000
            val total = remember(entries) { entries.sumOf { it.amountMl } }
            val progress = WaterCalculator.progress(total, target)
            val left = WaterCalculator.remainingMl(total, target)

            // ---- Hero ----
            GlassCard(highlight = true) {
                Row(
                    Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    ProgressRing(
                        progress = progress,
                        size = 148.dp,
                        stroke = 12.dp,
                        center = "$total ml",
                        label = "of $target ml",
                        description = "Water: $total of $target millilitres, ${(progress * 100).toInt()} percent of target",
                        color = c.secondary,
                        colorEnd = c.accent
                    )
                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text("Progress", style = MaterialTheme.typography.labelLarge, color = c.primary)
                        Text(
                            "${(progress * 100).toInt()}%",
                            style = MaterialTheme.typography.headlineMedium,
                            color = c.heading
                        )
                        Text(
                            if (left == 0) "Target reached. Well done!" else "$left ml to go",
                            style = MaterialTheme.typography.bodyLarge,
                            color = if (left == 0) c.success else c.onBackground
                        )
                    }
                }
                SmallNote("Your target can be changed in your profile. Needs rise in heat and with exercise.")
            }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                StatTile(
                    "Remaining", if (left == 0) "Done" else "$left ml", Modifier.weight(1f),
                    icon = Icons.Default.CheckCircle, accent = if (left == 0) c.success else c.secondary
                )
                StatTile("Drinks logged", "${entries.size}", Modifier.weight(1f), icon = Icons.AutoMirrored.Filled.List, accent = c.accent)
            }

            // ---- Add ----
            InfoCard("Add water") {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    WaterCalculator.QUICK_AMOUNTS_ML.forEach { ml ->
                        ArcButton(
                            text = "+$ml",
                            onClick = { vm.add(ml) },
                            modifier = Modifier.weight(1f),
                            style = ArcButtonStyle.SECONDARY,
                            compact = true
                        )
                    }
                }
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    NumberInput("Other amount (ml)", custom, { custom = it; customError = null }, Modifier.weight(1f), customError)
                    ArcButton(
                        text = "Add",
                        onClick = {
                            val ml = parseInt(custom)
                            if (WaterCalculator.isValidAmount(ml)) {
                                vm.add(ml ?: 0)
                                custom = ""
                            } else {
                                customError = "1–${WaterCalculator.MAX_SINGLE_ML} ml"
                            }
                        },
                        icon = Icons.Default.Add,
                        compact = true
                    )
                }
            }

            // ---- Entries ----
            InfoCard("Entries") {
                if (entries.isEmpty()) {
                    EmptyState(title = "No water yet", message = "No water logged for this day.")
                }
                entries.forEach { e ->
                    Row(
                        Modifier.fillMaxWidth().heightIn(min = 48.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Box(Modifier.size(10.dp).background(Arc.tokens.accentGradient, CircleShape))
                        Text("${e.amountMl} ml", Modifier.weight(1f), style = MaterialTheme.typography.bodyLarge, color = c.heading)
                        SmallNote(Instant.ofEpochMilli(e.createdAt).atZone(ZoneId.systemDefault()).format(timeFmt))
                        DeleteButton("Remove ${e.amountMl} ml") { vm.delete(e.id) }
                    }
                }
            }
            Spacer(Modifier.height(24.dp))
        }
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
