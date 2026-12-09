package com.arclife.app.ui.analytics

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.arclife.app.data.db.ProfileEntity
import com.arclife.app.domain.Analytics
import com.arclife.app.domain.SleepCalculator
import com.arclife.app.ui.AppViewModelProvider
import com.arclife.app.ui.common.ArcTopBar
import com.arclife.app.ui.common.BarChart
import com.arclife.app.ui.common.BottomBarSpacer
import com.arclife.app.ui.common.LineChart
import com.arclife.app.ui.common.ageYears
import com.arclife.app.ui.common.formatDate
import com.arclife.app.ui.common.guidance
import com.arclife.app.ui.common.waterTarget
import com.arclife.app.ui.design.ArcChip
import com.arclife.app.ui.design.ArcScaffold
import com.arclife.app.ui.design.CardTitle
import com.arclife.app.ui.design.GlassCard
import com.arclife.app.ui.design.Hint
import com.arclife.app.ui.design.SectionHeader
import com.arclife.app.ui.design.SkeletonCard
import com.arclife.app.ui.design.StatTile
import com.arclife.app.ui.theme.Arc
import kotlin.math.abs
import kotlin.math.roundToInt

@Composable
fun AnalyticsScreen(onBack: () -> Unit, vm: AnalyticsViewModel = viewModel(factory = AppViewModelProvider.Factory)) {
    val range by vm.rangeDays.collectAsStateWithLifecycle()
    val data by vm.data.collectAsStateWithLifecycle()
    val profile by vm.profile.collectAsStateWithLifecycle()

    ArcScaffold(topBar = { ArcTopBar("Progress & analytics", onBack) }) { padding ->
        Column(
            Modifier
                .padding(padding)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf(7, 30, 90).forEach { d ->
                    ArcChip(
                        text = "$d days",
                        selected = range == d,
                        onClick = { vm.setRange(d) },
                        modifier = Modifier.heightIn(min = 48.dp)
                    )
                }
            }
            val a = data
            val p = profile
            if (a == null || p == null) {
                SkeletonCard(lines = 2)
                SkeletonCard(lines = 4)
                SkeletonCard(lines = 4)
            } else {
                AnalyticsContent(a, p, range)
            }
            BottomBarSpacer()
        }
    }
}

/** Everything the screen shows, computed once per data/profile change rather than every frame. */
private class Summary(
    val waterTarget: Int,
    val waterAvg: Double?,
    val waterDaysMet: Int,
    val kcalAvg: Double?,
    val kcalLogged: Int,
    val kcalGuide: Int?,
    val workoutTotal: Double,
    val activePercent: Int,
    val sleepAvg: Double?,
    val sleepLogged: Int,
    val sleepLow: Int,
    val weightChange: Double?,
    val age: Int?
)

private fun weightChangeText(change: Double?): String = when {
    change == null -> "–"
    abs(change) < 0.05 -> "±0 kg"
    change < 0 -> "−${"%.1f".format(-change)} kg"
    else -> "+${"%.1f".format(change)} kg"
}

