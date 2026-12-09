package com.arclife.app.ui.theme

import android.content.Context
import android.os.Build
import android.provider.Settings
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.CornerBasedShape
import androidx.compose.foundation.shape.RoundedCornerShape
import com.arclife.app.domain.CornerStyle
import com.arclife.app.domain.GradientStyle
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.remember
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.arclife.app.data.prefs.AppSettings
import com.arclife.app.data.prefs.Appearance
import com.arclife.app.domain.DesignRules
import com.arclife.app.domain.Emblem
import com.arclife.app.domain.Motif
import com.arclife.app.domain.Palette
import com.arclife.app.domain.TextSpec
import com.arclife.app.domain.ThemeMode
import com.arclife.app.domain.ThemePacks
import com.arclife.app.domain.ThemeSpec

/** Every colour a screen may use. Screens never hard-code colours. */
@Immutable
data class ArcColors(
    val background: Color,
    val backgroundEnd: Color,
    val surface: Color,
    val surfaceHigh: Color,
    val onBackground: Color,
    val heading: Color,
    val muted: Color,
    val primary: Color,
    val onPrimary: Color,
    val secondary: Color,
    val onSecondary: Color,
    val accent: Color,
    val onAccent: Color,
    val outline: Color,
    val success: Color,
    val warning: Color,
    val danger: Color,
    val onDanger: Color,
    val metalLight: Color,
    val metalMid: Color,
    val metalDark: Color
)

fun Palette.toArcColors() = ArcColors(
    background = Color(background), backgroundEnd = Color(backgroundEnd),
    surface = Color(surface), surfaceHigh = Color(surfaceHigh),
    onBackground = Color(onBackground), heading = Color(heading), muted = Color(muted),
    primary = Color(primary), onPrimary = Color(onPrimary),
    secondary = Color(secondary), onSecondary = Color(onSecondary),
    accent = Color(accent), onAccent = Color(onAccent), outline = Color(outline),
    success = Color(success), warning = Color(warning), danger = Color(danger), onDanger = Color(onDanger),
    metalLight = Color(metalLight), metalMid = Color(metalMid), metalDark = Color(metalDark)
)

/**
 * The design tokens. Read them with [Arc.tokens] (or [Arc.colors]) inside any composable.
 * Spacing uses a 4 dp grid multiplied by the theme's spacing token: [space] (3) = 12 dp at 1.0.
 */
