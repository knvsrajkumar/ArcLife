package com.arclife.app.ui.design

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.withFrameNanos
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import androidx.compose.ui.Alignment
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.layout.ContentScale
import com.arclife.app.domain.GradientStyle
import com.arclife.app.domain.ImageAlign
import com.arclife.app.domain.ImageFit
import com.arclife.app.domain.ParticleStyle
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PointMode
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.semantics.clearAndSetSemantics
import com.arclife.app.domain.Motif
import com.arclife.app.ui.theme.Arc
import com.arclife.app.ui.theme.ArcColors
import com.arclife.app.ui.theme.ArcTokens
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.sin
import kotlin.random.Random

/** One loop of the background animation; every moving part repeats a whole number of times. */
private const val LOOP_MS = 120_000

/** 30 FPS cap for particles (nanoseconds per frame). */
private const val PARTICLE_FRAME_NS = 33_333_333L
private const val PARTICLE_COUNT = 42

private class Particle(val x: Float, val y: Float, val size: Float, val speed: Float, val phase: Float, val tint: Int)

private fun makeParticles(seed: Int): List<Particle> {
    val rnd = Random(seed)
    return List(PARTICLE_COUNT) {
        Particle(rnd.nextFloat(), rnd.nextFloat(), 0.6f + rnd.nextFloat(), 0.5f + rnd.nextFloat(), rnd.nextFloat(), rnd.nextInt(3))
    }
}

/**
 * Seasonal particles (snow, sparks, confetti, embers, petals). Its own clock only updates
 * 30 times a second, so it redraws at most at 30 FPS and never recomposes the screen.
 */
@Composable
private fun ParticleLayer(style: ParticleStyle, c: ArcColors, dark: Boolean) {
    val parts = remember(style) { makeParticles(style.ordinal + 11) }
    val time = remember { mutableFloatStateOf(0f) }
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    LaunchedEffect(style, lifecycle) {
        var start = -1L
        var last = 0L
        var offset = 0f
        // Runs only while RESUMED; when paused the loop stops and continues from the same moment.
        lifecycle.repeatOnLifecycle(Lifecycle.State.RESUMED) {
            start = -1L
            val base = offset
            while (true) {
                withFrameNanos { now ->
                    if (start < 0L) start = now
                    if (now - last >= PARTICLE_FRAME_NS) {
                        last = now
                        time.floatValue = base + (now - start) / 1_000_000_000f
                        offset = time.floatValue
                    }
                }
            }
        }
    }
    Spacer(
        Modifier
            .fillMaxSize()
            .drawBehind {
                val tt = time.floatValue
                val tints = listOf(c.primary, c.secondary, c.accent)
                parts.forEach { p ->
                    val unit = size.minDimension / 100f
                    when (style) {
                        ParticleStyle.SNOW -> {
                            val y = ((p.y + tt * 0.025f * p.speed) % 1f) * size.height
                            val x = (p.x + 0.02f * sin(tt * 0.8f * p.speed + p.phase * 6.28f)) * size.width
                            drawCircle(Color.White.copy(alpha = if (dark) 0.55f else 0.85f), unit * 0.55f * p.size, Offset(x, y))
                        }
                        ParticleStyle.SPARKS, ParticleStyle.EMBERS -> {
                            val life = (tt * 0.06f * p.speed + p.phase) % 1f
                            val y = (1f - ((p.y + life) % 1f)) * size.height
                            val x = (p.x + 0.015f * sin(tt * 1.3f + p.phase * 6.28f)) * size.width
                            val col = if (style == ParticleStyle.SPARKS) c.accent else lerp(c.primary, c.accent, 0.4f)
                            val a = (sin(life * PI.toFloat()) * (if (style == ParticleStyle.SPARKS) 0.8f else 0.5f)).coerceIn(0f, 1f)
                            drawCircle(col.copy(alpha = a), unit * (if (style == ParticleStyle.SPARKS) 0.35f else 0.6f) * p.size, Offset(x, y))
                        }
                        ParticleStyle.CONFETTI -> {
                            val y = ((p.y + tt * 0.04f * p.speed) % 1f) * size.height
                            val x = (p.x + 0.03f * sin(tt * 1.1f + p.phase * 6.28f)) * size.width
                            rotate(tt * 90f * p.speed + p.phase * 360f, Offset(x, y)) {
                                drawRect(tints[p.tint].copy(alpha = 0.75f), Offset(x - unit * 0.6f, y - unit * 0.3f), Size(unit * 1.2f * p.size, unit * 0.6f))
                            }
                        }
                        ParticleStyle.PETALS -> {
                            val y = ((p.y + tt * 0.02f * p.speed) % 1f) * size.height
                            val x = (p.x + 0.04f * sin(tt * 0.6f + p.phase * 6.28f)) * size.width
                            val s = unit * 1.1f * p.size
                            rotate(tt * 40f * p.speed + p.phase * 360f, Offset(x, y)) {
                                val petal = Path().apply {
                                    moveTo(x, y - s)
                                    quadraticBezierTo(x + s * 0.7f, y, x, y + s)
                                    quadraticBezierTo(x - s * 0.7f, y, x, y - s)
                                }
                                drawPath(petal, c.primary.copy(alpha = 0.45f))
                            }
                        }
                    }
                }
            }
    )
}

