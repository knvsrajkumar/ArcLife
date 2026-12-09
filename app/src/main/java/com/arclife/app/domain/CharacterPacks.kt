package com.arclife.app.domain

/**
 * Marvel-inspired palettes (exact colours from the design brief) and the four premium packs.
 * Palettes, geometry and mood only: every pattern is original vector art drawn by the app.
 * No logos, shields, film stills or character images; users can add their own image.
 *
 * Field mapping: primary / secondary / accent (glow) / steel (silver, borders) / bgDark (dark
 * background) / bgLight (light background). Surfaces and gradients are derived from these.
 */
object CharacterPacks {
    private fun inspired(name: String) = "$name-inspired"

    /** Exact palettes for the existing Marvel packs (applied over the 1.x definitions). */
    private val restyles: Map<String, (ThemeSpec) -> ThemeSpec> = mapOf(
        ThemePacks.CAPTAIN to { t -> t.copy(name = inspired("Captain America"), primary = 0xFFB31B1B, secondary = 0xFF1B2A4A, accent = 0xFFF5F5F5, steel = 0xFFA7A9AC, bgDark = 0xFF1B2A4A, bgLight = 0xFFF5F5F5) },
        ThemePacks.IRON to { t -> t.copy(name = inspired("Iron Man"), primary = 0xFF9E1B1B, secondary = 0xFFD4A72C, accent = 0xFF6FD3FF, steel = 0xFFB0B4BA, bgDark = 0xFF121212, bgLight = 0xFFFFF6EE) },
        ThemePacks.THUNDER to { t -> t.copy(name = inspired("Thor"), primary = 0xFF8B1E2D, secondary = 0xFF8D99AE, accent = 0xFF9AD7FF, steel = 0xFF8D99AE, bgDark = 0xFF1C2541, bgLight = 0xFFEEF2F8) },
        ThemePacks.SPIDER to { t -> t.copy(name = inspired("Spider-Man"), primary = 0xFFD7263D, secondary = 0xFF1E3A8A, accent = 0xFFFF6B7D, steel = 0xFF6B7280, bgDark = 0xFF111111, bgLight = 0xFFF8F2F3) },
        ThemePacks.MYSTIC to { t -> t.copy(name = inspired("Doctor Strange"), primary = 0xFFA4161A, secondary = 0xFFE9B44C, accent = 0xFFFF8C1A, steel = 0xFFE9B44C, bgDark = 0xFF1D3557, bgLight = 0xFFF8F3EA) },
        ThemePacks.PANTHER to { t -> t.copy(name = inspired("Black Panther"), primary = 0xFF6A3FBF, secondary = 0xFFC0C0C8, accent = 0xFF9B72F2, steel = 0xFFC0C0C8, bgDark = 0xFF0B0B0F, bgLight = 0xFFF2F0F8) },
        ThemePacks.HULK to { t -> t.copy(name = inspired("Hulk"), primary = 0xFF2E7D32, secondary = 0xFF5E35B1, accent = 0xFF66BB6A, steel = 0xFF8C9A8A, bgDark = 0xFF0B1A0C, bgLight = 0xFFF1F7EE) },
        ThemePacks.LOKI to { t -> t.copy(name = inspired("Loki"), primary = 0xFF0B6E4F, secondary = 0xFFC9A227, accent = 0xFFC9A227, steel = 0xFFB5A77A, bgDark = 0xFF0D0D0D, bgLight = 0xFFF3F6EE) },
        ThemePacks.AVENGERS to { t -> t.copy(name = inspired("Avengers"), primary = 0xFFA10D1A, secondary = 0xFFBFC4CC, accent = 0xFFE8424F, steel = 0xFFBFC4CC, bgDark = 0xFF0E0E10, bgLight = 0xFFF1F3F7) },
        ThemePacks.DOOM to { t -> t.copy(name = inspired("Doctor Doom"), primary = 0xFF1F5F3A, secondary = 0xFF4A4F57, accent = 0xFF9AA0A6, steel = 0xFF9AA0A6, bgDark = 0xFF14171A, bgLight = 0xFFEDF1EE) }
    )

