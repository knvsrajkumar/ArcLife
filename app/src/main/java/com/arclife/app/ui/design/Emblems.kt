package com.arclife.app.ui.design

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import com.arclife.app.domain.Emblem
import com.arclife.app.ui.theme.Arc
import com.arclife.app.ui.theme.ArcColors
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/*
 * Original vector emblems, drawn in code. They borrow colours and simple geometry
 * (stars, rings, bolts, petals) only; none reproduces a logo, shield artwork or character.
 */

/** Five-point (or [points]-point) star centred on ([cx], [cy]). */
fun starPath(cx: Float, cy: Float, outer: Float, inner: Float = outer * 0.42f, points: Int = 5, rotationDeg: Float = -90f): Path {
    val p = Path()
    for (i in 0 until points * 2) {
        val r = if (i % 2 == 0) outer else inner
        val a = ((rotationDeg + i * 180f / points) * PI / 180.0)
        val x = cx + (r * cos(a)).toFloat()
        val y = cy + (r * sin(a)).toFloat()
        if (i == 0) p.moveTo(x, y) else p.lineTo(x, y)
    }
    p.close()
    return p
}

private fun polygon(cx: Float, cy: Float, r: Float, sides: Int, rotationDeg: Float = -90f): Path {
    val p = Path()
    for (i in 0 until sides) {
        val a = ((rotationDeg + i * 360f / sides) * PI / 180.0)
        val x = cx + (r * cos(a)).toFloat()
        val y = cy + (r * sin(a)).toFloat()
        if (i == 0) p.moveTo(x, y) else p.lineTo(x, y)
    }
    p.close()
    return p
}

