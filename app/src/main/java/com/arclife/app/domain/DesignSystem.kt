package com.arclife.app.domain

/*
 * ARC LIFE design engine (pure Kotlin, unit-tested).
 *
 * A [ThemeSpec] is the editable, saveable description of a theme: a handful of key colours
 * plus effect/shape/motion tokens. [DesignRules.palette] turns it into a full, contrast-checked
 * [Palette] for light or dark mode. The UI layer only ever reads colours from that palette.
 * All colours are opaque 0xAARRGGBB longs.
 */

/** Decorative background pattern. All are original geometric vector drawings. */
enum class Motif(val label: String) {
    STARS_STRIPES("Stars & stripes"),
    REACTOR_GRID("Tech grid"),
    STORM("Storm bolts"),
    WEB("Web lines"),
    MANDALA("Mandala rings"),
    TRIBAL("Geometric chevrons"),
    CONSTELLATION("Constellation"),
    SAKURA("Petals & speed lines"),
    LEAVES("Contour lines"),
    DOTS("Dot grid"),
    PLATES("Armour plates"),
    SHATTER("Gamma shatter"),
    SERPENT("Serpent scales"),
    RANGOLI("Rangoli"),
    CRYSTALS("Ice crystals"),
    FIREWORKS("Firework bursts"),
    NONE("None");

    companion object {
        fun from(name: String?): Motif = entries.firstOrNull { it.name == name } ?: NONE
    }
}

/** The round emblem on the splash screen and the default logo. Original vector art only. */
enum class Emblem(val label: String) {
    ARC("ARC ring"),
    STAR_SHIELD("Star shield"),
    REACTOR("Reactor core"),
    BOLT("Storm bolt"),
    WEB("Web disc"),
    MANDALA("Mystic mandala"),
    CHEVRON("Chevron mask"),
    HEX("Hex alliance"),
    PETAL("Blossom"),
    LEAF("Leaf"),
    MASK("Iron mask"),
    GAMMA("Gamma burst"),
    HORNS("Twin crescents"),
    LOTUS("Lotus"),
    SNOWFLAKE("Snowflake"),
    DIYA("Diya flame"),
    BURST("Starburst");

    companion object {
        fun from(name: String?): Emblem = entries.firstOrNull { it.name == name } ?: ARC
    }
}

/** How the primary gradient (buttons, nav, rings) and the backdrop are shaded. */
enum class GradientStyle(val label: String) {
    LINEAR("Straight"),
    DIAGONAL("Diagonal"),
    CLOAK("Cloak drape"),
    RADIAL("Radial glow"),
    SWEEP("Metallic sweep");

    companion object {
        fun from(name: String?): GradientStyle = entries.firstOrNull { it.name == name } ?: DIAGONAL
    }
}

/** Corner geometry for cards, buttons and dialogs. */
enum class CornerStyle(val label: String) {
    ROUNDED("Rounded"), ANGULAR("Angular (cut)");

    companion object {
        fun from(name: String?): CornerStyle = entries.firstOrNull { it.name == name } ?: ROUNDED
    }
}

/** Optional seasonal particles. Off by default; drawn at most 30 times a second. */
enum class ParticleStyle(val label: String) {
    SNOW("Snow"), SPARKS("Sparks"), CONFETTI("Confetti"), EMBERS("Embers"), PETALS("Petals");

    companion object {
        fun from(name: String?): ParticleStyle = entries.firstOrNull { it.name == name } ?: EMBERS
    }
}

/** How a user's own background image fills the screen. */
enum class ImageFit(val label: String) {
    CROP("Fill (crop)"), FIT("Fit whole image"), STRETCH("Stretch");

    companion object {
        fun from(name: String?): ImageFit = entries.firstOrNull { it.name == name } ?: CROP
    }
}

/** Which part of a cropped image stays visible. */
enum class ImageAlign(val label: String) {
    TOP("Top"), CENTER("Centre"), BOTTOM("Bottom");

    companion object {
        fun from(name: String?): ImageAlign = entries.firstOrNull { it.name == name } ?: CENTER
    }
}

