package com.arclife.app.ui.common

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Checkbox
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TextFieldColors
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.arclife.app.ui.design.CardTitle
import com.arclife.app.ui.design.EmptyState
import com.arclife.app.ui.design.GlassCard
import com.arclife.app.ui.design.arcClickable
import com.arclife.app.ui.theme.Arc
import java.time.LocalDate

/*
 * Shared building blocks used by every screen. They all read the design tokens, so each
 * theme pack restyles cards, inputs, dialogs and lists without any screen hard-coding colours.
 */

/** Transparent top bar with the heading font; the animated backdrop shows through. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ArcTopBar(title: String, onBack: (() -> Unit)?, actions: @Composable RowScope.() -> Unit = {}) {
    val c = Arc.colors
    TopAppBar(
        title = { Text(title, maxLines = 1, overflow = TextOverflow.Ellipsis, style = MaterialTheme.typography.titleLarge) },
        colors = TopAppBarDefaults.topAppBarColors(
            containerColor = Color.Transparent,
            scrolledContainerColor = c.surfaceHigh,
            titleContentColor = c.heading,
            navigationIconContentColor = c.onBackground,
            actionIconContentColor = c.onBackground
        ),
        navigationIcon = {
            if (onBack != null) {
                Box(
                    Modifier
                        .padding(start = 4.dp)
                        .size(48.dp)
                        .arcClickable(onClick = onBack, corner = 24.dp, onClickLabel = "Back"),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                }
            }
        },
        actions = actions
    )
}

/** Glass card with a title. When [onClick] is set the whole card presses, glows and is focusable. */
@Composable
fun InfoCard(
    title: String,
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit
) {
    GlassCard(modifier = modifier, onClick = onClick, onClickLabel = if (onClick != null) "Open $title" else null) {
        CardTitle(title)
        content()
    }
}

/** Label above a big value. */
@Composable
fun Stat(label: String, value: String, modifier: Modifier = Modifier) {
    Column(modifier.semantics(mergeDescendants = true) { }) {
        Text(label, style = MaterialTheme.typography.labelMedium, color = Arc.colors.muted)
        Text(value, style = MaterialTheme.typography.titleLarge, color = Arc.colors.heading)
    }
}

/** "‹  Today  ›" day switcher in a glass pill. Future days are blocked unless [allowFuture]. */
@Composable
fun DaySelector(epochDay: Long, onChange: (Long) -> Unit, allowFuture: Boolean = false) {
    val t = Arc.tokens
    val today = LocalDate.now().toEpochDay()
    val label = when (epochDay) {
        today -> "Today"
        today - 1 -> "Yesterday"
        today + 1 -> "Tomorrow"
        else -> formatDate(epochDay)
    }
    val canNext = allowFuture || epochDay < today
    Row(
        Modifier
            .fillMaxWidth()
            .heightIn(min = 52.dp)
            .background(t.glassFill, t.pill)
            .border(1.dp, t.glassBorder, t.pill)
            .padding(2.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            Modifier.size(48.dp).arcClickable(onClick = { onChange(epochDay - 1) }, corner = 24.dp, onClickLabel = "Previous day"),
            contentAlignment = Alignment.Center
        ) { Icon(Icons.AutoMirrored.Filled.KeyboardArrowLeft, contentDescription = "Previous day") }
        Text(
            text = label,
            modifier = Modifier
                .weight(1f)
                .heightIn(min = 48.dp)
                .arcClickable(onClick = { onChange(today) }, corner = 24.dp, onClickLabel = "Go to today")
                .padding(vertical = 12.dp),
            textAlign = TextAlign.Center,
            style = MaterialTheme.typography.titleMedium,
            color = t.colors.heading
        )
        Box(
            Modifier.size(48.dp).arcClickable(onClick = { onChange(epochDay + 1) }, corner = 24.dp, enabled = canNext, onClickLabel = "Next day"),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = "Next day",
                tint = if (canNext) t.colors.onBackground else t.colors.muted.copy(alpha = 0.4f)
            )
        }
    }
}

@Composable
fun ConfirmDialog(
    title: String,
    text: String,
    confirmLabel: String,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit
) {
    val t = Arc.tokens
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = { Text(text) },
        shape = t.shape,
        containerColor = t.colors.surfaceHigh,
        titleContentColor = t.colors.heading,
        textContentColor = t.colors.onBackground,
        confirmButton = { TextButton(onClick = onConfirm) { Text(confirmLabel, color = t.colors.primary) } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel", color = t.colors.muted) } }
    )
}

fun errorText(msg: String?): @Composable (() -> Unit)? =
    if (msg == null) null else { { Text(msg) } }

/** Text-field colours from the design tokens (glass container, glowing focus border). */
@Composable
fun arcFieldColors(): TextFieldColors {
    val t = Arc.tokens
    val c = t.colors
    return OutlinedTextFieldDefaults.colors(
        focusedContainerColor = t.glassFillHigh,
        unfocusedContainerColor = t.glassFill,
        disabledContainerColor = t.glassFill,
        errorContainerColor = t.glassFill,
        focusedBorderColor = c.primary,
        unfocusedBorderColor = c.outline,
        focusedLabelColor = c.primary,
        unfocusedLabelColor = c.muted,
        cursorColor = c.accent,
        focusedTextColor = c.onBackground,
        unfocusedTextColor = c.onBackground
    )
}

