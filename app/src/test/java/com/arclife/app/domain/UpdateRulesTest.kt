package com.arclife.app.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class UpdateRulesTest {
    private val repo = "someone/arc-life"
    private val sha = "a".repeat(64)
    private fun manifest(code: Int = 9, url: String = "https://github.com/$repo/releases/download/v0.9.0/ARC_LIFE_v0.9.0.apk", min: Int = 1) =
        UpdateManifest(code, "0.9.0", url, sha, "Bug fixes", min)

    @Test fun repoValidation() {
        assertTrue(UpdateRules.isValidRepo("someone/arc-life"))
        assertTrue(UpdateRules.isValidRepo("Some_One/Arc.Life-2"))
        assertFalse(UpdateRules.isValidRepo(""))
        assertFalse(UpdateRules.isValidRepo("someone"))
        assertFalse(UpdateRules.isValidRepo("a/b/c"))
        assertFalse(UpdateRules.isValidRepo("evil.com/x?y"))
        assertFalse(UpdateRules.isValidRepo("a/.."))
    }

    @Test fun manifestUrlPointsAtLatestRelease() {
        assertEquals("https://github.com/someone/arc-life/releases/latest/download/update.json", UpdateRules.manifestUrl(repo))
    }

    @Test fun onlyOwnReleaseApksTrusted() {
        assertTrue(UpdateRules.isTrustedApkUrl("https://github.com/$repo/releases/download/v1.0.0/ARC_LIFE_v1.0.0.apk", repo))
        assertFalse(UpdateRules.isTrustedApkUrl("http://github.com/$repo/releases/download/v1/a.apk", repo))
        assertFalse(UpdateRules.isTrustedApkUrl("https://github.com/other/repo/releases/download/v1/a.apk", repo))
        assertFalse(UpdateRules.isTrustedApkUrl("https://evil.example/$repo/releases/download/v1/a.apk", repo))
        assertFalse(UpdateRules.isTrustedApkUrl("https://github.com/$repo/releases/download/v1/a.zip", repo))
        assertFalse(UpdateRules.isTrustedApkUrl("https://github.com/$repo/releases/download/../x/a.apk", repo))
        assertFalse(UpdateRules.isTrustedApkUrl("https://github.com/$repo/releases/download/v1/a.apk?x=1", repo))
    }

    @Test fun autoCheckInterval() {
        val day = UpdateRules.CHECK_INTERVAL_MS
        assertFalse(UpdateRules.shouldAutoCheck(false, 0, 10 * day))
        assertTrue(UpdateRules.shouldAutoCheck(true, 0, 10 * day))
        assertFalse(UpdateRules.shouldAutoCheck(true, 10 * day, 10 * day + 1000))
        assertTrue(UpdateRules.shouldAutoCheck(true, 10 * day, 11 * day))
        assertTrue(UpdateRules.shouldAutoCheck(true, 10 * day, 5 * day)) // clock moved back
    }

    @Test fun newerVersionIsAvailable() {
        val d = UpdateRules.decide(8, manifest(), repo, skippedVersionCode = 0, userInitiated = false)
        assertTrue(d is UpdateDecision.Available)
        assertFalse((d as UpdateDecision.Available).required)
    }

    @Test fun sameOrOlderIsUpToDate() {
        assertEquals(UpdateDecision.UpToDate, UpdateRules.decide(9, manifest(), repo, 0, false))
        assertEquals(UpdateDecision.UpToDate, UpdateRules.decide(10, manifest(), repo, 0, true))
    }

    @Test fun skippedOnlyHidesAutomaticChecks() {
        assertEquals(UpdateDecision.Skipped, UpdateRules.decide(8, manifest(), repo, skippedVersionCode = 9, userInitiated = false))
        assertTrue(UpdateRules.decide(8, manifest(), repo, skippedVersionCode = 9, userInitiated = true) is UpdateDecision.Available)
        // A newer release than the skipped one shows again.
        assertTrue(UpdateRules.decide(8, manifest(code = 10), repo, skippedVersionCode = 9, userInitiated = false) is UpdateDecision.Available)
    }

    @Test fun requiredUpdateIgnoresSkip() {
        val d = UpdateRules.decide(3, manifest(min = 5), repo, skippedVersionCode = 9, userInitiated = false)
        assertTrue(d is UpdateDecision.Available && d.required)
    }

    @Test fun badManifestsRejected() {
        assertTrue(UpdateRules.decide(1, manifest(url = "https://evil.example/a.apk"), repo, 0, true) is UpdateDecision.Invalid)
        assertTrue(UpdateRules.decide(1, manifest(code = 0), repo, 0, true) is UpdateDecision.Invalid)
        assertTrue(UpdateRules.decide(1, manifest().copy(sha256 = "xyz"), repo, 0, true) is UpdateDecision.Invalid)
    }

    @Test fun longNotesTrimmed() {
        val d = UpdateRules.decide(1, manifest().copy(notes = "x".repeat(5000)), repo, 0, true) as UpdateDecision.Available
        assertEquals(UpdateRules.MAX_NOTES, d.manifest.notes.length)
    }
}