@Immutable
class ArcTokens(
    val spec: ThemeSpec,
    val text: TextSpec,
    val colors: ArcColors,
    val isDark: Boolean,
    /** System "remove animations" setting. */
    val reduceMotion: Boolean,
    val headingFont: FontFamily,
    val bodyFont: FontFamily
) {
    val motif: Motif get() = spec.motif
    val emblem: Emblem get() = spec.emblem
    val glow: Float get() = spec.glow
    val blur: Float get() = spec.blur

    /** True when decorative animation should run. */
    val animate: Boolean get() = !reduceMotion && spec.motion > 0f

    val corner: Dp = roundedDp(spec.cornerDp).dp
    val cornerSmall: Dp = (roundedDp(spec.cornerDp) * 0.6f).dp
    val elevation: Dp = spec.elevationDp.dp

    /** Angular packs (Doom, Iron Man, Panther, Hulk) cut their corners instead of rounding them. */
    val angular: Boolean get() = spec.cornerStyle == CornerStyle.ANGULAR
    val shape: CornerBasedShape = cornerShape(spec.cornerStyle, corner)
    val shapeSmall: CornerBasedShape = cornerShape(spec.cornerStyle, cornerSmall)
    val pill = RoundedCornerShape(percent = 50)

    fun space(units: Int): Dp = (units * 4 * spec.spacing).dp

    /** Animation length for a base duration, 0 when motion is off. */
    fun duration(baseMs: Int): Int = DesignRules.durationMs(baseMs, spec.motion, reduceMotion)

    /** Card fill: more see-through with a higher glass token. */
    val glassFill: Color = colors.surface.copy(alpha = (1f - spec.glass * if (isDark) 0.62f else 0.5f).coerceIn(0.3f, 1f))
    val glassFillHigh: Color = colors.surfaceHigh.copy(alpha = (1f - spec.glass * 0.4f).coerceIn(0.55f, 1f))

    /** Light catching the top edge of a glass card. */
    val glassBorder: Brush = Brush.verticalGradient(
        listOf(
            Color.White.copy(alpha = if (isDark) 0.22f else 0.7f),
            colors.outline.copy(alpha = if (isDark) 0.18f else 0.35f)
        )
    )

    val primaryGradient: Brush = when (spec.gradient) {
        GradientStyle.LINEAR -> Brush.horizontalGradient(listOf(colors.primary, lerp(colors.primary, colors.secondary, 0.45f)))
        GradientStyle.DIAGONAL -> Brush.linearGradient(listOf(colors.primary, lerp(colors.primary, colors.secondary, 0.55f)))
        // A cape-like drape: lit fold at the top, deep shadow below.
        GradientStyle.CLOAK -> Brush.verticalGradient(
            listOf(lerp(colors.primary, colors.metalLight, 0.18f), colors.primary, lerp(colors.primary, Color.Black, 0.38f))
        )
        GradientStyle.RADIAL -> Brush.radialGradient(listOf(lerp(colors.primary, colors.accent, 0.35f), colors.primary, lerp(colors.primary, colors.secondary, 0.4f)))
        GradientStyle.SWEEP -> Brush.linearGradient(
            listOf(colors.primary, lerp(colors.primary, colors.metalLight, 0.35f), colors.primary, lerp(colors.primary, colors.metalDark, 0.4f))
        )
    }
    val accentGradient: Brush = Brush.linearGradient(listOf(colors.secondary, colors.accent))

    /** Brushed steel: light, mid, dark bands. */
    val metalBrush: Brush = Brush.linearGradient(
        listOf(colors.metalLight, colors.metalMid, colors.metalDark, colors.metalMid, colors.metalLight)
    )

    /** Text that sits on [primaryGradient]. */
    val onPrimaryGradient: Color get() = colors.onPrimary
}

private val LocalArcTokens = compositionLocalOf { fallbackTokens() }

private fun fallbackTokens(): ArcTokens {
    val spec = ThemePacks.default
    return ArcTokens(
        spec = spec, text = TextSpec(), colors = DesignRules.palette(spec, true).toArcColors(), isDark = true,
        reduceMotion = false, headingFont = FontFamily.SansSerif, bodyFont = FontFamily.SansSerif
    )
}

object Arc {
    val tokens: ArcTokens
        @Composable @ReadOnlyComposable get() = LocalArcTokens.current
    val colors: ArcColors
        @Composable @ReadOnlyComposable get() = LocalArcTokens.current.colors
}

/** Android's "Remove animations" accessibility setting (animator scale 0). */
fun systemReduceMotion(context: Context): Boolean = try {
    Settings.Global.getFloat(context.contentResolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f) == 0f
} catch (e: Exception) {
    false
}

/** Root theme: resolves the saved appearance + settings into tokens and a Material theme. */
@Composable
fun ArcTheme(appearance: Appearance, settings: AppSettings, content: @Composable () -> Unit) {
    ArcThemeFromSpec(
        spec = appearance.theme,
        text = appearance.text,
        themeMode = settings.themeMode,
        wallpaperColors = settings.dynamicColor,
        content = content
    )
}

