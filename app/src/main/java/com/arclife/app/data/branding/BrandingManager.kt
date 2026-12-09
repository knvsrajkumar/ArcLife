package com.arclife.app.data.branding

import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.Path
import android.graphics.Rect
import android.graphics.RectF
import android.media.ExifInterface
import android.net.Uri
import androidx.core.content.pm.ShortcutInfoCompat
import androidx.core.content.pm.ShortcutManagerCompat
import androidx.core.graphics.drawable.IconCompat
import com.arclife.app.ArcActivity
import com.arclife.app.R
import com.arclife.app.data.prefs.AppearanceRepository
import com.arclife.app.domain.BrandingRules
import com.arclife.app.domain.CropRect
import com.arclife.app.domain.LogoShape
import com.arclife.app.domain.ShortcutIconRules
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.io.IOException
import java.io.InputStream

enum class PinResult { REQUESTED, UPDATED, UNSUPPORTED, FAILED }

/**
 * App name, logo and launcher icon. The logo is a 512 px PNG in app-private storage
 * (files/branding/logo.png); it never leaves the phone except inside the user's own backup.
 */
class BrandingManager(private val context: Context, private val appearance: AppearanceRepository) {
    private val resolver get() = context.contentResolver
    private val dir: File get() = File(context.filesDir, "branding")
    private val logoFile: File get() = File(dir, "logo.png")

    // ------------------------------------------------------------------ logo

