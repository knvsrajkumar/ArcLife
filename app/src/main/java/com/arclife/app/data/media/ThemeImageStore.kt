package com.arclife.app.data.media

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.util.Base64
import com.arclife.app.domain.DesignRules
import com.arclife.app.domain.ImageSizing
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.IOException

/**
 * The user's own theme images ("Use my own image"): an emblem/shield/logo and a background,
 * copied from the Photo Picker into app-private storage (files/theme_images). Themes store
 * only the file name; exports and backups carry the bytes.
 */
class ThemeImageStore(private val context: Context) {
    enum class Kind(val prefix: String, val maxLong: Int, val png: Boolean) {
        EMBLEM("emblem", 512, true),
        BACKGROUND("bg", 1600, false)
    }

    private val dir: File get() = File(context.filesDir, "theme_images").apply { mkdirs() }

    private fun file(name: String): File? = if (DesignRules.isSafeFileName(name)) File(dir, name) else null

    /** Copies and downsizes a picked image. Returns the new file name; throws IOException with a friendly message. */
    suspend fun import(uri: Uri, kind: Kind): String = withContext(Dispatchers.IO) {
        val bmp = ImageTools.decode(context.contentResolver, uri, kind.maxLong)
            ?: throw IOException("That image could not be read. Try a JPEG or PNG photo.")
        try {
            write(if (kind.png) ImageTools.png(bmp) else ImageTools.jpeg(bmp, 88), kind)
        } finally {
            bmp.recycle()
        }
    }

    /** Writes already-encoded image bytes (from an import or backup). Null when not an image. */
    suspend fun importBytes(bytes: ByteArray, kind: Kind): String? = withContext(Dispatchers.IO) {
        if (bytes.isEmpty() || bytes.size > MAX_BYTES) return@withContext null
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeByteArray(bytes, 0, bytes.size, bounds)
        if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return@withContext null
        write(bytes, kind)
    }

    private fun write(bytes: ByteArray, kind: Kind): String {
        val name = "${kind.prefix}_${System.currentTimeMillis()}.${if (kind.png) "png" else "jpg"}"
        val target = File(dir, name)
        val tmp = File(dir, "$name.tmp")
        tmp.writeBytes(bytes)
        if (!tmp.renameTo(target)) {
            tmp.delete()
            throw IOException("Could not save the image in app storage.")
        }
        return name
    }

    suspend fun load(name: String?): Bitmap? = withContext(Dispatchers.IO) {
        val f = name?.let { file(it) } ?: return@withContext null
        if (!f.isFile) return@withContext null
        try {
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeFile(f.path, bounds)
            val opts = BitmapFactory.Options().apply {
                inSampleSize = ImageSizing.sampleSize(bounds.outWidth, bounds.outHeight, 1600)
            }
            BitmapFactory.decodeFile(f.path, opts)
        } catch (e: OutOfMemoryError) {
            null
        } catch (e: Exception) {
            null
        }
    }

    suspend fun base64(name: String?): String? = withContext(Dispatchers.IO) {
        val f = name?.let { file(it) }?.takeIf { it.isFile && it.length() in 1..MAX_BYTES.toLong() } ?: return@withContext null
        Base64.encodeToString(f.readBytes(), Base64.NO_WRAP)
    }

    suspend fun importBase64(data: String?, kind: Kind): String? {
        if (data.isNullOrBlank()) return null
        val bytes = try {
            Base64.decode(data, Base64.DEFAULT)
        } catch (e: IllegalArgumentException) {
            return null
        }
        return importBytes(bytes, kind)
    }

    companion object {
        const val MAX_BYTES = 4 * 1024 * 1024
    }
}