/** Whether a theme follows the app's light/dark setting or is always one of them. */
enum class ModePref(val label: String) {
    FOLLOW("Follow app setting"), DARK("Always dark"), LIGHT("Always light");

    companion object {
        fun from(name: String?): ModePref = entries.firstOrNull { it.name == name } ?: FOLLOW
    }
}

/** Editable theme. Ranges are enforced by [normalized]. */
data class ThemeSpec(
    val packId: String,
    val name: String,
    val primary: Long,
    val secondary: Long,
    /** Glow / highlight colour. */
    val accent: Long,
    /** Metallic neutral used for borders, the brushed-steel gradient and muted text. */
    val steel: Long,
    val bgDark: Long,
    val bgLight: Long,
    val mode: ModePref = ModePref.FOLLOW,
    /** 0 = no glow, 1 = strong glow. */
    val glow: Float = 0.6f,
    /** 0 = solid cards, 1 = very see-through glass. */
    val glass: Float = 0.55f,
    /** 0 = sharp background shapes, 1 = very soft/blurred. */
    val blur: Float = 0.5f,
    val cornerDp: Int = 22,
    val elevationDp: Int = 4,
    /** Multiplies every gap and padding. */
    val spacing: Float = 1f,
    /** Animation speed: 0 = no animation, 1 = normal, 2 = twice as fast. */
    val motion: Float = 1f,
    val motif: Motif = Motif.NONE,
    val emblem: Emblem = Emblem.ARC,
    val animatedBackground: Boolean = true,
    /** Legacy (1.2) drifting-stars layer. No longer drawn; kept so old theme files load. */
    val starfield: Boolean = false,
    /** Pure black background in dark mode (OLED). */
    val pureBlack: Boolean = false,
    val gradient: GradientStyle = GradientStyle.DIAGONAL,
    val cornerStyle: CornerStyle = CornerStyle.ROUNDED,
    /** Seasonal particles: OFF by default, capped at 30 FPS. */
    val particles: Boolean = false,
    val particleStyle: ParticleStyle = ParticleStyle.EMBERS,
    /** Typography pairing (FontCatalog ids); applied to the text settings with the theme. */
    val headingFont: String? = null,
    val bodyFont: String? = null,
    /** Short mood word(s) from the pack or the AI ("stormy", "regal"). Display only. */
    val mood: String = "",
    /** User's own images (file names in app storage, see ThemeImageStore). */
    val emblemImage: String? = null,
    val backgroundImage: String? = null,
    val imageFit: ImageFit = ImageFit.CROP,
    val imageAlign: ImageAlign = ImageAlign.CENTER,
    val backgroundOpacity: Float = 0.45f,
    val emblemOpacity: Float = 1f
) {
    fun normalized(): ThemeSpec = copy(
        name = DesignRules.cleanName(name).ifBlank { "My theme" },
        packId = packId.filter { it.isLetterOrDigit() || it == '_' }.take(32).ifBlank { "custom" },
        primary = DesignRules.opaque(primary),
        secondary = DesignRules.opaque(secondary),
        accent = DesignRules.opaque(accent),
        steel = DesignRules.opaque(steel),
        bgDark = DesignRules.opaque(bgDark),
        bgLight = DesignRules.opaque(bgLight),
        glow = glow.safe(0f, 1f, 0.6f),
        glass = glass.safe(0f, 1f, 0.55f),
        blur = blur.safe(0f, 1f, 0.5f),
        cornerDp = cornerDp.coerceIn(0, 36),
        elevationDp = elevationDp.coerceIn(0, 16),
        spacing = spacing.safe(0.8f, 1.3f, 1f),
        motion = motion.safe(0f, 2f, 1f),
        headingFont = headingFont?.let { FontCatalog.normalizeId(it, "") }?.takeIf { it.isNotEmpty() },
        bodyFont = bodyFont?.let { FontCatalog.normalizeId(it, "") }?.takeIf { it.isNotEmpty() },
        mood = DesignRules.cleanName(mood),
        emblemImage = emblemImage?.takeIf { DesignRules.isSafeFileName(it) },
        backgroundImage = backgroundImage?.takeIf { DesignRules.isSafeFileName(it) },
        backgroundOpacity = backgroundOpacity.safe(0.05f, 1f, 0.45f),
        emblemOpacity = emblemOpacity.safe(0.1f, 1f, 1f)
    )
}

