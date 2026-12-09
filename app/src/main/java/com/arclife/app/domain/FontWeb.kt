package com.arclife.app.domain

/**
 * Fonts from the web: a direct .ttf/.otf link, a GitHub file page, or just a Google Fonts family
 * name ("Orbitron"), which is looked up in the open-source google/fonts repository (OFL/Apache).
 */
object FontWeb {
    private const val GITHUB_BLOB = "https://github.com/"
    private val familyClean = Regex("[^a-z0-9]")

    fun isLink(input: String): Boolean = input.trim().startsWith("http://", true) || input.trim().startsWith("https://", true)

    /** https only; GitHub "blob" pages become raw file links. Null when the link can't be used. */
    fun normalizeUrl(input: String): String? {
        val u = input.trim()
        if (!u.startsWith("https://", ignoreCase = true)) return null
        if (u.startsWith(GITHUB_BLOB) && u.contains("/blob/")) {
            return "https://raw.githubusercontent.com/" + u.removePrefix(GITHUB_BLOB).replaceFirst("/blob/", "/")
        }
        return u
    }

    /** Folder name used by google/fonts: lower case letters and digits ("Bebas Neue" -> "bebasneue"). */
    fun familyId(name: String): String = name.lowercase().replace(familyClean, "").take(40)

    /** The google/fonts folders to try for a family, in order. */
    fun repoDirs(id: String): List<String> = listOf("ofl", "apache", "ufl").map { "https://api.github.com/repos/google/fonts/contents/$it/$id" }

    /** Best file of a family folder: Regular static, then a variable font, then any .ttf/.otf. */
    fun pickFile(names: List<String>): String? {
        val fonts = names.filter { it.endsWith(".ttf", true) || it.endsWith(".otf", true) }
        return fonts.firstOrNull { it.contains("-Regular.", true) }
            ?: fonts.firstOrNull { it.contains("[") && !it.contains("Italic", true) }
            ?: fonts.firstOrNull { !it.contains("Italic", true) }
            ?: fonts.firstOrNull()
    }

    /** File name for a downloaded font, from the end of its link ("Orbitron%5Bwght%5D.ttf" -> "Orbitron[wght].ttf"). */
    fun fileNameFromUrl(url: String): String {
        val last = url.substringBefore('?').substringAfterLast('/')
        val decoded = try { java.net.URLDecoder.decode(last, "UTF-8") } catch (e: Exception) { last }
        return decoded.ifBlank { "font.ttf" }
    }
}
