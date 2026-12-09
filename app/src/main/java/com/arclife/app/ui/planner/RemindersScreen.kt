package com.arclife.app.ui.planner

import android.Manifest
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.ShoppingCart
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.arclife.app.data.alarm.Notifier
import com.arclife.app.data.alarm.spec
import com.arclife.app.data.db.ReminderEntity
import com.arclife.app.domain.DayMask
import com.arclife.app.domain.ReminderKind
import com.arclife.app.domain.ReminderRules
import com.arclife.app.domain.ReminderSpec
import com.arclife.app.ui.AppViewModelProvider
import com.arclife.app.ui.common.ArcTopBar
import com.arclife.app.ui.common.ChoiceDropdown
import com.arclife.app.ui.common.ConfirmDialog
import com.arclife.app.ui.common.InfoCard
import com.arclife.app.ui.common.PickerButtonField
import com.arclife.app.ui.common.SmallNote
import com.arclife.app.ui.common.TextInput
import com.arclife.app.ui.common.formatDate
import com.arclife.app.ui.common.formatMinutes
import com.arclife.app.ui.common.showDatePicker
import com.arclife.app.ui.common.showTimePicker
import com.arclife.app.ui.design.ArcButton
import com.arclife.app.ui.design.ArcButtonStyle
import com.arclife.app.ui.design.ArcFab
import com.arclife.app.ui.design.ArcScaffold
import com.arclife.app.ui.design.EmptyState
import com.arclife.app.ui.design.GlassCard
import com.arclife.app.ui.design.Hint
import com.arclife.app.ui.design.StatTile
import com.arclife.app.ui.design.arcClickable
import com.arclife.app.ui.design.glow
import com.arclife.app.ui.theme.Arc
import java.time.DayOfWeek
import java.time.LocalDate

private enum class RepeatMode(val label: String) {
    DAILY("Every day"), WEEKDAYS("Weekdays"), WEEKEND("Weekends"), CUSTOM("Choose days"), ONCE("One time")
}

private val INTERVAL_OPTIONS = listOf(0, 30, 60, 90, 120, 180, 240)
private fun intervalLabel(m: Int) = when {
    m == 0 -> "Don't repeat during the day"
    m < 60 -> "Every $m minutes"
    m % 60 == 0 -> "Every ${m / 60} hour(s)"
    else -> "Every ${m / 60} h ${m % 60} min"
}

fun describeReminder(r: ReminderEntity): String {
    val time = if (r.intervalMinutes > 0 && r.endMinutes != null) {
        "${formatMinutes(r.timeMinutes)}–${formatMinutes(r.endMinutes)}, ${intervalLabel(r.intervalMinutes).lowercase()}"
    } else formatMinutes(r.timeMinutes)
    val days = r.onceEpochDay?.let { "on ${formatDate(it)}" } ?: DayMask.describe(r.daysMask)
    return "$time · $days"
}

