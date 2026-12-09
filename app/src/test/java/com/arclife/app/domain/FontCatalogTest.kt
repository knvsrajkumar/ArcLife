package com.arclife.app.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class FontCatalogTest {

    @Test fun idsAreUniqueAndSafe() {
        val ids = FontCatalog.all.map { it.id }
        assertEquals(ids.size, ids.toSet().size)
        ids.forEach { assertTrue(it, it.all { c -> c.isLowerCase() || c.isDigit() || c == '_' }) }
    }

    @Test fun bundledFontsHaveRegularFileAndLicence() {
        BundledFonts.list.forEach { f ->
            assertNotNull(f.id, f.regular)
            assertTrue(f.id, f.regular!!.startsWith("fonts/${f.id}/") && f.regular!!.endsWith(".ttf"))
            assertEquals(f.id, "fonts/${f.id}/OFL.txt", f.licence)
        }
    }

    /** Every bundled file named in the catalog really exists in assets (run from the app module). */
    @Test fun bundledFilesExistOnDisk() {
        val assets = listOf(File("src/main/assets"), File("app/src/main/assets")).firstOrNull { it.isDirectory } ?: return
        BundledFonts.list.forEach { f ->
            listOfNotNull(f.regular, f.bold, f.licence).forEach { path ->
                assertTrue("missing $path", File(assets, path).isFile)
            }
        }
    }

    @Test fun aboutEightyFontsAndIndianScripts() {
        assertTrue("only ${FontCatalog.all.size} fonts", FontCatalog.all.size >= 60)
        assertTrue(FontCatalog.all.any { it.category == FontCategory.INDIAN })
        assertTrue(FontCatalog.all.any { it.category == FontCategory.COMIC })
        assertTrue(FontCatalog.all.any { it.category == FontCategory.FUTURISTIC })
        assertTrue(FontCatalog.all.any { it.category == FontCategory.CONDENSED })
    }

    @Test fun searchFindsByNameCategoryAndScript() {
        assertTrue(FontCatalog.search("rajdhani").any { it.id == FontCatalog.RAJDHANI })
        assertTrue(FontCatalog.search("SYSTEM").isNotEmpty())
        assertEquals(FontCatalog.all.size, FontCatalog.search("").size)
        assertTrue(FontCatalog.search("", FontCategory.SYSTEM).all { it.category == FontCategory.SYSTEM })
        if (FontCatalog.byId("hindmadurai") != null) assertTrue(FontCatalog.search("tamil").isNotEmpty())
    }

    @Test fun recentListIsMostRecentFirstWithoutDuplicates() {
        val r = FontCatalog.pushRecent(listOf("a", "b", "c"), "b")
        assertEquals(listOf("b", "a", "c"), r)
        assertEquals(8, (1..20).fold(emptyList<String>()) { acc, i -> FontCatalog.pushRecent(acc, "f$i") }.size)
    }

    @Test fun displayNames() {
        assertEquals("My Font", FontCatalog.displayName("user:My_Font.ttf"))
        assertEquals("System sans", FontCatalog.displayName("nope"))
    }
}
