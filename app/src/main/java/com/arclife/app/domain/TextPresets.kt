package com.arclife.app.domain

/**
 * One-tap text styles: a font pairing (from the bundled fonts, with fallbacks) plus size scale,
 * weight, letter spacing and line height. Colours are left as the user set them.
 */
enum class TextPreset(
    val label: String,
    private val headings: List<String>,
    private val bodies: List<String>,
    val scale: Float,
    val weight: Int,
    val letterSpacing: Float,
    val lineHeight: Float
) {
    CINEMATIC("Cinematic", listOf("bebasneue", "staatliches"), listOf("lato", "firasans"), 1.0f, 400, 0.04f, 1.15f),
    BOLD_HERO("Bold Hero", listOf("anton", "archivoblack"), listOf("barlow", "firasans"), 1.1f, 600, 0.01f, 1.05f),
    ELEGANT("Elegant", listOf("marcellus", "cinzeldecorative"), listOf("crimsontext", "martel"), 1.0f, 400, 0.02f, 1.3f),
    FUTURISTIC("Futuristic", listOf("michroma", "zendots", "goldman"), listOf("titilliumweb", "electrolize"), 0.95f, 400, 0.06f, 1.15f),
    COMIC("Comic", listOf("bangers", "boogaloo"), listOf("comicneue", "sniglet"), 1.05f, 500, 0.02f, 1.2f),
    CLEAN("Clean", listOf("poppins", "lato"), listOf(FontCatalog.ATKINSON, FontCatalog.SYSTEM), 1.0f, 400, 0f, 1.25f),
    ROYAL("Royal", listOf("cinzeldecorative", "marcellus"), listOf("martel", "crimsontext"), 1.0f, 500, 0.03f, 1.25f),
    HANDWRITTEN("Handwritten", listOf("gochihand", "kalam"), listOf("kalam", "comicneue"), 1.05f, 400, 0.01f, 1.3f);

    val headingFont: String get() = pick(headings, FontCatalog.RAJDHANI)
    val bodyFont: String get() = pick(bodies, FontCatalog.SYSTEM)

    /** [base] with this preset's fonts and metrics; colours untouched. */
    fun applyTo(base: TextSpec): TextSpec = base.copy(
        headingFont = headingFont, bodyFont = bodyFont,
        scale = scale, weight = weight, letterSpacing = letterSpacing, lineHeight = lineHeight
    ).normalized()

    companion object {
        private fun pick(ids: List<String>, fallback: String): String = ids.firstOrNull { FontCatalog.byId(it) != null } ?: fallback

        /** "royal style", "use the comic preset", "bold hero" -> the preset, or null. */
        fun find(text: String): TextPreset? {
            val t = text.lowercase().replace('-', ' ')
            return entries.firstOrNull { t.contains(it.label.lowercase()) }
        }
    }
}
