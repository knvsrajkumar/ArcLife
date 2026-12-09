package com.arclife.app.ui.design

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.arclife.app.ui.theme.Arc

/**
 * A meaningful empty state: the theme emblem (dimmed), a title, a sentence saying what
 * belongs here and, optionally, the action that fills it.
 */
@Composable
fun EmptyState(
    title: String,
    message: String,
    modifier: Modifier = Modifier,
    actionLabel: String? = null,
    onAction: (() -> Unit)? = null
) {
    val t = Arc.tokens
    Column(
        modifier
            .fillMaxWidth()
            .padding(vertical = 18.dp, horizontal = 8.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Box(Modifier.size(64.dp).clearAndSetSemantics { }, contentAlignment = Alignment.Center) {
            EmblemView(t.emblem, 56.dp, modifier = Modifier.drawWithContent { drawContent() }, glow = t.glow * 0.5f)
        }
        Text(title, style = MaterialTheme.typography.titleMedium, color = t.colors.heading, textAlign = TextAlign.Center)
        Text(message, style = MaterialTheme.typography.bodyMedium, color = t.colors.muted, textAlign = TextAlign.Center)
        if (actionLabel != null && onAction != null) {
            Spacer(Modifier.height(4.dp))
            ArcButton(actionLabel, onAction, compact = true)
        }
    }
}

/** Shimmering placeholder block shown while data loads. */
@Composable
fun Skeleton(modifier: Modifier = Modifier, height: Dp = 16.dp, corner: Dp = 8.dp) {
    val t = Arc.tokens
    val c = t.colors
    val shift: State<Float> = if (t.animate) {
        rememberInfiniteTransition(label = "skeleton").animateFloat(
            -1f, 2f, infiniteRepeatable(tween(1400, easing = LinearEasing)), label = "shimmer"
        )
    } else remember { mutableFloatStateOf(0.5f) }
    Box(
        modifier
            .fillMaxWidth()
            .height(height)
            .clip(RoundedCornerShape(corner))
            .drawWithContent {
                val base = c.metalMid.copy(alpha = if (t.isDark) 0.14f else 0.22f)
                drawRect(base)
                val x = size.width * shift.value
                drawRect(
                    Brush.horizontalGradient(
                        listOf(Color.Transparent, c.heading.copy(alpha = 0.10f), Color.Transparent),
                        startX = x - size.width * 0.4f, endX = x + size.width * 0.4f
                    )
                )
            }
    )
}

/** A whole card of skeleton lines (for lists and dashboards while loading). */
@Composable
fun SkeletonCard(lines: Int = 3, modifier: Modifier = Modifier) {
    GlassCard(modifier.semantics { contentDescription = "Loading" }) {
        Skeleton(Modifier.fillMaxWidth(0.45f), height = 20.dp)
        repeat(lines) { i -> Skeleton(Modifier.fillMaxWidth(if (i % 2 == 0) 0.9f else 0.7f)) }
    }
}

/** Compact metric tile: icon, big value, small label. */
@Composable
fun StatTile(
    label: String,
    value: String,
    modifier: Modifier = Modifier,
    icon: ImageVector? = null,
    accent: Color = Arc.colors.primary,
    onClick: (() -> Unit)? = null
) {
    val t = Arc.tokens
    val base = if (onClick != null) Modifier.arcClickable(onClick = onClick, corner = t.cornerSmall, onClickLabel = label)
    else Modifier.clip(t.shapeSmall)
    Column(
        modifier
            .heightIn(min = 88.dp)
            .then(base)
            .background(t.glassFill)
            .border(1.dp, t.glassBorder, t.shapeSmall)
            .semantics(mergeDescendants = true) { }
            .padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        if (icon != null) {
            Box(
                Modifier
                    .size(30.dp)
                    .clip(RoundedCornerShape(50))
                    .background(accent.copy(alpha = 0.18f)),
                contentAlignment = Alignment.Center
            ) { Icon(icon, contentDescription = null, tint = accent, modifier = Modifier.size(18.dp)) }
        }
        Text(value, style = MaterialTheme.typography.titleLarge, color = t.colors.heading, maxLines = 1, overflow = TextOverflow.Ellipsis)
        Text(label, style = MaterialTheme.typography.labelMedium, color = t.colors.muted, maxLines = 2)
    }
}

/** Glowing gradient floating action button with a text label (always labelled for TalkBack). */
@Composable
fun ArcFab(label: String, icon: ImageVector, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val t = Arc.tokens
    val c = t.colors
    Row(
        modifier
            .heightIn(min = 56.dp)
            .glow(c.primary, t.glow, 28.dp, 14.dp)
            .arcClickable(onClick = onClick, corner = 28.dp)
            .background(t.primaryGradient)
            .padding(horizontal = 20.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(icon, contentDescription = null, tint = c.onPrimary)
        Spacer(Modifier.width(8.dp))
        Text(label, style = MaterialTheme.typography.labelLarge, color = c.onPrimary)
    }
}
