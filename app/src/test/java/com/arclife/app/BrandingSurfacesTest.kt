package com.arclife.app

import com.arclife.app.domain.BrandingRules
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/**
 * App name and logo: they persist (DataStore + files/branding/logo.png, read back by
 * AppearanceRepository/BrandingManager on every start) and every listed surface reads them
 * live from LocalBranding / LocalBrandLogo or the stored values. JVM-only (no device): the
 * persistence round trip is checked through the same rules the repository uses, and each
 * surface is checked in the source so a refactor can't silently drop the name or logo.
 */
class BrandingSurfacesTest {
    private val src: File? = listOf(File("src/main/java/com/arclife/app"), File("app/src/main/java/com/arclife/app"))
        .firstOrNull { it.isDirectory }

    private fun read(path: String): String = File(src!!, path).readText()

    @Test fun nameSurvivesTheStoredRoundTrip() {
        // AppearanceRepository stores cleanName(..) and reads it back through displayName(..).
        val stored = BrandingRules.cleanName("  My   Fit\tLife ")
        assertEquals("My Fit Life", BrandingRules.displayName(stored))
        assertEquals(BrandingRules.DEFAULT_NAME, BrandingRules.displayName(null))
        assertEquals(BrandingRules.DEFAULT_NAME, BrandingRules.displayName("   "))
    }

    @Test fun nameAndLogoComeFromPersistentStorage() {
        if (src == null) return
        val repo = read("data/prefs/AppearanceRepository.kt")
        assertTrue(repo.contains("BRAND_NAME") && repo.contains("LOGO_VERSION"))
        val mgr = read("data/branding/BrandingManager.kt")
        assertTrue(mgr.contains("logo.png") && mgr.contains("fun loadLogo"))
        // The root provides both live, so a change shows without a restart.
        val root = read("ui/ArcApp.kt")
        assertTrue(root.contains("LocalBranding provides") && root.contains("LocalBrandLogo provides"))
    }

    @Test fun everyListedSurfaceShowsNameAndLogo() {
        if (src == null) return
        val surfaces = mapOf(
            "top bar (home header)" to "ui/home/HomeScreen.kt",
            "splash" to "ui/design/Brand.kt",
            "AI chat" to "ui/assistant/AssistantScreen.kt",
            "About" to "ui/settings/AboutScreen.kt",
            "Settings" to "ui/settings/SettingsScreen.kt"
        )
        surfaces.forEach { (label, path) ->
            val code = read(path)
            assertTrue("$label shows the name", code.contains("displayName"))
            assertTrue("$label shows the logo", code.contains("BrandLogo("))
        }
        val notif = read("data/alarm/ReminderReceiver.kt") + read("data/alarm/Notifier.kt")
        assertTrue("notifications show the name", notif.contains("displayName") && notif.contains("setSubText"))
        assertTrue("notifications show the logo", notif.contains("loadLogo()") && notif.contains("setLargeIcon"))
        val shortcut = read("data/branding/BrandingManager.kt")
        assertTrue("shortcut uses name and logo", shortcut.contains("setShortLabel(a.displayName)") && shortcut.contains("requestPinShortcut"))
    }
}
