package com.arclife.app.ui.settings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.arclife.app.BuildConfig
import com.arclife.app.ui.common.ArcTopBar
import com.arclife.app.ui.design.ArcScaffold
import com.arclife.app.ui.design.BrandLogo
import com.arclife.app.ui.design.CardTitle
import com.arclife.app.ui.design.GlassCard
import com.arclife.app.ui.design.Hint
import com.arclife.app.ui.design.arcClickable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import com.arclife.app.ui.design.LocalBranding
import com.arclife.app.ui.theme.Arc
import com.arclife.app.ui.theme.ArcFonts
import kotlinx.coroutines.launch

/** Version, privacy, artwork note and open-source licences. */
@Composable
fun AboutScreen(onBack: () -> Unit) {
    val brand = LocalBranding.current
    ArcScaffold(topBar = { ArcTopBar("About", onBack) }) { padding ->
        Column(
            Modifier
                .padding(padding)
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            GlassCard(highlight = true) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    BrandLogo(56.dp)
                    Spacer(Modifier.width(14.dp))
                    Column {
                        Text(brand.displayName, style = MaterialTheme.typography.headlineSmall)
                        VersionTapper()
                    }
                }
                Text("Life, fitness and routine tracker. Cloud-synced, works offline too. No ads, no analytics.")
            }
            GlassCard {
                CardTitle("Your privacy")
                Text("Your data is stored on this phone and synced to your own private cloud account (only you can read it). Cycle data stays on the phone unless you turn on Sync cycle data. ARC AI receives only what each feature says it sends.")
                Hint("General wellness guidance and estimates only, not medical advice.")
            }
            GlassCard {
                CardTitle("Artwork and themes")
                Text(
                    "Theme packs named after heroes are inspired by colour palettes, simple geometry and mood only. " +
                        "Every emblem, pattern and icon in ARC LIFE is original vector art drawn by the app. " +
                        "No Marvel logos, official shield artwork, film stills, posters or character art are used, " +
                        "and ARC LIFE is not affiliated with or endorsed by Marvel or Disney."
                )
                Hint("Pictures you choose as your logo stay on your phone and in your own backups.")
            }
            GlassCard {
                CardTitle("Fonts")
                ArcFonts.licences.forEach { (name, licence) ->
                    Column {
                        Text(name, style = MaterialTheme.typography.titleSmall, color = Arc.colors.heading)
                        Hint(licence)
                    }
                }
                FontLicences()
                Hint("Every bundled font is under the SIL Open Font License 1.1; tap one to read its OFL.txt. Full texts are also in licenses/fonts in the source repository. System fonts belong to your phone; fonts you import are yours.")
            }
            GlassCard {
                CardTitle("Built with")
                Hint("Kotlin, Jetpack Compose, Material 3, Room, DataStore and WorkManager (Apache License 2.0).")
            }
            Spacer(Modifier.height(24.dp).fillMaxWidth())
        }
    }
}

/** Bundled OFL fonts with their copyright line; tap to read the full OFL.txt from the app. */
@Composable
private fun FontLicences() {
    val context = androidx.compose.ui.platform.LocalContext.current
    var open by androidx.compose.runtime.remember { androidx.compose.runtime.mutableStateOf<String?>(null) }
    var text by androidx.compose.runtime.remember { androidx.compose.runtime.mutableStateOf("") }
    com.arclife.app.domain.FontCatalog.all.filter { it.licence != null && it.licence != "res" }.forEach { f ->
        Column(
            Modifier
                .fillMaxWidth()
                .arcClickable(onClick = {
                    if (open == f.id) open = null else {
                        open = f.id
                        text = try {
                            context.assets.open(f.licence!!).bufferedReader().use { it.readText() }
                        } catch (e: Exception) {
                            "Licence file could not be read: SIL Open Font License 1.1."
                        }
                    }
                }, corner = 8.dp, onClickLabel = "Read the licence for ${f.name}")
                .padding(vertical = 4.dp)
        ) {
            Text(f.name, style = MaterialTheme.typography.titleSmall, color = Arc.colors.heading)
            Hint(f.copyright.ifBlank { "SIL Open Font License 1.1" })
            if (open == f.id) Text(text, style = MaterialTheme.typography.bodySmall)
        }
    }
}

/** The version line. Seven taps unlock the hidden Developer AI settings (Settings > ARC AI). */
@Composable
private fun VersionTapper() {
    val context = androidx.compose.ui.platform.LocalContext.current
    val scope = androidx.compose.runtime.rememberCoroutineScope()
    var taps by androidx.compose.runtime.remember { androidx.compose.runtime.mutableIntStateOf(0) }
    var note by androidx.compose.runtime.remember { androidx.compose.runtime.mutableStateOf<String?>(null) }
    Column(
        Modifier.arcClickable(onClick = {
            taps++
            when {
                taps >= 7 -> {
                    val app = context.applicationContext as com.arclife.app.ArcLifeApp
                    scope.launch { app.container.aiSettings.setDevMode(true) }
                    note = "Developer AI settings are on (Settings > ARC AI)."
                    taps = 0
                }
                taps >= 4 -> note = "${7 - taps} more taps for developer settings."
            }
        }, corner = 8.dp, onClickLabel = "Version")
    ) {
        Hint("ARC LIFE ${BuildConfig.VERSION_NAME} (build ${BuildConfig.VERSION_CODE})")
        note?.let { Hint(it) }
    }
}
