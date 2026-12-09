package com.arclife.app.domain

/**
 * "Search a theme": any movie, series, character, festival or idea ("Bahubali Kattappa",
 * "KGF", "Diwali night") becomes a brand-new theme. The model (with Groq browser search when
 * available) returns JSON that is validated here; nothing is picked from the built-in pack list
 * and no images are ever downloaded.
 */
object ThemeLookup {
    enum class Source(val label: String) {
        WEB("Based on a web search"),
        AI("Based on AI knowledge"),
        OFFLINE("Made offline from keywords")
    }

    data class Result(
        val spec: ThemeSpec,
        val description: String,
        val elements: List<String>,
        val pattern: String,
        val source: Source,
        val fixes: List<String> = emptyList(),
        val fromCache: Boolean = false,
        /** Shown above the preview (e.g. why the offline generator was used). */
        val notice: String? = null
    )

    const val MAX_QUERY = 80

    /** Cache key: lower case, single spaces, no punctuation at the ends. */
    fun normalizeQuery(q: String): String =
        q.lowercase().replace(Regex("\\s+"), " ").trim().trim('.', ',', '!', '?', '"', '\'').take(MAX_QUERY)

    /** Original background pattern words the model may use, mapped to the app's own motifs. */
    val patterns: Map<String, Motif> = linkedMapOf(
        "geometric" to Motif.TRIBAL,
        "ornate" to Motif.MANDALA,
        "royal" to Motif.RANGOLI,
        "stone" to Motif.PLATES,
        "metal" to Motif.REACTOR_GRID,
        "tech" to Motif.REACTOR_GRID,
        "fire" to Motif.SHATTER,
        "storm" to Motif.STORM,
        "web" to Motif.WEB,
        "stars" to Motif.CONSTELLATION,
        "space" to Motif.CONSTELLATION,
        "nature" to Motif.LEAVES,
        "floral" to Motif.SAKURA,
        "ice" to Motif.CRYSTALS,
        "festive" to Motif.FIREWORKS,
        "scales" to Motif.SERPENT,
        "stripes" to Motif.STARS_STRIPES,
        "dots" to Motif.DOTS,
        "minimal" to Motif.NONE
    )

    private val particleFor = mapOf(
        "fire" to ParticleStyle.EMBERS, "festive" to ParticleStyle.SPARKS, "ice" to ParticleStyle.SNOW,
        "floral" to ParticleStyle.PETALS, "royal" to ParticleStyle.SPARKS
    )

    fun systemPrompt(fontIds: List<String>, web: Boolean): String = buildString {
        append("You design complete visual themes for a premium phone app from any movie, series, character, festival or idea. ")
        if (web) append("First search the web to identify the title, its main characters or elements, signature colours, costumes, places and atmosphere. ")
        else append("Use what you know about the title: its main characters or elements, signature colours, costumes, places and atmosphere. ")
        append("Then reply with ONLY one JSON object, no prose, no markdown:\n")
        append("{\"name\":\"2-4 words\",\"description\":\"one sentence on the look\",\"elements\":[\"up to 6 main characters, places or symbols found\"],")
        append("\"primary\":\"#RRGGBB\",\"secondary\":\"#RRGGBB\",\"accent\":\"#RRGGBB\",\"glow\":\"#RRGGBB\",")
        append("\"backgroundDark\":\"#RRGGBB (very dark)\",\"backgroundLight\":\"#RRGGBB (very light)\",\"surface\":\"#RRGGBB\",\"steel\":\"#RRGGBB (metal/neutral)\",")
        append("\"gradient\":\"${GradientStyle.entries.joinToString("|") { it.name }}\",\"gradientColors\":[\"#RRGGBB\",\"#RRGGBB\"],")
        append("\"headingFont\":\"font id\",\"bodyFont\":\"font id\",\"corners\":\"ROUNDED|ANGULAR\",\"cornerDp\":12-32,\"motion\":0-2,\"glowStrength\":0-1,")
        append("\"pattern\":\"${patterns.keys.joinToString("|")}\",\"emblem\":\"${Emblem.entries.joinToString("|") { it.name }}\",")
        append("\"mode\":\"FOLLOW|DARK|LIGHT\",\"mood\":\"1-2 words\"}\n")
        append("Font ids (use only these): ${fontIds.joinToString(", ")}. Prefer a very readable body font. ")
        append("Colours must be original and inspired by the title; keep text readable. Never include logos, artwork, URLs or image links.")
    }