@Composable
fun RemindersScreen(onBack: () -> Unit, vm: RemindersViewModel = viewModel(factory = AppViewModelProvider.Factory)) {
    val context = LocalContext.current
    val reminders by vm.reminders.collectAsStateWithLifecycle()
    var canNotify by remember { mutableStateOf(Notifier.canPost(context)) }
    var canExact by remember { mutableStateOf(vm.canScheduleExact()) }
    var editing by remember { mutableStateOf<ReminderEntity?>(null) }
    var showEditor by remember { mutableStateOf(false) }
    var pendingDelete by remember { mutableStateOf<ReminderEntity?>(null) }
    var askedPermission by remember { mutableStateOf(false) }

    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) {
        canNotify = Notifier.canPost(context)
        canExact = vm.canScheduleExact()
    }
    val permissionLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {
        canNotify = Notifier.canPost(context)
    }

    val addReminder = {
        editing = null
        showEditor = true
        if (!canNotify && !askedPermission && Build.VERSION.SDK_INT >= 33) {
            askedPermission = true
            permissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
    }
    val activeCount = remember(reminders) { reminders.count { it.enabled } }
    val c = Arc.colors

    ArcScaffold(
        topBar = { ArcTopBar("Reminders", onBack) },
        floatingActionButton = { ArcFab("Add reminder", Icons.Default.Add, addReminder) }
    ) { padding ->
        Column(
            Modifier
                .padding(padding)
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            if (reminders.isNotEmpty()) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    StatTile("Active", "$activeCount", Modifier.weight(1f), icon = Icons.Default.Notifications, accent = c.primary)
                    StatTile("Paused", "${reminders.size - activeCount}", Modifier.weight(1f), icon = Icons.Default.Close, accent = c.muted)
                }
            }
            if (!canNotify) {
                InfoCard("Notifications are off") {
                    Text("ARC LIFE needs permission to show reminder notifications.", style = MaterialTheme.typography.bodyMedium)
                    ArcButton("Allow notifications", onClick = {
                        // First tap asks; if Android won't show the prompt again, open app settings.
                        if (Build.VERSION.SDK_INT >= 33 && !askedPermission) {
                            askedPermission = true
                            permissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                        } else {
                            context.startActivity(
                                Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS)
                                    .putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
                            )
                        }
                    }, compact = true)
                }
            }
            if (!canExact && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                InfoCard("Reminders may be a little late") {
                    Text("Allow \"Alarms & reminders\" so ARC LIFE can notify you at the exact minute.", style = MaterialTheme.typography.bodyMedium)
                    ArcButton("Open setting", onClick = {
                        context.startActivity(
                            Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM, Uri.parse("package:" + context.packageName))
                        )
                    }, style = ArcButtonStyle.SECONDARY, compact = true)
                }
            }
            if (reminders.isEmpty()) {
                GlassCard {
                    EmptyState(
                        title = "No reminders yet",
                        message = "Add one for water, medicine, workouts, meals or bedtime.",
                        actionLabel = "Add reminder",
                        onAction = addReminder
                    )
                }
            }
            reminders.forEach { r ->
                ReminderCard(
                    r = r,
                    onOpen = { editing = r; showEditor = true },
                    onToggle = { vm.setEnabled(r, it) },
                    onDelete = { pendingDelete = r }
                )
            }
            Hint("Reminders are local notifications. Nothing is sent off your phone.")
            Spacer(Modifier.height(88.dp))
        }
    }

    if (showEditor) {
        ReminderDialog(
            editing = editing,
            newId = vm::newId,
            onDismiss = { showEditor = false },
            onSave = { vm.save(it); showEditor = false }
        )
    }
    pendingDelete?.let { r ->
        ConfirmDialog(
            title = "Delete \"${r.title}\"?",
            text = "This reminder will stop and be removed.",
            confirmLabel = "Delete",
            onConfirm = { vm.delete(r.id); pendingDelete = null },
            onDismiss = { pendingDelete = null }
        )
    }
}

private fun kindIcon(kind: ReminderKind): ImageVector = when (kind) {
    ReminderKind.MEDICINE -> Icons.Default.Favorite
    ReminderKind.WORKOUT -> Icons.Default.PlayArrow
    ReminderKind.SLEEP -> Icons.Default.Star
    ReminderKind.MEAL -> Icons.Default.ShoppingCart
    ReminderKind.WATER -> Icons.Default.Refresh
    ReminderKind.CUSTOM -> Icons.Default.Notifications
}

/**
 * One reminder: an icon orb that glows while the reminder is on, a big time read-out and a
 * status pill. Paused reminders fade back so the on/off state is visible at a glance.
 */
