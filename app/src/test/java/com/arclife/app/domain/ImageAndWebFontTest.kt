package com.arclife.app.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ImageAndWebFontTest {
    private fun picture(vararg parts: Pair<Int, Int>): IntArray = parts.flatMap { (argb, n) -> List(n) { argb } }.toIntArray()

    @Test fun paletteFollowsTheMainColours() {
        // Mostly deep red with gold highlights on a near-black background.
        val px = picture(0xFF0A0505.toInt() to 5000, 0xFFC0182A.toInt() to 3000, 0xFFE8B030.toInt() to 1200)
        val c = ImagePalette.extract(px)!!
        assertTrue("primary should be red", (c.primary shr 16 and 0xFF) > 150 && (c.primary and 0xFF) < 80)
        assertTrue(c.dark)
        assertTrue(ColorMath.luminance(c.bgDark) < 0.05)
        assertTrue(ColorMath.luminance(c.bgLight) > 0.8)
    }

    @Test fun paletteThemeIsReadableAndUsesThePicture() {
        val c = ImagePalette.extract(picture(0xFFF4F0E8.toInt() to 6000, 0xFF2E7D32.toInt() to 2000))!!
        val spec = ImagePalette.theme(c, ThemePacks.default, "My picture theme", "bg_1.jpg")
        assertEquals("bg_1.jpg", spec.backgroundImage)
        for (dark in listOf(true, false)) {
            val p = DesignRules.palette(spec, dark)
            assertTrue(ColorMath.contrast(p.onBackground, p.background) >= 4.5)
        }
    }

    @Test fun emptyOrTransparentPicturesGiveNothing() {
        assertNull(ImagePalette.extract(IntArray(0)))
        assertNull(ImagePalette.extract(IntArray(100) { 0x00FFFFFF }))
    }

    @Test fun webFontLinksAndNames() {
        assertEquals(
            "https://raw.githubusercontent.com/google/fonts/main/ofl/orbitron/Orbitron%5Bwght%5D.ttf",
            FontWeb.normalizeUrl("https://github.com/google/fonts/blob/main/ofl/orbitron/Orbitron%5Bwght%5D.ttf")
        )
        assertNull(FontWeb.normalizeUrl("http://example.com/x.ttf"))
        assertEquals("bebasneue", FontWeb.familyId("Bebas Neue"))
        assertEquals("Orbitron[wght].ttf", FontWeb.fileNameFromUrl("https://x/Orbitron%5Bwght%5D.ttf?raw=1"))
        assertEquals("Lato-Regular.ttf", FontWeb.pickFile(listOf("OFL.txt", "Lato-Bold.ttf", "Lato-Regular.ttf")))
        assertEquals("Orbitron[wght].ttf", FontWeb.pickFile(listOf("METADATA.pb", "Orbitron[wght].ttf")))
        assertNull(FontWeb.pickFile(listOf("OFL.txt")))
        assertNotNull(FontWeb.repoDirs("orbitron").firstOrNull { it.endsWith("/ofl/orbitron") })
    }
}
