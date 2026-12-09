package com.arclife.app.ui.settings

import android.os.Build
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Create
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.arclife.app.BuildConfig
import com.arclife.app.data.prefs.AppSettings
import com.arclife.app.domain.ThemeMode
import com.arclife.app.ui.AppViewModelProvider
import com.arclife.app.ui.common.ArcTopBar
import com.arclife.app.ui.common.BottomBarSpacer
import com.arclife.app.ui.common.ConfirmDialog
import com.arclife.app.ui.common.SmallNote
import com.arclife.app.ui.common.womensHealthAvailable
import com.arclife.app.ui.design.ArcButton
import com.arclife.app.ui.design.ArcButtonStyle
import com.arclife.app.ui.design.ArcChip
import com.arclife.app.ui.design.ArcScaffold
import com.arclife.app.ui.design.BrandLogo
import com.arclife.app.ui.design.GlassCard
import com.arclife.app.ui.design.Hint
import com.arclife.app.ui.design.LocalBranding
import com.arclife.app.ui.design.SectionHeader
import com.arclife.app.ui.design.SkeletonCard
import com.arclife.app.ui.design.arcClickable
import com.arclife.app.ui.theme.Arc
import com.arclife.app.ui.update.UpdateDialog

class SettingsActions(
    val openCycle: () -> Unit,
    val openBackup: () -> Unit,
    val openSecurity: () -> Unit,
    val openThemeStudio: () -> Unit,
    val openTextStyle: () -> Unit,
    val openBranding: () -> Unit,
    val openAbout: () -> Unit,
    val openAiSettings: () -> Unit,
    val openSounds: () -> Unit,
    val openPremium: () -> Unit = {}
)

@Composable
fun SettingsScreen(
    onBack: () -> Unit,
    actions: SettingsActions,
    vm: SettingsViewModel = viewModel(factory = AppViewModelProvider.Factory)
) {
    val profile by vm.profile.collectAsStateWithLifecycle()
    val settings by vm.settings.collectAsStateWithLifecycle()
    var confirmEnable by remember { mutableStateOf(false) }
    var confirmDisable by remember { mutableStateOf(false) }
    var confirmDelete by remember { mutableStateOf(false) }

    ArcScaffold(topBar = { ArcTopBar("Settings", onBack) }) { padding ->
        Column(
            Modifier
                .padding(padding)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            HeroCard()

            AccountGroup(showCycleOption = settings?.womensHealthEnabled == true && womensHealthAvailable(profile))

            BriefingGroup()

            SettingsGroup("ARC AI & alarms") {
                NavRow(Icons.Default.Star, "Premium", "Plans, prices and what you unlock", actions.openPremium)
                NavRow(Icons.Default.Settings, "ARC AI", "Built in: chat, food photos, theme search. No setup needed.", actions.openAiSettings)
                NavRow(Icons.Default.Notifications, "Alarm & notification sounds", "Built-in alarm tones, phone sounds, vibration, test reminder", actions.openSounds)
            }

            val s = settings
            if (s == null) {
                SkeletonCard(lines = 4)
            } else {
                AppearanceGroup(s, vm, actions)
            }

            SettingsGroup("Privacy & security") {
                NavRow(
                    icon = Icons.Default.Lock,
                    title = "App lock & privacy",
                    subtitle = "Protect ARC LIFE with a PIN and fingerprint/face, and hide it from the recent-apps screen.",
                    onClick = actions.openSecurity
                )
            }

            // Women's Health exists only for Female profiles (and stays off until switched on).
            if (s != null && womensHealthAvailable(profile)) {
                SettingsGroup("Women's health (private)") {
                    SwitchRow(
                        "Cycle tracking",
                        "Off by default. Stays on this phone unless you turn on Sync cycle data.",
                        s.womensHealthEnabled
                    ) { on -> if (on) confirmEnable = true else confirmDisable = true }
                    if (s.womensHealthEnabled) {
                        SwitchRow(
                            "Show cycle summary on Home",
                            "Anyone who sees your Home screen would see it.",
                            s.cycleOnHome
                        ) { vm.setCycleOnHome(it) }
                        NavRow(
                            icon = Icons.Default.Favorite,
                            title = "Open cycle tracker",
                            subtitle = "Periods, symptoms and estimates",
                            onClick = actions.openCycle
                        )
                    }
                    ArcButton(
                        "Delete all cycle data",
                        onClick = { confirmDelete = true },
                        style = ArcButtonStyle.DANGER,
                        icon = Icons.Default.Delete,
                        compact = true
                    )
                }
            }

            SettingsGroup("Your data") {
                NavRow(
                    icon = Icons.Default.Refresh,
                    title = "Backup & restore",
                    subtitle = "Back up, restore, or export your data as a spreadsheet.",
                    onClick = actions.openBackup
                )
            }

            if (s != null) UpdatesGroup(s, vm)

            SettingsGroup("About") {
                NavRow(
                    icon = Icons.Default.Info,
                    title = "About, artwork & licences",
                    subtitle = "ARC LIFE ${BuildConfig.VERSION_NAME} (build ${BuildConfig.VERSION_CODE})",
                    onClick = actions.openAbout
                )
                SmallNote("Cloud-synced, works offline too. No ads. Your data is private to your account.")
                SmallNote("General wellness guidance and estimates only — not medical advice.")
            }
            Spacer(Modifier.height(8.dp))
            BottomBarSpacer()
        }
    }

    if (confirmEnable) {
        ConfirmDialog(
            title = "Turn on cycle tracking?",
            text = "Period and symptom logs stay on this phone unless you turn on \"Sync cycle data\" in Account, and are never sent to ARC AI. " +
                "They are hidden from Home and left out of backups unless you choose otherwise.",
            confirmLabel = "Turn on",
            onConfirm = { vm.setWomensHealth(true); confirmEnable = false },
            onDismiss = { confirmEnable = false }
        )
    }
    if (confirmDisable) {
        ConfirmDialog(
            title = "Turn off cycle tracking?",
            text = "Your existing cycle data is kept but hidden. Use \"Delete all cycle data\" to remove it.",
            confirmLabel = "Turn off",
            onConfirm = { vm.setWomensHealth(false); confirmDisable = false },
            onDismiss = { confirmDisable = false }
        )
    }
    if (confirmDelete) {
        ConfirmDialog(
            title = "Delete all cycle data?",
            text = "Every period and daily cycle log will be permanently deleted from this phone.",
            confirmLabel = "Delete",
            onConfirm = { vm.deleteCycleData(); confirmDelete = false },
            onDismiss = { confirmDelete = false }
        )
    }
}