/** Theme from explicit specs; also used for live previews in Theme Studio. */
@Composable
fun ArcThemeFromSpec(
    spec: ThemeSpec,
    text: TextSpec,
    themeMode: ThemeMode,
    wallpaperColors: Boolean = false,
    content: @Composable () -> Unit
) {
    val context = LocalContext.current
    val dark = DesignRules.isDark(spec.mode, themeMode, isSystemInDarkTheme())
    val reduceMotion = remember { systemReduceMotion(context) }
    val base = remember(spec, text, dark) { DesignRules.palette(spec, dark, text).toArcColors() }
    val colors = if (wallpaperColors && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
        val dyn = if (dark) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
        base.copy(
            primary = dyn.primary, onPrimary = dyn.onPrimary,
            secondary = dyn.secondary, onSecondary = dyn.onSecondary,
            accent = dyn.tertiary, onAccent = dyn.onTertiary
        )
    } else base
    val headingFont = remember(text.headingFont) { ArcFonts.family(text.headingFont, context) }
    val bodyFont = remember(text.bodyFont) { ArcFonts.family(text.bodyFont, context) }
    val tokens = remember(spec, text, colors, dark, reduceMotion, headingFont, bodyFont) {
        ArcTokens(spec, text, colors, dark, reduceMotion, headingFont, bodyFont)
    }
    val scheme = remember(colors, dark) { colors.toScheme(dark) }
    val typography = remember(text, colors.heading, headingFont, bodyFont) {
        arcTypography(text, headingFont, bodyFont, colors.heading)
    }
    val shapes = remember(spec.cornerDp, spec.cornerStyle) {
        val st = spec.cornerStyle
        Shapes(
            extraSmall = cornerShape(st, (roundedDp(spec.cornerDp) * 0.3f).dp),
            small = cornerShape(st, (roundedDp(spec.cornerDp) * 0.45f).dp),
            medium = cornerShape(st, (roundedDp(spec.cornerDp) * 0.65f).dp),
            large = cornerShape(st, roundedDp(spec.cornerDp).dp),
            extraLarge = cornerShape(st, (roundedDp(spec.cornerDp) * 1.3f).dp)
        )
    }
    CompositionLocalProvider(LocalArcTokens provides tokens) {
        MaterialTheme(colorScheme = scheme, typography = typography, shapes = shapes) {
            CompositionLocalProvider(LocalContentColor provides colors.onBackground, content = content)
        }
    }
}

private fun ArcColors.toScheme(dark: Boolean): ColorScheme {
    val primaryContainer = lerp(primary, background, 0.68f)
    val secondaryContainer = lerp(secondary, background, 0.72f)
    val tertiaryContainer = lerp(accent, background, 0.72f)
    val highest = lerp(surfaceHigh, metalMid, 0.08f)
    return if (dark) darkColorScheme(
        primary = primary, onPrimary = onPrimary,
        primaryContainer = primaryContainer, onPrimaryContainer = heading,
        secondary = secondary, onSecondary = onSecondary,
        secondaryContainer = secondaryContainer, onSecondaryContainer = onBackground,
        tertiary = accent, onTertiary = onAccent,
        tertiaryContainer = tertiaryContainer, onTertiaryContainer = onBackground,
        background = background, onBackground = onBackground,
        surface = surface, onSurface = onBackground,
        surfaceVariant = surfaceHigh, onSurfaceVariant = muted,
        surfaceTint = primary,
        inverseSurface = onBackground, inverseOnSurface = background, inversePrimary = lerp(primary, Color.Black, 0.3f),
        error = danger, onError = onDanger,
        errorContainer = lerp(danger, background, 0.7f), onErrorContainer = onBackground,
        outline = outline, outlineVariant = outline.copy(alpha = 0.5f),
        scrim = Color.Black,
        surfaceBright = surfaceHigh, surfaceDim = background,
        surfaceContainer = surfaceHigh, surfaceContainerHigh = surfaceHigh, surfaceContainerHighest = highest,
        surfaceContainerLow = surface, surfaceContainerLowest = background
    ) else lightColorScheme(
        primary = primary, onPrimary = onPrimary,
        primaryContainer = lerp(primary, Color.White, 0.82f), onPrimaryContainer = heading,
        secondary = secondary, onSecondary = onSecondary,
        secondaryContainer = lerp(secondary, Color.White, 0.84f), onSecondaryContainer = onBackground,
        tertiary = accent, onTertiary = onAccent,
        tertiaryContainer = lerp(accent, Color.White, 0.82f), onTertiaryContainer = onBackground,
        background = background, onBackground = onBackground,
        surface = surface, onSurface = onBackground,
        surfaceVariant = lerp(surface, metalMid, 0.12f), onSurfaceVariant = muted,
        surfaceTint = primary,
        inverseSurface = onBackground, inverseOnSurface = background, inversePrimary = lerp(primary, Color.White, 0.4f),
        error = danger, onError = onDanger,
        errorContainer = lerp(danger, Color.White, 0.85f), onErrorContainer = onBackground,
        outline = outline, outlineVariant = outline.copy(alpha = 0.5f),
        scrim = Color.Black,
        surfaceBright = surfaceHigh, surfaceDim = background,
        surfaceContainer = surface, surfaceContainerHigh = surfaceHigh, surfaceContainerHighest = lerp(surface, metalMid, 0.1f),
        surfaceContainerLow = surface, surfaceContainerLowest = surfaceHigh
    )
}

