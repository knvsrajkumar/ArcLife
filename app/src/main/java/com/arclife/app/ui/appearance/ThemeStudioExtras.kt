package com.arclife.app.ui.appearance

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.unit.dp
import com.arclife.app.data.media.ThemeImageStore
import com.arclife.app.domain.FontCatalog
import com.arclife.app.domain.ImageAlign
import com.arclife.app.domain.ImageFit
import com.arclife.app.domain.TextSpec
import com.arclife.app.domain.ThemeMode
import com.arclife.app.domain.ThemeSpec
import com.arclife.app.ui.common.arcFieldColors
import com.arclife.app.ui.design.ArcButton
import com.arclife.app.ui.design.ArcButtonStyle
import com.arclife.app.ui.design.ArcChip
import com.arclife.app.ui.design.CardTitle
import com.arclife.app.ui.design.GlassCard
import com.arclife.app.ui.design.Hint
import com.arclife.app.ui.design.LabeledSlider
import com.arclife.app.ui.design.rememberThemeImages
import com.arclife.app.ui.theme.Arc
import kotlin.math.roundToInt

private val PROMPT_IDEAS = listOf("Bahubali", "Bahubali Kattappa", "KGF", "Doctor Doom", "Diwali night")

/** "Search a theme": silent Groq web lookup (or AI knowledge / offline), with Apply / Tweak / Regenerate / Save. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AiThemeCard(vm: ThemeStudioViewModel, text: TextSpec, mode: ThemeMode) {
    var prompt by rememberSaveable { mutableStateOf("") }
    val emblemPicker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) vm.pickImage(uri, ThemeImageStore.Kind.EMBLEM)
    }
    val bgPicker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) vm.pickImage(uri, ThemeImageStore.Kind.BACKGROUND)
    }
    val request = PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
    val fromImage = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) vm.themeFromImage(uri)
    }
    GlassCard(highlight = vm.aiResult != null) {
        CardTitle("Search a theme")
        Hint("Type any movie, series, character, festival or idea. The app looks it up silently (Groq web search when your key allows it) and designs a brand-new theme. No images are downloaded.")
        OutlinedTextField(
            value = prompt, onValueChange = { prompt = it.take(80) },
            label = { Text("e.g. \"Bahubali Kattappa\"") }, singleLine = true,
            colors = arcFieldColors(), shape = Arc.tokens.shapeSmall, modifier = Modifier.fillMaxWidth()
        )
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            PROMPT_IDEAS.forEach { idea -> ArcChip(idea, selected = prompt == idea, onClick = { prompt = idea; vm.generate(idea) }) }
        }
        if (vm.aiBusy) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                CircularProgressIndicator(color = Arc.colors.primary, modifier = Modifier.size(24.dp))
                Text("Searching and designing your theme…", color = Arc.colors.onBackground)
            }
        } else {
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                ArcButton("Search theme", { vm.generate(prompt) }, enabled = prompt.isNotBlank(), compact = true)
                ArcButton("Theme from my image", { fromImage.launch(request) }, style = ArcButtonStyle.SECONDARY, compact = true)
            }
            Hint("Theme from my image: pick any picture, for example one you saved from the web. It becomes the background and the colours, fonts and pattern follow it.")
        }
        val r = vm.aiResult
        if (r != null) {
            ThemePreview(r, text, mode, height = 300.dp)
            Text(
                r.name + (if (r.mood.isNotBlank()) " · ${r.mood}" else ""),
                style = MaterialTheme.typography.titleMedium, color = Arc.colors.heading
            )
            val look = vm.aiLookup
            if (look != null) {
                if (look.description.isNotBlank()) Text(look.description, style = MaterialTheme.typography.bodyMedium, color = Arc.colors.onBackground)
                if (look.elements.isNotEmpty()) Hint("Found: " + look.elements.joinToString(", "))
                Hint("Pattern: ${look.pattern} · fonts: ${FontCatalog.displayName(r.headingFont ?: FontCatalog.SYSTEM)} / ${FontCatalog.displayName(r.bodyFont ?: FontCatalog.SYSTEM)}")
            }
            vm.aiNote?.let { Hint(it) }
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                ArcButton("Apply", vm::applyAi, compact = true)
                ArcButton("Tweak", vm::tweakAi, style = ArcButtonStyle.SECONDARY, compact = true)
                ArcButton("Regenerate", vm::regenerate, style = ArcButtonStyle.SECONDARY, compact = true, enabled = !vm.aiBusy)
                ArcButton("Save as my theme", vm::saveAi, style = ArcButtonStyle.SECONDARY, compact = true)
                ArcButton("Discard", vm::dismissAi, style = ArcButtonStyle.GHOST, compact = true)
            }
            Hint("Add my own image (from your gallery, stays on this phone):")
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                ArcButton(if (r.emblemImage != null) "Change emblem" else "Add emblem", { emblemPicker.launch(request) }, style = ArcButtonStyle.SECONDARY, compact = true)
                ArcButton(if (r.backgroundImage != null) "Change background" else "Add background", { bgPicker.launch(request) }, style = ArcButtonStyle.SECONDARY, compact = true)
            }
        }
    }
}

/** "Use my own image": emblem/shield/logo and background for this theme, with fit, crop and opacity. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ImagesTab(draft: ThemeSpec, vm: ThemeStudioViewModel) {
    val images = rememberThemeImages(draft)
    val emblemPicker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) vm.pickImage(uri, ThemeImageStore.Kind.EMBLEM)
    }
    val bgPicker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) vm.pickImage(uri, ThemeImageStore.Kind.BACKGROUND)
    }
    val request = PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
    val t = Arc.tokens
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        GlassCard {
            CardTitle("Emblem, shield or logo")
            Hint("Shown on the splash, the top bar and the coach when you haven't set an app logo. Use your own picture or design.")
            val e = images.emblem
            if (e != null) {
                Image(
                    e, contentDescription = "Your emblem", alpha = draft.emblemOpacity,
                    contentScale = if (draft.imageFit == ImageFit.FIT) ContentScale.Fit else ContentScale.Crop,
                    modifier = Modifier.size(96.dp).clip(CircleShape).border(1.dp, t.metalBrush, CircleShape)
                )
                LabeledSlider(
                    "Emblem opacity", draft.emblemOpacity, 0.1f..1f, "${(draft.emblemOpacity * 100).roundToInt()}%",
                    { v -> vm.update { it.copy(emblemOpacity = v) } }
                )
            } else {
                Hint(if (draft.emblemImage != null) "Loading…" else "None: the theme's original emblem is used.")
            }
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                ArcButton("Choose from gallery", { emblemPicker.launch(request) }, compact = true)
                if (draft.emblemImage != null) ArcButton("Remove", { vm.clearImage(ThemeImageStore.Kind.EMBLEM) }, style = ArcButtonStyle.SECONDARY, compact = true)
            }
        }
        GlassCard {
            CardTitle("Background")
            val b = images.background
            if (b != null) {
                Image(
                    b, contentDescription = "Your background", alpha = draft.backgroundOpacity,
                    contentScale = when (draft.imageFit) {
                        ImageFit.CROP -> ContentScale.Crop
                        ImageFit.FIT -> ContentScale.Fit
                        ImageFit.STRETCH -> ContentScale.FillBounds
                    },
                    alignment = when (draft.imageAlign) {
                        ImageAlign.TOP -> Alignment.TopCenter
                        ImageAlign.CENTER -> Alignment.Center
                        ImageAlign.BOTTOM -> Alignment.BottomCenter
                    },
                    modifier = Modifier.fillMaxWidth().height(180.dp).clip(t.shapeSmall).border(1.dp, t.glassBorder, t.shapeSmall)
                )
            } else {
                Hint(if (draft.backgroundImage != null) "Loading…" else "None: the theme's own pattern is used.")
            }
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                ArcButton("Choose from gallery", { bgPicker.launch(request) }, compact = true)
                if (draft.backgroundImage != null) ArcButton("Remove", { vm.clearImage(ThemeImageStore.Kind.BACKGROUND) }, style = ArcButtonStyle.SECONDARY, compact = true)
            }
            Text("Fit", style = MaterialTheme.typography.labelLarge, color = Arc.colors.heading)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                ImageFit.entries.forEach { f -> ArcChip(f.label, selected = draft.imageFit == f, onClick = { vm.update { it.copy(imageFit = f) } }) }
            }
            if (draft.imageFit == ImageFit.CROP) {
                Text("Crop: keep the", style = MaterialTheme.typography.labelLarge, color = Arc.colors.heading)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    ImageAlign.entries.forEach { a -> ArcChip(a.label, selected = draft.imageAlign == a, onClick = { vm.update { it.copy(imageAlign = a) } }) }
                }
            }
            LabeledSlider(
                "Background opacity", draft.backgroundOpacity, 0.05f..1f, "${(draft.backgroundOpacity * 100).roundToInt()}%",
                { v -> vm.update { it.copy(backgroundOpacity = v) } }
            )
        }
        Hint("Images are copied into ARC LIFE's private storage and included in theme exports and backups. ARC LIFE never bundles or downloads logos, posters or character images.")
    }
}