private fun wave(phase: Float, times: Int, offset: Float = 0f): Float = sin(2.0 * PI * (phase * times + offset)).toFloat()

/**
 * Full-screen animated background: a slowly turning gradient, two drifting light orbs, the
 * theme's original geometric motif and a three-depth star field (parallax). Drawing only
 * reads the animation clock inside draw blocks, so it never causes recomposition.
 * With "Remove animations" (or motion 0) everything is drawn once, still.
 */
@Composable
fun ArcBackdrop(modifier: Modifier = Modifier, tokens: ArcTokens = Arc.tokens, still: Boolean = false) {
    val t = tokens
    val animated = !still && t.animate && t.spec.animatedBackground
    val phase: State<Float> = if (animated) {
        val transition = rememberInfiniteTransition(label = "backdrop")
        val speed = t.spec.motion.coerceIn(0.25f, 2f)
        transition.animateFloat(
            initialValue = 0f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(tween((LOOP_MS / speed).toInt(), easing = LinearEasing)),
            label = "phase"
        )
    } else {
        remember { mutableFloatStateOf(0.12f) }
    }
    val c = t.colors
    val softness = 0.55f + t.blur * 0.45f
    Box(modifier.fillMaxSize().clearAndSetSemantics { }) {
        // Base gradient that slowly turns.
        Spacer(
            Modifier
                .fillMaxSize()
                .drawBehind {
                    val p = phase.value
                    val a = 2.0 * PI * p
                    val cx = size.width / 2f
                    val cy = size.height / 2f
                    val d = max(size.width, size.height)
                    val dx = (cos(a) * d / 2).toFloat()
                    val dy = (sin(a) * d / 2).toFloat()
                    drawRect(
                        Brush.linearGradient(
                            listOf(c.background, c.backgroundEnd, c.background),
                            Offset(cx - dx, cy - dy), Offset(cx + dx, cy + dy)
                        )
                    )
                    // Light orbs (soft radial lights), sized by the blur token.
                    val r1 = size.minDimension * 0.75f * softness
                    val o1 = Offset(size.width * (0.2f + 0.12f * wave(p, 2)), size.height * (0.18f + 0.06f * wave(p, 3, 0.25f)))
                    drawCircle(Brush.radialGradient(listOf(c.primary.copy(alpha = 0.22f * t.glow + 0.04f), Color.Transparent), o1, r1), r1, o1)
                    val o2 = Offset(size.width * (0.85f + 0.1f * wave(p, 3, 0.5f)), size.height * (0.72f + 0.08f * wave(p, 2, 0.1f)))
                    drawCircle(Brush.radialGradient(listOf(c.secondary.copy(alpha = 0.18f * t.glow + 0.04f), Color.Transparent), o2, r1), r1, o2)
                }
        )
        // The user's own background image ("Use my own image"), with fit, crop and opacity.
        val bgImage = LocalThemeImages.current.background
        if (bgImage != null) {
            Image(
                bitmap = bgImage,
                contentDescription = null,
                modifier = Modifier.fillMaxSize(),
                contentScale = when (t.spec.imageFit) {
                    ImageFit.CROP -> ContentScale.Crop
                    ImageFit.FIT -> ContentScale.Fit
                    ImageFit.STRETCH -> ContentScale.FillBounds
                },
                alignment = when (t.spec.imageAlign) {
                    ImageAlign.TOP -> Alignment.TopCenter
                    ImageAlign.CENTER -> Alignment.Center
                    ImageAlign.BOTTOM -> Alignment.BottomCenter
                },
                alpha = t.spec.backgroundOpacity
            )
        }
        // Gradient character: a cloak drape, a central glow or a metallic sheen.
        if (t.spec.gradient == GradientStyle.CLOAK || t.spec.gradient == GradientStyle.RADIAL || t.spec.gradient == GradientStyle.SWEEP) {
            Spacer(
                Modifier
                    .fillMaxSize()
                    .drawBehind {
                        val p = phase.value
                        when (t.spec.gradient) {
                            GradientStyle.CLOAK -> {
                                // Vertical folds that sway very slightly, darker towards the hem.
                                val folds = 7
                                for (i in 0 until folds) {
                                    val x0 = size.width * (i / folds.toFloat()) + size.width * 0.01f * wave(p, 2, i * 0.2f)
                                    val w = size.width / folds
                                    drawRect(
                                        Brush.horizontalGradient(
                                            listOf(Color.Transparent, c.primary.copy(alpha = 0.06f + 0.03f * (i % 2)), Color.Transparent),
                                            x0, x0 + w
                                        ),
                                        topLeft = Offset(x0, 0f), size = Size(w, size.height)
                                    )
                                }
                                drawRect(Brush.verticalGradient(listOf(Color.Transparent, Color.Black.copy(alpha = if (t.isDark) 0.35f else 0.08f)), size.height * 0.45f, size.height))
                            }
                            GradientStyle.RADIAL -> {
                                val ctr = Offset(size.width / 2f, size.height * 0.38f)
                                val r = size.maxDimension * 0.6f
                                drawCircle(Brush.radialGradient(listOf(c.primary.copy(alpha = 0.16f * t.glow + 0.04f), Color.Transparent), ctr, r), r, ctr)
                            }
                            else -> {
                                // Brushed-metal sheen sweeping slowly across.
                                val sx = size.width * ((p * 3f) % 1f) * 1.8f - size.width * 0.4f
                                drawRect(
                                    Brush.linearGradient(
                                        listOf(Color.Transparent, c.metalLight.copy(alpha = if (t.isDark) 0.06f else 0.12f), Color.Transparent),
                                        Offset(sx - size.width * 0.3f, 0f), Offset(sx + size.width * 0.3f, size.height)
                                    )
                                )
                            }
                        }
                    }
            )
        }
        // Theme motif.
        if (t.motif != Motif.NONE) {
            Spacer(
                Modifier
                    .fillMaxSize()
                    .drawWithCache {
                        val painter = MotifPainter(t.motif, size)
                        onDrawBehind { painter.draw(this, c, phase.value, t.isDark) }
                    }
            )
        }
        // Seasonal particles: off unless the user turns them on; at most 30 frames a second.
        if (animated && t.spec.particles) ParticleLayer(t.spec.particleStyle, c, t.isDark)
    }
}

