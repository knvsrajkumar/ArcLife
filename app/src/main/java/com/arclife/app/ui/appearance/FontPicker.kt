package com.arclife.app.ui.appearance

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.draw.clip
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.arclife.app.domain.FontCatalog
import com.arclife.app.domain.FontCategory
import com.arclife.app.domain.FontDef
import com.arclife.app.ui.common.arcFieldColors
import com.arclife.app.ui.design.ArcButton
import com.arclife.app.ui.design.ArcButtonStyle
import com.arclife.app.ui.design.ArcChip
import com.arclife.app.ui.design.GlassCard
import com.arclife.app.ui.design.Hint
import com.arclife.app.ui.design.arcClickable
import com.arclife.app.ui.theme.Arc
import com.arclife.app.ui.theme.ArcFonts

private const val PREVIEW_TEXT = "The quick brown fox · ARC LIFE 2026 · नमस्ते · வணக்கம் · నమస్తే"

private sealed interface FontFilter {
    data object All : FontFilter
    data object Favourites : FontFilter
    data object Recent : FontFilter
    data class Category(val c: FontCategory) : FontFilter
}

/**
 * Full-screen, searchable font picker. Every row is drawn in its own typeface (loaded lazily
 * as it scrolls into view), with category chips, favourites, recently used, a live preview
 * of the highlighted font and "My fonts" import.
 */
@Composable
fun FontPickerDialog(
    title: String,
    selected: String,
    vm: TextStyleViewModel,
    favourites: Set<String>,
    recent: List<String>,
    onPick: (String) -> Unit,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    var query by remember { mutableStateOf("") }
    var filter by remember { mutableStateOf<FontFilter>(FontFilter.All) }
    var highlighted by remember { mutableStateOf(selected) }
    var webFont by remember { mutableStateOf("") }
    val added = vm.lastAddedFont
    LaunchedEffect(added) { if (added != null) { highlighted = added; webFont = "" } }
    val importer = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) vm.importFont(uri)
    }
    val myFonts = vm.myFonts
    val source: List<FontDef> = remember(filter, favourites, recent, myFonts) {
        val everything = FontCatalog.all + myFonts.map { FontDef(it, FontCatalog.displayName(it), FontCategory.MINE) }
        when (val f = filter) {
            FontFilter.All -> everything
            FontFilter.Favourites -> everything.filter { it.id in favourites }
            FontFilter.Recent -> recent.mapNotNull { id -> everything.firstOrNull { it.id == id } }
            is FontFilter.Category -> everything.filter { it.category == f.c }
        }
    }
    // Typing is debounced (200 ms) and filtered off the main thread.
    LaunchedEffect(query, source) { vm.searchFonts(query, source) }
    val shown = vm.fontResults ?: source
    val t = Arc.tokens

    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Column(
            Modifier.fillMaxWidth(0.94f).fillMaxHeight(0.6f).clip(RoundedCornerShape(24.dp)).background(t.colors.background).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(title, style = MaterialTheme.typography.titleLarge, color = t.colors.heading, modifier = Modifier.weight(1f))
                Box(
                    Modifier.size(48.dp).arcClickable(onClick = onDismiss, corner = 24.dp, onClickLabel = "Close"),
                    contentAlignment = Alignment.Center
                ) { Icon(Icons.Default.Close, contentDescription = "Close", tint = t.colors.onBackground) }
            }
            GlassCard(highlight = true) {
                Text(FontCatalog.displayName(highlighted), style = MaterialTheme.typography.labelLarge, color = t.colors.primary)
                Text(PREVIEW_TEXT, fontFamily = ArcFonts.family(highlighted, context), style = MaterialTheme.typography.titleLarge, color = t.colors.heading)
                Text("Body text looks like this in a longer sentence.", fontFamily = ArcFonts.family(highlighted, context), style = MaterialTheme.typography.bodyLarge)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    ArcButton("Use this font", { onPick(highlighted) }, compact = true)
                    ArcButton("Cancel", onDismiss, style = ArcButtonStyle.GHOST, compact = true)
                }
            }
            OutlinedTextField(
                value = query, onValueChange = { query = it.take(40) },
                label = { Text("Search fonts, styles or scripts (e.g. \"tamil\")") }, singleLine = true,
                colors = arcFieldColors(), shape = t.shapeSmall, modifier = Modifier.fillMaxWidth()
            )
            val chips: List<Pair<String, FontFilter>> = listOf("All" to FontFilter.All, "★ Favourites" to FontFilter.Favourites, "Recent" to FontFilter.Recent) +
                FontCategory.entries.map { it.label to FontFilter.Category(it) }
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(chips, key = { it.first }) { (label, f) -> ArcChip(label, selected = filter == f, onClick = { filter = f }) }
            }
            // Fonts from the web: a Google Fonts name or a direct .ttf/.otf link.
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = webFont, onValueChange = { webFont = it.take(300) },
                    label = { Text("Font from the web: name or .ttf link") }, singleLine = true,
                    colors = arcFieldColors(), shape = t.shapeSmall, modifier = Modifier.weight(1f)
                )
                ArcButton(
                    if (vm.downloadingFont) "Getting…" else "Get",
                    { vm.downloadFont(webFont) },
                    enabled = webFont.isNotBlank() && !vm.downloadingFont, compact = true
                )
            }
            if (filter == FontFilter.Category(FontCategory.MINE)) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    ArcButton("Import font (.ttf / .otf)", { importer.launch(arrayOf("font/ttf", "font/otf", "font/*", "application/x-font-ttf", "application/octet-stream")) }, compact = true)
                }
                Hint("Imported fonts stay on this phone. Only import fonts you have the right to use.")
            }
            vm.fontMessage?.let { Hint(it) }
            Text("${shown.size} fonts", style = MaterialTheme.typography.labelMedium, color = t.colors.muted)
            LazyColumn(Modifier.weight(1f), contentPadding = PaddingValues(bottom = 24.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                items(shown, key = { it.id }) { def ->
                    FontRow(
                        def = def,
                        isSelected = def.id == highlighted,
                        isFavourite = def.id in favourites,
                        onClick = { highlighted = def.id },
                        onFavourite = { vm.toggleFavourite(def.id) },
                        onDelete = if (def.category == FontCategory.MINE) ({ vm.deleteFont(def.id) }) else null
                    )
                }
                if (shown.isEmpty()) item { Hint(if (filter == FontFilter.Favourites) "Tap ☆ on a font to add it to favourites." else "No fonts match.") }
            }
        }
    }
}

