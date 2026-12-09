package com.arclife.app.domain

/**
 * Built-in theme packs. "Inspired by" means colour palettes, geometry, typography and mood
 * only: every motif and emblem is original vector art drawn by the app; no logos, shields,
 * characters, film stills or other third-party artwork are bundled or downloaded. Users can
 * add their own images per theme ("Use my own image").
 */
object ThemePacks {
    const val CAPTAIN = "captain"
    const val IRON = "iron"
    const val THUNDER = "thunder"
    const val SPIDER = "spider"
    const val MYSTIC = "mystic"
    const val PANTHER = "panther"
    const val HULK = "hulk"
    const val LOKI = "loki"
    const val AVENGERS = "avengers"
    const val DOOM = "doom"
    const val INDIA = "india"
    const val CHRISTMAS = "christmas"
    const val DIWALI = "diwali"
    const val NEW_YEAR = "new_year"
    const val ANIME = "anime"
    const val NATURE = "nature"
    const val MINIMAL_DARK = "minimal_dark"
    const val MINIMAL_LIGHT = "minimal_light"

    /** Captain America inspired: deep navy, crimson, silver and white. The default. */
    val captain = ThemeSpec(
        packId = CAPTAIN, name = "Captain America",
        primary = 0xFFE0313F, secondary = 0xFF3B6BE0, accent = 0xFFCFE3FF, steel = 0xFFB8C2CF,
        bgDark = 0xFF07122A, bgLight = 0xFFEEF3FB,
        glow = 0.75f, glass = 0.55f, blur = 0.55f, cornerDp = 22, elevationDp = 6,
        motif = Motif.STARS_STRIPES, emblem = Emblem.STAR_SHIELD,
        gradient = GradientStyle.DIAGONAL, particleStyle = ParticleStyle.SPARKS,
        headingFont = PackFonts.HERO_HEADING, bodyFont = PackFonts.CLEAN_BODY, mood = "Steadfast"
    )

    val all: List<ThemeSpec> by lazy { base.map { CharacterPacks.restyle(it) } + CharacterPacks.extra + FranchiseThemes.all + CharacterPacks.premium }