/** Builds the motif's static geometry once per size; [draw] only animates it. */
private class MotifPainter(private val motif: Motif, private val size: Size) {
    private val w = size.width
    private val h = size.height
    private val m = min(w, h)
    private val rnd = Random(7)

    private val path = Path()
    private val path2 = Path()
    private val path3 = Path()
    private val points = ArrayList<Offset>()
    private val sizes = ArrayList<Float>()
    private val stars = ArrayList<Path>()

    init {
        when (motif) {
            Motif.STARS_STRIPES -> {
                repeat(16) {
                    points += Offset(rnd.nextFloat() * w, rnd.nextFloat() * h)
                    sizes += m * (0.012f + rnd.nextFloat() * 0.03f)
                    stars += starPath(points.last().x, points.last().y, sizes.last())
                }
            }
            Motif.REACTOR_GRID -> {
                val s = m / 9f
                val hexW = s * 1.732f
                var row = 0
                var y = 0f
                while (y < h + s) {
                    var x = if (row % 2 == 0) 0f else hexW / 2f
                    while (x < w + hexW) {
                        addHex(path, x, y, s * 0.98f)
                        x += hexW
                    }
                    y += s * 1.5f
                    row++
                }
            }
            Motif.STORM -> {
                fun bolt(x0: Float, y0: Float, len: Float) {
                    path.moveTo(x0, y0)
                    var x = x0
                    var y = y0
                    repeat(6) { i ->
                        x += (if (i % 2 == 0) 1 else -1) * len * (0.08f + rnd.nextFloat() * 0.1f)
                        y += len / 6f
                        path.lineTo(x, y)
                    }
                }
                bolt(w * 0.82f, 0f, h * 0.45f)
                bolt(w * 0.12f, h * 0.05f, h * 0.3f)
                bolt(w * 0.55f, h * 0.55f, h * 0.35f)
                var x = -h * 0.3f
                while (x < w) {
                    path2.moveTo(x, 0f)
                    path2.lineTo(x + h * 0.3f, h)
                    x += m / 7f
                }
            }
            Motif.WEB -> {
                fun web(ox: Float, oy: Float, radius: Float, from: Double, to: Double) {
                    val spokes = 9
                    val angles = (0..spokes).map { from + (to - from) * it / spokes }
                    angles.forEach { a ->
                        path.moveTo(ox, oy)
                        path.lineTo(ox + (radius * cos(a)).toFloat(), oy + (radius * sin(a)).toFloat())
                    }
                    for (k in 1..6) {
                        val rr = radius * k / 6.5f
                        angles.forEachIndexed { i, a ->
                            val px = ox + (rr * cos(a)).toFloat()
                            val py = oy + (rr * sin(a)).toFloat()
                            if (i == 0) path.moveTo(px, py) else {
                                val mid = (angles[i - 1] + a) / 2
                                val sag = rr * 0.88f
                                path.quadraticBezierTo(ox + (sag * cos(mid)).toFloat(), oy + (sag * sin(mid)).toFloat(), px, py)
                            }
                        }
                    }
                }
                web(0f, 0f, max(w, h) * 0.75f, 0.0, PI / 2)
                web(w, h, m * 0.55f, PI, PI * 1.5)
            }
            Motif.TRIBAL -> {
                val step = m / 10f
                for (row in 0 until 4) {
                    val y = h - step * (row + 1) * 1.1f
                    var x = -step
                    while (x < w + step) {
                        if (row % 2 == 0) {
                            path.moveTo(x, y)
                            path.lineTo(x + step / 2f, y - step * 0.45f)
                            path.lineTo(x + step, y)
                        } else {
                            path2.moveTo(x + step / 2f, y - step * 0.4f)
                            path2.lineTo(x + step * 0.8f, y)
                            path2.lineTo(x + step * 0.2f, y)
                            path2.close()
                        }
                        x += step
                    }
                }
            }
            Motif.CONSTELLATION -> {
                repeat(24) { points += Offset(rnd.nextFloat() * w, rnd.nextFloat() * h) }
                val maxD = m * 0.33f
                for (i in points.indices) for (j in i + 1 until points.size) {
                    val d = (points[i] - points[j]).getDistance()
                    if (d < maxD) {
                        path.moveTo(points[i].x, points[i].y)
                        path.lineTo(points[j].x, points[j].y)
                    }
                }
            }
            Motif.SAKURA -> {
                repeat(18) {
                    points += Offset(rnd.nextFloat(), rnd.nextFloat())
                    sizes += m * (0.018f + rnd.nextFloat() * 0.022f)
                }
                repeat(10) {
                    val y = rnd.nextFloat() * h
                    val len = w * (0.15f + rnd.nextFloat() * 0.25f)
                    path2.moveTo(w, y)
                    path2.lineTo(w - len, y + len * 0.18f)
                }
            }
            Motif.LEAVES -> {
                for (k in 0 until 10) {
                    val baseY = h * (k + 0.5f) / 10f
                    path.moveTo(0f, baseY)
                    var x = 0f
                    val stepX = w / 24f
                    while (x <= w) {
                        x += stepX
                        val y = baseY + (sin(x / w * 2 * PI * 2 + k * 0.7) * m * 0.03).toFloat()
                        path.lineTo(x, y)
                    }
                }
            }
            Motif.DOTS -> {
                val gap = m / 14f
                var y = gap / 2f
                while (y < h) {
                    var x = gap / 2f
                    while (x < w) {
                        points += Offset(x, y)
                        x += gap
                    }
                    y += gap
                }
            }
            Motif.PLATES -> {
                // Chamfered armour plates in offset rows.
                val pw = m / 4.2f
                val ph = pw * 0.62f
                val ch = pw * 0.12f
                var row = 0
                var y = -ph / 2f
                while (y < h + ph) {
                    var x = if (row % 2 == 0) -pw / 2f else 0f
                    while (x < w + pw) {
                        val l = x + 3f; val r = x + pw - 3f; val tp = y + 3f; val b = y + ph - 3f
                        path.moveTo(l + ch, tp); path.lineTo(r - ch, tp); path.lineTo(r, tp + ch); path.lineTo(r, b - ch)
                        path.lineTo(r - ch, b); path.lineTo(l + ch, b); path.lineTo(l, b - ch); path.lineTo(l, tp + ch); path.close()
                        points += Offset(l + ch * 1.5f, tp + ch * 1.5f)
                        points += Offset(r - ch * 1.5f, b - ch * 1.5f)
                        x += pw
                    }
                    y += ph
                    row++
                }
                // Original angular visor motif (top right): chamfered outline, two eye slots, a ridge.
                val cx = w * 0.74f
                val cy = h * 0.2f
                val s = m * 0.34f
                path2.moveTo(cx - s * 0.55f, cy - s * 0.6f); path2.lineTo(cx + s * 0.55f, cy - s * 0.6f)
                path2.lineTo(cx + s * 0.7f, cy - s * 0.2f); path2.lineTo(cx + s * 0.6f, cy + s * 0.45f)
                path2.lineTo(cx + s * 0.22f, cy + s * 0.78f); path2.lineTo(cx - s * 0.22f, cy + s * 0.78f)
                path2.lineTo(cx - s * 0.6f, cy + s * 0.45f); path2.lineTo(cx - s * 0.7f, cy - s * 0.2f); path2.close()
                path2.moveTo(cx, cy - s * 0.6f); path2.lineTo(cx, cy + s * 0.5f)
                path3.moveTo(cx - s * 0.5f, cy - s * 0.12f); path3.lineTo(cx - s * 0.1f, cy - s * 0.06f)
                path3.lineTo(cx - s * 0.12f, cy + s * 0.02f); path3.lineTo(cx - s * 0.48f, cy - s * 0.03f); path3.close()
                path3.moveTo(cx + s * 0.5f, cy - s * 0.12f); path3.lineTo(cx + s * 0.1f, cy - s * 0.06f)
                path3.lineTo(cx + s * 0.12f, cy + s * 0.02f); path3.lineTo(cx + s * 0.48f, cy - s * 0.03f); path3.close()
            }
            Motif.SHATTER -> {
                val ox = w * 0.18f
                val oy = h * 0.82f
                repeat(11) { i ->
                    var a = (-100.0 + i * 13.0 + rnd.nextFloat() * 8.0) * PI / 180.0
                    var x = ox
                    var y = oy
                    path.moveTo(x, y)
                    val segs = 5 + rnd.nextInt(4)
                    repeat(segs) {
                        a += (rnd.nextFloat() - 0.5f) * 0.5
                        val len = m * (0.06f + rnd.nextFloat() * 0.1f)
                        x += (len * cos(a)).toFloat()
                        y += (len * sin(a)).toFloat()
                        path.lineTo(x, y)
                    }
                }
                for (k in 1..3) {
                    val rr = m * 0.08f * k
                    for (i in 0..10) {
                        val a = (-100.0 + i * 13.0) * PI / 180.0
                        val px = ox + (rr * (0.9f + rnd.nextFloat() * 0.2f) * cos(a)).toFloat()
                        val py = oy + (rr * (0.9f + rnd.nextFloat() * 0.2f) * sin(a)).toFloat()
                        if (i == 0) path2.moveTo(px, py) else path2.lineTo(px, py)
                    }
                }
            }
            Motif.SERPENT -> {
                // Overlapping scale arcs, plus two large crescent horns at the top left.
                val sr = m / 14f
                var row = 0
                var y = h * 0.55f
                while (y < h + sr) {
                    var x = if (row % 2 == 0) 0f else sr
                    while (x < w + sr * 2) {
                        path.addArc(androidx.compose.ui.geometry.Rect(x - sr, y - sr, x + sr, y + sr), 0f, 180f)
                        x += sr * 2
                    }
                    y += sr * 0.9f
                    row++
                }
                val hx = w * 0.18f
                val hy = h * 0.16f
                val hr = m * 0.28f
                path2.moveTo(hx, hy + hr * 0.2f)
                path2.cubicTo(hx - hr * 0.9f, hy, hx - hr * 0.8f, hy - hr * 0.9f, hx - hr * 0.2f, hy - hr * 1.1f)
                path2.cubicTo(hx - hr * 0.5f, hy - hr * 0.6f, hx - hr * 0.4f, hy - hr * 0.1f, hx, hy + hr * 0.2f)
                path2.moveTo(hx + hr * 0.5f, hy + hr * 0.2f)
                path2.cubicTo(hx + hr * 1.4f, hy, hx + hr * 1.3f, hy - hr * 0.9f, hx + hr * 0.7f, hy - hr * 1.1f)
                path2.cubicTo(hx + hr * 1.0f, hy - hr * 0.6f, hx + hr * 0.9f, hy - hr * 0.1f, hx + hr * 0.5f, hy + hr * 0.2f)
            }
            Motif.RANGOLI -> {
                val cx = w * 0.82f
                val cy = h * 0.8f
                for (ring in 1..3) {
                    val rr = m * 0.12f * ring
                    val petals = 8 * ring
                    for (i in 0 until petals) {
                        val a = 2 * PI * i / petals
                        val a1 = a - PI / petals
                        val a2 = a + PI / petals
                        val inner = rr * 0.55f
                        path.moveTo(cx + (inner * cos(a1)).toFloat(), cy + (inner * sin(a1)).toFloat())
                        path.quadraticBezierTo(cx + (rr * 1.15f * cos(a)).toFloat(), cy + (rr * 1.15f * sin(a)).toFloat(),
                            cx + (inner * cos(a2)).toFloat(), cy + (inner * sin(a2)).toFloat())
                        points += Offset(cx + (rr * 1.25f * cos(a)).toFloat(), cy + (rr * 1.25f * sin(a)).toFloat())
                    }
                }
                points += Offset(cx, cy)
            }
            Motif.CRYSTALS -> {
                repeat(7) {
                    val x = rnd.nextFloat() * w
                    val y = rnd.nextFloat() * h
                    val r = m * (0.04f + rnd.nextFloat() * 0.06f)
                    points += Offset(x, y)
                    sizes += r
                }
                for (i in 0 until 6) {
                    val a = i * PI / 3
                    val ex = cos(a).toFloat()
                    val ey = sin(a).toFloat()
                    path.moveTo(0f, 0f); path.lineTo(ex, ey)
                    for (b in listOf(0.45f, 0.7f)) {
                        val bx = ex * b
                        val by = ey * b
                        val l = 0.22f
                        path.moveTo(bx, by); path.lineTo(bx + (l * cos(a + PI / 4)).toFloat(), by + (l * sin(a + PI / 4)).toFloat())
                        path.moveTo(bx, by); path.lineTo(bx + (l * cos(a - PI / 4)).toFloat(), by + (l * sin(a - PI / 4)).toFloat())
                    }
                }
            }
            Motif.FIREWORKS -> {
                repeat(5) {
                    points += Offset(w * (0.12f + rnd.nextFloat() * 0.76f), h * (0.08f + rnd.nextFloat() * 0.45f))
                    sizes += m * (0.12f + rnd.nextFloat() * 0.1f)
                }
            }
            Motif.MANDALA, Motif.NONE -> Unit
        }
    }

