package com.arclife.app.domain

import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.roundToInt

enum class ThemeMode(val label: String) {
    SYSTEM("Follow system"), LIGHT("Light"), DARK("Dark");

    companion object {
        fun from(name: String?): ThemeMode = entries.firstOrNull { it.name == name } ?: SYSTEM
    }
}

/** Accent presets. [seed] is an opaque ARGB colour. */
enum class AccentColor(val label: String, val seed: Long) {
    INDIGO("Indigo", 0xFF3A5BD9),
    TEAL("Teal", 0xFF0E8F7E),
    ROSE("Rose", 0xFFC2185B),
    AMBER("Amber", 0xFFB26A00),
    FOREST("Forest", 0xFF2E7D32),
    VIOLET("Violet", 0xFF6A3FC1),
    SLATE("Slate", 0xFF455A64);

    companion object {
        fun from(name: String?): AccentColor = entries.firstOrNull { it.name == name } ?: INDIGO
    }
}

enum class TextScale(val label: String, val factor: Float) {
    NORMAL("Normal", 1.0f), LARGE("Large", 1.15f), EXTRA_LARGE("Extra large", 1.3f);

    companion object {
        fun from(name: String?): TextScale = entries.firstOrNull { it.name == name } ?: NORMAL
    }
}

/** ARGB colour maths for the theme engine (pure, unit-tested). Colours are 0xAARRGGBB longs. */
object ColorMath {
    fun red(c: Long) = ((c shr 16) and 0xFF).toInt()
    fun green(c: Long) = ((c shr 8) and 0xFF).toInt()
    fun blue(c: Long) = (c and 0xFF).toInt()

    fun argb(r: Int, g: Int, b: Int): Long =
        (0xFFL shl 24) or (r.coerceIn(0, 255).toLong() shl 16) or (g.coerceIn(0, 255).toLong() shl 8) or b.coerceIn(0, 255).toLong()

    /** Mix [c] towards [other] by [amount] (0 = c, 1 = other). */
    fun mix(c: Long, other: Long, amount: Double): Long {
        val t = amount.coerceIn(0.0, 1.0)
        fun ch(a: Int, b: Int) = (a + (b - a) * t).roundToInt()
        return argb(ch(red(c), red(other)), ch(green(c), green(other)), ch(blue(c), blue(other)))
    }

    fun lighten(c: Long, amount: Double) = mix(c, 0xFFFFFFFF, amount)
    fun darken(c: Long, amount: Double) = mix(c, 0xFF000000, amount)

    /** WCAG relative luminance (0 = black, 1 = white). */
    fun luminance(c: Long): Double {
        fun lin(v: Int): Double {
            val s = v / 255.0
            return if (s <= 0.03928) s / 12.92 else ((s + 0.055) / 1.055).pow(2.4)
        }
        return 0.2126 * lin(red(c)) + 0.7152 * lin(green(c)) + 0.0722 * lin(blue(c))
    }

    /** WCAG contrast ratio, 1..21. */
    fun contrast(a: Long, b: Long): Double {
        val la = luminance(a)
        val lb = luminance(b)
        return (max(la, lb) + 0.05) / (min(la, lb) + 0.05)
    }

    /** Black or white, whichever reads better on [background]. */
    fun onColor(background: Long): Long =
        if (contrast(background, 0xFF000000) >= contrast(background, 0xFFFFFFFF)) 0xFF000000 else 0xFFFFFFFF

    /**
     * Adjusts [accent] until it has at least [minRatio] contrast with [background]
     * (darkening on light backgrounds, lightening on dark ones).
     */
    fun ensureContrast(accent: Long, background: Long, minRatio: Double = 4.5): Long {
        var c = accent
        val towardsLight = luminance(background) < 0.5
        var step = 0
        while (contrast(c, background) < minRatio && step < 20) {
            c = if (towardsLight) lighten(c, 0.1) else darken(c, 0.1)
            step++
        }
        return c
    }
}