@Composable
private fun ReminderCard(r: ReminderEntity, onOpen: () -> Unit, onToggle: (Boolean) -> Unit, onDelete: () -> Unit) {
    val t = Arc.tokens
    val c = t.colors
    val kind = ReminderKind.from(r.kind)
    val passed = r.enabled && r.onceEpochDay != null &&
        ReminderRules.nextTrigger(java.time.LocalDateTime.now(), r.spec()) == null
    GlassCard(onClick = onOpen, onClickLabel = "Edit ${r.title}", highlight = r.enabled && !passed, contentPadding = 14.dp) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                Modifier
                    .size(44.dp)
                    .then(if (r.enabled) Modifier.glow(c.primary, t.glow * 0.7f, 22.dp, 8.dp) else Modifier)
                    .clip(CircleShape)
                    .then(
                        if (r.enabled) Modifier.background(t.primaryGradient)
                        else Modifier.background(c.muted.copy(alpha = 0.18f))
                    ),
                contentAlignment = Alignment.Center
            ) {
                Icon(kindIcon(kind), contentDescription = null, tint = if (r.enabled) c.onPrimary else c.muted, modifier = Modifier.size(22.dp))
            }
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f).alpha(if (r.enabled) 1f else 0.6f)) {
                Text(r.title, style = MaterialTheme.typography.titleMedium, color = c.heading, maxLines = 2, overflow = TextOverflow.Ellipsis)
                Text(
                    formatMinutes(r.timeMinutes),
                    style = MaterialTheme.typography.headlineSmall,
                    color = if (r.enabled) c.primary else c.muted
                )
            }
            Switch(
                checked = r.enabled,
                onCheckedChange = onToggle,
                modifier = Modifier.semantics {
                    contentDescription = "${r.title} reminder"
                    stateDescription = if (r.enabled) "On" else "Paused"
                },
                colors = SwitchDefaults.colors(
                    checkedThumbColor = c.onPrimary,
                    checkedTrackColor = c.primary,
                    checkedBorderColor = c.primary,
                    uncheckedThumbColor = c.muted,
                    uncheckedTrackColor = t.glassFillHigh,
                    uncheckedBorderColor = c.outline
                )
            )
        }
        Column(Modifier.alpha(if (r.enabled) 1f else 0.6f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(describeReminder(r), style = MaterialTheme.typography.bodyMedium, color = c.onBackground)
            Hint(kind.label + if (r.message.isNotBlank()) " · ${r.message}" else "")
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
            StatusPill(
                text = when {
                    passed -> "Time passed"
                    r.enabled -> "On"
                    else -> "Paused"
                },
                active = r.enabled && !passed,
                warn = passed
            )
            Spacer(Modifier.weight(1f))
            Box(
                Modifier.size(48.dp).arcClickable(onClick = onDelete, corner = 24.dp, onClickLabel = "Delete ${r.title}"),
                contentAlignment = Alignment.Center
            ) { Icon(Icons.Default.Delete, contentDescription = "Delete ${r.title}", tint = c.muted) }
        }
    }
}

@Composable
private fun StatusPill(text: String, active: Boolean, warn: Boolean) {
    val t = Arc.tokens
    val c = t.colors
    val tint = when {
        warn -> c.warning
        active -> c.success
        else -> c.muted
    }
    Row(
        Modifier
            .clip(t.pill)
            .background(tint.copy(alpha = 0.16f))
            .padding(horizontal = 10.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            Modifier
                .size(8.dp)
                .then(if (active) Modifier.glow(tint, t.glow, 4.dp, 4.dp) else Modifier)
                .clip(CircleShape)
                .background(tint)
        )
        Spacer(Modifier.width(6.dp))
        Text(text, style = MaterialTheme.typography.labelMedium, color = tint)
    }
}

private fun modeFor(r: ReminderEntity?): RepeatMode = when {
    r == null -> RepeatMode.DAILY
    r.onceEpochDay != null -> RepeatMode.ONCE
    r.daysMask == DayMask.ALL -> RepeatMode.DAILY
    r.daysMask == DayMask.WEEKDAYS -> RepeatMode.WEEKDAYS
    r.daysMask == DayMask.WEEKEND -> RepeatMode.WEEKEND
    else -> RepeatMode.CUSTOM
}

private fun maskToDays(mask: Int): Set<Int> = DayOfWeek.entries.filter { DayMask.has(mask, it) }.map { it.value }.toSet()
private fun daysToMask(days: Set<Int>): Int = days.fold(0) { acc, d -> acc or DayMask.bit(DayOfWeek.of(d)) }

