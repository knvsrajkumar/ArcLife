package com.arclife.app.ui.design

import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import com.arclife.app.ArcLifeApp
import com.arclife.app.domain.TextSpec
import com.arclife.app.domain.ThemeSpec

/** The active theme's own images (decoded), or nulls to use the original vector art. */
@Immutable
data class ThemeImages(val emblem: ImageBitmap? = null, val background: ImageBitmap? = null)

val LocalThemeImages = compositionLocalOf { ThemeImages() }

/** Decodes [spec]'s images off the main thread; recomposes when they are ready. */
@Composable
fun rememberThemeImages(spec: ThemeSpec): ThemeImages {
    val context = LocalContext.current
    val store = remember { (context.applicationContext as ArcLifeApp).container.themeImageStore }
    var images by remember { mutableStateOf(ThemeImages()) }
    LaunchedEffect(spec.emblemImage, spec.backgroundImage) {
        images = try {
            ThemeImages(
                emblem = store.load(spec.emblemImage)?.asImageBitmap(),
                background = store.load(spec.backgroundImage)?.asImageBitmap()
            )
        } catch (e: Exception) {
            ThemeImages()
        }
    }
    return images
}

/** Text settings with the theme's font pairing applied (used for previews). */
fun TextSpec.withPairing(spec: ThemeSpec): TextSpec =
    copy(headingFont = spec.headingFont ?: headingFont, bodyFont = spec.bodyFont ?: bodyFont)
