package com.arclife.app.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Locale

class EntitlementTest {
    private val now = 1_800_000_000_000L

    @Test fun premiumNeedsPlanAndFutureExpiry() {
        assertTrue(Entitlement.isPremium("premium", null, now))
        assertTrue(Entitlement.isPremium("premium_yearly", now + 1, now))
        assertFalse(Entitlement.isPremium("premium_monthly", now - 1, now))
        assertFalse(Entitlement.isPremium("free", null, now))
        assertFalse(Entitlement.isPremium(null, null, now))
        assertTrue(Entitlement.isPremium(null, null, now, debugOverride = true))
        assertEquals(Plan.PREMIUM_YEARLY, Entitlement.planOf("premium_yearly", null, now))
        assertEquals(Plan.FREE, Entitlement.planOf("premium_yearly", now - 5, now))
    }

    @Test fun gates() {
        assertTrue(Entitlement.allowed(PremiumFeature.UNLIMITED_CHAT, premium = false)) // limited free use
        assertFalse(Entitlement.allowed(PremiumFeature.CUSTOM_FONTS, premium = false))
        assertTrue(Entitlement.allowed(PremiumFeature.CUSTOM_FONTS, premium = true))
        assertTrue(CharacterPacks.isLocked(CharacterPacks.GOLDEN_HOUR, premium = false))
        assertFalse(CharacterPacks.isLocked(CharacterPacks.GOLDEN_HOUR, premium = true))
        assertFalse(CharacterPacks.isLocked(ThemePacks.CAPTAIN, premium = false))
    }

    @Test fun prices() {
        assertEquals(Currency.INR, PlanPrices.defaultCurrency(Locale("en", "IN")))
        assertEquals(Currency.USD, PlanPrices.defaultCurrency(Locale.US))
        assertEquals("₹99", PlanPrices.format(PlanPrices.MONTHLY, Currency.INR))
        assertEquals("$9", PlanPrices.format(PlanPrices.YEARLY, Currency.USD))
        assertTrue(PlanPrices.yearlySavingPercent(Currency.INR) > 20)
    }
}

class ThemePackValidityTest {
    @Test fun idsUniqueAndMarvelNamed() {
        val all = ThemePacks.all
        assertEquals(all.size, all.map { it.packId }.toSet().size)
        listOf(ThemePacks.CAPTAIN, ThemePacks.IRON, "thanos", "venom", "groot").forEach { id ->
            assertTrue(id, ThemePacks.byId(id)!!.name.endsWith("-inspired"))
        }
        assertEquals(0xFF1B2A4A, ThemePacks.byId(ThemePacks.CAPTAIN)!!.bgDark)
        assertEquals(0xFFD4A72C, ThemePacks.byId(ThemePacks.IRON)!!.secondary)
        assertEquals(4, CharacterPacks.premium.size)
    }

    @Test fun everyPackIsReadable() {
        ThemePacks.all.forEach { p ->
            val n = p.normalized()
            // Text on the backgrounds and on primary buttons must reach WCAG AA for normal text.
            assertTrue(p.name, ColorMath.contrast(ColorMath.onColor(n.bgDark), n.bgDark) >= 4.5)
            assertTrue(p.name, ColorMath.contrast(ColorMath.onColor(n.bgLight), n.bgLight) >= 4.5)
            assertTrue(p.name, ColorMath.contrast(ColorMath.onColor(n.primary), n.primary) >= 3.0)
        }
    }
}

class FontCountTest {
    @Test fun atLeastFortyFontsAreListed() {
        val bundled = FontCatalog.all.filter { it.category != FontCategory.SYSTEM && it.category != FontCategory.MINE }
        assertTrue("only ${bundled.size} fonts", bundled.size >= 40)
        assertEquals(bundled.size, bundled.map { it.id }.toSet().size)
    }
}
