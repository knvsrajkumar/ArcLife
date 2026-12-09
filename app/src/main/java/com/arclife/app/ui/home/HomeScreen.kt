package com.arclife.app.ui.home

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.arclife.app.data.db.ProfileEntity
import com.arclife.app.domain.CycleCalculator
import com.arclife.app.domain.Period
import com.arclife.app.domain.SleepCalculator
import com.arclife.app.domain.WaterCalculator
import com.arclife.app.ui.AppViewModelProvider
import com.arclife.app.ui.common.BottomBarSpacer
import com.arclife.app.ui.common.formatDate
import com.arclife.app.ui.common.formatKg
import com.arclife.app.ui.common.formatMinutes
import com.arclife.app.ui.common.guidance
import com.arclife.app.ui.common.hasBodyData
import com.arclife.app.ui.common.waterTarget
import com.arclife.app.ui.common.womensHealthVisible
import com.arclife.app.ui.design.ArcButton
import com.arclife.app.ui.design.ArcChip
import com.arclife.app.ui.design.ArcIcons
import com.arclife.app.ui.design.ArcScaffold
import com.arclife.app.ui.design.BrandLogo
import com.arclife.app.ui.design.CardTitle
import com.arclife.app.ui.design.GlassCard
import com.arclife.app.ui.design.Hint
import com.arclife.app.ui.design.LocalBranding
import com.arclife.app.ui.design.ProgressBar
import com.arclife.app.ui.design.ProgressRing
import com.arclife.app.ui.design.SkeletonCard
import com.arclife.app.ui.design.StatTile
import com.arclife.app.ui.design.arcClickable
import com.arclife.app.ui.design.glow
import com.arclife.app.ui.theme.Arc
import java.time.LocalDate
import java.time.LocalTime
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle
import kotlin.math.roundToInt

/** Navigation targets the home dashboard can open. */
class HomeActions(
    val editProfile: () -> Unit,
    val body: () -> Unit,
    val diet: () -> Unit,
    val workouts: () -> Unit,
    val water: () -> Unit,
    val sleep: () -> Unit,
    val timetable: () -> Unit,
    val calendar: () -> Unit,
    val reminders: () -> Unit,
    val checklists: () -> Unit,
    val analytics: () -> Unit,
    val settings: () -> Unit,
    val cycle: () -> Unit,
    val assistant: () -> Unit
)

