package com.arclife.app.ui.planner

import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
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
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.arclife.app.data.db.ChecklistItemEntity
import com.arclife.app.data.repo.PlannerRepository
import com.arclife.app.domain.ChecklistRules
import com.arclife.app.ui.AppViewModelProvider
import com.arclife.app.ui.common.ArcTopBar
import com.arclife.app.ui.common.CheckLine
import com.arclife.app.ui.common.ConfirmDialog
import com.arclife.app.ui.common.DaySelector
import com.arclife.app.ui.common.SmallNote
import com.arclife.app.ui.common.TextInput
import com.arclife.app.ui.design.ArcFab
import com.arclife.app.ui.design.ArcScaffold
import com.arclife.app.ui.design.CardTitle
import com.arclife.app.ui.design.EmptyState
import com.arclife.app.ui.design.GlassCard
import com.arclife.app.ui.design.Hint
import com.arclife.app.ui.design.ProgressRing
import com.arclife.app.ui.design.arcClickable
import com.arclife.app.ui.design.glow
import com.arclife.app.ui.theme.Arc
import java.time.LocalDate

@Composable
fun ChecklistScreen(onBack: () -> Unit, vm: ChecklistViewModel = viewModel(factory = AppViewModelProvider.Factory)) {
    val day by vm.day.collectAsStateWithLifecycle()
    val items by vm.items.collectAsStateWithLifecycle()
    val dailyChecks by vm.dailyChecks.collectAsStateWithLifecycle()
    val oneOffChecks by vm.oneOffChecks.collectAsStateWithLifecycle()
    var showAdd by remember { mutableStateOf(false) }
    var renaming by remember { mutableStateOf<ChecklistItemEntity?>(null) }
    var pendingDelete by remember { mutableStateOf<ChecklistItemEntity?>(null) }
    val today = LocalDate.now().toEpochDay()

    val oneOffDone = remember(oneOffChecks) { oneOffChecks.map { it.itemId }.toSet() }
    val dailyByItem = remember(dailyChecks) { dailyChecks.groupBy({ it.itemId }, { it.epochDay }) }
    val streaks = remember(dailyByItem, today) {
        dailyByItem.mapValues { (_, days) -> ChecklistRules.streak(days.toSet(), today) }
    }
    val dailyItems = remember(items) { items.filter { it.daily } }
    val grouped = remember(items) { items.groupBy { it.listName } }

    fun isChecked(item: ChecklistItemEntity): Boolean =
        if (item.daily) dailyByItem[item.id]?.contains(day) == true else item.id in oneOffDone

    ArcScaffold(
        topBar = { ArcTopBar("Checklists", onBack) },
        floatingActionButton = { ArcFab("Add item", Icons.Default.Add, { showAdd = true }) }
    ) { padding ->
        Column(
            Modifier
                .padding(padding)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            DaySelector(day, vm::setDay)
            if (dailyItems.isNotEmpty()) {
                val done = dailyItems.count { isChecked(it) }
                CompletionHero(done = done, total = dailyItems.size, isToday = day == today)
            }
            if (items.isEmpty()) {
                GlassCard {
                    EmptyState(
                        title = "No checklist items yet",
                        message = "Add daily habits (e.g. stretch, read 10 pages) or one-off to-dos.",
                        actionLabel = "Add item",
                        onAction = { showAdd = true }
                    )
                }
            }
            grouped.forEach { (list, listItems) ->
                val listDone = listItems.count { isChecked(it) }
                GlassCard {
                    CardTitle(list) {
                        Text(
                            "$listDone / ${listItems.size}",
                            style = MaterialTheme.typography.labelLarge,
                            color = if (listDone == listItems.size) Arc.colors.success else Arc.colors.muted
                        )
                    }
                    listItems.forEach { item ->
                        val checked = isChecked(item)
                        val streak = if (item.daily) streaks[item.id] ?: 0 else 0
                        ChecklistRow(
                            item = item,
                            checked = checked,
                            subtitle = when {
                                !item.daily -> "To-do"
                                streak > 0 -> "Daily · streak $streak day(s)"
                                else -> "Daily"
                            },
                            onToggle = { vm.setChecked(item, !checked) },
                            onRename = { renaming = item },
                            onDelete = { pendingDelete = item }
                        )
                    }
                }
            }
            Spacer(Modifier.height(88.dp))
        }
    }

    if (showAdd) {
        AddItemDialog(
            existingLists = items.map { it.listName }.distinct(),
            onDismiss = { showAdd = false },
            onSave = { list, title, daily -> vm.add(list, title, daily); showAdd = false }
        )
    }
    renaming?.let { item ->
        RenameDialog(
            current = item.title,
            onDismiss = { renaming = null },
            onSave = { vm.rename(item, it); renaming = null }
        )
    }
    pendingDelete?.let { item ->
        ConfirmDialog(
            title = "Delete \"${item.title}\"?",
            text = "Its history and streak will be removed too.",
            confirmLabel = "Delete",
            onConfirm = { vm.delete(item.id); pendingDelete = null },
            onDismiss = { pendingDelete = null }
        )
    }
}

