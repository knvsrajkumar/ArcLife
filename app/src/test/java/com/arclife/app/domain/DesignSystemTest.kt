package com.arclife.app.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class DesignSystemTest {

    private fun assertReadable(label: String, fg: Long, bg: Long, min: Double) {
        val ratio = ColorMath.contrast(fg, bg)
        assertTrue("$label contrast $ratio < $min", ratio >= min - 0.01)
    }

    @Test fun everyPackIsReadableInBothModes() {
        for (spec in ThemePacks.all) for (dark in listOf(true, false)) {
            val p = DesignRules.palette(spec, dark)
            val tag = "${spec.packId}/${if (dark) "dark" else "light"}"
            for (bg in listOf(p.background, p.backgroundEnd, p.surface, p.surfaceHigh)) {
                assertReadable("$tag text", p.onBackground, bg, 4.5)
                assertReadable("$tag heading", p.heading, bg, 4.5)
                assertReadable("$tag muted", p.muted, bg, 4.5)
            }
            assertReadable("$tag primary", p.primary, p.background, 3.0)
            assertReadable("$tag onPrimary", p.onPrimary, p.primary, 3.0)
            assertReadable("$tag danger", p.danger, p.background, 4.5)
            assertEquals(dark, p.dark)
        }
    }

    @Test fun darkModeIsDarkAndLightModeIsLight() {
        for (spec in ThemePacks.all) {
            assertTrue(spec.packId, ColorMath.luminance(DesignRules.palette(spec, true).background) < 0.05)
            assertTrue(spec.packId, ColorMath.luminance(DesignRules.palette(spec, false).background) > 0.8)
        }
    }

    @Test fun pureBlackGivesBlackBackground() {
        val p = DesignRules.palette(ThemePacks.captain.copy(pureBlack = true), dark = true)
        assertEquals(0xFF000000, p.background)
    }

    @Test fun customTextColourIsContrastCorrected() {
        // Dark navy text on a dark navy theme must be pushed until it is readable.
        val text = TextSpec(textColor = 0xFF0A1630, headingColor = 0xFF07122A)
        val p = DesignRules.palette(ThemePacks.captain, dark = true, text = text)
        assertReadable("custom text", p.onBackground, p.surface, 4.5)
        assertReadable("custom heading", p.heading, p.background, 4.5)
        // A readable choice is kept as is.
        val ok = DesignRules.palette(ThemePacks.captain, dark = true, text = TextSpec(textColor = 0xFFFFE9A8))
        assertEquals(0xFFFFE9A8, ok.onBackground)
    }

    @Test fun modePreference() {
        assertTrue(DesignRules.isDark(ModePref.DARK, ThemeMode.LIGHT, false))
        assertFalse(DesignRules.isDark(ModePref.LIGHT, ThemeMode.DARK, true))
        assertTrue(DesignRules.isDark(ModePref.FOLLOW, ThemeMode.SYSTEM, true))
        assertFalse(DesignRules.isDark(ModePref.FOLLOW, ThemeMode.LIGHT, true))
    }

    @Test fun normalizeClampsEverything() {
        val wild = ThemePacks.captain.copy(
            name = "  Bad\nName that is far too long for a theme title  ", glow = 9f, glass = -1f, blur = Float.NaN,
            cornerDp = 400, elevationDp = -3, spacing = 5f, motion = 99f, primary = 0x00123456
        ).normalized()
        assertEquals(1f, wild.glow)
        assertEquals(0f, wild.glass)
        assertEquals(0.5f, wild.blur)
        assertEquals(36, wild.cornerDp)
        assertEquals(0, wild.elevationDp)
        assertEquals(1.3f, wild.spacing)
        assertEquals(2f, wild.motion)
        assertEquals(0xFF123456, wild.primary)
        assertFalse(wild.name.contains('\n'))
        assertTrue(wild.name.length <= 32)

        val t = TextSpec(scale = 3f, weight = 1000, letterSpacing = 1f, lineHeight = 0.1f).normalized()
        assertEquals(TextSpec.MAX_SCALE, t.scale)
        assertEquals(700, t.weight)
        assertEquals(0.12f, t.letterSpacing)
        assertEquals(0.9f, t.lineHeight)
        assertEquals(500, TextSpec(weight = 451).normalized().weight)
        assertEquals(900, TextSpec(weight = 700).headingWeight)
        assertEquals(600, TextSpec(weight = 300).headingWeight)
    }

    @Test fun durationsHonourMotion() {
        assertEquals(300, DesignRules.durationMs(300, 1f, false))
        assertEquals(150, DesignRules.durationMs(300, 2f, false))
        assertEquals(0, DesignRules.durationMs(300, 0f, false))
        assertEquals(0, DesignRules.durationMs(300, 1f, reduceMotion = true))
    }

    @Test fun packsAreCompleteAndUnique() {
        assertEquals(43, ThemePacks.all.size)
        assertEquals(ThemePacks.all.size, ThemePacks.all.map { it.packId }.toSet().size)
        assertEquals(ThemePacks.CAPTAIN, ThemePacks.default.packId)
        assertEquals(ThemePacks.default, ThemePacks.all.first())
        assertNull(ThemePacks.byId("nope"))
    }

    // ---- Theme files ----

    @Test fun themeRoundTripsThroughFile() {
        for (spec in ThemePacks.all) {
            val back = ThemeCodec.decode(ThemeCodec.encode(spec))
            assertEquals(spec.normalized(), back)
        }
        val custom = ThemePacks.captain.copy(name = "Night = Steel", primary = 0xFF112233, motion = 0f, pureBlack = true)
        assertEquals(custom.normalized(), ThemeCodec.decode(ThemeCodec.encode(custom)))
    }

    @Test fun themeFileIsForgiving() {
        assertNull(ThemeCodec.decode("hello"))
        assertNull(ThemeCodec.decode(""))
        // Missing keys come from the pack; bad values are ignored; CRLF is fine.
        val t = ThemeCodec.decode("ARC-THEME 1\r\npack=iron\r\nglow=abc\r\nprimary=#00FF00\r\nunknown=1\r\n")
        assertNotNull(t)
        val iron = ThemePacks.byId(ThemePacks.IRON)!!
        assertEquals(0xFF00FF00, t!!.primary)
        assertEquals(iron.glow, t.glow)
        assertEquals(iron.motif, t.motif)
        assertNull(ThemeCodec.decode("ARC-THEME 1\n" + "x".repeat(ThemeCodec.MAX_BYTES)))
    }

    @Test fun colourParsing() {
        assertEquals(0xFFAABBCC, ThemeCodec.color("#AABBCC"))
        assertEquals(0xFFAABBCC, ThemeCodec.color("80aabbcc"))
        assertNull(ThemeCodec.color("#GG0000"))
        assertNull(ThemeCodec.color("#123"))
        assertNull(ThemeCodec.color(null))
        assertEquals("#FFE0313F", ThemeCodec.hex(0xFFE0313F))
    }

    @Test fun textSpecRoundTrips() {
        val t = TextSpec(FontCatalog.ATKINSON, FontCatalog.AUDIOWIDE, 1.3f, 500, 0.04f, 1.2f, 0xFFFFE9A8, null)
        assertEquals(t.normalized(), ThemeCodec.decodeText(ThemeCodec.encodeText(t)))
        assertEquals(TextSpec(), ThemeCodec.decodeText(ThemeCodec.encodeText(TextSpec())))
        assertNull(ThemeCodec.decodeText(ThemeCodec.encode(ThemePacks.captain)))
    }

    // ---- Branding ----

    @Test fun appNameRules() {
        assertEquals("Enter a name", BrandingRules.nameError("   "))
        assertNull(BrandingRules.nameError("My  Life\tHub"))
        assertEquals("My Life Hub", BrandingRules.cleanName("  My  Life\tHub "))
        assertTrue(BrandingRules.nameError("x".repeat(25)) != null)
        assertEquals("arc life", BrandingRules.displayName(null))
        assertEquals("arc life", BrandingRules.displayName("  "))
        assertEquals("Sam's Life", BrandingRules.displayName("Sam's Life"))
    }

    @Test fun cropCentredAndClamped() {
        // 2000x1000 image in a 500px window: cover scale 0.5, centred crop is the middle square.
        assertEquals(0.5f, BrandingRules.coverScale(2000, 1000, 500f))
        assertEquals(CropRect(500, 0, 1000), BrandingRules.cropRect(2000, 1000, 500f, 1f, 0f, 0f))
        // Panning right as far as possible shows the left edge.
        assertEquals(CropRect(0, 0, 1000), BrandingRules.cropRect(2000, 1000, 500f, 1f, 10_000f, 0f))
        assertEquals(CropRect(1000, 0, 1000), BrandingRules.cropRect(2000, 1000, 500f, 1f, -10_000f, 0f))
        // Zoom 2x takes a 500px square from the centre.
        assertEquals(CropRect(750, 250, 500), BrandingRules.cropRect(2000, 1000, 500f, 2f, 0f, 0f))
        // Degenerate input never crashes.
        assertEquals(CropRect(0, 0, 0), BrandingRules.cropRect(0, 0, 500f, 1f, 0f, 0f))
    }

    @Test fun sampleSizeKeepsDecodesSmall() {
        assertEquals(1, BrandingRules.sampleSize(1000, 800))
        assertEquals(2, BrandingRules.sampleSize(4000, 3000))
        assertEquals(4, BrandingRules.sampleSize(8000, 6000))
    }

}
