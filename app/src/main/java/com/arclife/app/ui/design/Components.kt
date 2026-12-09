package com.arclife.app.ui.design

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.arclife.app.ui.theme.Arc

/**
 * Glassmorphism card: translucent fill, a light-catching edge and (optionally) a glow.
 * With [onClick] the whole card presses, glows on hover/focus and gives haptic feedback.
 */
@Composable
fun GlassCard(
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null,
    onClickLabel: String? = null,
    highlight: Boolean = false,
    contentPadding: Dp? = null,
    content: @Composable ColumnScope.() -> Unit
) {
    val t = Arc.tokens
    val interactive = if (onClick != null) {
        Modifier.arcClickable(onClick = onClick, corner = t.corner, onClickLabel = onClickLabel)
    } else {
        Modifier.clip(t.shape)
    }
    Column(
        modifier
            .fillMaxWidth()
            .then(if (highlight) Modifier.glow(t.colors.primary, t.glow * 0.8f, t.corner) else Modifier)
            .then(interactive)
            .background(t.glassFill)
            .border(1.dp, t.glassBorder, t.shape)
            .padding(contentPadding ?: t.space(4)),
        verticalArrangement = Arrangement.spacedBy(t.space(2))
    ) { content() }
}

/** Card title row with an optional trailing element. */
@Composable
fun CardTitle(text: String, modifier: Modifier = Modifier, trailing: @Composable RowScope.() -> Unit = {}) {
    Row(modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Text(
            text, style = MaterialTheme.typography.titleMedium, color = Arc.colors.heading,
            modifier = Modifier.weight(1f), maxLines = 2, overflow = TextOverflow.Ellipsis
        )
        trailing()
    }
}

enum class ArcButtonStyle { PRIMARY, SECONDARY, DANGER, GHOST }

