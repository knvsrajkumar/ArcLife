package com.arclife.app.ui.planner

import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.arclife.app.data.db.TimetableBlockEntity
import com.arclife.app.domain.DayMask
import com.arclife.app.ui.AppViewModelProvider
import com.arclife.app.ui.common.ArcTopBar
import com.arclife.app.ui.common.BottomBarSpacer
import com.arclife.app.ui.common.ConfirmDialog
import com.arclife.app.ui.common.PickerButtonField
import com.arclife.app.ui.common.TextInput
import com.arclife.app.ui.common.formatMinutes
import com.arclife.app.ui.common.showTimePicker
import com.arclife.app.ui.design.ArcChip
import com.arclife.app.ui.design.ArcFab
import com.arclife.app.ui.design.ArcScaffold
import com.arclife.app.ui.design.EmptyState
import com.arclife.app.ui.design.GlassCard
import com.arclife.app.ui.design.Hint
import com.arclife.app.ui.design.LocalBottomBarSpace
import com.arclife.app.ui.design.ProgressBar
import com.arclife.app.ui.design.SectionHeader
import com.arclife.app.ui.design.arcClickable
import com.arclife.app.ui.design.glow
import com.arclife.app.ui.theme.Arc
import kotlinx.coroutines.delay
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.LocalTime

private fun minuteOfDay(): Int = LocalTime.now().let { it.hour * 60 + it.minute }

private fun dayName(dow: Int): String =
    DayOfWeek.of(dow).name.lowercase().replaceFirstChar { it.uppercase() }

private fun durationText(minutes: Int): String = when {
    minutes < 60 -> "$minutes min"
    minutes % 60 == 0 -> "${minutes / 60} h"
    else -> "${minutes / 60} h ${minutes % 60} min"
}

@Composable
fun TimetableScreen(onBack: () -> Unit, vm: TimetableViewModel = viewModel(factory = AppViewModelProvider.Factory)) {
    val blocks by vm.blocks.collectAsStateWithLifecycle()
    val selected by vm.selectedDay.collectAsStateWithLifecycle()
    var editing by remember { mutableStateOf<TimetableBlockEntity?>(null) }
    var showAdd by remember { mutableStateOf(false) }
    var pendingDelete by remember { mutableStateOf<TimetableBlockEntity?>(null) }
    val todayDow = LocalDate.now().dayOfWeek.value
    // Refresh the clock every 30 s so the "now" highlight moves along on its own.
    val nowMinute by produceState(minuteOfDay()) {
        while (true) {
            delay(30_000)
            value = minuteOfDay()
        }
    }
    val dayBlocks = remember(blocks, selected) { blocks.filter { it.dayOfWeek == selected }.sortedBy { it.startMinutes } }
    val todayBlocks = remember(blocks, todayDow) { blocks.filter { it.dayOfWeek == todayDow }.sortedBy { it.startMinutes } }
    val current = todayBlocks.firstOrNull { nowMinute >= it.startMinutes && nowMinute < it.endMinutes }
    val next = todayBlocks.firstOrNull { it.startMinutes > nowMinute }
    val addBlock = { editing = null; showAdd = true }

    ArcScaffold(
        topBar = { ArcTopBar("Weekly timetable", onBack) },
        floatingActionButton = {
            ArcFab("Add block", Icons.Default.Add, addBlock, Modifier.padding(bottom = LocalBottomBarSpace.current))
        }
    ) { padding ->
        Column(
            Modifier
                .padding(padding)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            if (todayBlocks.isNotEmpty()) {
                NowNextHero(current = current, next = next, nowMinute = nowMinute)
            }

            Row(
                Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                DayOfWeek.entries.forEach { d ->
                    ArcChip(
                        text = DayMask.shortName(d) + if (d.value == todayDow) " •" else "",
                        selected = selected == d.value,
                        onClick = { vm.selectDay(d.value) },
                        modifier = Modifier.heightIn(min = 48.dp)
                    )
                }
            }

            SectionHeader(if (selected == todayDow) "Today · ${dayName(selected)}" else dayName(selected))

            if (dayBlocks.isEmpty()) {
                GlassCard {
                    EmptyState(
                        title = "Nothing planned",
                        message = "Nothing planned for ${dayName(selected)}. Add study, work, gym or any routine block.",
                        actionLabel = "Add block",
                        onAction = addBlock
                    )
                }
            }
            dayBlocks.forEach { b ->
                val isNow = b.dayOfWeek == todayDow && nowMinute >= b.startMinutes && nowMinute < b.endMinutes
                val isPast = b.dayOfWeek == todayDow && nowMinute >= b.endMinutes
                TimelineBlock(
                    block = b,
                    isNow = isNow,
                    isPast = isPast,
                    onOpen = { editing = b; showAdd = true },
                    onDelete = { pendingDelete = b }
                )
            }
            BottomBarSpacer()
            Spacer(Modifier.height(72.dp))
        }
    }

    if (showAdd) {
        BlockDialog(
            editing = editing,
            initialDay = selected,
            onDismiss = { showAdd = false },
            onSave = { title, note, start, end, days -> vm.save(editing, title, note, start, end, days) },
            onSaved = { showAdd = false }
        )
    }
    pendingDelete?.let { b ->
        ConfirmDialog(
            title = "Delete \"${b.title}\"?",
            text = "Only this block on ${DayMask.shortName(DayOfWeek.of(b.dayOfWeek))} is removed.",
            confirmLabel = "Delete",
            onConfirm = { vm.delete(b.id); pendingDelete = null },
            onDismiss = { pendingDelete = null }
        )
    }
}