@Composable
fun NumberInput(
    label: String,
    value: String,
    onChange: (String) -> Unit,
    modifier: Modifier = Modifier,
    error: String? = null,
    decimal: Boolean = false
) {
    OutlinedTextField(
        value = value,
        onValueChange = onChange,
        label = { Text(label) },
        isError = error != null,
        supportingText = errorText(error),
        singleLine = true,
        shape = Arc.tokens.shapeSmall,
        colors = arcFieldColors(),
        keyboardOptions = KeyboardOptions(keyboardType = if (decimal) KeyboardType.Decimal else KeyboardType.Number),
        modifier = modifier
    )
}

@Composable
fun TextInput(
    label: String,
    value: String,
    onChange: (String) -> Unit,
    modifier: Modifier = Modifier.fillMaxWidth(),
    error: String? = null,
    singleLine: Boolean = true
) {
    OutlinedTextField(
        value = value,
        onValueChange = onChange,
        label = { Text(label) },
        isError = error != null,
        supportingText = errorText(error),
        singleLine = singleLine,
        shape = Arc.tokens.shapeSmall,
        colors = arcFieldColors(),
        modifier = modifier
    )
}

@Composable
fun <T> ChoiceDropdown(
    label: String,
    selectedLabel: String,
    options: List<T>,
    optionLabel: (T) -> String,
    onSelect: (T) -> Unit,
    modifier: Modifier = Modifier.fillMaxWidth()
) {
    var expanded by remember { mutableStateOf(false) }
    val t = Arc.tokens
    Box(modifier) {
        OutlinedTextField(
            value = selectedLabel,
            onValueChange = {},
            readOnly = true,
            label = { Text(label) },
            trailingIcon = { Icon(Icons.Default.ArrowDropDown, contentDescription = null) },
            shape = t.shapeSmall,
            colors = arcFieldColors(),
            modifier = Modifier.fillMaxWidth()
        )
        Box(
            Modifier
                .matchParentSize()
                .padding(top = 8.dp)
                .arcClickable(onClick = { expanded = true }, corner = t.cornerSmall, haptic = false, onClickLabel = "Choose $label")
                .semantics { contentDescription = "$label: $selectedLabel" }
        )
        DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
            options.forEach { option ->
                DropdownMenuItem(
                    text = { Text(optionLabel(option)) },
                    onClick = {
                        onSelect(option)
                        expanded = false
                    }
                )
            }
        }
    }
}

/** Read-only field that opens a picker when tapped. */
@Composable
fun PickerButtonField(label: String, value: String, onClick: () -> Unit, modifier: Modifier = Modifier.fillMaxWidth()) {
    val t = Arc.tokens
    Box(modifier) {
        OutlinedTextField(
            value = value,
            onValueChange = {},
            readOnly = true,
            label = { Text(label) },
            shape = t.shapeSmall,
            colors = arcFieldColors(),
            modifier = Modifier.fillMaxWidth()
        )
        Box(
            Modifier
                .matchParentSize()
                .padding(top = 8.dp)
                .arcClickable(onClick = onClick, corner = t.cornerSmall, haptic = false, onClickLabel = "Change $label")
                .semantics { contentDescription = "$label: $value" }
        )
    }
}

/** Checklist line: the whole row toggles, glows on press/hover, and reads "checked/not checked". */
@Composable
fun CheckLine(label: String, checked: Boolean, onChange: (Boolean) -> Unit, modifier: Modifier = Modifier) {
    val t = Arc.tokens
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp)
            .arcClickable(onClick = { onChange(!checked) }, corner = t.cornerSmall, role = Role.Checkbox)
            .semantics { stateDescription = if (checked) "Checked" else "Not checked" }
            .padding(end = 8.dp)
    ) {
        Checkbox(checked = checked, onCheckedChange = null, modifier = Modifier.padding(12.dp))
        Text(
            label,
            style = MaterialTheme.typography.bodyLarge,
            color = if (checked) t.colors.muted else t.colors.onBackground
        )
    }
}

@Composable
fun SmallNote(text: String) {
    Text(text, style = MaterialTheme.typography.bodySmall, color = Arc.colors.muted)
}

/** Empty list placeholder: a short themed empty state. */
@Composable
fun EmptyText(text: String) {
    EmptyState(title = "Nothing here yet", message = text)
}

/** Spacer that keeps the last item clear of the floating navigation bar on tab screens. */
@Composable
fun BottomBarSpacer() {
    Spacer(Modifier.width(1.dp).heightIn(min = com.arclife.app.ui.design.LocalBottomBarSpace.current))
}

fun parseDecimal(text: String): Double? = text.trim().replace(',', '.').toDoubleOrNull()
fun parseInt(text: String): Int? = text.trim().toIntOrNull()