/** App-wide text settings (independent of the theme so switching themes keeps your text size). */
data class TextSpec(
    /** FontCatalog id (or "user:<file>"). */
    val bodyFont: String = FontCatalog.SYSTEM,
    val headingFont: String = FontCatalog.RAJDHANI,
    /** Size multiplier on top of the phone's own font-size setting. */
    val scale: Float = 1f,
    /** Body weight 300..700 (headings are drawn heavier). */
    val weight: Int = 400,
    /** Extra letter spacing in em (-0.02..0.12). */
    val letterSpacing: Float = 0f,
    /** Line-height multiplier (0.9..1.6). */
    val lineHeight: Float = 1f,
    /** Custom body text colour, or null for automatic. Always contrast-corrected. */
    val textColor: Long? = null,
    /** Custom heading colour, or null for automatic. Always contrast-corrected. */
    val headingColor: Long? = null
) {
    fun normalized(): TextSpec = copy(
        bodyFont = FontCatalog.normalizeId(bodyFont, FontCatalog.SYSTEM),
        headingFont = FontCatalog.normalizeId(headingFont, FontCatalog.RAJDHANI),
        scale = scale.safe(MIN_SCALE, MAX_SCALE, 1f),
        weight = ((weight.coerceIn(300, 700) + 50) / 100) * 100,
        letterSpacing = letterSpacing.safe(-0.02f, 0.12f, 0f),
        lineHeight = lineHeight.safe(0.9f, 1.6f, 1f),
        textColor = textColor?.let { DesignRules.opaque(it) },
        headingColor = headingColor?.let { DesignRules.opaque(it) }
    )

    /** Heading weight: always at least SemiBold and two steps heavier than body text. */
    val headingWeight: Int get() = (weight + 200).coerceIn(600, 900)

    companion object {
        const val MIN_SCALE = 0.85f
        const val MAX_SCALE = 1.6f
    }
}

private fun Float.safe(min: Float, max: Float, fallback: Float): Float =
    if (isNaN() || isInfinite()) fallback else coerceIn(min, max)

/** Fully resolved colours for one mode. */
data class Palette(
    val dark: Boolean,
    val background: Long,
    /** Second stop of the animated background gradient. */
    val backgroundEnd: Long,
    /** Opaque card colour (glass cards draw it partly transparent). */
    val surface: Long,
    /** Raised elements: dialogs, menus, the nav bar. */
    val surfaceHigh: Long,
    val onBackground: Long,
    val onSurface: Long,
    val heading: Long,
    /** Secondary text; still at least 4.5:1 on surfaces. */
    val muted: Long,
    val primary: Long,
    val onPrimary: Long,
    val secondary: Long,
    val onSecondary: Long,
    val accent: Long,
    val onAccent: Long,
    val outline: Long,
    val success: Long,
    val warning: Long,
    val danger: Long,
    val onDanger: Long,
    val metalLight: Long,
    val metalMid: Long,
    val metalDark: Long
)

object DesignRules {
    const val TEXT_MIN_CONTRAST = 4.5
    const val UI_MIN_CONTRAST = 3.0
    private const val WHITE = 0xFFFFFFFF
    private const val BLACK = 0xFF000000

    fun opaque(c: Long): Long = (c and 0xFFFFFF) or (0xFFL shl 24)

    fun cleanName(s: String): String =
        s.filter { !it.isISOControl() }.trim().take(32)

    /** File names the app itself creates for theme images ("bg_1712345678.jpg"). */
    fun isSafeFileName(s: String): Boolean =
        s.length in 1..64 && !s.startsWith(".") && s.all { it.isLetterOrDigit() || it == '.' || it == '_' || it == '-' }

