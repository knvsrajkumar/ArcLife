package com.arclife.app.ui.theme

import android.content.Context
import androidx.compose.ui.text.ExperimentalTextApi
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import com.arclife.app.R
import com.arclife.app.domain.FontCatalog
import com.arclife.app.domain.FontDef
import java.io.File
import java.util.concurrent.ConcurrentHashMap

/**
 * Turns FontCatalog ids into Compose font families. Bundled fonts (SIL Open Font License 1.1;
 * every font's OFL.txt is in assets/fonts/<id>/ and /licenses/fonts) load lazily the first
 * time text uses them. User fonts ("My fonts") live in files/fonts/. Anything missing falls
 * back to the system font instead of crashing.
 */
object ArcFonts {
    private val rajdhani = FontFamily(
        Font(R.font.rajdhani_regular, FontWeight.Normal),
        Font(R.font.rajdhani_medium, FontWeight.Medium),
        Font(R.font.rajdhani_semibold, FontWeight.SemiBold),
        Font(R.font.rajdhani_bold, FontWeight.Bold)
    )
    private val audiowide = FontFamily(Font(R.font.audiowide_regular, FontWeight.Normal))
    private val atkinson = FontFamily(
        Font(R.font.atkinson_regular, FontWeight.Normal),
        Font(R.font.atkinson_bold, FontWeight.Bold)
    )

    private val cache = ConcurrentHashMap<String, FontFamily>()

    fun userFontDir(context: Context): File = File(context.filesDir, "fonts")

    fun family(id: String?, context: Context): FontFamily {
        val key = id ?: FontCatalog.SYSTEM
        cache[key]?.let { return it }
        val fam = build(key, context)
        cache[key] = fam
        return fam
    }

    /** Forget a cached family (after deleting a user font). */
    fun evict(id: String) {
        cache.remove(id)
    }

    @OptIn(ExperimentalTextApi::class)
    private fun build(id: String, context: Context): FontFamily {
        when (id) {
            FontCatalog.SYSTEM -> return FontFamily.SansSerif
            FontCatalog.SERIF -> return FontFamily.Serif
            FontCatalog.MONO -> return FontFamily.Monospace
            FontCatalog.RAJDHANI -> return rajdhani
            FontCatalog.AUDIOWIDE -> return audiowide
            FontCatalog.ATKINSON -> return atkinson
        }
        if (FontCatalog.isUser(id)) {
            val file = File(userFontDir(context), id.removePrefix(FontCatalog.USER_PREFIX))
            return if (FontCatalog.isValidUserId(id) && file.isFile && file.length() > 0) {
                try {
                    FontFamily(Font(file, FontWeight.Normal))
                } catch (e: Exception) {
                    FontFamily.SansSerif
                }
            } else FontFamily.SansSerif
        }
        val def: FontDef = FontCatalog.byId(id) ?: return FontFamily.SansSerif
        val regular = def.regular ?: return FontFamily.SansSerif
        if (!assetExists(context, regular)) return FontFamily.SansSerif
        val fonts = mutableListOf(Font(regular, context.assets, FontWeight.Normal))
        def.bold?.takeIf { assetExists(context, it) }?.let { fonts += Font(it, context.assets, FontWeight.Bold) }
        return FontFamily(fonts)
    }

    private fun assetExists(context: Context, path: String): Boolean = try {
        context.assets.open(path).use { true }
    } catch (e: Exception) {
        false
    }

    fun sizeFix(id: String?): Float = FontCatalog.sizeFix(id)

    /** Licence notes for the original res/font fonts (asset fonts list their own OFL.txt). */
    val licences: List<Pair<String, String>> = listOf(
        "Rajdhani" to "© 2014 Indian Type Foundry. SIL Open Font License 1.1.",
        "Audiowide" to "© 2012 Brian J. Bonislawsky (Astigmatic). SIL Open Font License 1.1.",
        "Atkinson Hyperlegible" to "© 2020 Braille Institute of America. SIL Open Font License 1.1."
    )
}