    fun restyle(t: ThemeSpec): ThemeSpec = restyles[t.packId]?.invoke(t) ?: t

    private fun pack(
        id: String, name: String, primary: Long, secondary: Long, accent: Long, steel: Long, dark: Long, light: Long,
        motif: Motif, emblem: Emblem, heading: String, mood: String,
        gradient: GradientStyle = GradientStyle.DIAGONAL, particle: ParticleStyle = ParticleStyle.SPARKS,
        mode: ModePref = ModePref.FOLLOW, corner: Int = 20, glow: Float = 0.75f, body: String = PackFonts.CLEAN_BODY
    ) = ThemeSpec(
        packId = id, name = name, primary = primary, secondary = secondary, accent = accent, steel = steel,
        bgDark = dark, bgLight = light, mode = mode, glow = glow, cornerDp = corner, motif = motif, emblem = emblem,
        gradient = gradient, particleStyle = particle, headingFont = heading, bodyFont = body, mood = mood
    )

    /** New Marvel-inspired packs. */
    val extra: List<ThemeSpec> by lazy {
        listOf(
            pack("thanos", inspired("Thanos"), 0xFF4B2C7A, 0xFFD4A017, 0xFFF4A261, 0xFF2B4C7E, 0xFF120B1F, 0xFFF4F0FA,
                Motif.CONSTELLATION, Emblem.HEX, PackFonts.REGAL_HEADING, "Inevitable", GradientStyle.SWEEP),
            pack("scarlet", inspired("Scarlet Witch"), 0xFF8B0A1A, 0xFFC2185B, 0xFFFF4D8D, 0xFFB98A99, 0xFF1A0B12, 0xFFFBF0F4,
                Motif.MANDALA, Emblem.BURST, PackFonts.MYTH_HEADING, "Chaos", GradientStyle.SWEEP, ParticleStyle.EMBERS),
            pack("widow", inspired("Black Widow"), 0xFFC1121F, 0xFF6B7280, 0xFFFF4D5A, 0xFF6B7280, 0xFF101014, 0xFFF4F4F6,
                Motif.TRIBAL, Emblem.CHEVRON, PackFonts.IMPACT_HEADING, "Covert", mode = ModePref.DARK, corner = 12),
            pack("wolverine", inspired("Wolverine"), 0xFFF5C518, 0xFF1E3A8A, 0xFFFFE066, 0xFF8A8F99, 0xFF111111, 0xFFFFF9E6,
                Motif.SHATTER, Emblem.CHEVRON, PackFonts.IMPACT_HEADING, "Feral", corner = 10),
            pack("deadpool", inspired("Deadpool"), 0xFF9E1B32, 0xFFF2F2F2, 0xFFFF5470, 0xFFB0B0B0, 0xFF111111, 0xFFF2F2F2,
                Motif.DOTS, Emblem.BURST, PackFonts.COMIC_HEADING, "Cheeky", particle = ParticleStyle.CONFETTI),
            pack("marvel", inspired("Captain Marvel"), 0xFFB71C1C, 0xFF1A237E, 0xFFFFC107, 0xFFFFD54F, 0xFF0D1240, 0xFFF3F4FB,
                Motif.FIREWORKS, Emblem.BURST, PackFonts.HERO_HEADING, "Cosmic", GradientStyle.SWEEP),
            pack("antman", inspired("Ant-Man"), 0xFFB91C1C, 0xFF9CA3AF, 0xFFF87171, 0xFF9CA3AF, 0xFF111111, 0xFFF5F5F6,
                Motif.REACTOR_GRID, Emblem.REACTOR, PackFonts.TECH_HEADING, "Quantum", corner = 14, body = PackFonts.TECH_BODY),
            pack("groot", inspired("Groot"), 0xFF7CB342, 0xFF6D4C41, 0xFFAED581, 0xFF8D6E63, 0xFF1B140F, 0xFFF3F1EA,
                Motif.LEAVES, Emblem.LEAF, PackFonts.DISPLAY_HEADING, "Rooted", particle = ParticleStyle.PETALS, body = PackFonts.ROUND_BODY),
            pack("venom", inspired("Venom"), 0xFFF5F5F5, 0xFF3A3A3A, 0xFFBDBDBD, 0xFF3A3A3A, 0xFF050505, 0xFFF0F0F0,
                Motif.SERPENT, Emblem.MASK, PackFonts.IMPACT_HEADING, "Symbiote", mode = ModePref.DARK)
        )
    }