/** Hero card for today: what is running now (with progress) and what comes next. */
@Composable
private fun NowNextHero(current: TimetableBlockEntity?, next: TimetableBlockEntity?, nowMinute: Int) {
    val c = Arc.colors
    GlassCard(highlight = current != null) {
        Text(
            "TODAY",
            style = MaterialTheme.typography.labelMedium,
            color = c.primary,
            modifier = Modifier.semantics { heading() }
        )
        if (current != null) {
            val total = (current.endMinutes - current.startMinutes).coerceAtLeast(1)
            val elapsed = (nowMinute - current.startMinutes).coerceIn(0, total)
            val left = current.endMinutes - nowMinute
            Row(verticalAlignment = Alignment.CenterVertically) {
                LiveDot()
                Spacer(Modifier.width(8.dp))
                Text("Now", style = MaterialTheme.typography.labelLarge, color = c.accent)
            }
            Text(
                current.title,
                style = MaterialTheme.typography.headlineSmall,
                color = c.heading,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                "${formatMinutes(current.startMinutes)} – ${formatMinutes(current.endMinutes)} · ${durationText(left)} left",
                style = MaterialTheme.typography.bodyMedium,
                color = c.onBackground
            )
            ProgressBar(
                progress = elapsed.toFloat() / total,
                description = "${current.title}: ${(elapsed * 100) / total} percent done, ${durationText(left)} left"
            )
        } else {
            Text("Free right now", style = MaterialTheme.typography.titleLarge, color = c.heading)
        }
        if (next != null) {
            Row(
                Modifier
                    .fillMaxWidth()
                    .padding(top = 4.dp)
                    .clip(Arc.tokens.shapeSmall)
                    .background(Arc.tokens.glassFillHigh)
                    .padding(horizontal = 12.dp, vertical = 10.dp)
                    .semantics(mergeDescendants = true) { },
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(Modifier.weight(1f)) {
                    Text("Next", style = MaterialTheme.typography.labelMedium, color = c.muted)
                    Text(next.title, style = MaterialTheme.typography.titleMedium, color = c.heading, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
                Column(horizontalAlignment = Alignment.End) {
                    Text(formatMinutes(next.startMinutes), style = MaterialTheme.typography.labelLarge, color = c.primary)
                    Text("in ${durationText(next.startMinutes - nowMinute)}", style = MaterialTheme.typography.labelSmall, color = c.muted)
                }
            }
        } else {
            Hint(if (current != null) "Last block of the day." else "No more blocks today.")
        }
    }
}

@Composable
private fun LiveDot() {
    val c = Arc.colors
    Box(
        Modifier
            .size(10.dp)
            .glow(c.accent, Arc.tokens.glow, 5.dp, 6.dp)
            .clip(CircleShape)
            .background(c.accent)
    )
}

/** One block on the day's timeline: times on the left, a glowing rail, then the glass card. */
@Composable
private fun TimelineBlock(
    block: TimetableBlockEntity,
    isNow: Boolean,
    isPast: Boolean,
    onOpen: () -> Unit,
    onDelete: () -> Unit
) {
    val t = Arc.tokens
    val c = t.colors
    Row(Modifier.fillMaxWidth().height(IntrinsicSize.Min)) {
        Column(
            Modifier.widthIn(min = 64.dp).padding(top = 14.dp, end = 8.dp),
            horizontalAlignment = Alignment.End
        ) {
            Text(
                formatMinutes(block.startMinutes),
                style = MaterialTheme.typography.labelLarge,
                color = if (isNow) c.primary else c.onBackground,
                textAlign = TextAlign.End
            )
            Text(
                formatMinutes(block.endMinutes),
                style = MaterialTheme.typography.labelSmall,
                color = c.muted,
                textAlign = TextAlign.End
            )
        }
        Box(
            Modifier
                .fillMaxHeight()
                .padding(vertical = 4.dp)
                .width(4.dp)
                .then(if (isNow) Modifier.glow(c.primary, t.glow, 2.dp, 6.dp) else Modifier)
                .clip(RoundedCornerShape(2.dp))
                .then(
                    if (isNow) Modifier.background(t.primaryGradient)
                    else Modifier.background(c.outline.copy(alpha = if (isPast) 0.3f else 0.7f))
                )
        )
        Spacer(Modifier.width(10.dp))
        GlassCard(
            modifier = Modifier.weight(1f),
            onClick = onOpen,
            onClickLabel = "Edit ${block.title}",
            highlight = isNow,
            contentPadding = 12.dp
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    if (isNow) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            LiveDot()
                            Spacer(Modifier.width(6.dp))
                            Text("Now", style = MaterialTheme.typography.labelMedium, color = c.accent)
                        }
                    }
                    Text(
                        block.title,
                        style = MaterialTheme.typography.titleMedium,
                        color = if (isPast) c.muted else c.heading
                    )
                    Text(
                        durationText(block.endMinutes - block.startMinutes),
                        style = MaterialTheme.typography.labelMedium,
                        color = c.muted
                    )
                    if (block.note.isNotBlank()) Hint(block.note)
                }
                Box(
                    Modifier
                        .size(48.dp)
                        .arcClickable(onClick = onDelete, corner = 24.dp, onClickLabel = "Delete ${block.title}"),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(Icons.Default.Delete, contentDescription = "Delete ${block.title}", tint = c.muted)
                }
            }
        }
    }
}