    /**
     * Auto-fixes a theme whose colours would be hard to read: backgrounds are pushed dark /
     * light enough and primary, secondary and accent reach 3:1 against both backgrounds
     * where possible (dark background first). Returns the fixed spec and what changed.
     */
    fun fixContrast(spec: ThemeSpec): Pair<ThemeSpec, List<String>> {
        val s = spec.normalized()
        val fixes = ArrayList<String>()
        var bgDark = s.bgDark
        var guard = 0
        while (ColorMath.luminance(bgDark) > 0.045 && guard < 20) { bgDark = ColorMath.darken(bgDark, 0.15); guard++ }
        if (bgDark != s.bgDark) fixes += "Darker dark background"
        var bgLight = s.bgLight
        guard = 0
        while (ColorMath.luminance(bgLight) < 0.82 && guard < 20) { bgLight = ColorMath.lighten(bgLight, 0.2); guard++ }
        if (bgLight != s.bgLight) fixes += "Lighter light background"
        fun fix(c: Long, label: String): Long {
            var v = c
            var n = 0
            while (ColorMath.contrast(v, bgDark) < UI_MIN_CONTRAST && n < 24) { v = ColorMath.lighten(v, 0.1); n++ }
            if (v != c) fixes += "Brighter $label"
            return v
        }
        val fixed = s.copy(
            bgDark = bgDark, bgLight = bgLight,
            primary = fix(s.primary, "primary"),
            secondary = fix(s.secondary, "secondary"),
            accent = fix(s.accent, "accent")
        )
        return fixed to fixes
    }

    fun isDark(pref: ModePref, appMode: ThemeMode, systemDark: Boolean): Boolean = when (pref) {
        ModePref.DARK -> true
        ModePref.LIGHT -> false
        ModePref.FOLLOW -> when (appMode) {
            ThemeMode.SYSTEM -> systemDark
            ThemeMode.DARK -> true
            ThemeMode.LIGHT -> false
        }
    }

    /** Text colour that reads at [min] contrast on every one of [backgrounds]. */
    fun readable(color: Long, backgrounds: List<Long>, min: Double = TEXT_MIN_CONTRAST): Long {
        var c = opaque(color)
        val darkest = backgrounds.minByOrNull { ColorMath.luminance(it) } ?: return c
        val lightest = backgrounds.maxByOrNull { ColorMath.luminance(it) } ?: return c
        // Move towards white on dark backgrounds, towards black on light ones.
        val towardsLight = ColorMath.luminance(lightest) < 0.4
        var step = 0
        while (backgrounds.any { ColorMath.contrast(c, it) < min } && step < 24) {
            c = if (towardsLight) ColorMath.lighten(c, 0.12) else ColorMath.darken(c, 0.12)
            step++
        }
        if (backgrounds.any { ColorMath.contrast(c, it) < min }) {
            c = if (ColorMath.contrast(WHITE, darkest) >= ColorMath.contrast(BLACK, lightest)) WHITE else BLACK
        }
        return c
    }

    fun palette(spec: ThemeSpec, dark: Boolean, text: TextSpec = TextSpec()): Palette {
        val s = spec.normalized()
        val t = text.normalized()
        return if (dark) darkPalette(s, t) else lightPalette(s, t)
    }

