package com.arclife.app.ui.appearance

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.arclife.app.data.repo.SavedTheme
import com.arclife.app.domain.CornerStyle
import com.arclife.app.domain.Emblem
import com.arclife.app.domain.GradientStyle
import com.arclife.app.domain.ParticleStyle
import com.arclife.app.domain.ModePref
import com.arclife.app.domain.Motif
import com.arclife.app.domain.TextSpec
import com.arclife.app.domain.ThemeMode
import com.arclife.app.domain.ThemePacks
import com.arclife.app.domain.ThemeSpec
import com.arclife.app.ui.AppViewModelProvider
import com.arclife.app.ui.common.ArcTopBar
import com.arclife.app.ui.design.ArcButton
import com.arclife.app.ui.design.ArcButtonStyle
import com.arclife.app.ui.design.ArcChip
import com.arclife.app.ui.design.ArcScaffold
import com.arclife.app.ui.design.ArcSwitchRow
import com.arclife.app.ui.design.CardTitle
import com.arclife.app.ui.design.ColorPickerDialog
import com.arclife.app.ui.design.ColorRow
import com.arclife.app.ui.design.GlassCard
import com.arclife.app.ui.design.Hint
import com.arclife.app.ui.design.LabeledSlider
import com.arclife.app.ui.design.SectionHeader
import com.arclife.app.ui.design.rememberSnackbar
import com.arclife.app.ui.theme.Arc
import kotlin.math.roundToInt

/** Which colour token the picker is editing. */
private enum class ColorTarget(val label: String, val get: (ThemeSpec) -> Long, val set: (ThemeSpec, Long) -> ThemeSpec) {
    PRIMARY("Primary", { it.primary }, { s, c -> s.copy(primary = c) }),
    SECONDARY("Secondary", { it.secondary }, { s, c -> s.copy(secondary = c) }),
    ACCENT("Glow / accent", { it.accent }, { s, c -> s.copy(accent = c) }),
    STEEL("Steel / metal", { it.steel }, { s, c -> s.copy(steel = c) }),
    BG_DARK("Dark background", { it.bgDark }, { s, c -> s.copy(bgDark = c) }),
    BG_LIGHT("Light background", { it.bgLight }, { s, c -> s.copy(bgLight = c) })
}

