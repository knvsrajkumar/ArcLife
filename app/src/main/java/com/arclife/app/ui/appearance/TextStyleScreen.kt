package com.arclife.app.ui.appearance

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.arclife.app.domain.FontCatalog
import com.arclife.app.domain.TextSpec
import com.arclife.app.domain.ThemePacks
import com.arclife.app.ui.AppViewModelProvider
import com.arclife.app.ui.common.ArcTopBar
import com.arclife.app.ui.design.ArcButton
import com.arclife.app.ui.design.ArcButtonStyle
import com.arclife.app.ui.design.ArcScaffold
import com.arclife.app.ui.design.CardTitle
import com.arclife.app.ui.design.ColorPickerDialog
import com.arclife.app.ui.design.ColorRow
import com.arclife.app.ui.design.GlassCard
import com.arclife.app.ui.design.Hint
import com.arclife.app.ui.design.LabeledSlider
import com.arclife.app.ui.design.arcClickable
import com.arclife.app.ui.theme.Arc
import com.arclife.app.ui.theme.ArcFonts
import com.arclife.app.ui.theme.ArcThemeFromSpec
import kotlin.math.roundToInt

private enum class TextColorTarget { BODY, HEADING }

/** Font family, size, weight, spacing, line height and text colours, applied app-wide. */
@Composable
fun TextStyleScreen(
    onBack: () -> Unit,
    vm: TextStyleViewModel = viewModel(factory = AppViewModelProvider.Factory),
    studio: ThemeStudioViewModel = viewModel(factory = AppViewModelProvider.Factory)
) {
    val active by studio.active.collectAsStateWithLifecycle()
    val settings by studio.appSettings.collectAsStateWithLifecycle()
    val theme = active?.theme ?: ThemePacks.default
    val d = vm.draft
    var picking by remember { mutableStateOf<TextColorTarget?>(null) }
    var fontTarget by remember { mutableStateOf<Boolean?>(null) } // true = heading, false = body
    val fontPrefs by vm.fontPrefs.collectAsStateWithLifecycle()

    ArcScaffold(topBar = { ArcTopBar("Text & fonts", onBack) }) { padding ->
        LazyColumn(
            contentPadding = PaddingValues(
                start = 16.dp, end = 16.dp,
                top = padding.calculateTopPadding() + 4.dp, bottom = padding.calculateBottomPadding() + 32.dp
            ),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                // Live preview with the draft text settings (the whole app updates when you let go).
                ArcThemeFromSpec(theme, d, settings?.themeMode ?: com.arclife.app.domain.ThemeMode.SYSTEM) {
                    GlassCard(highlight = true) {
                        Text("Good morning", style = MaterialTheme.typography.headlineSmall)
                        Text("Today's plan", style = MaterialTheme.typography.titleMedium, color = Arc.colors.heading)
                        Text(
                            "Gym at 6:00 AM, college 9 to 4, study 7 to 9. You're 68% of the way to your water goal.",
                            style = MaterialTheme.typography.bodyLarge
                        )
                        Text("Small print looks like this.", style = MaterialTheme.typography.bodySmall, color = Arc.colors.muted)
                    }
                }
            }
            item { Hint("Changes apply to the whole app as soon as you let go of a control. Your phone's own font size still applies on top.") }
            item { PresetCard(d, vm) }
            item {
                GlassCard {
                    CardTitle("Fonts")
                    FontButton("Body font", d.bodyFont) { fontTarget = false }
                    FontButton("Heading font", d.headingFont) { fontTarget = true }
                    Hint("${FontCatalog.all.size} fonts: futuristic, display, comic, condensed, Indian scripts and more, plus your own in My fonts. Quick picks:")
                    FontChips(d.headingFont) { f -> vm.pickFont(true, f) }
                }
            }
            item {
                GlassCard {
                    CardTitle("Size & spacing")
                    LabeledSlider("Text size", d.scale, TextSpec.MIN_SCALE..TextSpec.MAX_SCALE, "${(d.scale * 100).roundToInt()}%",
                        { v -> vm.preview { it.copy(scale = v) } }, onCommit = vm::commit)
                    LabeledSlider("Weight", d.weight.toFloat(), 300f..700f, weightName(d.weight),
                        { v -> vm.preview { it.copy(weight = v.roundToInt()) } }, steps = 3, onCommit = vm::commit)
                    LabeledSlider("Letter spacing", d.letterSpacing, -0.02f..0.12f, "%.2f em".format(d.letterSpacing),
                        { v -> vm.preview { it.copy(letterSpacing = v) } }, onCommit = vm::commit)
                    LabeledSlider("Line height", d.lineHeight, 0.9f..1.6f, "%.2f×".format(d.lineHeight),
                        { v -> vm.preview { it.copy(lineHeight = v) } }, onCommit = vm::commit)
                }
            }
            item {
                GlassCard {
                    CardTitle("Text colours")
                    ColorRow("Body text" + if (d.textColor == null) " (automatic)" else "", d.textColor ?: Arc.colors.onBackground.toArgbLong()) {
                        picking = TextColorTarget.BODY
                    }
                    ColorRow("Headings" + if (d.headingColor == null) " (automatic)" else "", d.headingColor ?: Arc.colors.heading.toArgbLong()) {
                        picking = TextColorTarget.HEADING
                    }
                    Hint("If a colour would be hard to read on your theme, ARC LIFE adjusts it until it meets accessibility contrast.")
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        ArcButton("Automatic colours", { vm.change { it.copy(textColor = null, headingColor = null) } }, style = ArcButtonStyle.SECONDARY, compact = true)
                    }
                }
            }
            item { ArcButton("Reset all text settings", vm::reset, style = ArcButtonStyle.GHOST) }
        }
    }

    fontTarget?.let { heading ->
        FontPickerDialog(
            title = if (heading) "Heading font" else "Body font",
            selected = if (heading) d.headingFont else d.bodyFont,
            vm = vm,
            favourites = fontPrefs.favourites,
            recent = fontPrefs.recent,
            onPick = { id -> vm.pickFont(heading, id); fontTarget = null },
            onDismiss = { fontTarget = null; vm.clearFontMessage() }
        )
    }
    picking?.let { target ->
        ColorPickerDialog(
            title = if (target == TextColorTarget.BODY) "Body text colour" else "Heading colour",
            initial = (if (target == TextColorTarget.BODY) d.textColor else d.headingColor) ?: 0xFFFFFFFF,
            presets = listOf(0xFFFFFFFF, 0xFFE8EDF5, 0xFFFFE9A8, 0xFFCFE3FF, 0xFF0E1220, 0xFF1B2A4A, 0xFF4A1020),
            onPick = { c ->
                vm.change { if (target == TextColorTarget.BODY) it.copy(textColor = c) else it.copy(headingColor = c) }
                picking = null
            },
            onDismiss = { picking = null }
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun FontChips(selected: String, onPick: (String) -> Unit) {
    val t = Arc.tokens
    val context = androidx.compose.ui.platform.LocalContext.current
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        FontCatalog.builtIn.forEach { def ->
            val f = def.id
            val isSel = f == selected
            Column(
                Modifier
                    .arcClickable(onClick = { onPick(f) }, corner = t.cornerSmall, role = Role.RadioButton, onClickLabel = "Use ${def.name}")
                    .then(
                        if (isSel) Modifier.background(t.primaryGradient) else Modifier.background(t.glassFillHigh)
                    )
            ) {
                Text(
                    def.name,
                    fontFamily = ArcFonts.family(f, context),
                    style = MaterialTheme.typography.bodyLarge,
                    color = if (isSel) t.colors.onPrimary else t.colors.onBackground,
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp)
                )
            }
        }
    }
}

