package com.arclife.app.domain

/**
 * Plain-text theme file ("ARC-THEME 1" header, then key=value lines). Used for export/import,
 * DataStore and backups. Unknown keys are ignored and missing ones fall back to the pack
 * (or the default theme), so older and newer files both load.
 */
object ThemeCodec {
    const val HEADER = "ARC-THEME 1"
    const val TEXT_HEADER = "ARC-TEXT 1"
    const val FILE_EXTENSION = "arctheme"
    const val MAX_BYTES = 16 * 1024

    /** Exported theme files may carry the user's own images as base64 lines (export/import only). */
    const val EMBLEM_DATA = "emblemImageData"
    const val BACKGROUND_DATA = "backgroundImageData"
    const val MAX_FILE_BYTES = 8 * 1024 * 1024

    /** Splits an exported theme file into the plain theme text and its image data lines. */
    fun splitImages(text: String): Pair<String, Map<String, String>> {
        val images = HashMap<String, String>()
        val rest = StringBuilder()
        text.replace("\r", "").split('\n').forEach { line ->
            val i = line.indexOf('=')
            val key = if (i > 0) line.substring(0, i).trim() else ""
            if (key == EMBLEM_DATA || key == BACKGROUND_DATA) images[key] = line.substring(i + 1).trim()
            else rest.append(line).append('\n')
        }
        return rest.toString() to images
    }

    fun encode(spec: ThemeSpec): String {
        val s = spec.normalized()
        return buildString {
            append(HEADER).append('\n')
            line("pack", s.packId)
            line("name", s.name)
            line("primary", hex(s.primary))
            line("secondary", hex(s.secondary))
            line("accent", hex(s.accent))
            line("steel", hex(s.steel))
            line("bgDark", hex(s.bgDark))
            line("bgLight", hex(s.bgLight))
            line("mode", s.mode.name)
            line("glow", s.glow.toString())
            line("glass", s.glass.toString())
            line("blur", s.blur.toString())
            line("corner", s.cornerDp.toString())
            line("elevation", s.elevationDp.toString())
            line("spacing", s.spacing.toString())
            line("motion", s.motion.toString())
            line("motif", s.motif.name)
            line("emblem", s.emblem.name)
            line("animatedBackground", s.animatedBackground.toString())
            line("starfield", s.starfield.toString())
            line("pureBlack", s.pureBlack.toString())
            line("gradient", s.gradient.name)
            line("cornerStyle", s.cornerStyle.name)
            line("particles", s.particles.toString())
            line("particleStyle", s.particleStyle.name)
            line("headingFont", s.headingFont ?: "")
            line("bodyFont", s.bodyFont ?: "")
            line("mood", s.mood)
            line("emblemImage", s.emblemImage ?: "")
            line("backgroundImage", s.backgroundImage ?: "")
            line("imageFit", s.imageFit.name)
            line("imageAlign", s.imageAlign.name)
            line("backgroundOpacity", s.backgroundOpacity.toString())
            line("emblemOpacity", s.emblemOpacity.toString())
        }
    }