private val TABS = listOf("Colours", "Effects", "Shape & motion", "My images", "Saved", "File")
private const val SAVED_TAB = 4

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ThemeStudioScreen(onBack: () -> Unit, onPremium: () -> Unit = {}, vm: ThemeStudioViewModel = viewModel(factory = AppViewModelProvider.Factory)) {
    val active by vm.active.collectAsStateWithLifecycle()
    val saved by vm.saved.collectAsStateWithLifecycle()
    val appSettings by vm.appSettings.collectAsStateWithLifecycle()
    val mode = appSettings?.themeMode ?: ThemeMode.SYSTEM
    val premiumState by (androidx.compose.ui.platform.LocalContext.current.applicationContext as com.arclife.app.ArcLifeApp).container.premiumRepository.state.collectAsStateWithLifecycle()
    val text = active?.text ?: TextSpec()
    val draft = vm.draft
    var tab by rememberSaveable { mutableIntStateOf(0) }
    var picking by remember { mutableStateOf<ColorTarget?>(null) }
    var savingDialog by remember { mutableStateOf(false) }
    var renaming by remember { mutableStateOf<SavedTheme?>(null) }
    var deleting by remember { mutableStateOf<SavedTheme?>(null) }
    val snackbar = rememberSnackbar()
    val msg = vm.message
    LaunchedEffect(msg) {
        if (msg != null) {
            snackbar.showSnackbar(msg)
            vm.clearMessage()
        }
    }
    val exportLauncher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("text/plain")) { uri ->
        if (uri != null) vm.exportTo(uri)
    }
    val importLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) vm.importFrom(uri)
    }
    val isActive = active?.theme == draft

    ArcScaffold(
        topBar = { ArcTopBar("Theme Studio", onBack) },
        snackbarHost = snackbar,
        bottomBar = {
            Row(
                Modifier
                    .fillMaxWidth()
                    .background(Arc.tokens.glassFillHigh)
                    .navigationBarsPadding()
                    .padding(horizontal = 16.dp, vertical = 10.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                ArcButton("Reset", vm::resetToPack, style = ArcButtonStyle.GHOST, compact = true)
                ArcButton("Save…", { savingDialog = true }, style = ArcButtonStyle.SECONDARY, compact = true, modifier = Modifier.weight(1f))
                ArcButton(if (isActive) "Applied" else "Apply", vm::apply, enabled = !isActive, compact = true, modifier = Modifier.weight(1f))
            }
        }
    ) { padding ->
        LazyColumn(
            contentPadding = PaddingValues(
                start = 16.dp, end = 16.dp,
                top = padding.calculateTopPadding() + 4.dp,
                bottom = padding.calculateBottomPadding() + 24.dp
            ),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item { SectionHeader("Movie themes") }
            item { Hint("Tap a theme to apply it to the whole app.") }
            item {
                FlowRow(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    ThemePacks.movies.forEach { pack ->
                        androidx.compose.foundation.layout.Box {
                            PackTile(pack, selected = draft.packId == pack.packId && draft == pack, mode = mode) {
                                if (com.arclife.app.domain.CharacterPacks.isLocked(pack.packId, premiumState.premium)) onPremium() else vm.pickPack(pack)
                            }
                            if (com.arclife.app.domain.CharacterPacks.isLocked(pack.packId, premiumState.premium)) {
                                com.arclife.app.ui.premium.LockBadge(Modifier.align(Alignment.TopEnd).padding(6.dp))
                            }
                        }
                    }
                }
            }
            item { AiThemeCard(vm, text, mode) }
            item { ThemePreview(draft, text, mode) }
            item {
                Column {
                    Text(draft.name, style = MaterialTheme.typography.titleLarge, color = Arc.colors.heading)
                    Hint(
                        (if (isActive) "Your current theme. " else "Preview only until you tap Apply. ") +
                            "Based on ${ThemePacks.byId(draft.packId)?.name ?: "a custom theme"}."
                    )
                }
            }
            item { SectionHeader("Festive & other themes") }
            item {
                LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    items(ThemePacks.others, key = { it.packId }) { pack ->
                        androidx.compose.foundation.layout.Box {
                            PackTile(pack, selected = draft.packId == pack.packId && draft == pack, mode = mode) {
                                if (com.arclife.app.domain.CharacterPacks.isLocked(pack.packId, premiumState.premium)) onPremium() else vm.pickPack(pack)
                            }
                            if (com.arclife.app.domain.CharacterPacks.isLocked(pack.packId, premiumState.premium)) {
                                com.arclife.app.ui.premium.LockBadge(Modifier.align(Alignment.TopEnd).padding(6.dp))
                            }
                        }
                    }
                }
            }
            item {
                Hint(
                    "Packs are inspired by colour palettes and moods only. All artwork is original; " +
                        "no official logos, shields or characters are used."
                )
            }
            item {
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    TABS.forEachIndexed { i, label ->
                        ArcChip(if (i == SAVED_TAB) "$label (${saved.size})" else label, selected = tab == i, onClick = { tab = i })
                    }
                }
            }
            when (tab) {
                0 -> item { ColoursTab(draft, onPick = { picking = it }, onUpdate = vm::update) }
                1 -> item { EffectsTab(draft, vm::update) }
                2 -> item { ShapeMotionTab(draft, vm::update) }
                3 -> item { ImagesTab(draft, vm) }
                SAVED_TAB -> {
                    if (saved.isEmpty()) {
                        item {
                            GlassCard {
                                CardTitle("No saved themes yet")
                                Hint("Tweak a pack, then tap Save… to keep it here. You can save as many as you like.")
                            }
                        }
                    } else {
                        items(saved, key = { it.id }) { s ->
                            SavedThemeCard(
                                s, isActive = active?.activeSavedId == s.id && active?.theme == s.spec, editing = vm.editingId == s.id,
                                onApply = { vm.applySaved(s) }, onEdit = { vm.edit(s) },
                                onRename = { renaming = s }, onDelete = { deleting = s }
                            )
                        }
                    }
                }
                else -> item {
                    GlassCard {
                        CardTitle("Theme files")
                        Hint("Share a theme with another phone, or keep a copy. A theme file holds colours, effects, fonts and your own theme images, never personal data.")
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            ArcButton("Export this theme", { exportLauncher.launch(vm.fileName()) }, style = ArcButtonStyle.SECONDARY, compact = true)
                            ArcButton("Import…", { importLauncher.launch(arrayOf("text/plain", "application/octet-stream", "*/*")) }, style = ArcButtonStyle.SECONDARY, compact = true)
                        }
                    }
                }
            }
        }
    }

    picking?.let { target ->
        ColorPickerDialog(
            title = target.label,
            initial = target.get(draft),
            presets = ThemePacks.all.flatMap { listOf(it.primary, it.secondary, it.accent) }.distinct(),
            onPick = { c ->
                vm.update { target.set(it, c) }
                picking = null
            },
            onDismiss = { picking = null }
        )
    }
    if (savingDialog) {
        NameDialog(
            title = "Save theme",
            initial = if (vm.editingId != null) draft.name else draft.name + " (mine)",
            confirm = "Save as new",
            secondary = if (vm.editingId != null) "Update \"${draft.name}\"" else null,
            onSecondary = { vm.updateSaved(); savingDialog = false },
            onConfirm = { vm.saveAsNew(it); savingDialog = false },
            onDismiss = { savingDialog = false }
        )
    }
    renaming?.let { s ->
        NameDialog("Rename theme", s.name, "Rename", null, {}, { vm.rename(s, it); renaming = null }, { renaming = null })
    }
    deleting?.let { s ->
        AlertDialog(
            onDismissRequest = { deleting = null },
            title = { Text("Delete \"${s.name}\"?") },
            text = { Text("This saved theme will be removed. Your current look doesn't change.") },
            confirmButton = { TextButton(onClick = { vm.delete(s); deleting = null }) { Text("Delete") } },
            dismissButton = { TextButton(onClick = { deleting = null }) { Text("Cancel") } }
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ColoursTab(draft: ThemeSpec, onPick: (ColorTarget) -> Unit, onUpdate: ((ThemeSpec) -> ThemeSpec) -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
    GlassCard {
        CardTitle("Colours")
        ColorTarget.entries.forEach { target -> ColorRow(target.label, target.get(draft)) { onPick(target) } }
        Hint("Text and button colours are checked and adjusted automatically so everything stays readable.")
    }
    GlassCard {
        CardTitle("Light or dark")
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            ModePref.entries.forEach { m ->
                ArcChip(m.label, selected = draft.mode == m, onClick = { onUpdate { it.copy(mode = m) } })
            }
        }
        ArcSwitchRow("Pure black when dark", "Saves power on OLED screens.", draft.pureBlack) { on -> onUpdate { it.copy(pureBlack = on) } }
    }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun EffectsTab(draft: ThemeSpec, onUpdate: ((ThemeSpec) -> ThemeSpec) -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
    GlassCard {
        CardTitle("Glow & glass")
        LabeledSlider("Glow", draft.glow, 0f..1f, pct(draft.glow), { v -> onUpdate { it.copy(glow = v) } })
        LabeledSlider("Glass (see-through cards)", draft.glass, 0f..1f, pct(draft.glass), { v -> onUpdate { it.copy(glass = v) } })
        LabeledSlider("Blur / softness of background lights", draft.blur, 0f..1f, pct(draft.blur), { v -> onUpdate { it.copy(blur = v) } })
        ArcSwitchRow("Animated background", "Slowly moving gradient and motif.", draft.animatedBackground) { on -> onUpdate { it.copy(animatedBackground = on) } }
    }
    GlassCard {
        CardTitle("Gradient")
        Hint("How buttons, rings and the background are shaded.")
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            GradientStyle.entries.forEach { g -> ArcChip(g.label, selected = draft.gradient == g, onClick = { onUpdate { it.copy(gradient = g) } }) }
        }
    }
    GlassCard {
        CardTitle("Seasonal particles")
        ArcSwitchRow("Show particles", "Off by default. Drawn at most 30 times a second; off when animations are off.", draft.particles) { on -> onUpdate { it.copy(particles = on) } }
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            ParticleStyle.entries.forEach { ps -> ArcChip(ps.label, selected = draft.particleStyle == ps, onClick = { onUpdate { it.copy(particleStyle = ps) } }) }
        }
    }
    GlassCard {
        CardTitle("Background motif")
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Motif.entries.forEach { m -> ArcChip(m.label, selected = draft.motif == m, onClick = { onUpdate { it.copy(motif = m) } }) }
        }
    }
    GlassCard {
        CardTitle("Emblem")
        Hint("Shown on the splash screen and as the logo when you haven't chosen your own picture.")
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Emblem.entries.forEach { e -> ArcChip(e.label, selected = draft.emblem == e, onClick = { onUpdate { it.copy(emblem = e) } }) }
        }
    }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ShapeMotionTab(draft: ThemeSpec, onUpdate: ((ThemeSpec) -> ThemeSpec) -> Unit) {
    val reduce = Arc.tokens.reduceMotion
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
    GlassCard {
        CardTitle("Shape")
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            CornerStyle.entries.forEach { cs -> ArcChip(cs.label, selected = draft.cornerStyle == cs, onClick = { onUpdate { it.copy(cornerStyle = cs) } }) }
        }
        LabeledSlider("Corner size", draft.cornerDp.toFloat(), 0f..36f, "${draft.cornerDp} dp", { v -> onUpdate { it.copy(cornerDp = v.roundToInt()) } }, steps = 35)
        LabeledSlider("Elevation", draft.elevationDp.toFloat(), 0f..16f, "${draft.elevationDp} dp", { v -> onUpdate { it.copy(elevationDp = v.roundToInt()) } }, steps = 15)
        LabeledSlider("Spacing", draft.spacing, 0.8f..1.3f, pct(draft.spacing), { v -> onUpdate { it.copy(spacing = v) } })
    }
    GlassCard {
        CardTitle("Motion")
        LabeledSlider(
            "Animation speed", draft.motion, 0f..2f,
            if (draft.motion < 0.05f) "Off" else "${"%.1f".format(draft.motion)}×",
            { v -> onUpdate { it.copy(motion = if (v < 0.05f) 0f else v) } }
        )
        if (reduce) Hint("Your phone's \"Remove animations\" setting is on, so ARC LIFE stays still whatever this says.")
        else Hint("0 turns all decorative animation off.")
    }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun SavedThemeCard(
    s: SavedTheme,
    isActive: Boolean,
    editing: Boolean,
    onApply: () -> Unit,
    onEdit: () -> Unit,
    onRename: () -> Unit,
    onDelete: () -> Unit
) {
    GlassCard(highlight = isActive) {
        CardTitle(s.name) {
            if (isActive) Text("ACTIVE", style = MaterialTheme.typography.labelMedium, color = Arc.colors.success)
            else if (editing) Text("EDITING", style = MaterialTheme.typography.labelMedium, color = Arc.colors.accent)
        }
        Hint("Based on ${ThemePacks.byId(s.spec.packId)?.name ?: "a custom theme"} · ${s.spec.motif.label}")
        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            ArcButton("Apply", onApply, compact = true, enabled = !isActive)
            ArcButton("Edit", onEdit, style = ArcButtonStyle.SECONDARY, compact = true)
            ArcButton("Rename", onRename, style = ArcButtonStyle.GHOST, compact = true)
            ArcButton("Delete", onDelete, style = ArcButtonStyle.GHOST, compact = true)
        }
    }
}

/** Name entry dialog with an optional second action. */
@Composable
fun NameDialog(
    title: String,
    initial: String,
    confirm: String,
    secondary: String?,
    onSecondary: () -> Unit,
    onConfirm: (String) -> Unit,
    onDismiss: () -> Unit
) {
    var name by remember { mutableStateOf(initial.take(32)) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = name, onValueChange = { name = it.take(32) }, singleLine = true,
                    label = { Text("Name") }, modifier = Modifier.fillMaxWidth()
                )
                if (secondary != null) {
                    TextButton(onClick = onSecondary) { Text(secondary) }
                }
            }
        },
        confirmButton = { TextButton(onClick = { onConfirm(name) }, enabled = name.isNotBlank()) { Text(confirm) } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}

private fun pct(v: Float) = "${(v * 100).roundToInt()}%"