@Composable
private fun AnalyticsContent(a: AnalyticsData, p: ProfileEntity, range: Int) {
    val c = Arc.colors
    val s = remember(a, p) {
        val water = Analytics.stats(a.waterMl)
        val kcal = Analytics.stats(a.kcal)
        val wo = Analytics.stats(a.workoutMin)
        val sl = Analytics.stats(a.sleepHours)
        val age = p.ageYears()
        val target = p.waterTarget()
        Summary(
            waterTarget = target,
            waterAvg = water.averageLogged,
            waterDaysMet = Analytics.daysMeetingTarget(a.waterMl, target.toDouble()),
            kcalAvg = kcal.averageLogged,
            kcalLogged = kcal.loggedDays,
            kcalGuide = p.guidance().calorieTarget,
            workoutTotal = wo.total,
            activePercent = Analytics.consistencyPercent(a.workoutMin),
            sleepAvg = sl.averageLogged,
            sleepLogged = sl.loggedDays,
            sleepLow = SleepCalculator.recommendedHours(age).first,
            weightChange = Analytics.weightChange(a.weights),
            age = age
        )
    }
    val waterValues = remember(a) { a.waterMl.map { it.value } }
    val kcalValues = remember(a) { a.kcal.map { it.value } }
    val workoutValues = remember(a) { a.workoutMin.map { it.value } }
    val sleepValues = remember(a) { a.sleepHours.map { it.value } }
    val weightValues = remember(a) { a.weights.map { it.value } }
    val sleepAvgText = s.sleepAvg?.let { SleepCalculator.formatDuration((it * 60).roundToInt()) } ?: "–"

    Hint("${formatDate(a.from)} – ${formatDate(a.to)}")

    // ---- Hero: the period at a glance ----
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        StatTile(
            "Avg water / day", s.waterAvg?.let { "${it.roundToInt()} ml" } ?: "–",
            Modifier.weight(1f), icon = Icons.Default.Refresh, accent = c.secondary
        )
        StatTile(
            "Active days", "${s.activePercent}%",
            Modifier.weight(1f), icon = Icons.Default.PlayArrow, accent = c.success
        )
    }
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        StatTile(
            "Avg night's sleep", sleepAvgText,
            Modifier.weight(1f), icon = Icons.Default.Star, accent = c.accent
        )
        StatTile(
            "Weight change", weightChangeText(s.weightChange),
            Modifier.weight(1f), icon = Icons.Default.Person, accent = c.primary
        )
    }

    SectionHeader("Details")

    // ---- Water ----
    GlassCard {
        CardTitle("Water")
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            StatTile("Daily average", s.waterAvg?.let { "${it.roundToInt()} ml" } ?: "–", Modifier.weight(1f), accent = c.secondary)
            StatTile("Days target met", "${s.waterDaysMet} / $range", Modifier.weight(1f), accent = c.success)
        }
        BarChart(
            waterValues,
            "Water per day over $range days; average ${s.waterAvg?.roundToInt() ?: 0} ml; " +
                "target of ${s.waterTarget} ml met on ${s.waterDaysMet} days",
            target = s.waterTarget.toDouble()
        )
        Hint("Dashed line: your ${s.waterTarget} ml target.")
    }

    // ---- Food ----
    GlassCard {
        CardTitle("Food energy (estimates)")
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            StatTile("Average (logged days)", s.kcalAvg?.let { "${it.roundToInt()} kcal" } ?: "–", Modifier.weight(1f), accent = c.warning)
            StatTile("Days logged", "${s.kcalLogged}", Modifier.weight(1f), accent = c.primary)
        }
        BarChart(
            kcalValues,
            "Food energy per day; ${s.kcalLogged} days logged" +
                (s.kcalAvg?.let { ", average ${it.roundToInt()} kcal on logged days" } ?: ""),
            target = s.kcalGuide?.toDouble()
        )
        if (s.kcalGuide != null) Hint("Dashed line: your estimated guide of ${s.kcalGuide} kcal.")
        Hint("Days you did not log count as zero in the chart, not as days without food.")
    }

    // ---- Workouts ----
    GlassCard {
        CardTitle("Activity")
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            StatTile("Total", "${s.workoutTotal.roundToInt()} min", Modifier.weight(1f), accent = c.success)
            StatTile("Active days", "${s.activePercent}%", Modifier.weight(1f), accent = c.primary)
        }
        BarChart(
            workoutValues,
            "Workout minutes per day; ${s.workoutTotal.roundToInt()} minutes in total, active on ${s.activePercent}% of days"
        )
        if (s.age == null || s.age >= 18) {
            Hint("General adult guide: at least 150 minutes of moderate activity a week, if your health allows.")
        } else {
            Hint("General guide for under-18s: about 60 minutes of activity a day, mostly moderate.")
        }
    }

    // ---- Sleep ----
    GlassCard {
        CardTitle("Sleep")
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            StatTile("Average night", sleepAvgText, Modifier.weight(1f), accent = c.accent)
            StatTile("Nights logged", "${s.sleepLogged}", Modifier.weight(1f), accent = c.primary)
        }
        BarChart(
            sleepValues,
            "Hours of sleep per night; average $sleepAvgText over ${s.sleepLogged} logged nights",
            target = s.sleepLow.toDouble()
        )
        Hint("Dashed line: ${s.sleepLow} hours, the low end of the general guide for your age.")
    }

    // ---- Weight ----
    GlassCard {
        CardTitle("Weight") {
            if (s.weightChange != null) {
                Text(
                    weightChangeText(s.weightChange),
                    style = MaterialTheme.typography.labelLarge,
                    color = c.primary
                )
            }
        }
        val change = s.weightChange
        if (change == null) {
            Hint("Log your weight on at least two days in this period to see a trend.")
        } else {
            Text(
                when {
                    abs(change) < 0.05 -> "No change over this period"
                    change < 0 -> "Down ${"%.1f".format(-change)} kg over this period"
                    else -> "Up ${"%.1f".format(change)} kg over this period"
                },
                style = MaterialTheme.typography.bodyLarge,
                color = c.heading
            )
            LineChart(
                weightValues,
                "Weight readings from ${formatDate(a.weights.first().day)} to ${formatDate(a.weights.last().day)}; " +
                    "${"%.1f".format(a.weights.first().value)} kg to ${"%.1f".format(a.weights.last().value)} kg"
            )
            Hint("Day-to-day weight naturally moves up and down by about 1 kg (water, food, time of day).")
        }
    }
}
