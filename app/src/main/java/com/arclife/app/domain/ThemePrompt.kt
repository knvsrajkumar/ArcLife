package com.arclife.app.domain

/**
 * "Theme by prompt" with an online model: the model returns JSON, this validates every field,
 * keeps fonts to the bundled catalog, clamps numbers and auto-fixes low contrast.
 * Pure Kotlin so it is unit-tested; never throws.
 */
object ThemePrompt {
    data class Result(val spec: ThemeSpec, val fixes: List<String>)

    fun systemPrompt(fontIds: List<String>): String =
        "You design colour themes for a habit-tracker phone app. Reply with ONLY a JSON object: " +
            "{\"name\":\"2-4 words\",\"mood\":\"1-2 words\",\"primary\":\"#RRGGBB\",\"secondary\":\"#RRGGBB\"," +
            "\"accent\":\"#RRGGBB\",\"steel\":\"#RRGGBB\",\"bgDark\":\"#RRGGBB (very dark)\",\"bgLight\":\"#RRGGBB (very light)\"," +
            "\"mode\":\"FOLLOW|DARK|LIGHT\",\"gradient\":\"${GradientStyle.entries.joinToString("|") { it.name }}\"," +
            "\"corners\":\"ROUNDED|ANGULAR\",\"cornerDp\":0-36,\"glow\":0-1,\"glass\":0-1,\"motion\":0-2," +
            "\"motif\":\"${Motif.entries.joinToString("|") { it.name }}\"," +
            "\"emblem\":\"${Emblem.entries.joinToString("|") { it.name }}\"," +
            "\"particleStyle\":\"${ParticleStyle.entries.joinToString("|") { it.name }}\"," +
            "\"headingFont\":\"one of the font ids\",\"bodyFont\":\"one of the font ids\"}. " +
            "Font ids: ${fontIds.joinToString(", ")}. Prefer a highly readable body font. " +
            "The request may name any movie, series, cartoon, game, character or fictional universe: use what you know about its " +
            "signature colours, lighting, atmosphere and typography so the whole app (background, cards, buttons, chat bubbles) feels like it. " +
            "Keep text readable. Make it feel premium and distinct, never childish. Use original colours inspired by the request; " +
            "do not mention or reproduce logos or copyrighted artwork."

    /** Parses the model reply; null when there is no usable JSON or no valid colours. */
    fun parse(reply: String, base: ThemeSpec = ThemePacks.default): Result? {
        val m = MiniJson.extractObject(reply) ?: return null
        val primary = colour(m.str("primary")) ?: return null
        val bgDark = colour(m.str("bgDark"))
        val spec = base.copy(
            packId = "ai",
            name = m.str("name")?.let { DesignRules.cleanName(it) }?.ifBlank { null } ?: "My AI theme",
            mood = m.str("mood")?.take(24) ?: "",
            primary = primary,
            secondary = colour(m.str("secondary")) ?: ColorMath.mix(primary, 0xFFFFFFFF, 0.3),
            accent = colour(m.str("accent")) ?: primary,
            steel = colour(m.str("steel")) ?: base.steel,
            bgDark = bgDark ?: base.bgDark,
            bgLight = colour(m.str("bgLight")) ?: base.bgLight,
            mode = m.str("mode")?.uppercase()?.let { ModePref.from(it) } ?: ModePref.FOLLOW,
            gradient = GradientStyle.from(m.str("gradient")?.uppercase()),
            cornerStyle = CornerStyle.from(m.str("corners")?.uppercase()),
            cornerDp = m.num("cornerDp")?.toInt() ?: base.cornerDp,
            glow = m.num("glow")?.toFloat() ?: base.glow,
            glass = m.num("glass")?.toFloat() ?: base.glass,
            motion = m.num("motion")?.toFloat() ?: 1f,
            motif = m.str("motif")?.uppercase()?.let { Motif.from(it) } ?: base.motif,
            emblem = m.str("emblem")?.uppercase()?.let { Emblem.from(it) } ?: base.emblem,
            particleStyle = ParticleStyle.from(m.str("particleStyle")?.uppercase()),
            particles = false,
            headingFont = FontCatalog.normalizeId(m.str("headingFont"), FontCatalog.RAJDHANI).takeUnless { FontCatalog.isUser(it) },
            bodyFont = FontCatalog.normalizeId(m.str("bodyFont"), FontCatalog.SYSTEM).takeUnless { FontCatalog.isUser(it) },
            emblemImage = null,
            backgroundImage = null
        ).normalized()
        val (fixed, fixes) = DesignRules.fixContrast(spec)
        return Result(fixed, fixes)
    }

    /** Accepts #RRGGBB, RRGGBB or #AARRGGBB. */
    fun colour(s: String?): Long? = ThemeCodec.color(s)
}
