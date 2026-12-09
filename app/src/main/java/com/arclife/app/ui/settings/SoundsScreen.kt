package com.arclife.app.ui.settings

import android.app.Activity
import android.content.Intent
import android.media.Ringtone
import android.media.RingtoneManager
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import androidx.core.content.IntentCompat
import com.arclife.app.data.alarm.Notifier
import com.arclife.app.data.alarm.SoundSettings
import com.arclife.app.domain.BuiltInTone
import com.arclife.app.domain.SoundChoice
import com.arclife.app.domain.SoundRules
import com.arclife.app.ui.common.ArcTopBar
import com.arclife.app.ui.design.ArcButton
import com.arclife.app.ui.design.ArcButtonStyle
import com.arclife.app.ui.design.ArcScaffold
import com.arclife.app.ui.design.ArcSwitchRow
import com.arclife.app.ui.design.CardTitle
import com.arclife.app.ui.design.GlassCard
import com.arclife.app.ui.design.Hint
import com.arclife.app.ui.design.arcClickable
import com.arclife.app.ui.design.rememberSnackbar
import com.arclife.app.ui.theme.Arc

/** Settings > Alarm & notification sounds: built-in tones, phone sounds, silent, vibration, test. */
@Composable
fun SoundsScreen(onBack: () -> Unit) {
    val context = LocalContext.current
    var choice by remember { mutableStateOf(SoundSettings.choice(context)) }
    var vibrate by remember { mutableStateOf(SoundSettings.vibrate(context)) }
    var playing by remember { mutableStateOf<Ringtone?>(null) }
    var notice by remember { mutableStateOf<String?>(null) }
    val snackbar = rememberSnackbar()
    LaunchedEffect(notice) {
        notice?.let { snackbar.showSnackbar(it); notice = null }
    }
    DisposableEffect(Unit) { onDispose { playing?.stop() } }

    fun select(c: SoundChoice) {
        choice = c
        SoundSettings.save(context, c, vibrate)
    }

    fun preview(c: SoundChoice) {
        playing?.stop()
        val uri = SoundSettings.uri(context, c) ?: return
        playing = try {
            RingtoneManager.getRingtone(context, uri)?.also { it.play() }
        } catch (e: Exception) {
            notice = "Can't play that sound on this phone."
            null
        }
    }

    val picker = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
        if (result.resultCode == Activity.RESULT_OK) {
            val uri = result.data?.let { IntentCompat.getParcelableExtra(it, RingtoneManager.EXTRA_RINGTONE_PICKED_URI, Uri::class.java) }
            if (uri == null) {
                select(SoundChoice.Silent)
            } else {
                val title = try { RingtoneManager.getRingtone(context, uri)?.getTitle(context) } catch (e: Exception) { null } ?: "Phone sound"
                select(SoundChoice.Phone(uri.toString(), title))
            }
        }
    }

    ArcScaffold(topBar = { ArcTopBar("Alarm & notification sounds", onBack) }, snackbarHost = snackbar) { padding ->
        LazyColumn(
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = padding.calculateTopPadding() + 4.dp, bottom = padding.calculateBottomPadding() + 32.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                GlassCard(highlight = true) {
                    CardTitle("Now playing for reminders")
                    Text(SoundRules.label(choice), style = MaterialTheme.typography.titleMedium, color = Arc.colors.heading)
                    Hint("Reminders and event alerts ring at your phone's alarm volume.")
                }
            }
            item {
                GlassCard {
                    CardTitle("Built-in alarm tones")
                    BuiltInTone.entries.forEach { tone ->
                        val c = SoundChoice.BuiltIn(tone)
                        SoundRow(tone.label, selected = choice == c, onSelect = { select(c); preview(c) })
                    }
                }
            }
            item {
                GlassCard {
                    CardTitle("Other sounds")
                    SoundRow("Phone's default notification sound", selected = choice == SoundChoice.PhoneDefault, onSelect = { select(SoundChoice.PhoneDefault); preview(SoundChoice.PhoneDefault) })
                    (choice as? SoundChoice.Phone)?.let { p -> SoundRow(p.title, selected = true, onSelect = { preview(p) }) }
                    SoundRow("Silent", selected = choice == SoundChoice.Silent, onSelect = { playing?.stop(); select(SoundChoice.Silent) })
                    ArcButton("Choose from phone sounds…", {
                        val intent = Intent(RingtoneManager.ACTION_RINGTONE_PICKER).apply {
                            putExtra(RingtoneManager.EXTRA_RINGTONE_TYPE, RingtoneManager.TYPE_ALL)
                            putExtra(RingtoneManager.EXTRA_RINGTONE_TITLE, "Reminder sound")
                            putExtra(RingtoneManager.EXTRA_RINGTONE_SHOW_SILENT, true)
                            putExtra(RingtoneManager.EXTRA_RINGTONE_SHOW_DEFAULT, true)
                            putExtra(RingtoneManager.EXTRA_RINGTONE_EXISTING_URI, SoundSettings.uri(context, choice))
                        }
                        try {
                            picker.launch(intent)
                        } catch (e: Exception) {
                            notice = "This phone has no sound picker."
                        }
                    }, style = ArcButtonStyle.SECONDARY, compact = true)
                }
            }
            item {
                GlassCard {
                    ArcSwitchRow("Vibrate", "Vibrate with every reminder.", vibrate) { on ->
                        vibrate = on
                        SoundSettings.save(context, choice, on)
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        ArcButton("Play", { preview(choice) }, style = ArcButtonStyle.SECONDARY, compact = true, enabled = choice != SoundChoice.Silent)
                        ArcButton("Stop", { playing?.stop() }, style = ArcButtonStyle.GHOST, compact = true)
                        ArcButton("Send a test reminder", {
                            if (Notifier.canPost(context)) {
                                Notifier.show(context, 4242, "Test reminder", "This is how your reminders sound and look.")
                            } else {
                                notice = "Notifications are off for this app. Turn them on in Android settings."
                            }
                        }, compact = true)
                    }
                }
            }
        }
    }
}

@Composable
private fun SoundRow(label: String, selected: Boolean, onSelect: () -> Unit) {
    val t = Arc.tokens
    Row(
        Modifier
            .fillMaxWidth()
            .heightIn(min = 52.dp)
            .arcClickable(onClick = onSelect, corner = t.cornerSmall, role = Role.RadioButton, onClickLabel = "Use $label")
            .padding(horizontal = 4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        RadioButton(selected = selected, onClick = null)
        Spacer(Modifier.width(10.dp))
        Column(Modifier.weight(1f)) {
            Text(label, style = MaterialTheme.typography.bodyLarge)
        }
    }
}