@Composable
fun HomeScreen(
    profile: ProfileEntity,
    actions: HomeActions,
    vm: HomeViewModel = viewModel(factory = AppViewModelProvider.Factory)
) {
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) { vm.refreshDay() }
    val logs by vm.logs.collectAsStateWithLifecycle()
    val plan by vm.plan.collectAsStateWithLifecycle()
    val settings by vm.settings.collectAsStateWithLifecycle()
    val periods by vm.periods.collectAsStateWithLifecycle()
    val guidance = remember(profile) { profile.guidance() }
    val t = Arc.tokens
    val c = t.colors

    ArcScaffold { padding ->
        Column(
            modifier = Modifier
                .padding(padding)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(t.space(3))
        ) {
            HomeHeader(onProfile = actions.editProfile)

            val today = logs
            val todayPlan = plan
            val waterTarget = remember(profile) { profile.waterTarget() }
            val waterTotal = remember(today) { today?.water?.sumOf { it.amountMl } ?: 0 }
            val eaten = remember(today) { today?.food?.sumOf { it.kcal } ?: 0 }

            // ---- Hero: greeting + three live rings ----
            HeroCard(
                name = profile.name,
                loading = today == null || todayPlan == null,
                waterTotal = waterTotal,
                waterTarget = waterTarget,
                eaten = eaten,
                calorieTarget = guidance.calorieTarget,
                habitsDone = todayPlan?.habitsDone ?: 0,
                habitsTotal = todayPlan?.habitsTotal ?: 0,
                actions = actions
            )

            // ---- Missing height/weight prompt (they're optional since minimal onboarding) ----
            if (!profile.hasBodyData()) {
                GlassCard(onClick = actions.editProfile, onClickLabel = "Open profile", highlight = true) {
                    CardTitle("Add your height and weight")
                    Text("Add your height and weight to see BMI and daily targets.")
                    Hint("Tap to open your profile. Everything else in ARC LIFE works without them.")
                }
            }

            // ---- Today's plan ----
            if (todayPlan == null) SkeletonCard(3) else TodayPlanCard(todayPlan, actions)

            // ---- Quick actions ----
            QuickGrid(actions)

            if (today == null) {
                SkeletonCard(2)
            } else {
                // ---- Water ----
                GlassCard(onClick = actions.water, onClickLabel = "Open water log") {
                    CardTitle("Water") {
                        Icon(ArcIcons.Water, contentDescription = null, tint = c.secondary, modifier = Modifier.size(22.dp))
                    }
                    Text("$waterTotal / $waterTarget ml", style = MaterialTheme.typography.titleLarge, color = c.heading)
                    ProgressBar(WaterCalculator.progress(waterTotal, waterTarget), description = "Water ${(WaterCalculator.progress(waterTotal, waterTarget) * 100).roundToInt()} percent of today's goal")
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            "${WaterCalculator.remainingMl(waterTotal, waterTarget)} ml to go",
                            modifier = Modifier.weight(1f),
                            color = c.muted
                        )
                        ArcButton("+250 ml", { vm.addWater(250) }, compact = true, icon = ArcIcons.Water)
                    }
                }

                // ---- Food + workouts as stat tiles ----
                val minutes = remember(today) { today.workouts.sumOf { it.durationMin } }
                val burned = remember(today) { today.workouts.sumOf { it.kcalEstimate } }
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    StatTile(
                        "Eaten today (estimate)", "$eaten kcal", Modifier.weight(1f),
                        icon = ArcIcons.Food, accent = c.primary, onClick = actions.diet
                    )
                    StatTile(
                        if (guidance.calorieTarget != null) "Daily guide (estimate)" else "Items logged",
                        guidance.calorieTarget?.let { "$it kcal" } ?: "${today.food.size}",
                        Modifier.weight(1f), icon = ArcIcons.Spark, accent = c.accent, onClick = actions.diet
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    StatTile("Active minutes", "$minutes min", Modifier.weight(1f), icon = ArcIcons.Workout, accent = c.secondary, onClick = actions.workouts)
                    StatTile("Burned (estimate)", "$burned kcal", Modifier.weight(1f), icon = ArcIcons.Spark, accent = c.warning, onClick = actions.workouts)
                }

                // ---- Sleep ----
                GlassCard(onClick = actions.sleep, onClickLabel = "Open sleep log") {
                    CardTitle("Sleep") { Icon(ArcIcons.Sleep, contentDescription = null, tint = c.accent, modifier = Modifier.size(22.dp)) }
                    val s = today.lastSleep
                    if (s == null) {
                        Hint("No sleep logged yet. Tap to log last night.")
                    } else {
                        Text(SleepCalculator.formatDuration(s.durationMin), style = MaterialTheme.typography.titleLarge, color = c.heading)
                        Hint("Last logged: woke up ${formatDate(s.epochDay)} · quality ${s.quality}/5")
                    }
                }
            }

            // ---- Cycle (only when the user chose to show it here) ----
            // Women's Health only exists for Female profiles with its switch on.
            if (womensHealthVisible(profile, settings) && settings?.cycleOnHome == true) {
                val summary = remember(periods, profile.pregnantOrBreastfeeding) {
                    CycleCalculator.summary(
                        periods.map { Period(it.startDay, it.endDay) },
                        LocalDate.now().toEpochDay(),
                        profile.pregnantOrBreastfeeding
                    )
                }
                GlassCard(onClick = actions.cycle, onClickLabel = "Open cycle tracker") {
                    CardTitle("Cycle (estimate)")
                    val until = summary.daysUntilNext
                    Text(
                        when {
                            until == null -> "Open to log your cycle"
                            until >= 0 -> "Next period in about $until day(s)"
                            else -> "Period about ${-until} day(s) later than estimated"
                        }
                    )
                    summary.cycleDay?.let { Hint("Cycle day $it") }
                }
            }

            // ---- Coach ----
            CoachCard(onClick = actions.assistant)

            // ---- Weight ----
            GlassCard(onClick = actions.body, onClickLabel = "Open weight and body") {
                CardTitle("Weight & body") { Icon(ArcIcons.Body, contentDescription = null, tint = c.primary, modifier = Modifier.size(22.dp)) }
                Row(Modifier.fillMaxWidth()) {
                    com.arclife.app.ui.common.Stat("Current", profile.currentWeightKg?.let { formatKg(it) } ?: "Not set", Modifier.weight(1f))
                    com.arclife.app.ui.common.Stat("Target", profile.targetWeightKg?.let { formatKg(it) } ?: "Not set", Modifier.weight(1f))
                }
                Hint("BMI, daily targets and weight history")
            }

            Hint("ARC LIFE gives general wellness guidance and estimates. It is not medical advice.", textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth())
            Spacer(Modifier.heightIn(min = 8.dp))
            BottomBarSpacer()
        }
    }
}