/**
 * Material type scale rebuilt from the user's [TextSpec]: fonts, size, weight, letter spacing
 * and line height. Sizes are in sp, so the phone's own font-size setting still applies on top.
 */
fun arcTypography(text: TextSpec, heading: FontFamily, body: FontFamily, headingColor: Color): Typography {
    val t = text.normalized()
    val base = Typography()
    val headW = FontWeight(t.headingWeight)
    val titleW = FontWeight((t.weight + 100).coerceIn(500, 800))
    val bodyW = FontWeight(t.weight)
    val labelW = FontWeight(t.weight.coerceAtLeast(500))
    val headFix = ArcFonts.sizeFix(t.headingFont)
    val bodyFix = ArcFonts.sizeFix(t.bodyFont)

    fun TextStyle.tune(family: FontFamily, weight: FontWeight, fix: Float, color: Color = Color.Unspecified): TextStyle {
        val size = (if (fontSize.isSp) fontSize.value else 14f) * t.scale * fix
        val line = (if (lineHeight.isSp) lineHeight.value * t.scale * fix else size * 1.35f) * t.lineHeight
        val spacing = (if (letterSpacing.isSp) letterSpacing.value else 0f) + t.letterSpacing * size
        return copy(
            fontFamily = family, fontWeight = weight, color = color,
            fontSize = size.sp, lineHeight = line.coerceAtLeast(size * 1.05f).sp, letterSpacing = spacing.sp
        )
    }

    return Typography(
        displayLarge = base.displayLarge.tune(heading, headW, headFix, headingColor),
        displayMedium = base.displayMedium.tune(heading, headW, headFix, headingColor),
        displaySmall = base.displaySmall.tune(heading, headW, headFix, headingColor),
        headlineLarge = base.headlineLarge.tune(heading, headW, headFix, headingColor),
        headlineMedium = base.headlineMedium.tune(heading, headW, headFix, headingColor),
        headlineSmall = base.headlineSmall.tune(heading, headW, headFix, headingColor),
        titleLarge = base.titleLarge.tune(heading, headW, headFix),
        titleMedium = base.titleMedium.tune(heading, titleW, headFix),
        titleSmall = base.titleSmall.tune(heading, titleW, headFix),
        bodyLarge = base.bodyLarge.tune(body, bodyW, bodyFix),
        bodyMedium = base.bodyMedium.tune(body, bodyW, bodyFix),
        bodySmall = base.bodySmall.tune(body, bodyW, bodyFix),
        labelLarge = base.labelLarge.tune(body, labelW, bodyFix),
        labelMedium = base.labelMedium.tune(body, labelW, bodyFix),
        labelSmall = base.labelSmall.tune(body, labelW, bodyFix)
    )
}

/** Rounded or cut ("angular") corners of the given size. */
fun cornerShape(style: CornerStyle, size: Dp): CornerBasedShape =
    // Always rounded: "Angular" packs get slightly tighter curves, never sharp or cut corners.
    RoundedCornerShape(if (style == CornerStyle.ANGULAR) size * 0.75f else size)

/** Premium look: every card and button keeps at least a 16 dp radius. */
fun roundedDp(cornerDp: Int): Int = cornerDp.coerceIn(MIN_CORNER_DP, 36)

const val MIN_CORNER_DP = 16