@Composable
private fun BlockDialog(
    editing: TimetableBlockEntity?,
    initialDay: Int,
    onDismiss: () -> Unit,
    onSave: (String, String, Int, Int, Set<Int>) -> String?,
    onSaved: () -> Unit
) {
    val context = LocalContext.current
    val t = Arc.tokens
    var title by remember { mutableStateOf(editing?.title ?: "") }
    var note by remember { mutableStateOf(editing?.note ?: "") }
    var start by remember { mutableStateOf(editing?.startMinutes ?: (9 * 60)) }
    var end by remember { mutableStateOf(editing?.endMinutes ?: (10 * 60)) }
    var days by remember { mutableStateOf(setOf(editing?.dayOfWeek ?: initialDay)) }
    var error by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        shape = t.shape,
        containerColor = t.colors.surfaceHigh,
        titleContentColor = t.colors.heading,
        textContentColor = t.colors.onBackground,
        title = { Text(if (editing == null) "Add block" else "Edit block") },
        text = {
            Column(
                Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                TextInput("Title (e.g. Study, Gym, Office)", title, { title = it; error = null })
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    PickerButtonField("Start", formatMinutes(start), {
                        showTimePicker(context, start) { start = it; error = null }
                    }, Modifier.weight(1f))
                    PickerButtonField("End", formatMinutes(end), {
                        showTimePicker(context, end) { end = it; error = null }
                    }, Modifier.weight(1f))
                }
                if (editing == null) {
                    Text("Repeat on", style = MaterialTheme.typography.labelLarge, color = t.colors.heading)
                    DayChips(days) { d ->
                        days = if (d in days) days - d else days + d
                        error = null
                    }
                }
                TextInput("Note (optional)", note, { note = it })
                error?.let { Text(it, color = t.colors.danger, style = MaterialTheme.typography.bodyMedium) }
            }
        },
        confirmButton = {
            TextButton(onClick = {
                val result = onSave(title, note, start, end, days)
                if (result == null) onSaved() else error = result
            }) { Text("Save", color = t.colors.primary) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel", color = t.colors.muted) } }
    )
}

/** Seven toggle chips (Mon..Sun) in two rows so they fit inside a dialog. */
@Composable
fun DayChips(selected: Set<Int>, onToggle: (Int) -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        listOf(DayOfWeek.entries.take(4), DayOfWeek.entries.drop(4)).forEach { row ->
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                row.forEach { d ->
                    ArcChip(
                        text = DayMask.shortName(d),
                        selected = d.value in selected,
                        onClick = { onToggle(d.value) },
                        modifier = Modifier.heightIn(min = 48.dp)
                    )
                }
            }
        }
    }
}