@Composable
private fun HomeHeader(onProfile: () -> Unit) {
    val t = Arc.tokens
    val brand = LocalBranding.current.displayName
    Row(
        Modifier
            .fillMaxWidth()
            .statusBarsPadding()
            .padding(top = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        BrandLogo(44.dp)
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(
                brand, style = MaterialTheme.typography.titleLarge, color = t.colors.heading, maxLines = 1,
                overflow = TextOverflow.Ellipsis, modifier = Modifier.semantics { heading() }
            )
            Text(
                LocalDate.now().format(DateTimeFormatter.ofLocalizedDate(FormatStyle.FULL)),
                style = MaterialTheme.typography.bodySmall, color = t.colors.muted
            )
        }
        Box(
            Modifier
                .size(48.dp)
                .arcClickable(onClick = onProfile, corner = 24.dp, onClickLabel = "Edit profile")
                .background(t.glassFillHigh)
                .border(1.dp, t.glassBorder, RoundedCornerShape(24.dp)),
            contentAlignment = Alignment.Center
        ) { Icon(Icons.Default.Person, contentDescription = "Edit profile", tint = t.colors.onBackground) }
    }
}

@Composable
private fun HeroCard(
    name: String,
    loading: Boolean,
    waterTotal: Int,
    waterTarget: Int,
    eaten: Int,
    calorieTarget: Int?,
    habitsDone: Int,
    habitsTotal: Int,
    actions: HomeActions
) {
    val c = Arc.colors
    val hour = LocalTime.now().hour
    val greeting = when {
        hour < 12 -> "Good morning"
        hour < 17 -> "Good afternoon"
        else -> "Good evening"
    }
    GlassCard(highlight = true) {
        Text("$greeting, $name", style = MaterialTheme.typography.headlineSmall, modifier = Modifier.semantics { heading() })
        Hint("Here's your day at a glance.")
        if (loading) {
            com.arclife.app.ui.design.Skeleton(height = 96.dp, corner = 48.dp)
        } else {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
                val waterP = WaterCalculator.progress(waterTotal, waterTarget)
                RingButton(
                    progress = waterP, center = "${(waterP * 100).roundToInt()}%", label = "Water",
                    description = "Water: $waterTotal of $waterTarget millilitres", onClick = actions.water,
                    color = c.secondary, colorEnd = c.accent
                )
                val foodP = if (calorieTarget != null && calorieTarget > 0) eaten / calorieTarget.toFloat() else 0f
                RingButton(
                    progress = foodP,
                    center = if (calorieTarget != null) "${(foodP * 100).roundToInt().coerceAtMost(999)}%" else "$eaten",
                    label = if (calorieTarget != null) "Food (est.)" else "kcal (est.)",
                    description = if (calorieTarget != null) "Food: about $eaten of $calorieTarget kilocalories, estimate"
                    else "Food: about $eaten kilocalories eaten today, estimate",
                    onClick = actions.diet, color = c.primary, colorEnd = c.warning
                )
                val habitP = if (habitsTotal > 0) habitsDone / habitsTotal.toFloat() else 0f
                RingButton(
                    progress = habitP, center = if (habitsTotal > 0) "$habitsDone/$habitsTotal" else "–", label = "Habits",
                    description = if (habitsTotal > 0) "Habits: $habitsDone of $habitsTotal done today" else "No daily habits yet",
                    onClick = actions.checklists, color = c.success, colorEnd = c.accent
                )
            }
        }
    }
}

