package com.arclife.app.data.media

import android.content.ContentResolver
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import android.media.ExifInterface
import android.net.Uri
import android.util.Base64
import com.arclife.app.domain.ImageSizing
import java.io.ByteArrayOutputStream

/** Bitmap helpers shared by the food scanner, theme images and the logo. No logging, ever. */
object ImageTools {

    /** Decodes [uri] with power-of-two downsampling, applies EXIF rotation. Null when unreadable. */
    fun decode(resolver: ContentResolver, uri: Uri, maxLong: Int = ImageSizing.MAX_LONG_SIDE): Bitmap? {
        return try {
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            resolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, bounds) }
            if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null
            val opts = BitmapFactory.Options().apply {
                inSampleSize = ImageSizing.sampleSize(bounds.outWidth, bounds.outHeight, maxLong)
            }
            val bmp = resolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, opts) } ?: return null
            val degrees = try {
                resolver.openInputStream(uri)?.use { exifDegrees(ExifInterface(it)) } ?: 0
            } catch (e: Exception) {
                0
            }
            downscale(rotate(bmp, degrees), maxLong)
        } catch (e: OutOfMemoryError) {
            null
        } catch (e: Exception) {
            null
        }
    }

    fun exifDegrees(exif: ExifInterface): Int = when (
        exif.getAttributeInt(ExifInterface.TAG_ORIENTATION, ExifInterface.ORIENTATION_NORMAL)
    ) {
        ExifInterface.ORIENTATION_ROTATE_90 -> 90
        ExifInterface.ORIENTATION_ROTATE_180 -> 180
        ExifInterface.ORIENTATION_ROTATE_270 -> 270
        else -> 0
    }

    fun rotate(src: Bitmap, degrees: Int): Bitmap {
        if (degrees % 360 == 0) return src
        val m = Matrix().apply { postRotate(degrees.toFloat()) }
        val out = Bitmap.createBitmap(src, 0, 0, src.width, src.height, m, true)
        if (out !== src) src.recycle()
        return out
    }

    /** Scales so the long side is at most [maxLong] (never upscales). */
    fun downscale(src: Bitmap, maxLong: Int = ImageSizing.MAX_LONG_SIDE, recycleSource: Boolean = true): Bitmap {
        val (w, h) = ImageSizing.targetSize(src.width, src.height, maxLong)
        if (w == src.width && h == src.height) return src
        val out = Bitmap.createScaledBitmap(src, w, h, true)
        if (recycleSource && out !== src) src.recycle()
        return out
    }

    fun jpeg(bmp: Bitmap, quality: Int = 85): ByteArray =
        ByteArrayOutputStream().use { bmp.compress(Bitmap.CompressFormat.JPEG, quality, it); it.toByteArray() }

    fun png(bmp: Bitmap): ByteArray =
        ByteArrayOutputStream().use { bmp.compress(Bitmap.CompressFormat.PNG, 100, it); it.toByteArray() }

    fun base64(bytes: ByteArray): String = Base64.encodeToString(bytes, Base64.NO_WRAP)
}