/** Draws [emblem] filling the current draw area. [spin] 0..1 turns the animated parts. */
fun DrawScope.drawEmblem(emblem: Emblem, c: ArcColors, spin: Float = 0f, glow: Float = 0.6f) {
    val r = size.minDimension / 2f * 0.92f
    val cx = size.width / 2f
    val cy = size.height / 2f
    val center = Offset(cx, cy)
    // Shared soft halo.
    if (glow > 0f) {
        drawCircle(
            Brush.radialGradient(listOf(c.accent.copy(alpha = 0.35f * glow), Color.Transparent), center, r * 1.08f),
            radius = r * 1.08f, center = center
        )
    }
    val metalRing = Brush.sweepGradient(
        listOf(c.metalLight, c.metalMid, c.metalDark, c.metalMid, c.metalLight, c.metalDark, c.metalLight), center
    )
    when (emblem) {
        Emblem.STAR_SHIELD -> {
            // Steel bevel, a segmented crimson/silver dial, a navy core with wing bars and a star.
            drawCircle(metalRing, radius = r, center = center)
            drawCircle(c.background, radius = r * 0.9f, center = center)
            val segs = 16
            val dial = r * 0.78f
            rotate(spin * 22.5f, center) {
                for (i in 0 until segs) {
                    drawArc(
                        color = if (i % 2 == 0) c.primary else c.metalLight,
                        startAngle = i * 360f / segs + 2f, sweepAngle = 360f / segs - 4f, useCenter = false,
                        topLeft = Offset(cx - dial, cy - dial), size = Size(dial * 2, dial * 2),
                        style = Stroke(width = r * 0.13f)
                    )
                }
            }
            drawCircle(
                Brush.radialGradient(listOf(lerp(c.secondary, c.background, 0.25f), c.background), center, r * 0.62f),
                radius = r * 0.62f, center = center
            )
            for (k in -1..1) {
                val y = cy + k * r * 0.13f
                val w = r * (0.2f - kotlin.math.abs(k) * 0.04f)
                drawLine(c.metalLight, Offset(cx - r * 0.56f, y), Offset(cx - r * 0.56f + w, y), r * 0.05f, StrokeCap.Round)
                drawLine(c.metalLight, Offset(cx + r * 0.56f - w, y), Offset(cx + r * 0.56f, y), r * 0.05f, StrokeCap.Round)
            }
            drawPath(starPath(cx, cy + r * 0.02f, r * 0.34f), c.metalLight)
            val chevron = Path().apply {
                moveTo(cx - r * 0.16f, cy - r * 0.40f)
                lineTo(cx, cy - r * 0.52f)
                lineTo(cx + r * 0.16f, cy - r * 0.40f)
            }
            drawPath(chevron, c.primary, style = Stroke(width = r * 0.06f, cap = StrokeCap.Round))
        }
        Emblem.ARC -> {
            drawCircle(c.background.copy(alpha = 0.85f), radius = r, center = center)
            rotate(spin * 360f, center) {
                drawArc(
                    brush = Brush.sweepGradient(listOf(c.primary, c.accent, c.secondary, c.primary), center),
                    startAngle = 120f, sweepAngle = 300f, useCenter = false,
                    topLeft = Offset(cx - r * 0.7f, cy - r * 0.7f), size = Size(r * 1.4f, r * 1.4f),
                    style = Stroke(width = r * 0.16f, cap = StrokeCap.Round)
                )
            }
            drawLine(c.heading, Offset(cx, cy), Offset(cx, cy - r * 0.32f), r * 0.12f, StrokeCap.Round)
            drawCircle(c.accent, radius = r * 0.09f, center = center)
        }
        Emblem.REACTOR -> {
            drawCircle(metalRing, radius = r, center = center, style = Stroke(r * 0.08f))
            drawCircle(c.background, radius = r * 0.94f, center = center)
            rotate(spin * 36f, center) {
                for (i in 0 until 10) {
                    rotate(i * 36f, center) {
                        drawLine(c.accent, Offset(cx, cy - r * 0.82f), Offset(cx, cy - r * 0.62f), r * 0.11f, StrokeCap.Round)
                    }
                }
            }
            drawCircle(Brush.radialGradient(listOf(Color.White, c.accent, Color.Transparent), center, r * 0.5f), radius = r * 0.5f, center = center)
            val tri = polygon(cx, cy, r * 0.34f, 3, rotationDeg = 90f)
            drawPath(tri, c.metalLight, style = Stroke(width = r * 0.06f))
        }
        Emblem.BOLT -> {
            drawCircle(Brush.radialGradient(listOf(lerp(c.secondary, c.background, 0.3f), c.background), center, r), radius = r, center = center)
            drawCircle(metalRing, radius = r, center = center, style = Stroke(r * 0.08f))
            val pts = listOf(0.12f to -0.62f, -0.28f to 0.06f, -0.02f to 0.06f, -0.16f to 0.62f, 0.3f to -0.1f, 0.04f to -0.1f, 0.22f to -0.62f)
            val bolt = Path()
            pts.forEachIndexed { i, (x, y) -> if (i == 0) bolt.moveTo(cx + x * r, cy + y * r) else bolt.lineTo(cx + x * r, cy + y * r) }
            bolt.close()
            drawPath(bolt, c.accent)
            drawPath(bolt, c.heading, style = Stroke(width = r * 0.03f))
        }
        Emblem.WEB -> {
            drawCircle(Brush.radialGradient(listOf(c.primary, lerp(c.primary, c.background, 0.5f)), center, r), radius = r, center = center)
            val line = c.metalLight.copy(alpha = 0.9f)
            for (i in 0 until 8) {
                val a = (i * 45.0 - 90.0) * PI / 180.0
                drawLine(line, center, Offset(cx + (r * 0.92f * cos(a)).toFloat(), cy + (r * 0.92f * sin(a)).toFloat()), r * 0.03f)
            }
            for (k in 1..4) drawPath(polygon(cx, cy, r * 0.22f * k, 8, -90f), line, style = Stroke(width = r * 0.028f))
            drawCircle(c.secondary, radius = r, center = center, style = Stroke(r * 0.07f))
        }
        Emblem.MANDALA -> {
            drawCircle(c.background, radius = r, center = center)
            drawCircle(c.accent, radius = r * 0.96f, center = center, style = Stroke(r * 0.03f))
            drawCircle(c.primary, radius = r * 0.8f, center = center, style = Stroke(r * 0.02f))
            rotate(spin * 90f, center) {
                drawPath(polygon(cx, cy, r * 0.7f, 4, -90f), c.primary, style = Stroke(r * 0.04f))
                drawPath(polygon(cx, cy, r * 0.7f, 4, -45f), c.primary, style = Stroke(r * 0.04f))
                for (i in 0 until 12) {
                    val a = (i * 30.0) * PI / 180.0
                    drawCircle(c.accent, radius = r * 0.035f, center = Offset(cx + (r * 0.88f * cos(a)).toFloat(), cy + (r * 0.88f * sin(a)).toFloat()))
                }
            }
            rotate(-spin * 60f, center) { drawPath(starPath(cx, cy, r * 0.42f, r * 0.24f, 8), c.accent, style = Stroke(r * 0.035f)) }
            drawCircle(c.primary, radius = r * 0.1f, center = center)
        }
        Emblem.CHEVRON -> {
            drawPath(polygon(cx, cy, r, 6, -90f), metalRing)
            drawPath(polygon(cx, cy, r * 0.9f, 6, -90f), Brush.verticalGradient(listOf(lerp(c.background, c.primary, 0.25f), c.background), cy - r, cy + r))
            for (k in 0..2) {
                val w = r * (0.55f - k * 0.13f)
                val y = cy - r * 0.32f + k * r * 0.26f
                val p = Path().apply {
                    moveTo(cx - w, y)
                    lineTo(cx, y + w * 0.55f)
                    lineTo(cx + w, y)
                }
                drawPath(p, if (k == 1) c.metalLight else c.primary, style = Stroke(width = r * 0.08f, cap = StrokeCap.Round))
            }
        }
        Emblem.HEX -> {
            drawPath(polygon(cx, cy, r, 6, 0f), metalRing)
            drawPath(polygon(cx, cy, r * 0.88f, 6, 0f), Brush.radialGradient(listOf(lerp(c.primary, c.background, 0.45f), c.background), center, r))
            val nodes = listOf(Offset(cx, cy - r * 0.5f), Offset(cx - r * 0.45f, cy + r * 0.3f), Offset(cx + r * 0.45f, cy + r * 0.3f), center)
            for (i in 0 until 3) {
                drawLine(c.accent, nodes[i], nodes[(i + 1) % 3], r * 0.04f)
                drawLine(c.secondary, nodes[i], center, r * 0.03f)
            }
            nodes.forEach { drawCircle(c.heading, radius = r * 0.08f, center = it) }
        }
        Emblem.PETAL -> {
            drawCircle(c.background.copy(alpha = 0.9f), radius = r, center = center)
            rotate(spin * 72f, center) {
                for (i in 0 until 5) {
                    rotate(i * 72f, center) {
                        val petal = Path().apply {
                            moveTo(cx, cy)
                            quadraticBezierTo(cx - r * 0.42f, cy - r * 0.45f, cx, cy - r * 0.86f)
                            quadraticBezierTo(cx + r * 0.42f, cy - r * 0.45f, cx, cy)
                        }
                        drawPath(petal, Brush.verticalGradient(listOf(c.primary, lerp(c.primary, c.secondary, 0.6f)), cy - r, cy))
                    }
                }
            }
            drawCircle(c.accent, radius = r * 0.14f, center = center)
        }
        Emblem.LEAF -> {
            drawCircle(c.background.copy(alpha = 0.9f), radius = r, center = center)
            val leaf = Path().apply {
                moveTo(cx - r * 0.55f, cy + r * 0.55f)
                quadraticBezierTo(cx - r * 0.6f, cy - r * 0.55f, cx + r * 0.6f, cy - r * 0.6f)
                quadraticBezierTo(cx + r * 0.55f, cy + r * 0.6f, cx - r * 0.55f, cy + r * 0.55f)
                close()
            }
            drawPath(leaf, Brush.linearGradient(listOf(c.accent, c.primary), Offset(cx + r, cy - r), Offset(cx - r, cy + r)))
            drawLine(c.background.copy(alpha = 0.7f), Offset(cx - r * 0.5f, cy + r * 0.5f), Offset(cx + r * 0.45f, cy - r * 0.45f), r * 0.04f, StrokeCap.Round)
            drawCircle(c.secondary, radius = r, center = center, style = Stroke(r * 0.05f))
        }
        Emblem.MASK -> {
            // Original angular visor: chamfered metal plate, two glowing eye slots, a centre ridge.
            drawPath(polygon(cx, cy, r, 8, -90f + 22.5f), metalRing)
            drawPath(polygon(cx, cy, r * 0.9f, 8, -90f + 22.5f), Brush.verticalGradient(listOf(lerp(c.background, c.primary, 0.3f), c.background), cy - r, cy + r))
            val plate = Path().apply {
                moveTo(cx - r * 0.42f, cy - r * 0.55f); lineTo(cx + r * 0.42f, cy - r * 0.55f)
                lineTo(cx + r * 0.55f, cy - r * 0.15f); lineTo(cx + r * 0.46f, cy + r * 0.35f)
                lineTo(cx + r * 0.16f, cy + r * 0.62f); lineTo(cx - r * 0.16f, cy + r * 0.62f)
                lineTo(cx - r * 0.46f, cy + r * 0.35f); lineTo(cx - r * 0.55f, cy - r * 0.15f); close()
            }
            drawPath(plate, Brush.linearGradient(listOf(c.metalLight, c.metalMid, c.metalDark), Offset(cx - r, cy - r), Offset(cx + r, cy + r)))
            drawLine(c.metalDark, Offset(cx, cy - r * 0.55f), Offset(cx, cy + r * 0.5f), r * 0.035f)
            for (side in listOf(-1f, 1f)) {
                val slot = Path().apply {
                    moveTo(cx + side * r * 0.4f, cy - r * 0.12f); lineTo(cx + side * r * 0.08f, cy - r * 0.07f)
                    lineTo(cx + side * r * 0.1f, cy + r * 0.0f); lineTo(cx + side * r * 0.38f, cy - r * 0.03f); close()
                }
                drawPath(slot, c.accent)
            }
            drawLine(c.metalDark, Offset(cx - r * 0.22f, cy + r * 0.3f), Offset(cx + r * 0.22f, cy + r * 0.3f), r * 0.03f)
        }
        Emblem.GAMMA -> {
            drawCircle(metalRing, radius = r, center = center)
            drawCircle(Brush.radialGradient(listOf(lerp(c.primary, c.accent, 0.4f), c.background), center, r), radius = r * 0.9f, center = center)
            rotate(spin * 45f, center) {
                drawPath(starPath(cx, cy, r * 0.78f, r * 0.3f, 8), c.primary)
                drawPath(starPath(cx, cy, r * 0.5f, r * 0.2f, 8, -67.5f), c.accent)
            }
            drawCircle(c.secondary, radius = r * 0.14f, center = center)
        }
        Emblem.HORNS -> {
            drawCircle(c.background.copy(alpha = 0.92f), radius = r, center = center)
            drawCircle(Brush.sweepGradient(listOf(c.secondary, c.metalLight, c.secondary), center), radius = r, center = center, style = Stroke(r * 0.07f))
            for (side in listOf(-1f, 1f)) {
                val horn = Path().apply {
                    moveTo(cx + side * r * 0.12f, cy + r * 0.25f)
                    cubicTo(cx + side * r * 0.75f, cy + r * 0.1f, cx + side * r * 0.7f, cy - r * 0.55f, cx + side * r * 0.3f, cy - r * 0.78f)
                    cubicTo(cx + side * r * 0.45f, cy - r * 0.4f, cx + side * r * 0.4f, cy - r * 0.05f, cx + side * r * 0.12f, cy + r * 0.25f)
                    close()
                }
                drawPath(horn, Brush.verticalGradient(listOf(c.secondary, c.metalDark), cy - r, cy + r * 0.3f))
            }
            drawPath(polygon(cx, cy + r * 0.38f, r * 0.2f, 4, -90f), c.primary)
        }
        Emblem.LOTUS -> {
            drawCircle(c.background.copy(alpha = 0.9f), radius = r, center = center)
            drawCircle(Brush.sweepGradient(listOf(c.primary, c.secondary, c.accent, c.primary), center), radius = r, center = center, style = Stroke(r * 0.05f))
            val base = cy + r * 0.38f
            for (i in -2..2) {
                rotate(i * 26f, Offset(cx, base)) {
                    val len = r * (if (i == 0) 0.95f else 0.8f - kotlin.math.abs(i) * 0.08f)
                    val petal = Path().apply {
                        moveTo(cx, base)
                        quadraticBezierTo(cx - r * 0.26f, base - len * 0.5f, cx, base - len)
                        quadraticBezierTo(cx + r * 0.26f, base - len * 0.5f, cx, base)
                    }
                    drawPath(petal, Brush.verticalGradient(listOf(c.primary, lerp(c.primary, c.accent, 0.5f)), base - len, base))
                }
            }
            drawLine(c.secondary, Offset(cx - r * 0.5f, base + r * 0.08f), Offset(cx + r * 0.5f, base + r * 0.08f), r * 0.06f, StrokeCap.Round)
        }
        Emblem.SNOWFLAKE -> {
            drawCircle(Brush.radialGradient(listOf(lerp(c.background, c.secondary, 0.35f), c.background), center, r), radius = r, center = center)
            drawCircle(c.accent, radius = r, center = center, style = Stroke(r * 0.04f))
            rotate(spin * 30f, center) {
                for (i in 0 until 6) {
                    rotate(i * 60f, center) {
                        drawLine(c.heading, center, Offset(cx, cy - r * 0.78f), r * 0.06f, StrokeCap.Round)
                        for (b in listOf(0.35f, 0.58f)) {
                            val by = cy - r * b
                            drawLine(c.heading, Offset(cx, by), Offset(cx - r * 0.16f, by - r * 0.16f), r * 0.045f, StrokeCap.Round)
                            drawLine(c.heading, Offset(cx, by), Offset(cx + r * 0.16f, by - r * 0.16f), r * 0.045f, StrokeCap.Round)
                        }
                    }
                }
            }
            drawCircle(c.primary, radius = r * 0.1f, center = center)
        }
        Emblem.DIYA -> {
            drawCircle(Brush.radialGradient(listOf(lerp(c.background, c.accent, 0.25f), c.background), center, r), radius = r, center = center)
            drawCircle(c.primary, radius = r, center = center, style = Stroke(r * 0.05f))
            val lamp = Path().apply {
                moveTo(cx - r * 0.6f, cy + r * 0.1f)
                quadraticBezierTo(cx, cy + r * 0.75f, cx + r * 0.6f, cy + r * 0.1f)
                lineTo(cx + r * 0.75f, cy - r * 0.02f)
                lineTo(cx + r * 0.42f, cy + r * 0.08f)
                close()
            }
            drawPath(lamp, Brush.verticalGradient(listOf(c.primary, c.secondary), cy, cy + r * 0.6f))
            val flicker = 1f + 0.06f * sin(spin * 2 * PI * 6).toFloat()
            val flame = Path().apply {
                moveTo(cx, cy - r * 0.62f * flicker)
                quadraticBezierTo(cx + r * 0.2f, cy - r * 0.2f, cx, cy + r * 0.02f)
                quadraticBezierTo(cx - r * 0.2f, cy - r * 0.2f, cx, cy - r * 0.62f * flicker)
            }
            drawPath(flame, Brush.verticalGradient(listOf(c.accent, c.primary), cy - r * 0.62f, cy))
        }
        Emblem.BURST -> {
            drawCircle(c.background.copy(alpha = 0.92f), radius = r, center = center)
            rotate(spin * 90f, center) {
                for (i in 0 until 16) {
                    val a = i * 2 * PI / 16
                    val inner = r * 0.22f
                    val outer = r * (if (i % 2 == 0) 0.9f else 0.65f)
                    drawLine(
                        if (i % 2 == 0) c.primary else c.accent,
                        Offset(cx + (inner * cos(a)).toFloat(), cy + (inner * sin(a)).toFloat()),
                        Offset(cx + (outer * cos(a)).toFloat(), cy + (outer * sin(a)).toFloat()),
                        r * 0.06f, StrokeCap.Round
                    )
                }
            }
            drawPath(starPath(cx, cy, r * 0.24f, r * 0.11f, 5), c.secondary)
        }
    }
}

/** An emblem as a composable (decorative unless [description] is given). */
@Composable
fun EmblemView(
    emblem: Emblem,
    size: Dp,
    modifier: Modifier = Modifier,
    spin: Float = 0f,
    colors: ArcColors = Arc.colors,
    glow: Float = Arc.tokens.glow,
    description: String? = null
) {
    val m = if (description != null) modifier.semantics { contentDescription = description } else modifier
    Canvas(m.size(size)) { drawEmblem(emblem, colors, spin, glow) }
}
