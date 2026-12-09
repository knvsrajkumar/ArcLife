package com.arclife.app.data.media

import android.content.Context
import android.graphics.Typeface
import android.net.Uri
import android.provider.OpenableColumns
import com.arclife.app.domain.FontCatalog
import com.arclife.app.domain.FontWeb
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONArray
import com.arclife.app.ui.theme.ArcFonts
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.IOException

/**
 * "My fonts": .ttf/.otf files the user imports, copied into files/fonts. They are only on
 * this phone; the user is responsible for having the right to use them.
 */
class UserFontStore(private val context: Context) {
    private val dir: File get() = ArcFonts.userFontDir(context).apply { mkdirs() }

    /** Ids ("user:<file>") of the imported fonts, newest first. */
    suspend fun list(): List<String> = withContext(Dispatchers.IO) {
        (dir.listFiles() ?: emptyArray())
            .filter { it.isFile && (it.name.endsWith(".ttf", true) || it.name.endsWith(".otf", true)) }
            .sortedByDescending { it.lastModified() }
            .map { FontCatalog.USER_PREFIX + it.name }
            .filter { FontCatalog.isValidUserId(it) }
    }

    /** Copies and validates a picked font file. Returns its id; throws IOException with a friendly message. */
    suspend fun import(uri: Uri): String = withContext(Dispatchers.IO) {
        val resolver = context.contentResolver
        val display = resolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { c ->
            if (c.moveToFirst()) c.getString(0) else null
        } ?: "font.ttf"
        val ext = if (display.endsWith(".otf", true)) ".otf" else ".ttf"
        val base = display.substringBeforeLast('.').map { if (it.isLetterOrDigit()) it else '_' }.joinToString("")
            .trim('_').take(40).ifBlank { "font" }
        var name = base + ext
        var n = 2
        while (File(dir, name).exists()) { name = "${base}_$n$ext"; n++ }
        val target = File(dir, name)
        val size = resolver.openInputStream(uri)?.use { input ->
            target.outputStream().use { out -> input.copyTo(out) }
        } ?: throw IOException("That file could not be opened.")
        if (size <= 0 || size > MAX_BYTES) {
            target.delete()
            throw IOException(if (size <= 0) "That file is empty." else "That font is larger than 15 MB.")
        }
        val head = ByteArray(4)
        val read = target.inputStream().use { it.read(head) }
        val magicOk = read == 4 && (
            (head[0].toInt() == 0 && head[1].toInt() == 1 && head[2].toInt() == 0 && head[3].toInt() == 0) ||
                String(head, Charsets.ISO_8859_1) in setOf("OTTO", "true")
            )
        val readable = magicOk && try {
            Typeface.createFromFile(target) !== Typeface.DEFAULT
        } catch (e: Exception) {
            false
        }
        if (!readable) {
            target.delete()
            throw IOException("That file is not a font ARC LIFE can read. Choose a .ttf or .otf file.")
        }
        FontCatalog.USER_PREFIX + name
    }

    suspend fun delete(id: String) = withContext(Dispatchers.IO) {
        if (!FontCatalog.isValidUserId(id)) return@withContext
        File(dir, id.removePrefix(FontCatalog.USER_PREFIX)).delete()
        ArcFonts.evict(id)
    }

    /**
     * Downloads a font into My fonts: a direct https .ttf/.otf link, a GitHub file page, or a
     * Google Fonts family name ("Orbitron"). Returns its id; throws IOException with a friendly message.
     */
    suspend fun download(input: String, http: OkHttpClient): String = withContext(Dispatchers.IO) {
        val text = input.trim()
        if (text.isEmpty()) throw IOException("Type a font name (for example Orbitron) or paste a .ttf / .otf link.")
        val url = if (FontWeb.isLink(text)) {
            FontWeb.normalizeUrl(text) ?: throw IOException("Use an https:// link.")
        } else {
            findFamily(text, http)
        }
        val display = FontWeb.fileNameFromUrl(url)
        val ext = if (display.endsWith(".otf", true)) ".otf" else ".ttf"
        val base = display.substringBeforeLast('.').map { if (it.isLetterOrDigit()) it else '_' }.joinToString("")
            .trim('_').take(40).ifBlank { "font" }
        var name = base + ext
        var n = 2
        while (File(dir, name).exists()) { name = "${base}_$n$ext"; n++ }
        val target = File(dir, name)
        val request = Request.Builder().url(url).header("User-Agent", "arc-life-app").get().build()
        try {
            http.newCall(request).execute().use { r ->
                if (!r.isSuccessful) throw IOException("The font link answered with error ${r.code}.")
                val body = r.body ?: throw IOException("The font link sent nothing.")
                if (body.contentLength() > MAX_BYTES) throw IOException("That font is larger than 15 MB.")
                var total = 0L
                body.byteStream().use { input ->
                    target.outputStream().use { out ->
                        val buf = ByteArray(16 * 1024)
                        while (true) {
                            val read = input.read(buf)
                            if (read < 0) break
                            total += read
                            if (total > MAX_BYTES) throw IOException("That font is larger than 15 MB.")
                            out.write(buf, 0, read)
                        }
                    }
                }
            }
        } catch (e: IOException) {
            target.delete()
            throw if (e.message?.startsWith("Th") == true) e else IOException("Couldn't download the font. Check your internet connection and the link.")
        }
        if (!isReadableFont(target)) {
            target.delete()
            throw IOException("That download is not a .ttf or .otf font the app can read.")
        }
        FontCatalog.USER_PREFIX + name
    }

    /** Finds a family in the open-source google/fonts repository; returns the file's download link. */
    private fun findFamily(name: String, http: OkHttpClient): String {
        val id = FontWeb.familyId(name)
        if (id.isEmpty()) throw IOException("Type a font name such as Orbitron or Bebas Neue.")
        for (folder in FontWeb.repoDirs(id)) {
            val req = Request.Builder().url(folder)
                .header("Accept", "application/vnd.github+json").header("User-Agent", "arc-life-app").get().build()
            val files = try {
                http.newCall(req).execute().use { r ->
                    if (r.code == 404) return@use null
                    if (r.code == 403) throw IOException("The font library is busy (rate limit). Try again in an hour, or paste a direct link.")
                    if (!r.isSuccessful) return@use null
                    val arr = JSONArray(r.body?.string().orEmpty())
                    (0 until arr.length()).mapNotNull { arr.optJSONObject(it) }.associate { it.optString("name") to it.optString("download_url") }
                }
            } catch (e: IOException) {
                if (e.message?.startsWith("The font library") == true) throw e
                throw IOException("Couldn't reach the font library. Check your internet connection.")
            } ?: continue
            val pick = FontWeb.pickFile(files.keys.toList()) ?: continue
            val link = files[pick].orEmpty()
            if (link.startsWith("https://")) return link
        }
        throw IOException("\"$name\" wasn't found in Google Fonts. Check the spelling or paste a .ttf / .otf link.")
    }

    private fun isReadableFont(target: File): Boolean {
        if (target.length() <= 0) return false
        val head = ByteArray(4)
        val read = target.inputStream().use { it.read(head) }
        val magicOk = read == 4 && (
            (head[0].toInt() == 0 && head[1].toInt() == 1 && head[2].toInt() == 0 && head[3].toInt() == 0) ||
                String(head, Charsets.ISO_8859_1) in setOf("OTTO", "true")
            )
        return magicOk && try {
            Typeface.createFromFile(target) !== Typeface.DEFAULT
        } catch (e: Exception) {
            false
        }
    }

    companion object {
        const val MAX_BYTES = 15L * 1024 * 1024
    }
}