private fun weightName(w: Int) = when {
    w <= 300 -> "Light"
    w <= 400 -> "Regular"
    w <= 500 -> "Medium"
    w <= 600 -> "Semi-bold"
    else -> "Bold"
}

private fun androidx.compose.ui.graphics.Color.toArgbLong(): Long = toArgb().toLong() and 0xFFFFFFFFL

/** Shows the current font, drawn in that font; opens the picker. */
@Composable
private fun FontButton(label: String, id: String, onClick: () -> Unit) {
    val t = Arc.tokens
    val context = androidx.compose.ui.platform.LocalContext.current
    Column(
        Modifier
            .fillMaxWidth()
            .arcClickable(onClick = onClick, corner = t.cornerSmall, onClickLabel = "Choose $label")
            .background(t.glassFillHigh)
            .padding(horizontal = 14.dp, vertical = 10.dp)
    ) {
        Text(label, style = MaterialTheme.typography.labelMedium, color = t.colors.muted)
        Text(FontCatalog.displayName(id), fontFamily = ArcFonts.family(id, context), style = MaterialTheme.typography.titleLarge, color = t.colors.heading)
    }
}

/** Text-style presets: tap one to preview it live at the top, then Apply (or Undo). */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun PresetCard(d: TextSpec, vm: TextStyleViewModel) {
    val t = Arc.tokens
    val context = androidx.compose.ui.platform.LocalContext.current
    var previewing by remember { mutableStateOf<com.arclife.app.domain.TextPreset?>(null) }
    var before by remember { mutableStateOf<TextSpec?>(null) }
    GlassCard {
        CardTitle("Text styles")
        Hint("Each style sets a font pairing, size, weight, letter spacing and line height. Tap to preview, then Apply.")
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            com.arclife.app.domain.TextPreset.entries.forEach { p ->
                val isSel = previewing == p
                Text(
                    p.label,
                    fontFamily = ArcFonts.family(p.headingFont, context),
                    style = MaterialTheme.typography.bodyLarge,
                    color = if (isSel) t.colors.onPrimary else t.colors.onBackground,
                    modifier = Modifier
                        .arcClickable(onClick = {
                            if (before == null) before = d
                            previewing = p
                            vm.preview { cur -> p.applyTo(before ?: cur) }
                        }, corner = t.cornerSmall, role = Role.RadioButton, onClickLabel = "Preview ${p.label}")
                        .background(if (isSel) t.primaryGradient else androidx.compose.ui.graphics.SolidColor(t.glassFillHigh))
                        .padding(horizontal = 14.dp, vertical = 10.dp)
                )
            }
        }
        val p = previewing
        if (p != null) {
            Hint("Previewing ${p.label}: ${FontCatalog.displayName(p.headingFont)} + ${FontCatalog.displayName(p.bodyFont)}. The preview card above shows it live.")
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                ArcButton("Apply ${p.label}", {
                    vm.commit()
                    previewing = null
                    before = null
                }, compact = true)
                ArcButton("Undo", {
                    before?.let { b -> vm.preview { b } }
                    vm.commit()
                    previewing = null
                    before = null
                }, style = ArcButtonStyle.GHOST, compact = true)
            }
        }
    }
}
