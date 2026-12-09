package com.arclife.app.ui.backup

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.DateRange
import androidx.compose.material.icons.filled.Done
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.automirrored.filled.List
import androidx.compose.material.icons.filled.Refresh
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.arclife.app.data.backup.ParsedBackup
import com.arclife.app.domain.BackupRules
import com.arclife.app.domain.RestoreMode
import com.arclife.app.ui.AppViewModelProvider
import com.arclife.app.ui.common.ArcTopBar
import com.arclife.app.ui.common.CheckLine
import com.arclife.app.ui.common.ConfirmDialog
import com.arclife.app.ui.common.SmallNote
import com.arclife.app.ui.common.womensHealthAvailable
import com.arclife.app.ui.design.ArcButton
import com.arclife.app.ui.design.ArcButtonStyle
import com.arclife.app.ui.design.ArcScaffold
import com.arclife.app.ui.design.GlassCard
import com.arclife.app.ui.design.Hint
import com.arclife.app.ui.design.SkeletonCard
import com.arclife.app.ui.settings.SwitchRow
import com.arclife.app.ui.theme.Arc
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle

private val TABLE_LABELS = mapOf(
    "profile" to "Profile", "weight_entries" to "Weight entries", "food_entries" to "Food entries",
    "workout_entries" to "Workouts", "water_entries" to "Water entries", "sleep_entries" to "Sleep entries",
    "timetable_blocks" to "Timetable blocks", "calendar_events" to "Calendar events", "reminders" to "Reminders",
    "checklist_items" to "Checklist items", "checklist_checks" to "Checklist ticks",
    "period_entries" to "Periods (private)", "cycle_day_logs" to "Cycle day logs (private)",
    "saved_themes" to "Saved themes"
)

private fun formatMillis(ms: Long): String =
    if (ms <= 0L) "unknown date" else Instant.ofEpochMilli(ms).atZone(ZoneId.systemDefault())
        .format(DateTimeFormatter.ofLocalizedDateTime(FormatStyle.MEDIUM, FormatStyle.SHORT))