/** Pill button: gradient + glow (primary), glass (secondary), red (danger) or text-only (ghost). */
@Composable
fun ArcButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    style: ArcButtonStyle = ArcButtonStyle.PRIMARY,
    enabled: Boolean = true,
    icon: ImageVector? = null,
    compact: Boolean = false
) {
    val t = Arc.tokens
    val c = t.colors
    val pill = 100.dp
    val shape = RoundedCornerShape(pill)
    val content: Color
    var mod = modifier
        .heightIn(min = 48.dp)
        .then(if (style == ArcButtonStyle.PRIMARY && enabled) Modifier.glow(c.primary, t.glow * 0.7f, pill, 10.dp) else Modifier)
        .alpha(if (enabled) 1f else 0.45f)
        .arcClickable(onClick = onClick, corner = pill, enabled = enabled)
    when (style) {
        ArcButtonStyle.PRIMARY -> {
            mod = mod.background(t.primaryGradient).border(1.dp, Brush.verticalGradient(listOf(Color.White.copy(alpha = 0.35f), Color.Transparent)), shape)
            content = c.onPrimary
        }
        ArcButtonStyle.SECONDARY -> {
            mod = mod.background(t.glassFillHigh).border(1.dp, c.outline, shape)
            content = c.onBackground
        }
        ArcButtonStyle.DANGER -> {
            mod = mod.background(c.danger)
            content = c.onDanger
        }
        ArcButtonStyle.GHOST -> content = c.primary
    }
    Row(
        mod.padding(horizontal = if (compact) 14.dp else 20.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center
    ) {
        if (icon != null) {
            Icon(icon, contentDescription = null, tint = content, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(8.dp))
        }
        Text(text, color = content, style = MaterialTheme.typography.labelLarge, textAlign = TextAlign.Center, maxLines = 2)
    }
}

/** Selectable pill chip (also used for quick replies). */
@Composable
fun ArcChip(text: String, selected: Boolean, onClick: () -> Unit, modifier: Modifier = Modifier, icon: ImageVector? = null) {
    val t = Arc.tokens
    val c = t.colors
    val pill = 100.dp
    val shape = RoundedCornerShape(pill)
    Row(
        modifier
            .heightIn(min = 40.dp)
            .arcClickable(onClick = onClick, corner = pill, role = Role.Tab)
            .then(if (selected) Modifier.background(t.primaryGradient) else Modifier.background(t.glassFillHigh))
            .border(1.dp, if (selected) Color.Transparent else c.outline, shape)
            .semantics { stateDescription = if (selected) "Selected" else "Not selected" }
            .padding(horizontal = 14.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (icon != null) {
            Icon(icon, null, tint = if (selected) c.onPrimary else c.onBackground, modifier = Modifier.size(16.dp))
            Spacer(Modifier.width(6.dp))
        }
        Text(text, style = MaterialTheme.typography.labelLarge, color = if (selected) c.onPrimary else c.onBackground, maxLines = 1)
    }
}

/** Section heading inside a screen (heading font, themed colour). */
@Composable
fun SectionHeader(text: String, modifier: Modifier = Modifier) {
    Text(
        text.uppercase(), style = MaterialTheme.typography.labelLarge, color = Arc.colors.primary,
        modifier = modifier.padding(top = 8.dp, bottom = 2.dp).semantics { contentDescription = text }
    )
}

/** Slider with a label and a value read-out; [onCommit] runs when the finger lifts. */
@Composable
fun LabeledSlider(
    label: String,
    value: Float,
    range: ClosedFloatingPointRange<Float>,
    valueText: String,
    onChange: (Float) -> Unit,
    modifier: Modifier = Modifier,
    steps: Int = 0,
    onCommit: () -> Unit = {}
) {
    Column(modifier.fillMaxWidth()) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Text(label, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
            Text(valueText, style = MaterialTheme.typography.labelLarge, color = Arc.colors.primary)
        }
        Slider(
            value = value.coerceIn(range.start, range.endInclusive),
            onValueChange = onChange,
            valueRange = range,
            steps = steps,
            onValueChangeFinished = onCommit,
            modifier = Modifier.semantics { contentDescription = "$label, $valueText" }
        )
    }
}

/** Switch row with title and optional subtitle; the whole row toggles. */
@Composable
fun ArcSwitchRow(title: String, subtitle: String?, checked: Boolean, enabled: Boolean = true, onChange: (Boolean) -> Unit) {
    val t = Arc.tokens
    Row(
        Modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp)
            .arcClickable(onClick = { onChange(!checked) }, corner = t.cornerSmall, enabled = enabled, role = Role.Switch)
            .semantics { stateDescription = if (checked) "On" else "Off" }
            .padding(horizontal = 4.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.bodyLarge)
            if (subtitle != null) Text(subtitle, style = MaterialTheme.typography.bodySmall, color = Arc.colors.muted)
        }
        Switch(checked = checked, onCheckedChange = null, enabled = enabled)
    }
}

/** Muted helper text. */
@Composable
fun Hint(text: String, modifier: Modifier = Modifier, textAlign: TextAlign? = null) {
    Text(text, style = MaterialTheme.typography.bodySmall, color = Arc.colors.muted, modifier = modifier, textAlign = textAlign)
}

/** Scaffold that lets the animated backdrop show through. */
@Composable
fun ArcScaffold(
    modifier: Modifier = Modifier,
    topBar: @Composable () -> Unit = {},
    bottomBar: @Composable () -> Unit = {},
    floatingActionButton: @Composable () -> Unit = {},
    snackbarHost: SnackbarHostState? = null,
    content: @Composable (PaddingValues) -> Unit
) {
    Scaffold(
        modifier = modifier,
        topBar = topBar,
        bottomBar = bottomBar,
        floatingActionButton = floatingActionButton,
        snackbarHost = { if (snackbarHost != null) SnackbarHost(snackbarHost) },
        containerColor = Color.Transparent,
        contentColor = Arc.colors.onBackground,
        content = content
    )
}

/** Remembered snackbar state, for screens that show short confirmations. */
@Composable
fun rememberSnackbar(): SnackbarHostState = remember { SnackbarHostState() }

/** Small round colour swatch (decorative; the caller adds semantics). */
@Composable
fun Swatch(color: Color, size: Dp = 28.dp, modifier: Modifier = Modifier) {
    Box(
        modifier
            .size(size)
            .clip(RoundedCornerShape(50))
            .background(color)
            .border(1.dp, Arc.colors.outline, RoundedCornerShape(50))
    )
}