@Composable
private fun FontRow(
    def: FontDef,
    isSelected: Boolean,
    isFavourite: Boolean,
    onClick: () -> Unit,
    onFavourite: () -> Unit,
    onDelete: (() -> Unit)?
) {
    val t = Arc.tokens
    val context = LocalContext.current
    val family = remember(def.id) { ArcFonts.family(def.id, context) }
    Row(
        Modifier
            .fillMaxWidth()
            .heightIn(min = 56.dp)
            .arcClickable(onClick = onClick, corner = t.cornerSmall, onClickLabel = "Preview ${def.name}")
            .background(if (isSelected) t.glassFillHigh else t.glassFill)
            .padding(horizontal = 12.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(Modifier.weight(1f)) {
            Text(
                def.name, fontFamily = family, style = MaterialTheme.typography.titleMedium,
                color = if (isSelected) t.colors.primary else t.colors.heading, maxLines = 1, overflow = TextOverflow.Ellipsis
            )
            Text("${def.category.label} · ${def.scripts}", style = MaterialTheme.typography.bodySmall, color = t.colors.muted, maxLines = 1)
        }
        if (onDelete != null) {
            Box(Modifier.size(44.dp).arcClickable(onClick = onDelete, corner = 22.dp, onClickLabel = "Remove ${def.name}"), contentAlignment = Alignment.Center) {
                Icon(Icons.Default.Delete, contentDescription = "Remove ${def.name}", tint = t.colors.muted)
            }
        }
        Box(
            Modifier.size(44.dp).arcClickable(onClick = onFavourite, corner = 22.dp, onClickLabel = if (isFavourite) "Remove from favourites" else "Add to favourites"),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                Icons.Filled.Star,
                contentDescription = if (isFavourite) "Favourite" else "Not a favourite",
                tint = if (isFavourite) t.colors.warning else t.colors.muted
            )
        }
    }
}
