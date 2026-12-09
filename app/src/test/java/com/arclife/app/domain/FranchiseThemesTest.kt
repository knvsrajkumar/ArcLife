package com.arclife.app.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class FranchiseThemesTest {

    @Test fun titlesAreRecognised() {
        assertEquals("barbie", FranchiseThemes.match("Make it Barbie please")?.packId)
        assertEquals("wizard", FranchiseThemes.match("harry potter theme")?.packId)
        assertEquals("batman", FranchiseThemes.match("The Dark Knight vibes")?.packId)
        assertEquals("stranger", FranchiseThemes.match("stranger things")?.packId)
        assertNull(FranchiseThemes.match("more glow"))
    }

    @Test fun generatorStartsFromTheTitle() {
        val r = ThemeGenerator.generate("Frozen theme", ThemePacks.default)
        assertEquals("frozen", r.spec.packId)
        assertTrue(r.changedAnything)
    }

    @Test fun categoriesAreSeparateFromDirectChat() {
        assertTrue(AiCategory.options.none { it == AiCategory.DIRECT })
        assertEquals(7, AiCategory.options.size)
        assertEquals(AiCategory.CODING, AiCategory.from("coding"))
        assertEquals(AiCategory.DIRECT, AiCategory.from("unknown"))
    }
}