@Composable
private fun RingButton(
    progress: Float,
    center: String,
    label: String,
    description: String,
    onClick: () -> Unit,
    color: Color,
    colorEnd: Color
) {
    val t = Arc.tokens
    Box(
        Modifier
            .arcClickable(onClick = onClick, corner = t.cornerSmall, onClickLabel = "Open $label")
            .padding(6.dp)
    ) {
        ProgressRing(progress, 86.dp, stroke = 9.dp, center = center, label = label, description = description, color = color, colorEnd = colorEnd)
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun TodayPlanCard(todayPlan: TodayPlan, actions: HomeActions) {
    val c = Arc.colors
    val nowMin = LocalTime.now().let { it.hour * 60 + it.minute }
    val blocks = todayPlan.blocks
    val current = blocks.firstOrNull { nowMin >= it.startMinutes && nowMin < it.endMinutes }
    val next = blocks.filter { it.startMinutes > nowMin }.minByOrNull { it.startMinutes }
    GlassCard(onClick = actions.timetable, onClickLabel = "Open timetable") {
        CardTitle("Today's plan") { Icon(ArcIcons.Plan, contentDescription = null, tint = c.primary, modifier = Modifier.size(22.dp)) }
        if (current != null) TimelineRow("NOW", current.title, "until ${formatMinutes(current.endMinutes)}", c.primary, live = true)
        if (next != null) TimelineRow("NEXT", next.title, "at ${formatMinutes(next.startMinutes)}", c.secondary, live = false)
        if (current == null && next == null) Hint("No more timetable blocks today.")
        todayPlan.events.forEach { e ->
            TimelineRow("EVENT", e.title, e.startMinutes?.let { "at ${formatMinutes(it)}" } ?: "all day", c.accent, live = false)
        }
        if (todayPlan.habitsTotal > 0) {
            Text("Habits: ${todayPlan.habitsDone} of ${todayPlan.habitsTotal} done", style = MaterialTheme.typography.bodyMedium)
            ProgressBar(todayPlan.habitsDone / todayPlan.habitsTotal.toFloat())
        }
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            ArcChip("Calendar", selected = false, onClick = actions.calendar, icon = ArcIcons.Calendar)
            ArcChip("Reminders", selected = false, onClick = actions.reminders, icon = ArcIcons.Bell)
            ArcChip("Checklists", selected = false, onClick = actions.checklists, icon = ArcIcons.Checklist)
        }
    }
}

@Composable
private fun TimelineRow(tag: String, title: String, detail: String, color: Color, live: Boolean) {
    val t = Arc.tokens
    Row(
        Modifier
            .fillMaxWidth()
            .semantics(mergeDescendants = true) { contentDescription = "${tag.lowercase()}: $title, $detail" },
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            Modifier
                .size(10.dp)
                .then(if (live) Modifier.glow(color, t.glow, 5.dp, 6.dp) else Modifier)
                .clip(RoundedCornerShape(50))
                .background(color)
        )
        Spacer(Modifier.width(10.dp))
        Text(tag, style = MaterialTheme.typography.labelMedium, color = color, modifier = Modifier.width(52.dp))
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.bodyLarge, maxLines = 2, overflow = TextOverflow.Ellipsis)
            Text(detail, style = MaterialTheme.typography.bodySmall, color = t.colors.muted)
        }
    }
}

private class Quick(val label: String, val icon: ImageVector, val onClick: () -> Unit)

@Composable
private fun QuickGrid(actions: HomeActions) {
    val t = Arc.tokens
    val c = t.colors
    val items = listOf(
        Quick("Food", ArcIcons.Food, actions.diet),
        Quick("Workout", ArcIcons.Workout, actions.workouts),
        Quick("Water", ArcIcons.Water, actions.water),
        Quick("Sleep", ArcIcons.Sleep, actions.sleep),
        Quick("Body", ArcIcons.Body, actions.body),
        Quick("Calendar", ArcIcons.Calendar, actions.calendar),
        Quick("Reminders", ArcIcons.Bell, actions.reminders),
        Quick("Checklists", ArcIcons.Checklist, actions.checklists)
    )
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        items.chunked(4).forEach { row ->
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                row.forEach { q ->
                    Column(
                        Modifier
                            .weight(1f)
                            .heightIn(min = 84.dp)
                            .arcClickable(onClick = q.onClick, corner = t.cornerSmall, onClickLabel = "Open ${q.label}")
                            .background(t.glassFill)
                            .border(1.dp, t.glassBorder, t.shapeSmall)
                            .padding(vertical = 12.dp, horizontal = 4.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Box(
                            Modifier
                                .size(38.dp)
                                .clip(RoundedCornerShape(50))
                                .background(t.primaryGradient),
                            contentAlignment = Alignment.Center
                        ) { Icon(q.icon, contentDescription = null, tint = c.onPrimary, modifier = Modifier.size(20.dp)) }
                        Text(q.label, style = MaterialTheme.typography.labelMedium, maxLines = 1, overflow = TextOverflow.Ellipsis, textAlign = TextAlign.Center)
                    }
                }
            }
        }
    }
}

@Composable
private fun CoachCard(onClick: () -> Unit) {
    val t = Arc.tokens
    val c = t.colors
    val brand = LocalBranding.current.displayName
    Row(
        Modifier
            .fillMaxWidth()
            .heightIn(min = 76.dp)
            .glow(c.primary, t.glow * 0.7f, t.corner)
            .arcClickable(onClick = onClick, corner = t.corner, onClickLabel = "Open the coach chat")
            .background(t.primaryGradient)
            .padding(16.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(ArcIcons.Coach, contentDescription = null, tint = c.onPrimary, modifier = Modifier.size(32.dp))
        Spacer(Modifier.width(14.dp))
        Column(Modifier.weight(1f)) {
            Text("$brand Coach", style = MaterialTheme.typography.titleMedium, color = c.onPrimary)
            Text("Plan your week, log meals, change your theme — just ask.", style = MaterialTheme.typography.bodySmall, color = c.onPrimary)
        }
        Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = null, tint = c.onPrimary)
    }
}