    /** Vision prompt: design a theme that matches the attached picture (used as the background). */
    fun imagePrompt(fontIds: List<String>): String =
        systemPrompt(fontIds, web = false).replace(
            "from any movie, series, character, festival or idea. Use what you know about the title",
            "from the attached picture, which will be the app background. Look at the picture"
        ) + " If the picture shows a known movie, series, character or festival, name the theme after it and list it in elements."

    /** Validates a model reply. Returns null when there is no JSON object or no valid primary colour. */
    fun parse(reply: String, base: ThemeSpec, source: Source, query: String = ""): Result? {
        val m = MiniJson.extractObject(reply) ?: return null
        val primary = ThemePrompt.colour(m.str("primary")) ?: return null
        val pattern = m.str("pattern")?.lowercase()?.trim()?.takeIf { it in patterns } ?: "geometric"
        val gradientColours = m.list("gradientColors").orEmpty().mapNotNull { ThemePrompt.colour(it as? String) }
        val glow = ThemePrompt.colour(m.str("glow"))
        val accent = ThemePrompt.colour(m.str("accent"))
        val fallbackName = query.split(' ').filter { it.isNotBlank() }.joinToString(" ") { w -> w.replaceFirstChar { it.uppercase() } }
        val spec = base.copy(
            packId = "web",
            name = m.str("name")?.let { DesignRules.cleanName(it) }?.ifBlank { null } ?: fallbackName.ifBlank { "My theme" }.take(32),
            mood = m.str("mood")?.take(24) ?: "",
            primary = primary,
            secondary = ThemePrompt.colour(m.str("secondary")) ?: gradientColours.getOrNull(1) ?: ColorMath.mix(primary, 0xFFFFFFFF, 0.3),
            accent = glow ?: accent ?: primary,
            steel = ThemePrompt.colour(m.str("steel")) ?: ThemePrompt.colour(m.str("surface")) ?: base.steel,
            bgDark = ThemePrompt.colour(m.str("backgroundDark")) ?: ThemePrompt.colour(m.str("background")) ?: base.bgDark,
            bgLight = ThemePrompt.colour(m.str("backgroundLight")) ?: base.bgLight,
            mode = m.str("mode")?.uppercase()?.let { ModePref.from(it) } ?: ModePref.FOLLOW,
            gradient = GradientStyle.from(m.str("gradient")?.uppercase()),
            cornerStyle = CornerStyle.from(m.str("corners")?.uppercase()),
            cornerDp = (m.num("cornerDp")?.toInt() ?: 22).coerceIn(12, 32),
            glow = (m.num("glowStrength")?.toFloat() ?: 0.6f).coerceIn(0f, 1f),
            motion = (m.num("motion")?.toFloat() ?: 1f).coerceIn(0f, 2f),
            motif = patterns.getValue(pattern),
            emblem = m.str("emblem")?.uppercase()?.let { Emblem.from(it) } ?: Emblem.ARC,
            particles = false,
            particleStyle = particleFor[pattern] ?: ParticleStyle.SPARKS,
            headingFont = FontCatalog.normalizeId(m.str("headingFont"), FontCatalog.RAJDHANI).takeUnless { FontCatalog.isUser(it) },
            bodyFont = FontCatalog.normalizeId(m.str("bodyFont"), FontCatalog.SYSTEM).takeUnless { FontCatalog.isUser(it) },
            emblemImage = null,
            backgroundImage = null
        ).normalized()
        val (fixed, fixes) = DesignRules.fixContrast(spec)
        val elements = m.list("elements").orEmpty()
            .mapNotNull { (it as? String)?.trim()?.takeIf { s -> s.isNotEmpty() && !s.contains("http", ignoreCase = true) }?.take(40) }
            .distinct().take(6)
        val description = m.str("description")?.replace(Regex("https?://\\S+"), "")?.trim()?.take(200).orEmpty()
        return Result(fixed, description, elements, pattern, source, fixes)
    }

    /** Offline fallback: the keyword generator, always with a fresh custom theme. */
    fun offline(query: String, base: ThemeSpec, notice: String?): Result {
        val g = ThemeGenerator.generate(query, base)
        val name = query.split(' ').filter { it.isNotBlank() }.joinToString(" ") { w -> w.replaceFirstChar { it.uppercase() } }.take(32)
        val (fixed, fixes) = DesignRules.fixContrast(g.spec.copy(packId = "custom", name = name.ifBlank { g.spec.name }))
        return Result(
            fixed,
            if (g.changedAnything) g.changes.joinToString(", ") + "." else "Built from your words without the internet.",
            emptyList(),
            patterns.entries.firstOrNull { it.value == fixed.motif }?.key ?: "minimal",
            Source.OFFLINE,
            fixes,
            notice = notice
        )
    }
}
