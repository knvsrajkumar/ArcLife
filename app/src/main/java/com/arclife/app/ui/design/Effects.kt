package com.arclife.app.ui.design

import android.view.HapticFeedbackConstants
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.hoverable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.arclife.app.ui.theme.Arc

/**
 * Soft halo around a rounded rectangle, drawn as a few expanding translucent layers.
 * Works on every Android version (no blur APIs needed). [intensity] 0..1.
 */
fun Modifier.glow(color: Color, intensity: Float, corner: Dp, spread: Dp = 16.dp): Modifier {
    if (intensity <= 0.01f) return this
    return drawBehind {
        val steps = 6
        val spreadPx = spread.toPx() * (0.5f + intensity * 0.6f)
        val r = corner.toPx()
        for (i in steps downTo 1) {
            val f = i / steps.toFloat()
            val grow = spreadPx * f
            val a = (intensity * 0.075f * (1.15f - f)).coerceIn(0f, 1f)
            drawRoundRect(
                color = color.copy(alpha = a),
                topLeft = Offset(-grow, -grow),
                size = Size(size.width + 2 * grow, size.height + 2 * grow),
                cornerRadius = CornerRadius(r + grow, r + grow)
            )
        }
    }
}

/**
 * The one interaction style used everywhere: ripple + slight scale + glow when pressed,
 * the same highlight on mouse/stylus hover and on keyboard focus (plus a focus ring),
 * and a light haptic tick on click. Clips to the rounded shape so the ripple fits.
 */
fun Modifier.arcClickable(
    onClick: () -> Unit,
    corner: Dp,
    enabled: Boolean = true,
    role: Role? = Role.Button,
    onClickLabel: String? = null,
    haptic: Boolean = true
): Modifier = composed {
    val t = Arc.tokens
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val hovered by interaction.collectIsHoveredAsState()
    val focused by interaction.collectIsFocusedAsState()
    val view = LocalView.current
    val dur = t.duration(140)
    val scale by animateFloatAsState(
        targetValue = when {
            !enabled -> 1f
            pressed -> 0.97f
            hovered || focused -> 1.015f
            else -> 1f
        },
        animationSpec = tween(dur),
        label = "pressScale"
    )
    val highlight by animateFloatAsState(
        targetValue = if (enabled && (pressed || hovered || focused)) 1f else 0f,
        animationSpec = tween(dur * 2),
        label = "highlight"
    )
    val shape = RoundedCornerShape(corner)
    val tint = t.colors.onBackground
    this
        .graphicsLayer {
            scaleX = scale
            scaleY = scale
        }
        .glow(t.colors.accent, t.glow * highlight, corner)
        .then(if (focused && enabled) Modifier.border(2.dp, t.colors.accent, shape) else Modifier)
        .clip(shape)
        .hoverable(interaction, enabled)
        .clickable(
            interactionSource = interaction,
            indication = LocalIndication.current,
            enabled = enabled,
            onClickLabel = onClickLabel,
            role = role
        ) {
            if (haptic) view.performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY)
            onClick()
        }
        .drawWithContent {
            drawContent()
            if (highlight > 0.01f) drawRect(tint.copy(alpha = 0.06f * highlight))
        }
}
