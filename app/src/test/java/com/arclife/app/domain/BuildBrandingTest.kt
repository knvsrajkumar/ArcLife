package com.arclife.app.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class BuildBrandingTest {

    @Test fun appNameIsReadFromTheBrandingFolder() {
        val file = listOf(File("../branding/app_name.txt"), File("branding/app_name.txt")).firstOrNull { it.isFile } ?: return
        val name = BrandingRules.buildName(file.readText())
        assertTrue(name.isNotBlank() && name.length <= BrandingRules.MAX_BUILD_NAME)
    }

    @Test fun buildNameRules() {
        assertEquals("arc life", BrandingRules.buildName(null))
        assertEquals("arc life", BrandingRules.buildName("   \n"))
        assertEquals("My Hub", BrandingRules.buildName("  My Hub  \nsecond line"))
        assertEquals(30, BrandingRules.buildName("x".repeat(80)).length)
        assertEquals("arc life", BrandingRules.DEFAULT_NAME)
    }

    @Test fun shortcutIconKeepsTheLogoInsideTheSafeZone() {
        val canvas = ShortcutIconRules.CANVAS_PX
        assertEquals(432, canvas)
        val content = ShortcutIconRules.contentPx()
        val safe = canvas * ShortcutIconRules.SAFE_DP / ShortcutIconRules.FULL_DP
        assertTrue("logo $content must fit the safe zone $safe", content <= safe)
        assertEquals(canvas, content + 2 * ShortcutIconRules.paddingPx())
        assertTrue(content >= canvas / 2)
    }

    @Test fun defaultIconFingerprintMatchesTheCommittedIcon() {
        val dir = listOf(File("../branding"), File("branding")).firstOrNull { it.isDirectory } ?: return
        val icon = File(dir, "icon.png")
        val sum = File(dir, ".default-icon.sha256")
        if (!icon.isFile || !sum.isFile) return
        val bytes = java.security.MessageDigest.getInstance("SHA-256").digest(icon.readBytes())
        val hex = bytes.joinToString("") { "%02x".format(it) }
        // Only meaningful while icon.png is the default; a custom icon must differ.
        if (hex != sum.readText().trim()) println("branding/icon.png is custom: CI will generate the launcher icon from it.")
    }
}