@Composable
fun BackupScreen(onBack: () -> Unit, vm: BackupViewModel = viewModel(factory = AppViewModelProvider.Factory)) {
    val state by vm.state.collectAsStateWithLifecycle()
    val settings by vm.settings.collectAsStateWithLifecycle()
    val profile by vm.profile.collectAsStateWithLifecycle()
    val cycleOption = womensHealthAvailable(profile)
    var includeCycle by remember { mutableStateOf(false) }
    var confirmReplace by remember { mutableStateOf(false) }
    val c = Arc.colors

    val createBackup = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri: Uri? ->
        if (uri != null) vm.exportTo(uri, includeCycle)
    }
    val createCsv = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("text/csv")) { uri: Uri? ->
        if (uri != null) vm.exportCsv(uri)
    }
    val openBackup = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri: Uri? ->
        if (uri != null) vm.readFile(uri)
    }
    val openFolder = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocumentTree()) { uri: Uri? ->
        if (uri != null) vm.chooseAutoFolder(uri)
    }

    ArcScaffold(topBar = { ArcTopBar("Backup & restore", onBack) }) { padding ->
        Column(
            Modifier
                .padding(padding)
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            GlassCard(highlight = true) {
                IconTitle(Icons.Default.Info, "Why back up?", c.primary)
                Text("All your data lives only on this phone. Uninstalling ARC LIFE, resetting or losing the phone deletes it.")
                Hint("Save a backup file regularly and keep a copy somewhere else (computer, cloud drive, email to yourself).")
            }

            if (state.busy) {
                SkeletonCard(lines = 2)
            }
            state.message?.let { msg ->
                GlassCard(Modifier.semantics { liveRegion = LiveRegionMode.Polite }) {
                    IconTitle(
                        if (state.isError) Icons.Default.Warning else Icons.Default.CheckCircle,
                        if (state.isError) "Problem" else "Done",
                        if (state.isError) c.danger else c.success
                    )
                    Text(msg, color = if (state.isError) c.danger else c.onBackground)
                    ArcButton("OK", onClick = vm::dismissMessage, style = ArcButtonStyle.GHOST, compact = true)
                }
            }

            BackupCard(Icons.Default.Done, "Save a backup file") {
                Text("Creates one .json file with your profile, logs, plans and reminders.")
                if (cycleOption) {
                    CheckLine("Include private cycle data", includeCycle, { includeCycle = it })
                    SmallNote("Off by default. Anyone who opens the file can read what's in it.")
                }
                ArcButton(
                    "Save backup…",
                    onClick = { createBackup.launch(BackupRules.manualFileName(LocalDate.now())) },
                    style = ArcButtonStyle.PRIMARY,
                    enabled = !state.busy,
                    modifier = Modifier.fillMaxWidth()
                )
            }

            BackupCard(Icons.Default.Refresh, "Restore from a backup") {
                Text("Pick an ARC LIFE backup file. You'll see what's inside before anything changes.")
                ArcButton(
                    "Choose backup file…",
                    onClick = { openBackup.launch(arrayOf("application/json", "text/plain", "application/octet-stream")) },
                    style = ArcButtonStyle.SECONDARY,
                    enabled = !state.busy,
                    modifier = Modifier.fillMaxWidth()
                )
                if (state.hasSafetyCopy) {
                    ArcButton(
                        "Undo last restore (use the copy saved before it)",
                        onClick = vm::readSafetyCopy,
                        style = ArcButtonStyle.GHOST,
                        enabled = !state.busy,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }

            BackupCard(Icons.AutoMirrored.Filled.List, "Spreadsheet export") {
                Text("A CSV file with one row per day: water, food energy, protein, activity, sleep and weight.")
                SmallNote("Cycle data is never included in this export.")
                ArcButton(
                    "Export daily summary (CSV)…",
                    onClick = { createCsv.launch(BackupRules.csvFileName(LocalDate.now())) },
                    style = ArcButtonStyle.SECONDARY,
                    enabled = !state.busy,
                    modifier = Modifier.fillMaxWidth()
                )
            }

            val s = settings
            if (s != null) {
                BackupCard(Icons.Default.DateRange, "Automatic backup") {
                    if (s.autoBackupUri == null) {
                        Text("Pick a folder (for example Documents, or a cloud-drive folder) and ARC LIFE will save a backup there automatically. The newest ${BackupRules.KEEP_AUTO_BACKUPS} copies are kept.")
                        ArcButton(
                            "Choose folder and turn on",
                            onClick = { openFolder.launch(null) },
                            style = ArcButtonStyle.PRIMARY,
                            modifier = Modifier.fillMaxWidth()
                        )
                    } else {
                        SwitchRow("Automatic backup", if (s.autoBackupWeekly) "Weekly" else "Daily", s.autoBackupEnabled) {
                            vm.setAutoEnabled(it)
                        }
                        SwitchRow("Back up weekly (off = daily)", null, s.autoBackupWeekly) { vm.setAutoWeekly(it) }
                        if (cycleOption) {
                            SwitchRow("Include private cycle data", null, s.autoBackupIncludeCycle) { vm.setAutoIncludeCycle(it) }
                        }
                        SmallNote(
                            if (s.lastAutoBackupAt > 0) "Last automatic backup: ${formatMillis(s.lastAutoBackupAt)}"
                            else "No automatic backup has finished yet."
                        )
                        s.lastAutoBackupError?.let { Text(it, color = c.danger) }
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            ArcButton(
                                "Back up now",
                                onClick = vm::backupNow,
                                style = ArcButtonStyle.SECONDARY,
                                enabled = s.autoBackupEnabled,
                                compact = true,
                                modifier = Modifier.weight(1f)
                            )
                            ArcButton(
                                "Change folder",
                                onClick = { openFolder.launch(null) },
                                style = ArcButtonStyle.SECONDARY,
                                compact = true,
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                }
            }
            Spacer(Modifier.height(24.dp))
        }
    }

    state.pending?.let { p ->
        RestorePreviewDialog(
            backup = p,
            onMerge = { vm.restorePending(RestoreMode.MERGE) },
            onReplace = { confirmReplace = true },
            onCancel = vm::cancelPending
        )
    }
    if (confirmReplace) {
        ConfirmDialog(
            title = "Replace your current data?",
            text = "Everything in the tables contained in this backup will be deleted and replaced. " +
                "A copy of your current data is saved first, so you can undo this from this screen.",
            confirmLabel = "Replace",
            onConfirm = {
                confirmReplace = false
                vm.restorePending(RestoreMode.REPLACE)
            },
            onDismiss = { confirmReplace = false }
        )
    }
}

/** Glass card whose title carries a small glowing icon badge. */
@Composable
private fun BackupCard(icon: ImageVector, title: String, content: @Composable ColumnScope.() -> Unit) {
    GlassCard {
        IconTitle(icon, title, Arc.colors.primary)
        content()
    }
}

@Composable
private fun IconTitle(icon: ImageVector, title: String, tint: Color) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(
            Modifier
                .size(36.dp)
                .clip(CircleShape)
                .background(tint.copy(alpha = 0.16f)),
            contentAlignment = Alignment.Center
        ) { Icon(icon, contentDescription = null, tint = tint, modifier = Modifier.size(20.dp)) }
        Spacer(Modifier.width(12.dp))
        Text(title, style = MaterialTheme.typography.titleMedium, color = Arc.colors.heading)
    }
}

@Composable
internal fun RestorePreviewDialog(backup: ParsedBackup, onMerge: () -> Unit, onReplace: () -> Unit, onCancel: () -> Unit) {
    val t = Arc.tokens
    AlertDialog(
        onDismissRequest = onCancel,
        shape = t.shape,
        containerColor = t.colors.surfaceHigh,
        titleContentColor = t.colors.heading,
        textContentColor = t.colors.onBackground,
        title = { Text("Restore this backup?") },
        text = {
            Column(
                Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Text("Made: ${formatMillis(backup.header.createdAt)}")
                Text(if (backup.header.includesCycleData) "Includes private cycle data" else "No cycle data")
                Column(
                    Modifier
                        .fillMaxWidth()
                        .clip(t.shapeSmall)
                        .background(t.glassFill)
                        .padding(10.dp),
                    verticalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    backup.counts.forEach { (table, n) -> SmallNote("${TABLE_LABELS[table] ?: table}: $n") }
                }
                Spacer(Modifier.height(8.dp))
                Hint(RestoreMode.MERGE.label)
                ArcButton("Merge", onClick = onMerge, style = ArcButtonStyle.PRIMARY, modifier = Modifier.fillMaxWidth())
                Spacer(Modifier.height(4.dp))
                Hint(RestoreMode.REPLACE.label)
                ArcButton("Replace…", onClick = onReplace, style = ArcButtonStyle.DANGER, modifier = Modifier.fillMaxWidth())
            }
        },
        confirmButton = {},
        dismissButton = { TextButton(onClick = onCancel) { Text("Cancel", color = t.colors.muted) } }
    )
}
