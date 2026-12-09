package com.arclife.app.ui.design

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.arclife.app.data.prefs.Branding
import com.arclife.app.domain.LogoShape
import com.arclife.app.ui.theme.Arc

/** The user's app name/logo settings, provided at the app root. */
val LocalBranding = compositionLocalOf { Branding() }

/** The decoded custom logo, or null to use the theme's emblem. */
val LocalBrandLogo = compositionLocalOf<ImageBitmap?> { null }

fun logoShape(shape: LogoShape): Shape = if (shape == LogoShape.CIRCLE) CircleShape else RoundedCornerShape(22)

/** The app's logo: the user's own image when set, otherwise the theme's emblem. */
@Composable
fun BrandLogo(size: Dp, modifier: Modifier = Modifier, spin: Float = 0f, decorative: Boolean = true) {
    val branding = LocalBranding.current
    val logo = LocalBrandLogo.current
    val t = Arc.tokens
    val label = if (decorative) null else "${branding.displayName} logo"
    if (logo != null) {
        val shape = logoShape(branding.logoShape)
        Image(
            bitmap = logo,
            contentDescription = label,
            contentScale = ContentScale.Crop,
            modifier = modifier
                .size(size)
                .glow(t.colors.accent, t.glow * 0.6f, size / 2, 8.dp)
                .clip(shape)
                .border(1.5.dp, t.metalBrush, shape)
        )
    } else {
        ThemeEmblem(size, modifier, spin = spin, description = label)
    }
}

/**
 * The theme's emblem: the user's own emblem/shield image for this theme when set
 * ("Use my own image"), otherwise the original vector emblem.
 */
@Composable
fun ThemeEmblem(size: Dp, modifier: Modifier = Modifier, spin: Float = 0f, description: String? = null) {
    val t = Arc.tokens
    val own = LocalThemeImages.current.emblem
    if (own != null) {
        Image(
            bitmap = own,
            contentDescription = description,
            contentScale = if (t.spec.imageFit == com.arclife.app.domain.ImageFit.FIT) ContentScale.Fit else ContentScale.Crop,
            alpha = t.spec.emblemOpacity,
            modifier = modifier
                .size(size)
                .glow(t.colors.accent, t.glow * 0.5f, size / 2, 8.dp)
                .clip(CircleShape)
                .border(1.5.dp, t.metalBrush, CircleShape)
        )
    } else {
        EmblemView(t.emblem, size, modifier, spin = spin, description = description)
    }
}

/**
 * In-app splash in the current theme: the emblem (or the user's logo) powers up inside a
 * rotating glow ring while the app name fades in. Calls [onFinished] after [minMillis].
 * No AndroidX SplashScreen library is used.
 */
@Composable
fun ArcSplash(onFinished: () -> Unit, minMillis: Int = 1400) {
    val t = Arc.tokens
    val c = t.colors
    val branding = LocalBranding.current
    val reveal = remember { Animatable(if (t.animate) 0f else 1f) }
    val spin: State<Float> = if (t.animate) {
        rememberInfiniteTransition(label = "splash").animateFloat(
            0f, 1f, infiniteRepeatable(tween(2400, easing = LinearEasing)), label = "spin"
        )
    } else remember { mutableFloatStateOf(0f) }
    LaunchedEffect(Unit) {
        if (t.animate) reveal.animateTo(1f, tween(900, easing = FastOutSlowInEasing))
        kotlinx.coroutines.delay((if (t.animate) minMillis - 900 else 350).toLong().coerceAtLeast(0L))
        onFinished()
    }
    Box(
        Modifier
            .fillMaxSize()
            .semantics { contentDescription = "${branding.displayName} is starting" },
        contentAlignment = Alignment.Center
    ) {
        ArcBackdrop()
        Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
            Box(contentAlignment = Alignment.Center) {
                Canvas(Modifier.size(196.dp)) {
                    val r = size.minDimension / 2f
                    rotate(spin.value * 360f) {
                        drawArc(
                            brush = Brush.sweepGradient(listOf(Color.Transparent, c.accent, c.primary, Color.Transparent)),
                            startAngle = 0f, sweepAngle = 300f * reveal.value, useCenter = false,
                            topLeft = Offset(4.dp.toPx(), 4.dp.toPx()), size = Size(size.width - 8.dp.toPx(), size.height - 8.dp.toPx()),
                            style = Stroke(width = 3.dp.toPx(), cap = StrokeCap.Round)
                        )
                    }
                    drawCircle(c.metalMid.copy(alpha = 0.25f), r - 14.dp.toPx(), style = Stroke(1.dp.toPx()))
                }
                BrandLogo(
                    size = 128.dp,
                    spin = spin.value * 0.25f,
                    modifier = Modifier.graphicsLayer {
                        val s = 0.7f + 0.3f * reveal.value
                        scaleX = s
                        scaleY = s
                        alpha = reveal.value
                    }
                )
            }
            Spacer(Modifier.height(28.dp))
            Text(
                branding.displayName,
                style = MaterialTheme.typography.headlineMedium.copy(letterSpacing = 6.sp),
                color = c.heading,
                textAlign = TextAlign.Center,
                modifier = Modifier
                    .padding(horizontal = 24.dp)
                    .graphicsLayer { alpha = reveal.value; translationY = (1f - reveal.value) * 24f }
            )
            Spacer(Modifier.height(8.dp))
            Text(
                "LIFE  ·  FITNESS  ·  ROUTINE",
                style = MaterialTheme.typography.labelMedium.copy(letterSpacing = 3.sp),
                color = c.muted,
                modifier = Modifier.graphicsLayer { alpha = reveal.value }
            )
            Spacer(Modifier.height(24.dp))
            Box(
                Modifier
                    .size(width = 120.dp, height = 3.dp)
                    .clip(RoundedCornerShape(2.dp))
                    .drawBehind {
                        drawRect(c.metalDark.copy(alpha = 0.4f))
                        drawRect(t.primaryGradient, size = Size(size.width * reveal.value, size.height))
                    }
            )
        }
    }
}