/** Brand hero: the logo with a halo, the app name and the version. */
@Composable
private fun HeroCard() {
    val t = Arc.tokens
    val branding = LocalBranding.current
    GlassCard(highlight = true) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(contentAlignment = Alignment.Center) {
                BrandLogo(size = 64.dp)
            }
            Spacer(Modifier.width(16.dp))
            Column(Modifier.weight(1f).semantics(mergeDescendants = true) { }) {
                Text(
                    branding.displayName,
                    style = MaterialTheme.typography.headlineSmall,
                    color = t.colors.heading,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                Hint("Version ${BuildConfig.VERSION_NAME} · cloud-synced, works offline too")
            }
        }
    }
}

/** A glass group with a small glowing section heading. */
@Composable
private fun SettingsGroup(title: String, content: @Composable ColumnScope.() -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        SectionHeader(title, Modifier.padding(start = 6.dp).semantics { heading() })
        GlassCard(contentPadding = 10.dp) { content() }
    }
}

/** Tappable row inside a group: tinted icon, title, subtitle and a chevron. */
@Composable
private fun NavRow(icon: ImageVector, title: String, subtitle: String?, onClick: () -> Unit) {
    val t = Arc.tokens
    val c = t.colors
    Row(
        Modifier
            .fillMaxWidth()
            .heightIn(min = 56.dp)
            .arcClickable(onClick = onClick, corner = t.cornerSmall, onClickLabel = "Open $title")
            .semantics(mergeDescendants = true) { }
            .padding(horizontal = 6.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            Modifier
                .size(40.dp)
                .clip(CircleShape)
                .background(c.primary.copy(alpha = 0.16f)),
            contentAlignment = Alignment.Center
        ) { Icon(icon, contentDescription = null, tint = c.primary, modifier = Modifier.size(22.dp)) }
        Spacer(Modifier.width(14.dp))
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.bodyLarge, color = c.heading)
            if (subtitle != null) Text(subtitle, style = MaterialTheme.typography.bodySmall, color = c.muted)
        }
        Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = null, tint = c.muted)
    }
}

@Composable
private fun UpdatesGroup(s: AppSettings, vm: SettingsViewModel) {
    val message by vm.updateMessage.collectAsStateWithLifecycle()
    val checking by vm.checking.collectAsStateWithLifecycle()
    val found by vm.found.collectAsStateWithLifecycle()
    SettingsGroup("Updates") {
        if (!vm.updatesConfigured) {
            SmallNote("Update checks are only available in builds made by GitHub Actions.")
        } else {
            SwitchRow(
                "Check for updates automatically",
                "Off by default. Once a day ARC LIFE asks GitHub for the latest release. No personal data is sent; GitHub sees your IP address.",
                s.updateChecksEnabled
            ) { vm.setUpdateChecks(it) }
            ArcButton(
                if (checking) "Checking…" else "Check now",
                onClick = vm::checkNow,
                style = ArcButtonStyle.SECONDARY,
                enabled = !checking,
                icon = Icons.Default.Refresh,
                compact = true
            )
            message?.let { Text(it, style = MaterialTheme.typography.bodyMedium) }
        }
    }
    found?.let { f ->
        UpdateDialog(f.manifest, f.required, onLater = vm::dismissFound, onSkip = vm::skipFound)
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun AppearanceGroup(s: AppSettings, vm: SettingsViewModel, actions: SettingsActions) {
    SettingsGroup("Appearance") {
        NavRow(Icons.Default.Star, "Movie themes & Theme Studio", "One tap applies a movie theme to the whole app", actions.openThemeStudio)
        NavRow(Icons.Default.Create, "Text & fonts", "Fonts, sizes and text colours", actions.openTextStyle)
        NavRow(Icons.Default.Edit, "App name & logo", "Make ARC LIFE your own", actions.openBranding)
        Column(Modifier.padding(horizontal = 6.dp, vertical = 4.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text("Light / dark", style = MaterialTheme.typography.bodyLarge, color = Arc.colors.heading)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                ThemeMode.entries.forEach { m ->
                    ArcChip(m.label, selected = s.themeMode == m, onClick = { vm.setThemeMode(m) })
                }
            }
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            SwitchRow(
                "Wallpaper colours (Material You)",
                "Replaces the theme's accent colours with colours from your wallpaper.",
                s.dynamicColor
            ) { vm.setDynamicColor(it) }
        }
    }
}

/** Switch row used across settings screens (the whole row toggles; themed by the design kit). */
@Composable
fun SwitchRow(title: String, subtitle: String?, checked: Boolean, onChange: (Boolean) -> Unit) {
    com.arclife.app.ui.design.ArcSwitchRow(title, subtitle, checked, onChange = onChange)
}