    private fun addHex(p: Path, cx: Float, cy: Float, r: Float) {
        for (i in 0..5) {
            val a = (60.0 * i - 30.0) * PI / 180.0
            val x = cx + (r * cos(a)).toFloat()
            val y = cy + (r * sin(a)).toFloat()
            if (i == 0) p.moveTo(x, y) else p.lineTo(x, y)
        }
        p.close()
    }

    fun draw(scope: DrawScope, c: ArcColors, phase: Float, dark: Boolean) = with(scope) {
        val line = if (dark) c.heading else c.primary
        val k = if (dark) 1f else 0.7f
        when (motif) {
            Motif.STARS_STRIPES -> {
                // Diagonal stripes across the top-right corner.
                rotate(-28f, Offset(w, 0f)) {
                    val stripe = m * 0.035f
                    for (i in 0 until 7) {
                        drawRect(
                            color = if (i % 2 == 0) c.primary.copy(alpha = 0.10f * k) else line.copy(alpha = 0.05f * k),
                            topLeft = Offset(w * 0.25f, -m * 0.05f + i * stripe * 1.6f),
                            size = Size(w * 1.2f, stripe)
                        )
                    }
                }
                // No scattered small stars: they read as falling snow on a phone screen.
                // Large slow-turning outline star, bottom left.
                rotate(phase * 360f, Offset(w * 0.12f, h * 0.88f)) {
                    drawPath(starPath(w * 0.12f, h * 0.88f, m * 0.38f), c.secondary.copy(alpha = 0.10f * k), style = Stroke(width = 2f * density))
                }
                drawLine(c.metalMid.copy(alpha = 0.18f * k), Offset(0f, h * 0.62f), Offset(w, h * 0.55f), 1.2f * density)
                drawLine(c.primary.copy(alpha = 0.16f * k), Offset(0f, h * 0.64f), Offset(w, h * 0.57f), 1.2f * density)
            }
            Motif.REACTOR_GRID -> {
                drawPath(path, c.accent.copy(alpha = 0.06f * k), style = Stroke(width = 1f * density))
                val ctr = Offset(w * 0.85f, h * 0.82f)
                val r = m * 0.42f
                drawCircle(c.accent.copy(alpha = 0.12f * k), r, ctr, style = Stroke(1.5f * density))
                drawCircle(c.secondary.copy(alpha = 0.10f * k), r * 0.72f, ctr, style = Stroke(1.5f * density))
                rotate(phase * 360f * 3, ctr) {
                    for (i in 0 until 10) {
                        drawArc(
                            c.accent.copy(alpha = 0.18f * k), i * 36f, 22f, false,
                            Offset(ctr.x - r * 0.86f, ctr.y - r * 0.86f), Size(r * 1.72f, r * 1.72f),
                            style = Stroke(width = 4f * density)
                        )
                    }
                }
            }
            Motif.STORM -> {
                drawPath(path2, line.copy(alpha = 0.035f * k), style = Stroke(width = 1f * density))
                val flash = max(0f, wave(phase, 14)).pow(24)
                drawPath(path, c.accent.copy(alpha = (0.10f + 0.5f * flash) * k), style = Stroke(width = (2f + 3f * flash) * density, cap = StrokeCap.Round))
                if (flash > 0.02f) drawRect(c.accent.copy(alpha = 0.06f * flash * k))
            }
            Motif.WEB -> drawPath(path, line.copy(alpha = 0.07f * k), style = Stroke(width = 1f * density))
            Motif.MANDALA -> {
                val ctr = Offset(w * 0.8f, h * 0.2f)
                val r = m * 0.48f
                for (i in 1..4) drawCircle(c.primary.copy(alpha = 0.08f * k), r * i / 4f, ctr, style = Stroke(1.2f * density))
                rotate(phase * 360f, ctr) {
                    drawPath(starPath(ctr.x, ctr.y, r * 0.8f, r * 0.55f, 12), c.accent.copy(alpha = 0.12f * k), style = Stroke(1.4f * density))
                }
                rotate(-phase * 360f * 2, ctr) {
                    for (i in 0 until 24) {
                        val a = i * 15.0 * PI / 180.0
                        drawCircle(c.primary.copy(alpha = 0.16f * k), 2.2f * density, Offset(ctr.x + (r * 0.92f * cos(a)).toFloat(), ctr.y + (r * 0.92f * sin(a)).toFloat()))
                    }
                }
            }
            Motif.TRIBAL -> {
                drawPath(path, c.primary.copy(alpha = 0.12f * k), style = Stroke(width = 1.6f * density))
                drawPath(path2, c.metalMid.copy(alpha = 0.07f * k))
                // A slow shimmer sweeping across the pattern.
                val sx = w * (phase * 4f % 1f) * 1.6f - w * 0.3f
                drawRect(
                    Brush.horizontalGradient(listOf(Color.Transparent, c.accent.copy(alpha = 0.06f * k), Color.Transparent), sx - w * 0.2f, sx + w * 0.2f),
                    topLeft = Offset(0f, h * 0.5f), size = Size(w, h * 0.5f)
                )
            }
            Motif.CONSTELLATION -> {
                // Constellation lines only; no twinkling dots (they looked like snow).
                drawPath(path, c.accent.copy(alpha = 0.08f * k), style = Stroke(width = 1f * density))
            }
            Motif.SAKURA -> {
                drawPath(path2, c.accent.copy(alpha = 0.06f * k), style = Stroke(width = 1.4f * density, cap = StrokeCap.Round))
                points.forEachIndexed { i, pt ->
                    val speed = 2 + i % 3
                    val y = ((pt.y + phase * speed) % 1f) * (h + 40f * density) - 20f * density
                    val x = (pt.x + 0.04f * wave(phase, speed * 3, pt.x)) * w
                    val s = sizes[i]
                    rotate(phase * 360f * speed + i * 40f, Offset(x, y)) {
                        val petal = Path().apply {
                            moveTo(x, y - s)
                            quadraticBezierTo(x + s * 0.8f, y, x, y + s)
                            quadraticBezierTo(x - s * 0.8f, y, x, y - s)
                        }
                        drawPath(petal, c.primary.copy(alpha = 0.22f * k))
                    }
                }
            }
            Motif.LEAVES -> {
                translate(top = 6f * density * wave(phase, 3)) {
                    drawPath(path, c.primary.copy(alpha = 0.09f * k), style = Stroke(width = 1.2f * density))
                }
            }
            Motif.DOTS -> drawPoints(points, PointMode.Points, line.copy(alpha = 0.10f * k), strokeWidth = 2.4f * density, cap = StrokeCap.Round)
            Motif.PLATES -> {
                drawPath(path, Brush.linearGradient(listOf(c.metalLight.copy(alpha = 0.09f * k), c.metalDark.copy(alpha = 0.05f * k))), style = Stroke(width = 1.2f * density))
                drawPoints(points, PointMode.Points, c.metalMid.copy(alpha = 0.22f * k), strokeWidth = 2.6f * density, cap = StrokeCap.Round)
                drawPath(path2, c.metalMid.copy(alpha = 0.16f * k), style = Stroke(width = 2f * density))
                val pulse = 0.5f + 0.5f * wave(phase, 12)
                drawPath(path3, c.accent.copy(alpha = (0.18f + 0.22f * pulse) * k))
            }
            Motif.SHATTER -> {
                val pulse = 0.6f + 0.4f * wave(phase, 10)
                drawPath(path, c.accent.copy(alpha = 0.16f * pulse * k), style = Stroke(width = 1.8f * density, cap = StrokeCap.Round))
                drawPath(path2, c.secondary.copy(alpha = 0.10f * k), style = Stroke(width = 1.2f * density))
            }
            Motif.SERPENT -> {
                translate(left = 4f * density * wave(phase, 3)) {
                    drawPath(path, c.primary.copy(alpha = 0.09f * k), style = Stroke(width = 1.2f * density))
                }
                drawPath(path2, Brush.linearGradient(listOf(c.secondary.copy(alpha = 0.22f * k), c.metalLight.copy(alpha = 0.10f * k))))
            }
            Motif.RANGOLI -> {
                val ctr = points.lastOrNull() ?: Offset(w / 2f, h / 2f)
                rotate(phase * 360f, ctr) {
                    drawPath(path, c.primary.copy(alpha = 0.13f * k), style = Stroke(width = 1.4f * density))
                    points.forEachIndexed { i, pt ->
                        drawCircle((if (i % 2 == 0) c.accent else c.secondary).copy(alpha = 0.22f * k), 2.2f * density, pt)
                    }
                }
            }
            Motif.CRYSTALS -> {
                points.forEachIndexed { i, pt ->
                    val r = sizes[i]
                    rotate(phase * 360f * (if (i % 2 == 0) 1 else -1), pt) {
                        translate(pt.x, pt.y) {
                            scale(r, r, Offset.Zero) {
                                drawPath(path, line.copy(alpha = 0.16f * k), style = Stroke(width = 1.4f * density / r, cap = StrokeCap.Round))
                            }
                        }
                    }
                }
            }
            Motif.FIREWORKS -> {
                points.forEachIndexed { i, ctr ->
                    val life = (phase * 18f + i * 0.21f) % 1f
                    val rr = sizes[i] * life
                    val alpha = (1f - life) * 0.35f * k
                    val col = when (i % 3) { 0 -> c.primary; 1 -> c.secondary; else -> c.accent }
                    for (j in 0 until 14) {
                        val a = j * 2 * PI / 14
                        val e = Offset(ctr.x + (rr * cos(a)).toFloat(), ctr.y + (rr * sin(a)).toFloat())
                        val s0 = Offset(ctr.x + (rr * 0.7f * cos(a)).toFloat(), ctr.y + (rr * 0.7f * sin(a)).toFloat())
                        drawLine(col.copy(alpha = alpha), s0, e, 1.6f * density, StrokeCap.Round)
                    }
                }
            }
            Motif.NONE -> Unit
        }
        Unit
    }
}