@Composable
private fun ReminderDialog(
    editing: ReminderEntity?,
    newId: () -> String,
    onDismiss: () -> Unit,
    onSave: (ReminderEntity) -> Unit
) {
    val context = LocalContext.current
    var kind by remember { mutableStateOf(ReminderKind.from(editing?.kind)) }
    var title by remember { mutableStateOf(editing?.title ?: ReminderKind.CUSTOM.label) }
    var message by remember { mutableStateOf(editing?.message ?: "") }
    var time by remember { mutableStateOf(editing?.timeMinutes ?: (9 * 60)) }
    var mode by remember { mutableStateOf(modeFor(editing)) }
    var customDays by remember { mutableStateOf(maskToDays(editing?.daysMask ?: DayMask.ALL)) }
    var onceDay by remember { mutableStateOf(editing?.onceEpochDay ?: LocalDate.now().toEpochDay()) }
    var interval by remember { mutableStateOf(editing?.intervalMinutes ?: 0) }
    var endTime by remember { mutableStateOf(editing?.endMinutes ?: (21 * 60)) }
    var error by remember { mutableStateOf<String?>(null) }
    val t = Arc.tokens

    AlertDialog(
        onDismissRequest = onDismiss,
        shape = t.shape,
        containerColor = t.colors.surfaceHigh,
        titleContentColor = t.colors.heading,
        textContentColor = t.colors.onBackground,
        title = { Text(if (editing == null) "Add reminder" else "Edit reminder") },
        text = {
            Column(
                Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                ChoiceDropdown("Type", kind.label, ReminderKind.entries.toList(), { it.label }, { k ->
                    // Replace the title only if the user hasn't typed their own.
                    if (title.isBlank() || ReminderKind.entries.any { it.label == title }) title = k.label
                    kind = k
                    if (k == ReminderKind.WATER && editing == null) {
                        interval = 120; time = 8 * 60; endTime = 20 * 60
                    }
                })
                TextInput("Title", title, { title = it; error = null })
                TextInput("Message (optional)", message, { message = it })
                ChoiceDropdown("Repeat", mode.label, RepeatMode.entries.toList(), { it.label }, { mode = it; error = null })
                if (mode == RepeatMode.CUSTOM) {
                    DayChips(customDays) { d -> customDays = if (d in customDays) customDays - d else customDays + d }
                }
                if (mode == RepeatMode.ONCE) {
                    PickerButtonField("Date", formatDate(onceDay), {
                        showDatePicker(context, onceDay, allowFuture = true) { onceDay = it }
                    })
                }
                PickerButtonField(if (interval > 0 && mode != RepeatMode.ONCE) "From" else "Time", formatMinutes(time), {
                    showTimePicker(context, time) { time = it; error = null }
                })
                if (mode != RepeatMode.ONCE) {
                    ChoiceDropdown("Repeat during the day", intervalLabel(interval), INTERVAL_OPTIONS, { intervalLabel(it) }, {
                        interval = it; error = null
                    })
                    if (interval > 0) {
                        PickerButtonField("Until", formatMinutes(endTime), {
                            showTimePicker(context, endTime) { endTime = it; error = null }
                        })
                    }
                }
                if (kind == ReminderKind.WATER) {
                    SmallNote("Water reminders stay quiet once you reach today's water target.")
                }
                if (kind == ReminderKind.MEDICINE) {
                    SmallNote("A reminder aid only. Always follow your doctor's or pharmacist's instructions.")
                }
                error?.let { Text(it, color = t.colors.danger, style = MaterialTheme.typography.labelLarge) }
            }
        },
        confirmButton = {
            TextButton(onClick = {
                val mask = when (mode) {
                    RepeatMode.DAILY -> DayMask.ALL
                    RepeatMode.WEEKDAYS -> DayMask.WEEKDAYS
                    RepeatMode.WEEKEND -> DayMask.WEEKEND
                    RepeatMode.CUSTOM -> daysToMask(customDays)
                    RepeatMode.ONCE -> DayMask.NONE
                }
                val once = if (mode == RepeatMode.ONCE) onceDay else null
                val iv = if (mode == RepeatMode.ONCE) 0 else interval
                val spec = ReminderSpec(time, mask, once, iv, if (iv > 0) endTime else null)
                error = when {
                    title.isBlank() -> "Enter a title"
                    else -> ReminderRules.validate(spec)
                }
                if (error == null && ReminderRules.nextTrigger(java.time.LocalDateTime.now(), spec) == null) {
                    error = "That time has already passed"
                }
                if (error == null) {
                    onSave(
                        ReminderEntity(
                            id = editing?.id ?: newId(),
                            title = title.trim(),
                            message = message.trim(),
                            kind = kind.name,
                            timeMinutes = spec.timeMinutes,
                            daysMask = spec.daysMask,
                            onceEpochDay = spec.onceEpochDay,
                            intervalMinutes = spec.intervalMinutes,
                            endMinutes = spec.endMinutes,
                            enabled = true,
                            createdAt = editing?.createdAt ?: System.currentTimeMillis()
                        )
                    )
                }
            }) { Text("Save", color = t.colors.primary) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel", color = t.colors.muted) } }
    )
}