/** Hero: glowing ring of the day's daily-habit completion. */
@Composable
private fun CompletionHero(done: Int, total: Int, isToday: Boolean) {
    val c = Arc.colors
    val progress = ChecklistRules.completion(done, total)
    val allDone = total > 0 && done >= total
    GlassCard(highlight = allDone) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            ProgressRing(
                progress = progress,
                size = 96.dp,
                center = "${(progress * 100).toInt()}%",
                description = "Daily habits: $done of $total done",
                color = if (allDone) c.success else c.primary
            )
            Spacer(Modifier.width(16.dp))
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    if (isToday) "Today's habits" else "Daily habits",
                    style = MaterialTheme.typography.labelLarge,
                    color = c.primary
                )
                Text("$done of $total done", style = MaterialTheme.typography.titleLarge, color = c.heading)
                Hint(
                    when {
                        allDone -> "Everything ticked. Nice work."
                        total - done == 1 -> "1 habit to go."
                        else -> "${total - done} habits to go."
                    }
                )
            }
        }
    }
}

/** A checklist line: glowing check orb, title, subtitle, and rename/delete actions. The row itself toggles. */
@Composable
private fun ChecklistRow(
    item: ChecklistItemEntity,
    checked: Boolean,
    subtitle: String,
    onToggle: () -> Unit,
    onRename: () -> Unit,
    onDelete: () -> Unit
) {
    val t = Arc.tokens
    val c = t.colors
    Row(
        Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Row(
            Modifier
                .weight(1f)
                .heightIn(min = 56.dp)
                .arcClickable(onClick = onToggle, corner = t.cornerSmall, role = Role.Checkbox, onClickLabel = if (checked) "Untick" else "Tick")
                .semantics(mergeDescendants = true) { stateDescription = if (checked) "Checked" else "Not checked" }
                .padding(horizontal = 4.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                Modifier
                    .padding(8.dp)
                    .size(28.dp)
                    .then(if (checked) Modifier.glow(c.primary, t.glow, 14.dp, 8.dp) else Modifier)
                    .clip(CircleShape)
                    .then(
                        if (checked) Modifier.background(t.primaryGradient)
                        else Modifier.border(2.dp, c.outline, CircleShape)
                    ),
                contentAlignment = Alignment.Center
            ) {
                if (checked) Icon(Icons.Default.Check, contentDescription = null, tint = c.onPrimary, modifier = Modifier.size(18.dp))
            }
            Spacer(Modifier.width(4.dp))
            Column(Modifier.weight(1f)) {
                Text(
                    item.title,
                    style = MaterialTheme.typography.bodyLarge,
                    color = if (checked) c.muted else c.onBackground,
                    textDecoration = if (checked && !item.daily) TextDecoration.LineThrough else null,
                    maxLines = 3,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    subtitle,
                    style = MaterialTheme.typography.labelMedium,
                    color = if (checked && item.daily) c.success else c.muted
                )
            }
        }
        Box(
            Modifier.size(48.dp).arcClickable(onClick = onRename, corner = 24.dp, onClickLabel = "Rename ${item.title}"),
            contentAlignment = Alignment.Center
        ) { Icon(Icons.Default.Edit, contentDescription = "Rename ${item.title}", tint = c.muted, modifier = Modifier.size(20.dp)) }
        Box(
            Modifier.size(48.dp).arcClickable(onClick = onDelete, corner = 24.dp, onClickLabel = "Delete ${item.title}"),
            contentAlignment = Alignment.Center
        ) { Icon(Icons.Default.Delete, contentDescription = "Delete ${item.title}", tint = c.muted, modifier = Modifier.size(20.dp)) }
    }
}

@Composable
private fun AddItemDialog(
    existingLists: List<String>,
    onDismiss: () -> Unit,
    onSave: (String, String, Boolean) -> Unit
) {
    var list by remember { mutableStateOf(existingLists.firstOrNull() ?: PlannerRepository.DEFAULT_LIST) }
    var title by remember { mutableStateOf("") }
    var daily by remember { mutableStateOf(true) }
    var error by remember { mutableStateOf<String?>(null) }
    val t = Arc.tokens

    AlertDialog(
        onDismissRequest = onDismiss,
        shape = t.shape,
        containerColor = t.colors.surfaceHigh,
        titleContentColor = t.colors.heading,
        textContentColor = t.colors.onBackground,
        title = { Text("Add checklist item") },
        text = {
            Column(
                Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                TextInput("Item", title, { title = it; error = null }, error = error)
                TextInput("List name", list, { list = it })
                if (existingLists.size > 1) {
                    SmallNote("Existing lists: " + existingLists.joinToString(", "))
                }
                CheckLine("Repeat daily (habit)", daily, { daily = it })
                SmallNote(if (daily) "Resets every day and tracks a streak." else "A one-off to-do; stays ticked once done.")
            }
        },
        confirmButton = {
            TextButton(onClick = {
                if (title.isBlank()) error = "Enter the item" else onSave(list, title, daily)
            }) { Text("Save", color = t.colors.primary) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel", color = t.colors.muted) } }
    )
}

@Composable
private fun RenameDialog(current: String, onDismiss: () -> Unit, onSave: (String) -> Unit) {
    var title by remember { mutableStateOf(current) }
    val t = Arc.tokens
    AlertDialog(
        onDismissRequest = onDismiss,
        shape = t.shape,
        containerColor = t.colors.surfaceHigh,
        titleContentColor = t.colors.heading,
        textContentColor = t.colors.onBackground,
        title = { Text("Rename item") },
        text = { TextInput("Item", title, { title = it }) },
        confirmButton = { TextButton(onClick = { if (title.isNotBlank()) onSave(title) }) { Text("Save", color = t.colors.primary) } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel", color = t.colors.muted) } }
    )
}
