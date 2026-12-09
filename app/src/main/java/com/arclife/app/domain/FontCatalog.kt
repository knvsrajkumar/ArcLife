package com.arclife.app.domain

/** Picker categories. */
enum class FontCategory(val label: String) {
    SANS("Sans"),
    SERIF("Serif"),
    DISPLAY("Display"),
    FUTURISTIC("Futuristic"),
    COMIC("Comic"),
    CONDENSED("Condensed"),
    HANDWRITING("Handwriting"),
    MONO("Mono"),
    INDIAN("Indian scripts"),
    SYSTEM("System"),
    MINE("My fonts")
}

/**
 * One selectable font. [regular] / [bold] are asset paths ("fonts/<id>/<File>.ttf") for the
 * bundled SIL OFL fonts, null for system families and the three original res/font fonts.
 */
data class FontDef(
    val id: String,
    val name: String,
    val category: FontCategory,
    val regular: String? = null,
    val bold: String? = null,
    /** Size correction so narrow/wide faces read about as large as system text. */
    val sizeFix: Float = 1f,
    val scripts: String = "Latin",
    /** Licence file inside assets ("fonts/<id>/OFL.txt"), null for system fonts. */
    val licence: String? = null,
    /** Copyright line from the font's OFL.txt. */
    val copyright: String = ""
)

/**
 * Every font the app can use, addressed by a stable string id stored in [TextSpec] and in
 * theme packs. User-imported fonts use "user:<file name>". Unknown ids fall back safely.
 */
object FontCatalog {
    const val SYSTEM = "system"
    const val SERIF = "serif"
    const val MONO = "mono"
    const val RAJDHANI = "rajdhani"
    const val AUDIOWIDE = "audiowide"
    const val ATKINSON = "atkinson"
    const val USER_PREFIX = "user:"

    val builtIn: List<FontDef> = listOf(
        FontDef(SYSTEM, "System sans", FontCategory.SYSTEM),
        FontDef(SERIF, "System serif", FontCategory.SYSTEM),
        FontDef(MONO, "System mono", FontCategory.SYSTEM, sizeFix = 0.95f),
        FontDef(RAJDHANI, "Rajdhani", FontCategory.FUTURISTIC, sizeFix = 1.12f, scripts = "Latin, Devanagari", licence = "res"),
        FontDef(AUDIOWIDE, "Audiowide", FontCategory.FUTURISTIC, sizeFix = 0.9f, licence = "res"),
        FontDef(ATKINSON, "Atkinson Hyperlegible", FontCategory.SANS, licence = "res")
    )

    val all: List<FontDef> by lazy { builtIn + BundledFonts.list.filter { b -> builtIn.none { it.id == b.id } } }

    private val index: Map<String, FontDef> by lazy { all.associateBy { it.id } }

    fun byId(id: String?): FontDef? = id?.let { index[it] }

    fun isUser(id: String?): Boolean = id != null && id.startsWith(USER_PREFIX)

    /** A safe file name for an imported font ("user:My_Font.ttf"). */
    fun isValidUserId(id: String): Boolean {
        if (!id.startsWith(USER_PREFIX)) return false
        val f = id.removePrefix(USER_PREFIX)
        return f.isNotEmpty() && f.length <= 64 && !f.startsWith(".") &&
            f.all { it.isLetterOrDigit() || it == '.' || it == '_' || it == '-' } &&
            (f.endsWith(".ttf", ignoreCase = true) || f.endsWith(".otf", ignoreCase = true))
    }

    /**
     * Maps any stored value to a usable id: known ids pass, old enum names ("RAJDHANI")
     * become ids, valid user ids pass, anything else becomes [fallback].
     */
    fun normalizeId(raw: String?, fallback: String): String {
        val r = raw?.trim().orEmpty()
        if (r.isEmpty()) return fallback
        if (r.startsWith(USER_PREFIX)) return if (isValidUserId(r)) r else fallback
        byId(r)?.let { return it.id }
        byId(r.lowercase())?.let { return it.id }
        return fallback
    }

    /** Most recent first, no duplicates, at most [max]. */
    fun pushRecent(recent: List<String>, id: String, max: Int = 8): List<String> =
        (listOf(id) + recent.filter { it != id }).take(max)

    fun sizeFix(id: String?): Float = byId(id)?.sizeFix ?: 1f

    fun displayName(id: String?): String = when {
        id == null -> "System sans"
        isUser(id) -> id.removePrefix(USER_PREFIX).substringBeforeLast('.').replace('_', ' ')
        else -> byId(id)?.name ?: "System sans"
    }

    /** Search by name, category or script ("tamil", "comic"); blank query = everything. */
    fun search(query: String, category: FontCategory? = null, fonts: List<FontDef> = all): List<FontDef> {
        val q = query.trim().lowercase()
        return fonts.filter { f ->
            (category == null || f.category == category) &&
                (q.isEmpty() || f.name.lowercase().contains(q) || f.category.label.lowercase().contains(q) ||
                    f.scripts.lowercase().contains(q))
        }
    }
}
