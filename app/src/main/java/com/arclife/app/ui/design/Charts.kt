package com.arclife.app.ui.design

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.arclife.app.ui.theme.Arc

/** Animates 0 → 1 once when shown (instantly with reduced motion), and again if [key] changes. */
@Composable
fun rememberEntry(key: Any? = Unit, durationMs: Int = 900): Animatable<Float, *> {
    val t = Arc.tokens
    val anim = remember(key) { Animatable(if (t.animate) 0f else 1f) }
    LaunchedEffect(key) {
        if (t.animate) anim.animateTo(1f, tween(t.duration(durationMs), easing = FastOutSlowInEasing))
    }
    return anim
}

/**
 * Glowing progress ring with an animated sweep. [progress] 0..1 (values over 1 show a full
 * ring). [center] text sits in the middle; [label] goes below.
 */
@Composable
fun ProgressRing(
    progress: Float,
    size: Dp,
    modifier: Modifier = Modifier,
    stroke: Dp = 10.dp,
    center: String? = null,
    label: String? = null,
    description: String,
    color: Color = Arc.colors.primary,
    colorEnd: Color = Arc.colors.accent
) {
    val t = Arc.tokens
    val c = t.colors
    val entry = rememberEntry(progress)
    val target = progress.coerceIn(0f, 1f)
    Column(
        modifier.semantics(mergeDescendants = true) { contentDescription = description },
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Box(Modifier.size(size), contentAlignment = Alignment.Center) {
            Canvas(Modifier.size(size).clearAndSetSemantics { }) {
                val sw = stroke.toPx()
                val inset = sw / 2f + 2.dp.toPx()
                val arcSize = Size(this.size.width - inset * 2, this.size.height - inset * 2)
                val tl = Offset(inset, inset)
                drawArc(c.metalDark.copy(alpha = 0.35f), -90f, 360f, false, tl, arcSize, style = Stroke(sw))
                val sweep = 360f * target * entry.value
                if (sweep > 0.5f) {
                    // Glow under the arc, then the gradient arc itself.
                    drawArc(color.copy(alpha = 0.22f * t.glow), -90f, sweep, false, tl, arcSize, style = Stroke(sw * 2.2f, cap = StrokeCap.Round))
                    drawArc(
                        Brush.sweepGradient(listOf(color, colorEnd, color), Offset(this.size.width / 2f, this.size.height / 2f)),
                        -90f, sweep, false, tl, arcSize, style = Stroke(sw, cap = StrokeCap.Round)
                    )
                }
            }
            if (center != null) {
                Text(center, style = MaterialTheme.typography.titleMedium, color = c.heading, textAlign = TextAlign.Center)
            }
        }
        if (label != null) Text(label, style = MaterialTheme.typography.labelMedium, color = c.muted, textAlign = TextAlign.Center)
    }
}

/** Thin animated progress bar with a gradient fill. */
@Composable
fun ProgressBar(progress: Float, modifier: Modifier = Modifier, height: Dp = 8.dp, description: String? = null) {
    val t = Arc.tokens
    val c = t.colors
    val entry = rememberEntry(progress)
    val m = if (description != null) modifier.semantics { contentDescription = description } else modifier
    Canvas(m.fillMaxWidth().height(height)) {
        val r = CornerRadius(this.size.height / 2f, this.size.height / 2f)
        drawRoundRect(c.metalDark.copy(alpha = 0.3f), cornerRadius = r)
        val w = this.size.width * progress.coerceIn(0f, 1f) * entry.value
        if (w > 0f) drawRoundRect(t.primaryGradient, size = Size(w, this.size.height), cornerRadius = r)
    }
}

/** Bar chart with rounded gradient bars that grow in, and an optional dashed target line. */
@Composable
fun GlowBarChart(
    values: List<Double>,
    description: String,
    modifier: Modifier = Modifier,
    target: Double? = null,
    height: Dp = 150.dp
) {
    val t = Arc.tokens
    val c = t.colors
    val entry = rememberEntry(values)
    Canvas(
        modifier
            .fillMaxWidth()
            .height(height)
            .semantics { contentDescription = description }
    ) {
        if (values.isEmpty()) return@Canvas
        val maxV = maxOf(values.maxOrNull() ?: 0.0, target ?: 0.0).let { if (it <= 0.0) 1.0 else it * 1.12 }
        val slot = size.width / values.size
        val barW = slot * 0.56f
        drawLine(c.outline.copy(alpha = 0.6f), Offset(0f, size.height), Offset(size.width, size.height), 1.dp.toPx())
        values.forEachIndexed { i, v ->
            val h = (v / maxV * size.height).toFloat() * entry.value
            if (h > 0f) {
                val left = i * slot + (slot - barW) / 2f
                drawRoundRect(
                    Brush.verticalGradient(listOf(c.accent, c.primary), size.height - h, size.height),
                    topLeft = Offset(left, size.height - h), size = Size(barW, h),
                    cornerRadius = CornerRadius(barW / 2f, barW / 2f)
                )
            }
        }
        if (target != null && target > 0.0) {
            val y = size.height - (target / maxV * size.height).toFloat()
            drawLine(
                c.secondary, Offset(0f, y), Offset(size.width, y), 2.dp.toPx(),
                pathEffect = PathEffect.dashPathEffect(floatArrayOf(12f, 10f))
            )
        }
    }
}

/** Smooth line chart with a glowing gradient area that draws in from the left. */
@Composable
fun GlowLineChart(values: List<Double>, description: String, modifier: Modifier = Modifier, height: Dp = 150.dp) {
    val t = Arc.tokens
    val c = t.colors
    val entry = rememberEntry(values, 1200)
    Canvas(
        modifier
            .fillMaxWidth()
            .height(height)
            .semantics { contentDescription = description }
    ) {
        if (values.size < 2) return@Canvas
        val minV = values.minOrNull() ?: 0.0
        val maxV = values.maxOrNull() ?: 1.0
        val span = if (maxV - minV < 0.5) 1.0 else (maxV - minV)
        val pad = 10.dp.toPx()
        val h = size.height - 2 * pad
        val stepX = (size.width - 2 * pad) / (values.size - 1)
        fun pt(i: Int) = Offset(pad + i * stepX, pad + h - ((values[i] - minV) / span * h).toFloat())
        val line = Path()
        values.indices.forEach { i ->
            val p = pt(i)
            if (i == 0) line.moveTo(p.x, p.y) else {
                val prev = pt(i - 1)
                val midX = (prev.x + p.x) / 2f
                line.cubicTo(midX, prev.y, midX, p.y, p.x, p.y)
            }
        }
        val area = Path().apply {
            addPath(line)
            lineTo(pt(values.size - 1).x, size.height)
            lineTo(pt(0).x, size.height)
            close()
        }
        val reveal = size.width * entry.value
        clipRect(left = 0f, top = 0f, right = reveal, bottom = size.height) {
            drawPath(area, Brush.verticalGradient(listOf(c.primary.copy(alpha = 0.35f), Color.Transparent)))
            drawPath(line, c.primary.copy(alpha = 0.25f * t.glow), style = Stroke(8.dp.toPx(), cap = StrokeCap.Round))
            drawPath(line, Brush.horizontalGradient(listOf(c.secondary, c.primary, c.accent)), style = Stroke(3.dp.toPx(), cap = StrokeCap.Round))
            values.indices.forEach { i -> drawCircle(c.heading, 3.5f.dp.toPx(), pt(i)) }
        }
    }
}