    /** Decodes a picked image for cropping: downsampled to at most ~2048 px and upright. */
    suspend fun loadForCrop(uri: Uri): Bitmap = withContext(Dispatchers.IO) {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        resolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, bounds) }
            ?: throw IOException("Could not open the image.")
        if (bounds.outWidth <= 0 || bounds.outHeight <= 0) throw IOException("This file is not a picture ARC LIFE can read.")
        val opts = BitmapFactory.Options().apply { inSampleSize = BrandingRules.sampleSize(bounds.outWidth, bounds.outHeight) }
        val bitmap = resolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, opts) }
            ?: throw IOException("This file is not a picture ARC LIFE can read.")
        val rotation = try {
            resolver.openInputStream(uri)?.use { exifRotation(it) } ?: 0
        } catch (e: Exception) {
            0
        }
        if (rotation == 0) bitmap else {
            val m = Matrix().apply { postRotate(rotation.toFloat()) }
            Bitmap.createBitmap(bitmap, 0, 0, bitmap.width, bitmap.height, m, true)
        }
    }

    private fun exifRotation(input: InputStream): Int = when (
        ExifInterface(input).getAttributeInt(ExifInterface.TAG_ORIENTATION, ExifInterface.ORIENTATION_NORMAL)
    ) {
        ExifInterface.ORIENTATION_ROTATE_90 -> 90
        ExifInterface.ORIENTATION_ROTATE_180 -> 180
        ExifInterface.ORIENTATION_ROTATE_270 -> 270
        else -> 0
    }

    /** Crops [source] to [crop], scales to 512 px and stores it as the logo. */
    suspend fun saveLogo(source: Bitmap, crop: CropRect, shape: LogoShape) {
        withContext(Dispatchers.IO) {
            val side = crop.size.coerceAtLeast(1)
            val square = Bitmap.createBitmap(source, crop.left, crop.top, side, side)
            val scaled = Bitmap.createScaledBitmap(square, BrandingRules.LOGO_PX, BrandingRules.LOGO_PX, true)
            writeLogoAtomically { out -> scaled.compress(Bitmap.CompressFormat.PNG, 100, out) }
        }
        appearance.setLogo(System.currentTimeMillis(), shape)
        refreshPinnedShortcut()
    }

    private fun writeLogoAtomically(write: (FileOutputStream) -> Unit) {
        dir.mkdirs()
        val tmp = File(dir, "logo.tmp")
        FileOutputStream(tmp).use { write(it) }
        if (!tmp.renameTo(logoFile)) {
            logoFile.delete()
            if (!tmp.renameTo(logoFile)) throw IOException("Could not save the logo.")
        }
    }

    suspend fun loadLogo(): Bitmap? = withContext(Dispatchers.IO) {
        if (logoFile.exists()) BitmapFactory.decodeFile(logoFile.path) else null
    }

    suspend fun removeLogo() {
        withContext(Dispatchers.IO) { logoFile.delete() }
        appearance.clearLogo()
        refreshPinnedShortcut()
    }

    /** Writes the 512 px logo PNG to [uri] (for the repo's branding/icon.png). False when there is no logo. */
    suspend fun exportIcon(uri: Uri): Boolean = withContext(Dispatchers.IO) {
        if (!logoFile.exists()) return@withContext false
        resolver.openOutputStream(uri)?.use { out -> logoFile.inputStream().use { it.copyTo(out) } }
            ?: throw IOException("Could not write the file.")
        true
    }

    /** PNG bytes of the logo for backups, or null. */
    suspend fun logoBytes(): ByteArray? = withContext(Dispatchers.IO) {
        if (logoFile.exists() && logoFile.length() in 1..(4L * 1024 * 1024)) logoFile.readBytes() else null
    }

    /** Restores a logo from a backup; ignores anything that isn't a readable image. */
    suspend fun restoreLogo(bytes: ByteArray, shape: LogoShape): Boolean {
        val ok = withContext(Dispatchers.IO) {
            val bmp = BitmapFactory.decodeByteArray(bytes, 0, bytes.size) ?: return@withContext false
            val side = minOf(bmp.width, bmp.height)
            val square = Bitmap.createBitmap(bmp, (bmp.width - side) / 2, (bmp.height - side) / 2, side, side)
            val scaled = Bitmap.createScaledBitmap(square, BrandingRules.LOGO_PX, BrandingRules.LOGO_PX, true)
            writeLogoAtomically { out -> scaled.compress(Bitmap.CompressFormat.PNG, 100, out) }
            true
        }
        if (ok) appearance.setLogo(System.currentTimeMillis(), shape)
        return ok
    }

    // ------------------------------------------------------------------ launcher entry

    /**
     * Earlier versions let the user switch between four launcher entries. Only the default one
     * is left; make sure it is enabled again (otherwise the app could vanish from the launcher).
     */
    suspend fun ensureDefaultLauncher() {
        withContext(Dispatchers.IO) {
            try {
                context.packageManager.setComponentEnabledSetting(
                    ComponentName(context.packageName, DEFAULT_ALIAS),
                    PackageManager.COMPONENT_ENABLED_STATE_DEFAULT,
                    PackageManager.DONT_KILL_APP
                )
            } catch (e: Exception) {
                // Never block start-up over this.
            }
        }
        appearance.clearLauncherPreset()
    }

    // ------------------------------------------------------------------ pinned shortcut

    fun canPinShortcut(): Boolean = ShortcutManagerCompat.isRequestPinShortcutSupported(context)

    /**
     * Asks the launcher to pin a home-screen shortcut with the user's own name and logo.
     * If it is already pinned, its name and icon are updated instead.
     */
    suspend fun pinShortcut(): PinResult {
        if (!canPinShortcut()) return PinResult.UNSUPPORTED
        return try {
            val info = buildShortcut()
            if (isPinned()) {
                ShortcutManagerCompat.updateShortcuts(context, listOf(info))
                PinResult.UPDATED
            } else if (ShortcutManagerCompat.requestPinShortcut(context, info, null)) {
                PinResult.REQUESTED
            } else {
                PinResult.FAILED
            }
        } catch (e: Exception) {
            PinResult.FAILED
        }
    }

    /** Keeps an already pinned shortcut in step with a new name or logo. */
    suspend fun refreshPinnedShortcut() {
        try {
            if (isPinned()) ShortcutManagerCompat.updateShortcuts(context, listOf(buildShortcut()))
        } catch (e: Exception) {
            // The launcher may not allow updates; the next "Add shortcut" tap tries again.
        }
    }

    private fun isPinned(): Boolean = try {
        ShortcutManagerCompat.getShortcuts(context, ShortcutManagerCompat.FLAG_MATCH_PINNED).any { it.id == SHORTCUT_ID }
    } catch (e: Exception) {
        false
    }

    private suspend fun buildShortcut(): ShortcutInfoCompat {
        val a = appearance.current().branding
        val logo = loadLogo()
        val icon = if (logo != null) {
            IconCompat.createWithAdaptiveBitmap(withContext(Dispatchers.Default) { adaptive(logo, a.logoShape) })
        } else {
            IconCompat.createWithResource(context, R.mipmap.ic_launcher)
        }
        val intent = Intent(context, ArcActivity::class.java).setAction(Intent.ACTION_MAIN)
        return ShortcutInfoCompat.Builder(context, SHORTCUT_ID)
            .setShortLabel(a.displayName)
            .setLongLabel(a.displayName)
            .setIcon(icon)
            .setIntent(intent)
            .build()
    }

    /** Full-bleed adaptive canvas: the logo's edge colour behind it, the logo inside the safe zone. */
    private fun adaptive(src: Bitmap, shape: LogoShape): Bitmap {
        val size = ShortcutIconRules.CANVAS_PX
        val out = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(out)
        canvas.drawColor(edgeColour(src))
        val inner = ShortcutIconRules.contentPx(size)
        val off = ShortcutIconRules.paddingPx(size)
        canvas.drawBitmap(masked(src, shape, inner), off.toFloat(), off.toFloat(), Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG))
        return out
    }

    /** Average opaque colour of the picture's border, so the padding blends with the logo. */
    private fun edgeColour(src: Bitmap): Int {
        var r = 0L; var g = 0L; var b = 0L; var n = 0L
        val w = src.width; val h = src.height
        if (w <= 0 || h <= 0) return 0xFF0A1630.toInt()
        val step = maxOf(1, minOf(w, h) / 32)
        fun add(x: Int, y: Int) {
            val p = src.getPixel(x.coerceIn(0, w - 1), y.coerceIn(0, h - 1))
            r += (p shr 16) and 0xFF; g += (p shr 8) and 0xFF; b += p and 0xFF; n++
        }
        var i = 0
        while (i < w) { add(i, 0); add(i, h - 1); i += step }
        i = 0
        while (i < h) { add(0, i); add(w - 1, i); i += step }
        if (n == 0L) return 0xFF0A1630.toInt()
        return (0xFF shl 24) or ((r / n).toInt() shl 16) or ((g / n).toInt() shl 8) or (b / n).toInt()
    }

    private fun masked(src: Bitmap, shape: LogoShape, size: Int = 192): Bitmap {
        val out = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(out)
        val path = Path()
        val s = size.toFloat()
        if (shape == LogoShape.CIRCLE) {
            path.addCircle(s / 2f, s / 2f, s / 2f, Path.Direction.CW)
        } else {
            path.addRoundRect(RectF(0f, 0f, s, s), s * 0.22f, s * 0.22f, Path.Direction.CW)
        }
        canvas.clipPath(path)
        canvas.drawBitmap(src, null, Rect(0, 0, size, size), Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG))
        return out
    }

    companion object {
        const val SHORTCUT_ID = "arc_custom_shortcut"
        const val DEFAULT_ALIAS = "com.arclife.app.MainActivity"
    }
}