    private val base: List<ThemeSpec> = listOf(
        captain,
        ThemeSpec(
            packId = IRON, name = "Iron Man",
            primary = 0xFFD0142C, secondary = 0xFFF2B33D, accent = 0xFF5CE1FF, steel = 0xFF9AA3AD,
            bgDark = 0xFF140608, bgLight = 0xFFFFF6EE,
            glow = 0.9f, glass = 0.5f, blur = 0.45f, cornerDp = 14, elevationDp = 6, motion = 1.1f,
            motif = Motif.REACTOR_GRID, emblem = Emblem.REACTOR,
            gradient = GradientStyle.SWEEP, cornerStyle = CornerStyle.ANGULAR, particleStyle = ParticleStyle.SPARKS,
            headingFont = PackFonts.TECH_HEADING, bodyFont = PackFonts.TECH_BODY, mood = "High-tech"
        ),
        ThemeSpec(
            packId = THUNDER, name = "Thor",
            primary = 0xFF3D7BFF, secondary = 0xFFC0303A, accent = 0xFFB9E6FF, steel = 0xFFA7B3C2,
            bgDark = 0xFF0B1220, bgLight = 0xFFEEF2F8,
            glow = 0.8f, glass = 0.5f, blur = 0.6f, cornerDp = 18, elevationDp = 5,
            motif = Motif.STORM, emblem = Emblem.BOLT,
            gradient = GradientStyle.CLOAK, particleStyle = ParticleStyle.SPARKS,
            headingFont = PackFonts.MYTH_HEADING, bodyFont = PackFonts.CLEAN_BODY, mood = "Stormy"
        ),
        ThemeSpec(
            packId = SPIDER, name = "Spider-Man",
            primary = 0xFFE23636, secondary = 0xFF2257C9, accent = 0xFF7FB0FF, steel = 0xFFB0B8C4,
            bgDark = 0xFF0D0F1E, bgLight = 0xFFF8F2F3,
            glow = 0.65f, glass = 0.55f, blur = 0.5f, cornerDp = 20, elevationDp = 4, motion = 1.2f,
            motif = Motif.WEB, emblem = Emblem.WEB,
            gradient = GradientStyle.DIAGONAL,
            headingFont = PackFonts.COMIC_HEADING, bodyFont = PackFonts.CLEAN_BODY, mood = "Agile"
        ),
        ThemeSpec(
            packId = MYSTIC, name = "Doctor Strange",
            primary = 0xFFFF9B29, secondary = 0xFF3A62C4, accent = 0xFF3DDC97, steel = 0xFFC9B79C,
            bgDark = 0xFF0E0A1A, bgLight = 0xFFF8F3EA,
            glow = 0.85f, glass = 0.5f, blur = 0.65f, cornerDp = 24, elevationDp = 4, motion = 0.8f,
            motif = Motif.MANDALA, emblem = Emblem.MANDALA,
            gradient = GradientStyle.RADIAL, particleStyle = ParticleStyle.EMBERS,
            headingFont = PackFonts.MYTH_HEADING, bodyFont = PackFonts.SERIF_BODY, mood = "Arcane"
        ),
        ThemeSpec(
            packId = PANTHER, name = "Black Panther",
            primary = 0xFF9A6BFF, secondary = 0xFFC0C4D6, accent = 0xFFB78CFF, steel = 0xFF8E92A6,
            bgDark = 0xFF07060C, bgLight = 0xFFF2F0F8,
            glow = 0.7f, glass = 0.45f, blur = 0.4f, cornerDp = 10, elevationDp = 6, motion = 0.8f,
            motif = Motif.TRIBAL, emblem = Emblem.CHEVRON,
            gradient = GradientStyle.SWEEP, cornerStyle = CornerStyle.ANGULAR,
            headingFont = PackFonts.TECH_HEADING, bodyFont = PackFonts.CLEAN_BODY, mood = "Regal"
        ),
        ThemeSpec(
            packId = HULK, name = "Hulk",
            primary = 0xFF4CC24A, secondary = 0xFF7A4FC0, accent = 0xFFB6FF5C, steel = 0xFF8C9A8A,
            bgDark = 0xFF08110A, bgLight = 0xFFF1F7EE,
            glow = 0.85f, glass = 0.45f, blur = 0.5f, cornerDp = 12, elevationDp = 7, motion = 1.1f,
            motif = Motif.SHATTER, emblem = Emblem.GAMMA,
            gradient = GradientStyle.RADIAL, cornerStyle = CornerStyle.ANGULAR, particleStyle = ParticleStyle.EMBERS,
            headingFont = PackFonts.IMPACT_HEADING, bodyFont = PackFonts.CLEAN_BODY, mood = "Unstoppable"
        ),
        ThemeSpec(
            packId = LOKI, name = "Loki",
            primary = 0xFF2E9D5A, secondary = 0xFFD4A537, accent = 0xFF7CE0A3, steel = 0xFFB5A77A,
            bgDark = 0xFF05110B, bgLight = 0xFFF3F6EE,
            glow = 0.7f, glass = 0.5f, blur = 0.55f, cornerDp = 20, elevationDp = 5, motion = 0.9f,
            motif = Motif.SERPENT, emblem = Emblem.HORNS,
            gradient = GradientStyle.CLOAK, particleStyle = ParticleStyle.EMBERS,
            headingFont = PackFonts.MYTH_HEADING, bodyFont = PackFonts.SERIF_BODY, mood = "Mischief"
        ),
        ThemeSpec(
            packId = AVENGERS, name = "Avengers",
            primary = 0xFF4C8DFF, secondary = 0xFFE8B04A, accent = 0xFFFF5A5F, steel = 0xFFA0A8B5,
            bgDark = 0xFF0A0D14, bgLight = 0xFFF1F3F7,
            glow = 0.7f, glass = 0.5f, blur = 0.5f, cornerDp = 18, elevationDp = 5,
            motif = Motif.CONSTELLATION, emblem = Emblem.HEX,
            gradient = GradientStyle.DIAGONAL, particleStyle = ParticleStyle.SPARKS,
            headingFont = PackFonts.HERO_HEADING, bodyFont = PackFonts.CLEAN_BODY, mood = "United"
        ),
        // Doctor Doom inspired: dark gunmetal, deep emerald, metallic accents, a cloak-style
        // gradient and an original angular mask-like motif. No character art.
        ThemeSpec(
            packId = DOOM, name = "Doctor Doom",
            primary = 0xFF1E9A63, secondary = 0xFF5C6670, accent = 0xFF3FD08A, steel = 0xFF8D969E,
            bgDark = 0xFF0A0E0F, bgLight = 0xFFEDF1EE, mode = ModePref.DARK,
            glow = 0.55f, glass = 0.35f, blur = 0.35f, cornerDp = 8, elevationDp = 8, motion = 0.6f,
            motif = Motif.PLATES, emblem = Emblem.MASK,
            gradient = GradientStyle.CLOAK, cornerStyle = CornerStyle.ANGULAR, particleStyle = ParticleStyle.EMBERS,
            headingFont = PackFonts.REGAL_HEADING, bodyFont = PackFonts.SERIF_BODY, mood = "Sovereign"
        ),
        ThemeSpec(
            packId = INDIA, name = "India",
            primary = 0xFFFF9933, secondary = 0xFF138808, accent = 0xFF4A6CF0, steel = 0xFFC9C2B0,
            bgDark = 0xFF0D0B14, bgLight = 0xFFFFF8EE,
            glow = 0.6f, glass = 0.5f, blur = 0.55f, cornerDp = 22, elevationDp = 4,
            motif = Motif.RANGOLI, emblem = Emblem.LOTUS,
            gradient = GradientStyle.LINEAR, particleStyle = ParticleStyle.PETALS,
            headingFont = PackFonts.INDIAN_HEADING, bodyFont = PackFonts.INDIAN_BODY, mood = "Vibrant"
        ),
        ThemeSpec(
            packId = CHRISTMAS, name = "Christmas",
            primary = 0xFFD23A44, secondary = 0xFF1F8A55, accent = 0xFFF4D27A, steel = 0xFFD9DEE4,
            bgDark = 0xFF09130F, bgLight = 0xFFF7F4EE,
            glow = 0.6f, glass = 0.55f, blur = 0.6f, cornerDp = 24, elevationDp = 4, motion = 0.8f,
            motif = Motif.CRYSTALS, emblem = Emblem.SNOWFLAKE,
            gradient = GradientStyle.DIAGONAL, particleStyle = ParticleStyle.SNOW,
            headingFont = PackFonts.FESTIVE_HEADING, bodyFont = PackFonts.CLEAN_BODY, mood = "Festive"
        ),
        ThemeSpec(
            packId = DIWALI, name = "Diwali",
            primary = 0xFFFFA62B, secondary = 0xFFD6336C, accent = 0xFFFFD86B, steel = 0xFFD1B48C,
            bgDark = 0xFF130A1B, bgLight = 0xFFFFF6E8,
            glow = 0.9f, glass = 0.5f, blur = 0.6f, cornerDp = 22, elevationDp = 4,
            motif = Motif.RANGOLI, emblem = Emblem.DIYA,
            gradient = GradientStyle.RADIAL, particleStyle = ParticleStyle.SPARKS,
            headingFont = PackFonts.INDIAN_HEADING, bodyFont = PackFonts.INDIAN_BODY, mood = "Radiant"
        ),
        ThemeSpec(
            packId = NEW_YEAR, name = "New Year",
            primary = 0xFFE8C468, secondary = 0xFF7A5CFF, accent = 0xFF6FE3FF, steel = 0xFFC0C6D4,
            bgDark = 0xFF07081A, bgLight = 0xFFF4F4FA,
            glow = 0.85f, glass = 0.5f, blur = 0.5f, cornerDp = 20, elevationDp = 5, motion = 1.1f,
            motif = Motif.FIREWORKS, emblem = Emblem.BURST,
            gradient = GradientStyle.SWEEP, particleStyle = ParticleStyle.CONFETTI,
            headingFont = PackFonts.DISPLAY_HEADING, bodyFont = PackFonts.CLEAN_BODY, mood = "Celebratory"
        ),
        ThemeSpec(
            packId = ANIME, name = "Anime",
            primary = 0xFFFF5FA2, secondary = 0xFF7B5CFF, accent = 0xFF4FE3FF, steel = 0xFFC7C3D9,
            bgDark = 0xFF140B22, bgLight = 0xFFFFF4FA,
            glow = 0.8f, glass = 0.6f, blur = 0.7f, cornerDp = 28, elevationDp = 3, motion = 1.2f,
            motif = Motif.SAKURA, emblem = Emblem.PETAL,
            gradient = GradientStyle.DIAGONAL, particleStyle = ParticleStyle.PETALS,
            headingFont = PackFonts.COMIC_HEADING, bodyFont = PackFonts.ROUND_BODY, mood = "Playful"
        ),
        ThemeSpec(
            packId = NATURE, name = "Nature",
            primary = 0xFF2FA36B, secondary = 0xFFC08B4B, accent = 0xFF9BE15D, steel = 0xFF9FB0A2,
            bgDark = 0xFF0B1610, bgLight = 0xFFF2F7F0,
            glow = 0.35f, glass = 0.5f, blur = 0.7f, cornerDp = 26, elevationDp = 2, motion = 0.7f,
            motif = Motif.LEAVES, emblem = Emblem.LEAF,
            gradient = GradientStyle.LINEAR, particleStyle = ParticleStyle.PETALS,
            headingFont = PackFonts.ROUND_BODY, bodyFont = PackFonts.CLEAN_BODY, mood = "Calm"
        ),
        ThemeSpec(
            packId = MINIMAL_DARK, name = "Minimal Dark",
            primary = 0xFF8AB4F8, secondary = 0xFFB0B0B0, accent = 0xFF8AB4F8, steel = 0xFF9E9E9E,
            bgDark = 0xFF111111, bgLight = 0xFFF7F8FA, mode = ModePref.DARK,
            glow = 0.1f, glass = 0.15f, blur = 0.2f, cornerDp = 16, elevationDp = 2,
            motif = Motif.NONE, emblem = Emblem.ARC, animatedBackground = false,
            gradient = GradientStyle.LINEAR,
            headingFont = PackFonts.CLEAN_BODY, bodyFont = PackFonts.CLEAN_BODY, mood = "Quiet"
        ),
        ThemeSpec(
            packId = MINIMAL_LIGHT, name = "Minimal Light",
            primary = 0xFF2B59C3, secondary = 0xFF5F6B7A, accent = 0xFF2B59C3, steel = 0xFF8A94A3,
            bgDark = 0xFF111111, bgLight = 0xFFF7F8FA, mode = ModePref.LIGHT,
            glow = 0.05f, glass = 0.1f, blur = 0.2f, cornerDp = 16, elevationDp = 2,
            motif = Motif.DOTS, emblem = Emblem.ARC, animatedBackground = false,
            gradient = GradientStyle.LINEAR,
            headingFont = PackFonts.CLEAN_BODY, bodyFont = PackFonts.CLEAN_BODY, mood = "Clean"
        )
    )

