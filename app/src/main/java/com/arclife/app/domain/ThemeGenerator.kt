package com.arclife.app.domain

/**
 * Offline "theme by prompt": maps pack names, colour words, moods and adjectives in a
 * sentence to design tokens. "Captain America theme, darker steel, more glow, bigger text"
 * picks the pack, darkens the steel, raises glow and (separately) returns a text-size hint.
 */
object ThemeGenerator {
    data class Result(val spec: ThemeSpec, val textScaleDelta: Float, val changes: List<String>) {
        val changedAnything: Boolean get() = changes.isNotEmpty()
    }

    private val packWords: List<Pair<String, String>> = listOf(
        "doctor doom" to ThemePacks.DOOM, "dr doom" to ThemePacks.DOOM, "doom" to ThemePacks.DOOM, "latveria" to ThemePacks.DOOM,
        "hulk" to ThemePacks.HULK, "gamma" to ThemePacks.HULK, "smash" to ThemePacks.HULK,
        "loki" to ThemePacks.LOKI, "trickster" to ThemePacks.LOKI, "mischief" to ThemePacks.LOKI,
        "diwali" to ThemePacks.DIWALI, "deepavali" to ThemePacks.DIWALI, "diya" to ThemePacks.DIWALI,
        "christmas" to ThemePacks.CHRISTMAS, "xmas" to ThemePacks.CHRISTMAS, "festive" to ThemePacks.CHRISTMAS,
        "new year" to ThemePacks.NEW_YEAR, "newyear" to ThemePacks.NEW_YEAR, "fireworks" to ThemePacks.NEW_YEAR,
        "india" to ThemePacks.INDIA, "indian" to ThemePacks.INDIA, "tiranga" to ThemePacks.INDIA, "bharat" to ThemePacks.INDIA,
        "captain america" to ThemePacks.CAPTAIN, "captain" to ThemePacks.CAPTAIN, "cap" to ThemePacks.CAPTAIN, "shield" to ThemePacks.CAPTAIN,
        "iron man" to ThemePacks.IRON, "ironman" to ThemePacks.IRON, "iron" to ThemePacks.IRON, "stark" to ThemePacks.IRON, "reactor" to ThemePacks.IRON,
        "thor" to ThemePacks.THUNDER, "thunder" to ThemePacks.THUNDER, "storm" to ThemePacks.THUNDER, "asgard" to ThemePacks.THUNDER,
        "spider man" to ThemePacks.SPIDER, "spiderman" to ThemePacks.SPIDER, "spider" to ThemePacks.SPIDER, "web" to ThemePacks.SPIDER,
        "doctor strange" to ThemePacks.MYSTIC, "strange" to ThemePacks.MYSTIC, "mystic" to ThemePacks.MYSTIC, "magic" to ThemePacks.MYSTIC,
        "black panther" to ThemePacks.PANTHER, "panther" to ThemePacks.PANTHER, "wakanda" to ThemePacks.PANTHER,
        "avengers" to ThemePacks.AVENGERS, "avenger" to ThemePacks.AVENGERS, "team" to ThemePacks.AVENGERS,
        "anime" to ThemePacks.ANIME, "manga" to ThemePacks.ANIME, "kawaii" to ThemePacks.ANIME, "sakura" to ThemePacks.ANIME,
        "nature" to ThemePacks.NATURE, "forest" to ThemePacks.NATURE, "green" to ThemePacks.NATURE, "calm" to ThemePacks.NATURE,
        "minimal dark" to ThemePacks.MINIMAL_DARK, "minimal light" to ThemePacks.MINIMAL_LIGHT,
        "minimal" to ThemePacks.MINIMAL_DARK, "minimalist" to ThemePacks.MINIMAL_DARK, "plain" to ThemePacks.MINIMAL_LIGHT, "simple" to ThemePacks.MINIMAL_LIGHT
    )

    private val colourWords: Map<String, Long> = mapOf(
        "red" to 0xFFE0313F, "crimson" to 0xFFC8102E, "scarlet" to 0xFFFF2400, "orange" to 0xFFFF8C1A, "gold" to 0xFFF2B33D,
        "yellow" to 0xFFFFD53D, "amber" to 0xFFFFB300, "green" to 0xFF2FA36B, "emerald" to 0xFF2ECC71, "teal" to 0xFF1FA8A0,
        "cyan" to 0xFF4FE3FF, "blue" to 0xFF3B6BE0, "navy" to 0xFF0A1A3F, "indigo" to 0xFF4B4FD9, "purple" to 0xFF8E54E9,
        "violet" to 0xFF9A6BFF, "pink" to 0xFFFF5FA2, "magenta" to 0xFFE040FB, "white" to 0xFFF5F7FA, "silver" to 0xFFC9D2DE,
        "grey" to 0xFF9AA3AD, "gray" to 0xFF9AA3AD, "black" to 0xFF111111, "bronze" to 0xFFCD7F32,
        "neon" to 0xFF39FF14, "lime" to 0xFFB9F23A, "turquoise" to 0xFF30D5C8, "coral" to 0xFFFF6F61
    )

