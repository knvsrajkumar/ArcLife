package com.arclife.app.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ThemeFeaturesTest {

    // ---- Packs ----
    @Test fun requiredPacksExist() {
        listOf(
            ThemePacks.CAPTAIN, ThemePacks.IRON, ThemePacks.THUNDER, ThemePacks.SPIDER, ThemePacks.MYSTIC,
            ThemePacks.PANTHER, ThemePacks.HULK, ThemePacks.LOKI, ThemePacks.AVENGERS, ThemePacks.DOOM,
            ThemePacks.INDIA, ThemePacks.CHRISTMAS, ThemePacks.DIWALI, ThemePacks.NEW_YEAR, ThemePacks.ANIME,
            ThemePacks.NATURE, ThemePacks.MINIMAL_DARK, ThemePacks.MINIMAL_LIGHT
        ).forEach { assertNotNull(it, ThemePacks.byId(it)) }
    }

    @Test fun doomIsGunmetalAndEmeraldWithAngularMask() {
        val doom = ThemePacks.byId(ThemePacks.DOOM)!!
        assertEquals(Emblem.MASK, doom.emblem)
        assertEquals(Motif.PLATES, doom.motif)
        assertEquals(GradientStyle.CLOAK, doom.gradient)
        assertEquals(CornerStyle.ANGULAR, doom.cornerStyle)
        // Emerald primary: green channel dominates.
        assertTrue(ColorMath.green(doom.primary) > ColorMath.red(doom.primary) + 60)
        // Gunmetal background: very dark and nearly neutral.
        assertTrue(ColorMath.luminance(doom.bgDark) < 0.01)
    }

    @Test fun particlesAreOffByDefaultEverywhere() {
        ThemePacks.all.forEach { assertFalse(it.packId, it.particles) }
        ThemePacks.all.forEach { assertFalse(it.packId, it.starfield) }
        assertFalse(ThemeSpec("x", "x", 0, 0, 0, 0, 0, 0).particles)
    }

    @Test fun everyPackHasAFontPairingThatExists() {
        ThemePacks.all.forEach { p ->
            assertNotNull(p.packId, FontCatalog.byId(p.headingFont))
            assertNotNull(p.packId, FontCatalog.byId(p.bodyFont))
        }
    }

    // ---- Palette contrast fixing ----
    @Test fun lowContrastThemeIsFixed() {
        val bad = ThemePacks.captain.copy(primary = 0xFF101010, secondary = 0xFF050505, accent = 0xFF0A0A0A, bgDark = 0xFF303030, bgLight = 0xFF808080)
        val (fixed, fixes) = DesignRules.fixContrast(bad)
        assertTrue(fixes.isNotEmpty())
        assertTrue(ColorMath.luminance(fixed.bgDark) <= 0.045)
        assertTrue(ColorMath.luminance(fixed.bgLight) >= 0.82)
        for (c in listOf(fixed.primary, fixed.secondary, fixed.accent)) {
            assertTrue(ColorMath.contrast(c, fixed.bgDark) >= DesignRules.UI_MIN_CONTRAST)
        }
    }

    @Test fun goodThemeIsLeftAlone() {
        val (fixed, fixes) = DesignRules.fixContrast(ThemePacks.captain)
        assertTrue(fixes.isEmpty())
        assertEquals(ThemePacks.captain.normalized(), fixed)
    }

    // ---- Theme JSON validation (theme by prompt) ----
    @Test fun validThemeJsonParses() {
        val reply = """{"name":"Emerald Sovereign","mood":"regal","primary":"#1E9A63","secondary":"#5C6670",
            "accent":"#3FD08A","steel":"#8D969E","bgDark":"#0A0E0F","bgLight":"#EDF1EE","mode":"DARK",
            "gradient":"CLOAK","corners":"ANGULAR","cornerDp":8,"glow":0.6,"glass":0.4,"motion":0.7,
            "motif":"PLATES","emblem":"MASK","particleStyle":"EMBERS","headingFont":"serif","bodyFont":"system"}"""
        val r = ThemePrompt.parse(reply)
        assertNotNull(r)
        val s = r!!.spec
        assertEquals("Emerald Sovereign", s.name)
        assertEquals(GradientStyle.CLOAK, s.gradient)
        assertEquals(CornerStyle.ANGULAR, s.cornerStyle)
        assertEquals(Motif.PLATES, s.motif)
        assertEquals(Emblem.MASK, s.emblem)
        assertEquals(ModePref.DARK, s.mode)
        assertEquals(FontCatalog.SERIF, s.headingFont)
        assertFalse(s.particles)
        assertNull(s.emblemImage)
    }

    @Test fun themeJsonIsClampedAndCleaned() {
        val reply = """```json
            {"name":"X","primary":"#FF0000","glow":9,"glass":-3,"motion":40,"cornerDp":400,
             "motif":"NOPE","gradient":"wavy","headingFont":"Comic Sans MS","bodyFont":"user:../../etc/passwd"}
            ```"""
        val s = ThemePrompt.parse(reply)!!.spec
        assertEquals(1f, s.glow)
        assertEquals(0f, s.glass)
        assertEquals(2f, s.motion)
        assertEquals(36, s.cornerDp)
        assertEquals(Motif.NONE, s.motif)
        assertEquals(GradientStyle.DIAGONAL, s.gradient)
        assertEquals(FontCatalog.RAJDHANI, s.headingFont)  // unknown font -> fallback
        assertEquals(FontCatalog.SYSTEM, s.bodyFont)       // unsafe user path -> fallback
    }

    @Test fun themeJsonWithoutColoursIsRejected() {
        assertNull(ThemePrompt.parse("I made you a lovely theme!"))
        assertNull(ThemePrompt.parse("""{"name":"No colours"}"""))
        assertNull(ThemePrompt.parse("""{"primary":"blue"}"""))
    }

    @Test fun aiThemeLowContrastGetsFixed() {
        val r = ThemePrompt.parse("""{"primary":"#0B0B0B","bgDark":"#000000"}""")!!
        assertTrue(r.fixes.isNotEmpty())
        assertTrue(ColorMath.contrast(r.spec.primary, r.spec.bgDark) >= DesignRules.UI_MIN_CONTRAST)
    }

    // ---- Theme files with images ----
    @Test fun newTokensRoundTrip() {
        val s = ThemePacks.byId(ThemePacks.DOOM)!!.copy(
            particles = true, particleStyle = ParticleStyle.SNOW, emblemImage = "emblem_1.png", backgroundImage = "bg_2.jpg",
            imageFit = ImageFit.FIT, imageAlign = ImageAlign.TOP, backgroundOpacity = 0.3f, emblemOpacity = 0.8f
        )
        assertEquals(s.normalized(), ThemeCodec.decode(ThemeCodec.encode(s)))
    }

    @Test fun unsafeImageNamesAreDropped() {
        val s = ThemePacks.captain.copy(emblemImage = "../secret.png", backgroundImage = "ok_1.jpg").normalized()
        assertNull(s.emblemImage)
        assertEquals("ok_1.jpg", s.backgroundImage)
    }

    @Test fun exportedImagesSplitFromThemeText() {
        val file = ThemeCodec.encode(ThemePacks.captain) + "emblemImageData=QUJD\nbackgroundImageData=REVG\n"
        val (plain, images) = ThemeCodec.splitImages(file)
        assertEquals("QUJD", images[ThemeCodec.EMBLEM_DATA])
        assertEquals("REVG", images[ThemeCodec.BACKGROUND_DATA])
        assertFalse(plain.contains("ImageData"))
        assertEquals(ThemePacks.captain.normalized(), ThemeCodec.decode(plain))
    }

    // ---- Font fallback ----
    @Test fun fontIdsFallBackSafely() {
        assertEquals(FontCatalog.RAJDHANI, FontCatalog.normalizeId("RAJDHANI", FontCatalog.SYSTEM)) // 1.2 enum name
        assertEquals(FontCatalog.SERIF, FontCatalog.normalizeId("SERIF", FontCatalog.SYSTEM))
        assertEquals(FontCatalog.SYSTEM, FontCatalog.normalizeId("no-such-font", FontCatalog.SYSTEM))
        assertEquals(FontCatalog.SYSTEM, FontCatalog.normalizeId(null, FontCatalog.SYSTEM))
        assertEquals("user:My_Font.ttf", FontCatalog.normalizeId("user:My_Font.ttf", FontCatalog.SYSTEM))
        assertEquals(FontCatalog.SYSTEM, FontCatalog.normalizeId("user:../x.ttf", FontCatalog.SYSTEM))
        assertEquals(FontCatalog.SYSTEM, FontCatalog.normalizeId("user:evil.exe", FontCatalog.SYSTEM))
        assertEquals(1f, FontCatalog.sizeFix("no-such-font"))
    }

    @Test fun oldTextSettingsStillLoad() {
        val old = "ARC-TEXT 1\nbodyFont=ATKINSON\nheadingFont=AUDIOWIDE\nscale=1.1\n"
        val t = ThemeCodec.decodeText(old)!!
        assertEquals(FontCatalog.ATKINSON, t.bodyFont)
        assertEquals(FontCatalog.AUDIOWIDE, t.headingFont)
        val unknown = ThemeCodec.decodeText("ARC-TEXT 1\nbodyFont=GONE\nheadingFont=\n")!!
        assertEquals(TextSpec().bodyFont, unknown.bodyFont)
        assertEquals(TextSpec().headingFont, unknown.headingFont)
    }

    @Test fun offlineGeneratorKnowsNewPacks() {
        assertEquals(ThemePacks.DOOM, ThemeGenerator.generate("Doctor Doom green theme", ThemePacks.captain).spec.packId)
        assertEquals(ThemePacks.THUNDER, ThemeGenerator.generate("Thor stormy", ThemePacks.captain).spec.packId)
        assertEquals(ThemePacks.INDIA, ThemeGenerator.generate("India", ThemePacks.captain).spec.packId)
        assertTrue(ThemeGenerator.generate("christmas with snow", ThemePacks.captain).spec.particles)
    }
}