    // ------------------------------------------------------------------ premium packs (original designs)

    const val DARK_AESTHETIC = "premium_dark"
    const val PASTEL = "premium_pastel"
    const val MIND_GARDEN = "premium_garden"
    const val GOLDEN_HOUR = "premium_golden"

    /** Four distinct premium looks: matte black + lime, soft pastel gradient, deep garden green, golden glow. */
    val premium: List<ThemeSpec> by lazy {
        listOf(
            ThemeSpec(
                packId = DARK_AESTHETIC, name = "Dark Aesthetic",
                primary = 0xFFD4F25A, secondary = 0xFFB9A6F0, accent = 0xFFE6FF8A, steel = 0xFF3A3A3F,
                bgDark = 0xFF0C0C0E, bgLight = 0xFFF2F2F4, mode = ModePref.DARK, pureBlack = true,
                glow = 0.35f, glass = 0.15f, blur = 0.2f, cornerDp = 28, elevationDp = 2,
                motif = Motif.NONE, emblem = Emblem.ARC, animatedBackground = false,
                gradient = GradientStyle.LINEAR, headingFont = PackFonts.DISPLAY_HEADING, bodyFont = PackFonts.CLEAN_BODY, mood = "Matte"
            ),
            ThemeSpec(
                packId = PASTEL, name = "Pastel Dream",
                primary = 0xFFF472B6, secondary = 0xFF60A5FA, accent = 0xFFFDBA74, steel = 0xFFD8CCE6,
                bgDark = 0xFF1E1A2B, bgLight = 0xFFFBF4FA, mode = ModePref.LIGHT,
                glow = 0.45f, glass = 0.75f, blur = 0.85f, cornerDp = 30, elevationDp = 3,
                motif = Motif.DOTS, emblem = Emblem.PETAL, gradient = GradientStyle.SWEEP,
                particleStyle = ParticleStyle.PETALS, headingFont = PackFonts.DISPLAY_HEADING, bodyFont = PackFonts.ROUND_BODY, mood = "Dreamy"
            ),
            ThemeSpec(
                packId = MIND_GARDEN, name = "Mind Garden",
                primary = 0xFF4CAF50, secondary = 0xFFF06292, accent = 0xFFA5D6A7, steel = 0xFF7FA98A,
                bgDark = 0xFF0F3D2E, bgLight = 0xFFEFF7EF, mode = ModePref.DARK,
                glow = 0.55f, glass = 0.6f, blur = 0.7f, cornerDp = 32, elevationDp = 4,
                motif = Motif.LEAVES, emblem = Emblem.LOTUS, gradient = GradientStyle.CLOAK,
                particleStyle = ParticleStyle.PETALS, headingFont = PackFonts.FESTIVE_HEADING, bodyFont = PackFonts.ROUND_BODY, mood = "Calm"
            ),
            ThemeSpec(
                packId = GOLDEN_HOUR, name = "Golden Hour",
                primary = 0xFFF5A623, secondary = 0xFFFF7A00, accent = 0xFFFFC857, steel = 0xFF8A6A3B,
                bgDark = 0xFF0B0906, bgLight = 0xFFFFF7EA, mode = ModePref.DARK,
                glow = 0.95f, glass = 0.45f, blur = 0.6f, cornerDp = 24, elevationDp = 6,
                motif = Motif.CONSTELLATION, emblem = Emblem.BURST, gradient = GradientStyle.SWEEP,
                particleStyle = ParticleStyle.EMBERS, headingFont = PackFonts.HERO_HEADING, bodyFont = PackFonts.CLEAN_BODY, mood = "Radiant"
            )
        )
    }

    /** Free users get the classic packs; these need Premium (lock badge + paywall). */
    val premiumIds: Set<String> by lazy { (premium + extra).map { it.packId }.toSet() }

    fun isLocked(packId: String, premium: Boolean): Boolean = !premium && packId in premiumIds
}
