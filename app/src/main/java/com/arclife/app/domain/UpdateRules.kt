package com.arclife.app.domain

/** Contents of update.json, published as an asset on each GitHub Release. */
data class UpdateManifest(
    val versionCode: Int,
    val versionName: String,
    val apkUrl: String,
    val sha256: String,
    val notes: String,
    val minSupportedVersionCode: Int
)

sealed interface UpdateDecision {
    data object UpToDate : UpdateDecision
    data object Skipped : UpdateDecision
    data class Available(val manifest: UpdateManifest, val required: Boolean) : UpdateDecision
    data class Invalid(val reason: String) : UpdateDecision
}

object UpdateRules {
    const val CHECK_INTERVAL_MS = 24L * 60 * 60 * 1000
    const val MAX_MANIFEST_BYTES = 64 * 1024
    const val MAX_NOTES = 2000
    private val REPO = Regex("""^[A-Za-z0-9_.-]+/[A-Za-z0-9_.-]+$""")
    private val SHA256 = Regex("""^[0-9a-fA-F]{64}$""")

    fun isValidRepo(repo: String): Boolean = REPO.matches(repo) && !repo.contains("..")

    fun manifestUrl(repo: String): String = "https://github.com/$repo/releases/latest/download/update.json"

    /** Only APKs attached to this repository's own GitHub Releases are trusted. */
    fun isTrustedApkUrl(url: String, repo: String): Boolean {
        val prefix = "https://github.com/$repo/releases/download/"
        if (!url.startsWith(prefix)) return false
        val rest = url.removePrefix(prefix)
        return rest.count { it == '/' } == 1 && rest.endsWith(".apk") && !rest.contains("..") &&
            rest.none { it.isWhitespace() || it == '?' || it == '#' }
    }

    fun shouldAutoCheck(enabled: Boolean, lastCheckMs: Long, nowMs: Long): Boolean =
        enabled && (lastCheckMs <= 0L || nowMs - lastCheckMs >= CHECK_INTERVAL_MS || nowMs < lastCheckMs)

    fun decide(currentVersionCode: Int, m: UpdateManifest, repo: String, skippedVersionCode: Int, userInitiated: Boolean): UpdateDecision {
        when {
            m.versionCode <= 0 || m.versionName.isBlank() -> return UpdateDecision.Invalid("The update information is incomplete.")
            !isTrustedApkUrl(m.apkUrl, repo) -> return UpdateDecision.Invalid("The download link is not from this app's GitHub Releases, so it was ignored.")
            m.sha256.isNotEmpty() && !SHA256.matches(m.sha256) -> return UpdateDecision.Invalid("The update checksum is malformed.")
        }
        if (m.versionCode <= currentVersionCode) return UpdateDecision.UpToDate
        val required = currentVersionCode < m.minSupportedVersionCode
        // A skipped version is not shown again automatically, but a manual check (or a required update) still shows it.
        if (!userInitiated && !required && m.versionCode <= skippedVersionCode) return UpdateDecision.Skipped
        return UpdateDecision.Available(m.copy(notes = m.notes.take(MAX_NOTES)), required)
    }
}
