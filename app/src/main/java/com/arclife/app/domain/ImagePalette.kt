package com.arclife.app.domain

import kotlin.math.max
import kotlin.math.min

/**
 * Picks theme colours from a picture (pure Kotlin, ARGB ints). Colours are grouped into 4-bit
 * buckets; the most common vivid bucket becomes primary, the next distinct one secondary, the
 * brightest vivid one the glow/accent, and the darkest/lightest common ones the backgrounds.
 */
object ImagePalette {
    data class Colours(val primary: Long, val secondary: Long, val accent: Long, val bgDark: Long, val bgLight: Long, val dark: Boolean)

    private class Bucket(var r: Long = 0, var g: Long = 0, var b: Long = 0, var n: Int = 0) {
        fun argb(): Long = 0xFF000000 or ((r / n) shl 16) or ((g / n) shl 8) or (b / n)
    }

    private fun sat(c: Long): Double {
        val r = (c shr 16 and 0xFF) / 255.0; val g = (c shr 8 and 0xFF) / 255.0; val b = (c and 0xFF) / 255.0
        val mx = max(r, max(g, b)); val mn = min(r, min(g, b))
        return if (mx == 0.0) 0.0 else (mx - mn) / mx
    }

    private fun distance(a: Long, b: Long): Int {
        val dr = (a shr 16 and 0xFF) - (b shr 16 and 0xFF)
        val dg = (a shr 8 and 0xFF) - (b shr 8 and 0xFF)
        val db = (a and 0xFF) - (b and 0xFF)
        return (dr * dr + dg * dg + db * db).toInt()
    }

    fun extract(pixels: IntArray): Colours? {
        if (pixels.isEmpty()) return null
        val buckets = HashMap<Int, Bucket>()
        val step = max(1, pixels.size / 40_000)
        var i = 0
        while (i < pixels.size) {
            val p = pixels[i]
            i += step
            if ((p ushr 24) < 128) continue // transparent
            val r = p shr 16 and 0xFF; val g = p shr 8 and 0xFF; val b = p and 0xFF
            val key = (r shr 4 shl 8) or (g shr 4 shl 4) or (b shr 4)
            val bk = buckets.getOrPut(key) { Bucket() }
            bk.r += r; bk.g += g; bk.b += b; bk.n++
        }
        if (buckets.isEmpty()) return null
        val ranked = buckets.values.sortedByDescending { it.n }.map { it.argb() to it.n }
        val total = ranked.sumOf { it.second }.toDouble()
        val vivid = ranked.filter { sat(it.first) > 0.35 && ColorMath.luminance(it.first) in 0.03..0.85 }
        val primary = (vivid.firstOrNull() ?: ranked.first()).first
        val secondary = vivid.map { it.first }.firstOrNull { distance(it, primary) > 6000 }
            ?: ColorMath.mix(primary, 0xFFFFFFFF, 0.35)
        val accent = vivid.map { it.first }.maxByOrNull { ColorMath.luminance(it) * sat(it) } ?: secondary
        val common = ranked.filter { it.second / total > 0.01 }.map { it.first }.ifEmpty { listOf(primary) }
        val darkest = common.minByOrNull { ColorMath.luminance(it) } ?: primary
        val lightest = common.maxByOrNull { ColorMath.luminance(it) } ?: primary
        // Whole-picture brightness decides the default mode.
        val avgLum = ranked.sumOf { ColorMath.luminance(it.first) * it.second } / total
        return Colours(
            primary = primary,
            secondary = secondary,
            accent = accent,
            bgDark = ColorMath.mix(darkest, 0xFF000000, 0.75),
            bgLight = ColorMath.mix(lightest, 0xFFFFFFFF, 0.85),
            dark = avgLum < 0.35
        )
    }

    /** A complete theme from the picture's colours, with the picture as the background. */
    fun theme(c: Colours, base: ThemeSpec, name: String, backgroundImage: String?): ThemeSpec {
        val spec = base.copy(
            packId = "image", name = name.take(32), mood = if (c.dark) "Moody" else "Bright",
            primary = c.primary, secondary = c.secondary, accent = c.accent, steel = ColorMath.mix(c.primary, 0xFF9AA3AD, 0.7),
            bgDark = c.bgDark, bgLight = c.bgLight,
            mode = if (c.dark) ModePref.DARK else ModePref.LIGHT,
            motif = Motif.NONE, particles = false, backgroundImage = backgroundImage,
            backgroundOpacity = 0.5f, imageFit = ImageFit.CROP
        ).normalized()
        return DesignRules.fixContrast(spec).first
    }
}
