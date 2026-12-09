package com.arclife.app.domain

import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

/** Shape the user's logo is shown in. */
enum class LogoShape(val label: String) {
    CIRCLE("Circle"), ROUNDED("Rounded square");

    companion object {
        fun from(name: String?): LogoShape = entries.firstOrNull { it.name == name } ?: CIRCLE
    }
}

data class CropRect(val left: Int, val top: Int, val size: Int)

object BrandingRules {
    const val DEFAULT_NAME = "arc life"
    const val MAX_NAME = 24
    const val LOGO_PX = 512

    fun cleanName(raw: String): String =
        raw.map { if (it.isISOControl()) ' ' else it }.joinToString("").trim().replace(Regex("\\s+"), " ")

    /** Error message, or null when [raw] is a usable app name. */
    fun nameError(raw: String): String? {
        val n = cleanName(raw)
        return when {
            n.isEmpty() -> "Enter a name"
            n.length > MAX_NAME -> "Use at most $MAX_NAME characters"
            else -> null
        }
    }

    /** Longest name the build accepts from branding/app_name.txt (launcher labels are short). */
    const val MAX_BUILD_NAME = 30

    /** Same rules as app/build.gradle.kts: first line, no control characters, trimmed, max 30, default if blank. */
    fun buildName(fileText: String?): String =
        fileText.orEmpty().lineSequence().firstOrNull().orEmpty().filter { !it.isISOControl() }.trim().take(MAX_BUILD_NAME).ifBlank { DEFAULT_NAME }

    /** The name to show: the user's own, or the default. */
    fun displayName(stored: String?): String =
        stored?.let { cleanName(it) }?.takeIf { it.isNotEmpty() && it.length <= MAX_NAME } ?: DEFAULT_NAME

    /** Smallest zoom (1 = image just covers the square crop window). */
    fun coverScale(imageW: Int, imageH: Int, viewport: Float): Float =
        if (imageW <= 0 || imageH <= 0 || viewport <= 0f) 1f else max(viewport / imageW, viewport / imageH)

    /** Largest allowed pan in each direction so the image always covers the crop window. */
    fun maxPan(imageSide: Int, scale: Float, viewport: Float): Float = max(0f, (imageSide * scale - viewport) / 2f)

    /**
     * Converts what the user sees in the square crop window into a square rectangle of the
     * original image. The image is drawn centred, scaled by coverScale * [zoom] and moved by
     * ([panX], [panY]) viewport pixels.
     */
    fun cropRect(imageW: Int, imageH: Int, viewport: Float, zoom: Float, panX: Float, panY: Float): CropRect {
        if (imageW <= 0 || imageH <= 0 || viewport <= 0f) return CropRect(0, 0, max(0, min(imageW, imageH)))
        val scale = coverScale(imageW, imageH, viewport) * zoom.coerceIn(1f, 8f)
        val px = panX.coerceIn(-maxPan(imageW, scale, viewport), maxPan(imageW, scale, viewport))
        val py = panY.coerceIn(-maxPan(imageH, scale, viewport), maxPan(imageH, scale, viewport))
        val imgLeft = viewport / 2f - imageW * scale / 2f + px
        val imgTop = viewport / 2f - imageH * scale / 2f + py
        val side = (viewport / scale).roundToInt().coerceIn(1, min(imageW, imageH))
        val left = ((0f - imgLeft) / scale).roundToInt().coerceIn(0, imageW - side)
        val top = ((0f - imgTop) / scale).roundToInt().coerceIn(0, imageH - side)
        return CropRect(left, top, side)
    }

    /** BitmapFactory inSampleSize so the decoded image is at most [maxSide] on its longer side. */
    fun sampleSize(width: Int, height: Int, maxSide: Int = 2048): Int {
        var s = 1
        while (max(width, height) / s > maxSide && s < 64) s *= 2
        return s
    }
}

/**
 * Home-screen shortcut icon as an adaptive bitmap: a 108dp canvas (432 px) of which launchers
 * show the middle 72dp and guarantee only a 66dp circle. The logo is drawn inside that safe zone.
 */
object ShortcutIconRules {
    const val CANVAS_PX = 432
    const val FULL_DP = 108
    const val SAFE_DP = 66
    /** Logo side in the canvas: 60dp of 108dp, so even a square logo's rounded corners stay visible. */
    const val CONTENT_DP = 60

    fun contentPx(canvasPx: Int = CANVAS_PX): Int = canvasPx * CONTENT_DP / FULL_DP
    fun paddingPx(canvasPx: Int = CANVAS_PX): Int = (canvasPx - contentPx(canvasPx)) / 2
}