    val default: ThemeSpec get() = all.first()

    fun byId(id: String?): ThemeSpec? = all.firstOrNull { it.packId == id }

    /** Movie-character themes, shown first in Theme Studio; one tap applies them. */
    val movieIds: List<String> = listOf(CAPTAIN, IRON, THUNDER, SPIDER, MYSTIC, PANTHER, HULK, LOKI, AVENGERS, DOOM) +
        CharacterPacks.extra.map { it.packId } + FranchiseThemes.all.map { it.packId }
    val movies: List<ThemeSpec> get() = movieIds.mapNotNull { byId(it) }
    val others: List<ThemeSpec> get() = all.filter { it.packId !in movieIds }
}

/**
 * Font pairings used by the packs. Each picks the first bundled font that exists and falls
 * back to a font that always exists, so a missing download never breaks a pack.
 */
object PackFonts {
    val HERO_HEADING: String get() = pick("bebasneue", FontCatalog.RAJDHANI)
    val TECH_HEADING: String get() = pick("michroma", "chakrapetch", FontCatalog.AUDIOWIDE)
    val TECH_BODY: String get() = pick("titilliumweb", FontCatalog.SYSTEM)
    val MYTH_HEADING: String get() = pick("cinzeldecorative", "uncialantiqua", FontCatalog.SERIF)
    val REGAL_HEADING: String get() = pick("cinzeldecorative", "marcellus", FontCatalog.SERIF)
    val IMPACT_HEADING: String get() = pick("anton", "russoone", FontCatalog.RAJDHANI)
    val COMIC_HEADING: String get() = pick("bangers", FontCatalog.AUDIOWIDE)
    val DISPLAY_HEADING: String get() = pick("righteous", FontCatalog.AUDIOWIDE)
    val FESTIVE_HEADING: String get() = pick("mountainsofchristmas", "berkshireswash", FontCatalog.SERIF)
    val INDIAN_HEADING: String get() = pick("yatraone", "rozhaone", FontCatalog.RAJDHANI)
    val INDIAN_BODY: String get() = pick("hind", "mukta", FontCatalog.SYSTEM)
    val SERIF_BODY: String get() = pick("crimsontext", "librebaskerville", FontCatalog.SERIF)
    val ROUND_BODY: String get() = pick("varelaround", "comicneue", FontCatalog.ATKINSON)
    val CLEAN_BODY: String get() = FontCatalog.SYSTEM

    private fun pick(vararg ids: String): String = ids.firstOrNull { FontCatalog.byId(it) != null } ?: FontCatalog.SYSTEM
}