    /** Returns null when [text] is not an ARC LIFE theme file. */
    fun decode(text: String): ThemeSpec? {
        if (text.length > MAX_BYTES) return null
        val map = parse(text, HEADER) ?: return null
        val base = ThemePacks.byId(map["pack"]) ?: ThemePacks.default
        return ThemeSpec(
            packId = map["pack"] ?: base.packId,
            name = map["name"] ?: base.name,
            primary = color(map["primary"]) ?: base.primary,
            secondary = color(map["secondary"]) ?: base.secondary,
            accent = color(map["accent"]) ?: base.accent,
            steel = color(map["steel"]) ?: base.steel,
            bgDark = color(map["bgDark"]) ?: base.bgDark,
            bgLight = color(map["bgLight"]) ?: base.bgLight,
            mode = map["mode"]?.let { ModePref.from(it) } ?: base.mode,
            glow = map["glow"]?.toFloatOrNull() ?: base.glow,
            glass = map["glass"]?.toFloatOrNull() ?: base.glass,
            blur = map["blur"]?.toFloatOrNull() ?: base.blur,
            cornerDp = map["corner"]?.toIntOrNull() ?: base.cornerDp,
            elevationDp = map["elevation"]?.toIntOrNull() ?: base.elevationDp,
            spacing = map["spacing"]?.toFloatOrNull() ?: base.spacing,
            motion = map["motion"]?.toFloatOrNull() ?: base.motion,
            motif = map["motif"]?.let { Motif.from(it) } ?: base.motif,
            emblem = map["emblem"]?.let { Emblem.from(it) } ?: base.emblem,
            animatedBackground = map["animatedBackground"]?.toBooleanStrictOrNull() ?: base.animatedBackground,
            starfield = map["starfield"]?.toBooleanStrictOrNull() ?: base.starfield,
            pureBlack = map["pureBlack"]?.toBooleanStrictOrNull() ?: base.pureBlack,
            gradient = map["gradient"]?.let { GradientStyle.from(it) } ?: base.gradient,
            cornerStyle = map["cornerStyle"]?.let { CornerStyle.from(it) } ?: base.cornerStyle,
            particles = map["particles"]?.toBooleanStrictOrNull() ?: base.particles,
            particleStyle = map["particleStyle"]?.let { ParticleStyle.from(it) } ?: base.particleStyle,
            headingFont = if (map.containsKey("headingFont")) map["headingFont"]?.ifBlank { null } else base.headingFont,
            bodyFont = if (map.containsKey("bodyFont")) map["bodyFont"]?.ifBlank { null } else base.bodyFont,
            mood = map["mood"] ?: base.mood,
            emblemImage = map["emblemImage"]?.ifBlank { null },
            backgroundImage = map["backgroundImage"]?.ifBlank { null },
            imageFit = map["imageFit"]?.let { ImageFit.from(it) } ?: base.imageFit,
            imageAlign = map["imageAlign"]?.let { ImageAlign.from(it) } ?: base.imageAlign,
            backgroundOpacity = map["backgroundOpacity"]?.toFloatOrNull() ?: base.backgroundOpacity,
            emblemOpacity = map["emblemOpacity"]?.toFloatOrNull() ?: base.emblemOpacity
        ).normalized()
    }

    fun encodeText(spec: TextSpec): String {
        val t = spec.normalized()
        return buildString {
            append(TEXT_HEADER).append('\n')
            line("bodyFont", t.bodyFont)
            line("headingFont", t.headingFont)
            line("scale", t.scale.toString())
            line("weight", t.weight.toString())
            line("letterSpacing", t.letterSpacing.toString())
            line("lineHeight", t.lineHeight.toString())
            line("textColor", t.textColor?.let { hex(it) } ?: "auto")
            line("headingColor", t.headingColor?.let { hex(it) } ?: "auto")
        }
    }

    fun decodeText(text: String): TextSpec? {
        if (text.length > MAX_BYTES) return null
        val map = parse(text, TEXT_HEADER) ?: return null
        val d = TextSpec()
        return TextSpec(
            bodyFont = FontCatalog.normalizeId(map["bodyFont"], d.bodyFont),
            headingFont = FontCatalog.normalizeId(map["headingFont"], d.headingFont),
            scale = map["scale"]?.toFloatOrNull() ?: d.scale,
            weight = map["weight"]?.toIntOrNull() ?: d.weight,
            letterSpacing = map["letterSpacing"]?.toFloatOrNull() ?: d.letterSpacing,
            lineHeight = map["lineHeight"]?.toFloatOrNull() ?: d.lineHeight,
            textColor = color(map["textColor"]),
            headingColor = color(map["headingColor"])
        ).normalized()
    }

    private fun StringBuilder.line(key: String, value: String) {
        // Values never contain line breaks (names are cleaned), so one line per key is safe.
        append(key).append('=').append(value.replace('\n', ' ').replace('\r', ' ')).append('\n')
    }

    private fun parse(text: String, header: String): Map<String, String>? {
        val lines = text.replace("\r", "").split('\n')
        val first = lines.firstOrNull { it.isNotBlank() }?.trim() ?: return null
        if (first != header) return null
        val map = HashMap<String, String>()
        lines.forEach { raw ->
            val i = raw.indexOf('=')
            if (i > 0) map[raw.substring(0, i).trim()] = raw.substring(i + 1).trim()
        }
        return map
    }

    fun hex(c: Long): String = "#" + (c and 0xFFFFFFFFL).toString(16).uppercase().padStart(8, '0')

    /** Parses #RRGGBB or #AARRGGBB (alpha is forced opaque). */
    fun color(s: String?): Long? {
        if (s == null) return null
        val h = s.trim().removePrefix("#")
        if (h.length != 6 && h.length != 8) return null
        if (!h.all { it in '0'..'9' || it in 'a'..'f' || it in 'A'..'F' }) return null
        val v = h.toLongOrNull(16) ?: return null
        return DesignRules.opaque(v)
    }
}
