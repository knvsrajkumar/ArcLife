package com.arclife.app.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ThemeLookupTest {
    private val reply = """
        Sure! {"name":"Mahishmati Royal","description":"Stone palaces, gold and saffron see https://x.y",
        "elements":["Baahubali","Kattappa","http://bad","Mahishmati"],
        "primary":"#C8102E","secondary":"#E0A526","accent":"#FFD27A","glow":"#FFB347",
        "backgroundDark":"#120A06","backgroundLight":"#FFF6E8","surface":"#2A1C12","steel":"#9C8A74",
        "gradient":"CLOAK","gradientColors":["#C8102E","#E0A526"],"headingFont":"cinzeldecorative","bodyFont":"nope",
        "corners":"ANGULAR","cornerDp":99,"motion":7,"glowStrength":2,"pattern":"ROYAL","emblem":"MANDALA","mood":"Regal"}
    """.trimIndent()

    @Test fun validJsonBecomesAFreshTheme() {
        val r = ThemeLookup.parse(reply, ThemePacks.default, ThemeLookup.Source.WEB, "bahubali")
        assertNotNull(r)
        r!!
        assertEquals("web", r.spec.packId)
        assertEquals("Mahishmati Royal", r.spec.name)
        assertEquals("royal", r.pattern)
        assertEquals(Motif.RANGOLI, r.spec.motif)
        assertEquals(32, r.spec.cornerDp)
        assertTrue(r.spec.motion <= 2f && r.spec.glow <= 1f)
        assertFalse(r.spec.particles)
        assertEquals(listOf("Baahubali", "Kattappa", "Mahishmati"), r.elements)
        assertFalse(r.description.contains("http"))
        assertNotNull(FontCatalog.byId(r.spec.bodyFont))
        assertNull(r.spec.backgroundImage)
    }

    @Test fun badRepliesAreRejected() {
        assertNull(ThemeLookup.parse("no json here", ThemePacks.default, ThemeLookup.Source.AI))
        assertNull(ThemeLookup.parse("{\"name\":\"x\",\"primary\":\"red\"}", ThemePacks.default, ThemeLookup.Source.AI))
    }

    @Test fun resultsAreReadable() {
        val r = ThemeLookup.parse(reply.replace("#FFF6E8", "#777777"), ThemePacks.default, ThemeLookup.Source.AI)!!
        for (dark in listOf(true, false)) {
            val p = DesignRules.palette(r.spec, dark)
            assertTrue(ColorMath.contrast(p.onBackground, p.background) >= 4.5)
        }
    }

    @Test fun offlineFallbackAlwaysGivesATheme() {
        val r = ThemeLookup.offline("kgf", ThemePacks.default, "No internet connection.")
        assertEquals(ThemeLookup.Source.OFFLINE, r.source)
        assertEquals("Kgf", r.spec.name)
        assertEquals("No internet connection.", r.notice)
    }

    @Test fun queriesAreNormalisedForTheCache() {
        assertEquals("bahubali kattappa", ThemeLookup.normalizeQuery("  Bahubali   KATTAPPA!! "))
        assertTrue(ThemeLookup.normalizeQuery("x".repeat(500)).length <= ThemeLookup.MAX_QUERY)
    }
}
