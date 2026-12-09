package com.arclife.app.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class FontRegistryTest {
    private fun main(): File? = listOf(File("src/main"), File("app/src/main")).firstOrNull { it.isDirectory }

    /** Every font folder in assets/fonts is in the catalog, so the picker lists it. */
    @Test fun everyAssetFontIsListed() {
        val dir = main()?.let { File(it, "assets/fonts") } ?: return
        val folders = dir.listFiles().orEmpty().filter { it.isDirectory && it.listFiles().orEmpty().any { f -> f.extension in setOf("ttf", "otf") } }.map { it.name }
        val ids = BundledFonts.list.map { it.id }.toSet()
        val missing = folders.filter { it !in ids }
        assertTrue("Fonts missing from BundledFonts: $missing", missing.isEmpty())
        assertTrue(folders.size >= 80)
        folders.forEach { assertNotNull(it, FontCatalog.byId(it)) }
    }

    /** res/font families are the built-in ones in the catalog. */
    @Test fun resFontsAreListed() {
        val dir = main()?.let { File(it, "res/font") } ?: return
        val families = dir.listFiles().orEmpty().map { it.nameWithoutExtension.substringBefore('_') }.toSet()
        families.forEach { assertNotNull("res/font/$it not in catalog", FontCatalog.byId(it)) }
    }

    @Test fun everyPresetUsesExistingFonts() {
        TextPreset.entries.forEach { p ->
            assertNotNull(p.label, FontCatalog.byId(p.headingFont))
            assertNotNull(p.label, FontCatalog.byId(p.bodyFont))
            val t = p.applyTo(TextSpec(textColor = 0xFF123456))
            assertEquals(p.headingFont, t.headingFont)
            assertEquals(0xFF123456, t.textColor)
            assertEquals(t, t.normalized())
        }
        assertEquals(8, TextPreset.entries.size)
    }

    @Test fun chatUnderstandsStylesAndFonts() {
        val royal = ChatIntentParser.parse("use royal style")
        assertTrue(royal is ChatIntent.TextStyleChange)
        assertEquals(TextPreset.ROYAL.name, (royal as ChatIntent.TextStyleChange).preset)

        val font = ChatIntentParser.textStyle("font michroma bigger")!!
        assertEquals("michroma", font.fontId)
        assertEquals(0.15f, font.scaleDelta)

        val unknown = ChatIntentParser.textStyle("font orbitron bigger")!!
        assertNull(unknown.fontId)
        assertEquals("orbitron", unknown.requested)

        assertNull(ChatIntentParser.textStyle("log 500 ml water"))
    }

    @Test fun textStyleSurvivesTheCardCodec() {
        val i = ChatIntent.TextStyleChange("ELEGANT", "marcellus", true, -0.1f, "marcellus")
        assertEquals(i, ChatActionCodec.decode(ChatActionCodec.encode(i)))
    }
}
