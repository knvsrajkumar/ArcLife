package com.arclife.app.data.update

import com.arclife.app.BuildConfig
import com.arclife.app.data.prefs.SettingsRepository
import com.arclife.app.domain.UpdateDecision
import com.arclife.app.domain.UpdateManifest
import com.arclife.app.domain.UpdateRules
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.ByteArrayOutputStream
import java.net.HttpURLConnection
import java.net.URL

sealed interface CheckOutcome {
    data class Result(val decision: UpdateDecision) : CheckOutcome
    data class Failed(val message: String) : CheckOutcome
    data object NotConfigured : CheckOutcome
}

/**
 * Reads update.json from this app's latest GitHub Release. The request carries no
 * personal data (GitHub sees only the phone's IP address and a generic user agent),
 * and it only happens when the user has turned update checks on or taps "Check now".
 */
class UpdateChecker(private val settings: SettingsRepository) {
    val repo: String = BuildConfig.UPDATE_REPO

    fun isConfigured(): Boolean = UpdateRules.isValidRepo(repo)

    suspend fun check(userInitiated: Boolean): CheckOutcome {
        if (!isConfigured()) return CheckOutcome.NotConfigured
        val manifest = try {
            fetch()
        } catch (e: Exception) {
            return CheckOutcome.Failed(
                when (e) {
                    is java.net.UnknownHostException -> "No internet connection."
                    is java.net.SocketTimeoutException -> "GitHub did not answer in time. Try again later."
                    is HttpStatusException -> if (e.code == 404) {
                        "No published release with update information was found (the repository may be private)."
                    } else "GitHub answered with error ${e.code}."
                    else -> "Could not check for updates (${e.javaClass.simpleName})."
                }
            )
        }
        settings.recordUpdateCheck(System.currentTimeMillis())
        val skipped = settings.current().skippedVersionCode
        return CheckOutcome.Result(UpdateRules.decide(BuildConfig.VERSION_CODE, manifest, repo, skipped, userInitiated))
    }

    private class HttpStatusException(val code: Int) : Exception("HTTP $code")

    private suspend fun fetch(): UpdateManifest = withContext(Dispatchers.IO) {
        val conn = URL(UpdateRules.manifestUrl(repo)).openConnection() as HttpURLConnection
        try {
            conn.connectTimeout = 10_000
            conn.readTimeout = 10_000
            conn.instanceFollowRedirects = true
            conn.setRequestProperty("Accept", "application/json")
            conn.setRequestProperty("User-Agent", "ARC-LIFE-Android")
            val code = conn.responseCode
            if (code != HttpURLConnection.HTTP_OK) throw HttpStatusException(code)
            // Redirects must stay on HTTPS.
            if (conn.url.protocol != "https") throw HttpStatusException(-1)
            val body = conn.inputStream.use { input ->
                val out = ByteArrayOutputStream()
                val buf = ByteArray(8 * 1024)
                while (true) {
                    val n = input.read(buf)
                    if (n < 0) break
                    out.write(buf, 0, n)
                    if (out.size() > UpdateRules.MAX_MANIFEST_BYTES) throw HttpStatusException(-2)
                }
                out.toString("UTF-8")
            }
            val o = JSONObject(body)
            UpdateManifest(
                versionCode = o.optInt("versionCode", 0),
                versionName = o.optString("versionName", ""),
                apkUrl = o.optString("apkUrl", ""),
                sha256 = o.optString("sha256", ""),
                notes = o.optString("notes", ""),
                minSupportedVersionCode = o.optInt("minSupportedVersionCode", 0)
            )
        } finally {
            conn.disconnect()
        }
    }
}