    private fun darkPalette(s: ThemeSpec, t: TextSpec): Palette {
        var bg = if (s.pureBlack) BLACK else s.bgDark
        var guard = 0
        while (ColorMath.luminance(bg) > 0.045 && guard < 20) { bg = ColorMath.darken(bg, 0.15); guard++ }
        val bgEnd = if (s.pureBlack) BLACK else ColorMath.darken(ColorMath.mix(bg, s.primary, 0.22), 0.25)
        val surface = ColorMath.mix(bg, s.steel, 0.10)
        val surfaceHigh = ColorMath.mix(bg, s.steel, 0.18)
        val surfaces = listOf(bg, bgEnd, surface, surfaceHigh)
        val defaultText = ColorMath.mix(WHITE, s.steel, 0.08)
        val onBg = readable(t.textColor ?: defaultText, surfaces, 7.0.takeIf { t.textColor == null } ?: TEXT_MIN_CONTRAST)
        val heading = readable(t.headingColor ?: WHITE, surfaces)
        val muted = readable(ColorMath.mix(onBg, surface, 0.32), surfaces)
        val primary = readable(s.primary, listOf(bg, surface), UI_MIN_CONTRAST)
        val secondary = readable(s.secondary, listOf(bg, surface), UI_MIN_CONTRAST)
        val accent = readable(s.accent, listOf(bg, surface), UI_MIN_CONTRAST)
        val danger = readable(0xFFFF5A6E, listOf(bg, surface), TEXT_MIN_CONTRAST)
        return Palette(
            dark = true,
            background = bg, backgroundEnd = bgEnd, surface = surface, surfaceHigh = surfaceHigh,
            onBackground = onBg, onSurface = onBg, heading = heading, muted = muted,
            primary = primary, onPrimary = ColorMath.onColor(primary),
            secondary = secondary, onSecondary = ColorMath.onColor(secondary),
            accent = accent, onAccent = ColorMath.onColor(accent),
            outline = ColorMath.mix(s.steel, bg, 0.45),
            success = readable(0xFF3DDC84, listOf(bg, surface), UI_MIN_CONTRAST),
            warning = readable(0xFFFFC145, listOf(bg, surface), UI_MIN_CONTRAST),
            danger = danger, onDanger = ColorMath.onColor(danger),
            metalLight = ColorMath.lighten(s.steel, 0.35),
            metalMid = s.steel,
            metalDark = ColorMath.darken(s.steel, 0.45)
        )
    }

    private fun lightPalette(s: ThemeSpec, t: TextSpec): Palette {
        var bg = s.bgLight
        var guard = 0
        while (ColorMath.luminance(bg) < 0.82 && guard < 20) { bg = ColorMath.lighten(bg, 0.2); guard++ }
        val bgEnd = ColorMath.mix(bg, s.primary, 0.10)
        val surface = ColorMath.mix(WHITE, bg, 0.35)
        val surfaceHigh = WHITE
        val surfaces = listOf(bg, bgEnd, surface, surfaceHigh)
        val defaultText = ColorMath.mix(0xFF0E1220, s.steel, 0.06)
        val onBg = readable(t.textColor ?: defaultText, surfaces, 7.0.takeIf { t.textColor == null } ?: TEXT_MIN_CONTRAST)
        val heading = readable(t.headingColor ?: ColorMath.mix(0xFF0B0F1C, s.primary, 0.12), surfaces)
        val muted = readable(ColorMath.mix(onBg, surface, 0.35), surfaces)
        val primary = readable(s.primary, listOf(bg, surface, surfaceHigh), TEXT_MIN_CONTRAST)
        val secondary = readable(s.secondary, listOf(bg, surface, surfaceHigh), TEXT_MIN_CONTRAST)
        val accent = readable(s.accent, listOf(bg, surface), UI_MIN_CONTRAST)
        val danger = readable(0xFFC62828, listOf(bg, surface), TEXT_MIN_CONTRAST)
        return Palette(
            dark = false,
            background = bg, backgroundEnd = bgEnd, surface = surface, surfaceHigh = surfaceHigh,
            onBackground = onBg, onSurface = onBg, heading = heading, muted = muted,
            primary = primary, onPrimary = ColorMath.onColor(primary),
            secondary = secondary, onSecondary = ColorMath.onColor(secondary),
            accent = accent, onAccent = ColorMath.onColor(accent),
            outline = ColorMath.mix(s.steel, bg, 0.25),
            success = readable(0xFF1E8E4E, listOf(bg, surface), UI_MIN_CONTRAST),
            warning = readable(0xFFB26A00, listOf(bg, surface), UI_MIN_CONTRAST),
            danger = danger, onDanger = ColorMath.onColor(danger),
            metalLight = ColorMath.lighten(s.steel, 0.6),
            metalMid = ColorMath.lighten(s.steel, 0.2),
            metalDark = ColorMath.darken(s.steel, 0.2)
        )
    }

    /** Duration in ms for a base animation length, honouring the motion token (0 = instant). */
    fun durationMs(baseMs: Int, motion: Float, reduceMotion: Boolean): Int =
        if (reduceMotion || motion <= 0f) 0 else (baseMs / motion.coerceIn(0.25f, 2f)).toInt()
}