    private val slotWords = mapOf(
        "primary" to "primary", "main" to "primary", "button" to "primary", "buttons" to "primary",
        "secondary" to "secondary", "accent" to "accent", "glow" to "accent", "highlight" to "accent",
        "steel" to "steel", "metal" to "steel", "border" to "steel", "borders" to "steel",
        "background" to "bg", "backdrop" to "bg", "wallpaper" to "bg"
    )

    /**
     * Builds a theme from [prompt] on top of [current]. If a pack is named it starts from
     * that pack. Returns an unchanged spec with no changes when nothing was understood.
     */
    fun generate(prompt: String, current: ThemeSpec): Result {
        val text = prompt.lowercase()
        val changes = ArrayList<String>()
        var spec = current
        val franchise = FranchiseThemes.match(text)
        if (franchise != null) {
            spec = franchise
            changes += "Built the ${franchise.name} theme"
        } else packWords.firstOrNull { Fuzzy.containsPhrase(text, it.first) }?.let { (_, id) ->
            ThemePacks.byId(id)?.let { pack ->
                if (pack.packId != spec.packId || spec == ThemePacks.byId(spec.packId)) {
                    spec = pack
                    changes += "Started from the ${pack.name} pack"
                }
            }
        }
        val words = Fuzzy.words(text)
        val moreWords = listOf("more", "bigger", "stronger", "extra", "max", "lots", "increase", "higher", "brighter", "heavier")
        val lessWords = listOf("less", "lower", "reduce", "subtle", "softer", "smaller", "minimal", "calmer", "decrease", "lighter")
        val offWords = listOf("no", "without", "remove", "disable", "off", "zero")
        val step = if (Fuzzy.containsAny(text, "much", "way", "a lot", "very", "max")) 0.35f else 0.2f

        // "more glow", "less blur", "no glass": the qualifier must sit within two words of the token name.
        fun adjust(name: String, value: Float, lo: Float = 0f, hi: Float = 1f): Float {
            val i = words.indexOfFirst { Fuzzy.close(it, name) }
            if (i < 0) return value
            val near = listOfNotNull(words.getOrNull(i - 2), words.getOrNull(i - 1), words.getOrNull(i + 1))
            val more = near.any { w -> moreWords.any { Fuzzy.close(w, it) } }
            val less = near.any { w -> lessWords.any { Fuzzy.close(w, it) } }
            val off = near.any { w -> offWords.any { Fuzzy.close(w, it) } } || Fuzzy.containsPhrase(text, "turn off $name")
            // A colour before the name ("cyan glow") is a colour request, not an intensity change.
            if (listOfNotNull(words.getOrNull(i - 1)).any { w -> colourWords.keys.any { Fuzzy.close(w, it) } } && !more && !less && !off) return value
            val v = when {
                off && !more -> lo
                more -> (value + step).coerceIn(lo, hi)
                less -> (value - step).coerceIn(lo, hi)
                else -> (value + step).coerceIn(lo, hi)
            }
            if (v != value) changes += "${name.replaceFirstChar { it.uppercase() }} ${if (v > value) "up" else "down"}"
            return v
        }
        spec = spec.copy(glow = adjust("glow", spec.glow))
        spec = spec.copy(glass = adjust("glass", spec.glass))
        spec = spec.copy(blur = adjust("blur", spec.blur))
        if (Fuzzy.containsAny(text, "transparent", "see through", "see-through")) { spec = spec.copy(glass = (spec.glass + step).coerceAtMost(1f)); changes += "More see-through cards" }
        if (Fuzzy.containsAny(text, "solid", "opaque")) { spec = spec.copy(glass = 0.1f); changes += "Solid cards" }

        // Corners.
        if (Fuzzy.containsAny(text, "rounder", "more rounded", "round corners", "rounded", "softer corners", "pill")) { spec = spec.copy(cornerDp = (spec.cornerDp + 8).coerceAtMost(36)); changes += "Rounder corners" }
        if (Fuzzy.containsAny(text, "sharper", "sharp corners", "square", "squared", "angular", "less rounded")) { spec = spec.copy(cornerDp = (spec.cornerDp - 8).coerceAtLeast(0)); changes += "Sharper corners" }

        // Motion.
        if (Fuzzy.containsAny(text, "no animation", "no animations", "stop moving", "static", "still", "turn off animation", "without animation")) {
            spec = spec.copy(motion = 0f, animatedBackground = false); changes += "Animation off"
        } else if (Fuzzy.containsAny(text, "faster", "quicker", "snappier", "fast animation")) {
            spec = spec.copy(motion = (spec.motion + 0.5f).coerceAtMost(2f)); changes += "Faster animation"
        } else if (Fuzzy.containsAny(text, "slower", "slow animation", "gentle animation", "relaxed")) {
            spec = spec.copy(motion = (spec.motion - 0.3f).coerceAtLeast(0.3f)); changes += "Slower animation"
        } else if (Fuzzy.containsAny(text, "animate", "animated", "moving background", "more motion", "lively")) {
            spec = spec.copy(animatedBackground = true, motion = if (spec.motion <= 0f) 1f else spec.motion); changes += "Animated background on"
        }
        if (Fuzzy.containsAny(text, "no stars", "without stars", "remove stars", "stars off", "no particles", "no snow", "particles off")) {
            spec = spec.copy(starfield = false, particles = false); changes += "Particles off"
        } else if (Fuzzy.containsAny(text, "snow", "snowfall")) { spec = spec.copy(particles = true, particleStyle = ParticleStyle.SNOW); changes += "Snow particles on" }
        else if (Fuzzy.containsAny(text, "sparks", "sparkles", "glitter")) { spec = spec.copy(particles = true, particleStyle = ParticleStyle.SPARKS); changes += "Spark particles on" }
        else if (Fuzzy.containsAny(text, "confetti")) { spec = spec.copy(particles = true, particleStyle = ParticleStyle.CONFETTI); changes += "Confetti on" }
        else if (Fuzzy.containsAny(text, "particles", "embers")) { spec = spec.copy(particles = true); changes += "Particles on" }

        // Light/dark.
        if (Fuzzy.containsAny(text, "light mode", "light theme", "bright theme", "always light", "light version")) { spec = spec.copy(mode = ModePref.LIGHT); changes += "Always light" }
        else if (Fuzzy.containsAny(text, "dark mode", "dark theme", "always dark", "night mode", "dark version")) { spec = spec.copy(mode = ModePref.DARK); changes += "Always dark" }
        else if (Fuzzy.containsAny(text, "follow system", "system theme", "auto theme")) { spec = spec.copy(mode = ModePref.FOLLOW); changes += "Follows the app's light/dark setting" }
        if (Fuzzy.containsAny(text, "pure black", "amoled", "oled", "true black")) { spec = spec.copy(pureBlack = true, mode = ModePref.DARK); changes += "Pure black background" }

        // Motif / emblem by word.
        Motif.entries.firstOrNull { m -> m != Motif.NONE && Fuzzy.containsPhrase(text, m.label.lowercase().substringBefore(" &").substringBefore(" ")) && Fuzzy.containsAny(text, "motif", "pattern", "background") }
            ?.let { spec = spec.copy(motif = it); changes += "${it.label} motif" }
        if (Fuzzy.containsAny(text, "no pattern", "no motif", "plain background", "clean background")) { spec = spec.copy(motif = Motif.NONE); changes += "Plain background" }

        // Colours: "<slot> <colour>" or "<colour> <slot>", or a lone colour → primary.
        val ws = Fuzzy.words(text)
        var usedColour = false
        for (i in ws.indices) {
            val colour = colourWords.entries.firstOrNull { Fuzzy.close(ws[i], it.key) } ?: continue
            val prev = ws.getOrNull(i - 1)
            // "pure black", "dark mode", "light theme" are modes, not colour choices.
            if (prev == "pure" || prev == "true" || ((colour.key == "black" || colour.key == "white") && Fuzzy.containsAny(text, "pure black", "amoled", "oled", "true black"))) continue
            if ((colour.key == "white" || colour.key == "black") && listOfNotNull(ws.getOrNull(i + 1)).any { it == "mode" || it == "theme" }) continue
            val slotWord = listOfNotNull(ws.getOrNull(i - 1), ws.getOrNull(i + 1), ws.getOrNull(i + 2)).firstNotNullOfOrNull { w -> slotWords.entries.firstOrNull { Fuzzy.close(w, it.key) }?.value }
            val darker = (i > 0 && Fuzzy.close(ws[i - 1], "darker")) || (i > 0 && Fuzzy.close(ws[i - 1], "dark")) || (i > 0 && Fuzzy.close(ws[i - 1], "deep"))
            val lighter = (i > 0 && Fuzzy.close(ws[i - 1], "lighter")) || (i > 0 && Fuzzy.close(ws[i - 1], "light")) || (i > 0 && Fuzzy.close(ws[i - 1], "pale"))
            var c = colour.value
            if (darker) c = ColorMath.darken(c, 0.35)
            if (lighter) c = ColorMath.lighten(c, 0.35)
            // Words like "green" also name the Nature pack; keep them as colours only with a slot.
            if (slotWord == null && colour.key == "green" && changes.any { it.contains("Nature") }) continue
            when (slotWord ?: if (!usedColour) "primary" else "secondary") {
                "primary" -> { spec = spec.copy(primary = c); changes += "Primary colour ${colour.key}" }
                "secondary" -> { spec = spec.copy(secondary = c); changes += "Secondary colour ${colour.key}" }
                "accent" -> { spec = spec.copy(accent = c); changes += "Glow colour ${colour.key}" }
                "steel" -> { spec = spec.copy(steel = c); changes += "Steel colour ${colour.key}" }
                "bg" -> { spec = spec.copy(bgDark = ColorMath.darken(c, 0.7), bgLight = ColorMath.lighten(c, 0.85)); changes += "Background tinted ${colour.key}" }
            }
            usedColour = true
        }
        // "darker steel" / "lighter background" without a colour name.
        fun shade(slot: String, darkerWords: Boolean) {
            when (slot) {
                "steel" -> spec = spec.copy(steel = if (darkerWords) ColorMath.darken(spec.steel, 0.3) else ColorMath.lighten(spec.steel, 0.3))
                "primary" -> spec = spec.copy(primary = if (darkerWords) ColorMath.darken(spec.primary, 0.25) else ColorMath.lighten(spec.primary, 0.25))
                "secondary" -> spec = spec.copy(secondary = if (darkerWords) ColorMath.darken(spec.secondary, 0.25) else ColorMath.lighten(spec.secondary, 0.25))
                "accent" -> spec = spec.copy(accent = if (darkerWords) ColorMath.darken(spec.accent, 0.25) else ColorMath.lighten(spec.accent, 0.25))
                "bg" -> spec = spec.copy(bgDark = if (darkerWords) ColorMath.darken(spec.bgDark, 0.4) else ColorMath.lighten(spec.bgDark, 0.15), bgLight = if (darkerWords) ColorMath.darken(spec.bgLight, 0.08) else ColorMath.lighten(spec.bgLight, 0.4))
            }
            changes += "${if (darkerWords) "Darker" else "Lighter"} $slot"
        }
        for (i in ws.indices) {
            val isDark = Fuzzy.close(ws[i], "darker") || Fuzzy.close(ws[i], "deeper")
            val isLight = Fuzzy.close(ws[i], "lighter") || Fuzzy.close(ws[i], "paler")
            if (!isDark && !isLight) continue
            val next = ws.getOrNull(i + 1) ?: continue
            if (colourWords.keys.any { Fuzzy.close(next, it) }) continue // handled above
            slotWords.entries.firstOrNull { Fuzzy.close(next, it.key) }?.let { shade(it.value, isDark) }
        }
        if (Fuzzy.containsAny(text, "darker overall", "darker theme", "make it darker", "overall darker") && !changes.any { it.startsWith("Darker") }) shade("bg", true)
        if (Fuzzy.containsAny(text, "lighter overall", "lighter theme", "make it lighter", "brighter theme")) shade("bg", false)

        // Moods.
        if (Fuzzy.containsAny(text, "futuristic", "sci fi", "sci-fi", "cyber", "tech")) { spec = spec.copy(glow = (spec.glow + 0.15f).coerceAtMost(1f), cornerDp = 12, motif = if (spec.motif == Motif.NONE) Motif.REACTOR_GRID else spec.motif); changes += "Futuristic mood" }
        if (Fuzzy.containsAny(text, "cozy", "cosy", "warm", "soft")) { spec = spec.copy(glow = (spec.glow - 0.15f).coerceAtLeast(0f), cornerDp = 26, blur = 0.8f); changes += "Soft, warm mood" }
        if (Fuzzy.containsAny(text, "elegant", "luxury", "premium", "classy")) { spec = spec.copy(steel = 0xFFD4AF37, glow = 0.5f, glass = 0.45f); changes += "Elegant gold accents" }

        // Text size hint (applied to TextSpec by the caller).
        var delta = 0f
        if (Fuzzy.containsAny(text, "bigger text", "larger text", "big text", "larger font", "bigger font", "increase text", "text bigger", "text larger")) { delta = 0.15f; changes += "Bigger text" }
        if (Fuzzy.containsAny(text, "smaller text", "small text", "smaller font", "decrease text", "text smaller")) { delta = -0.1f; changes += "Smaller text" }

        if (changes.isNotEmpty() && spec.name == current.name && spec.packId == current.packId) {
            spec = spec.copy(name = if (spec.name.endsWith("(custom)")) spec.name else "${spec.name} (custom)")
        } else if (changes.size > 1) {
            spec = spec.copy(name = "${spec.name} (custom)")
        }
        return Result(spec.normalized(), delta, changes.distinct())
    }
}
