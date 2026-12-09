package com.arclife.app.ui.security

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.arclife.app.data.prefs.Biometrics
import com.arclife.app.domain.LockTimeout
import com.arclife.app.domain.SecurityRules
import com.arclife.app.ui.AppViewModelProvider
import com.arclife.app.ui.common.ArcTopBar
import com.arclife.app.ui.common.ChoiceDropdown
import com.arclife.app.ui.common.InfoCard
import com.arclife.app.ui.common.SmallNote
import com.arclife.app.ui.common.arcFieldColors
import com.arclife.app.ui.design.ArcButton
import com.arclife.app.ui.design.ArcButtonStyle
import com.arclife.app.ui.design.ArcScaffold
import com.arclife.app.ui.design.GlassCard
import com.arclife.app.ui.design.Hint
import com.arclife.app.ui.design.SkeletonCard
import com.arclife.app.ui.design.glow
import com.arclife.app.ui.settings.SwitchRow
import com.arclife.app.ui.theme.Arc

private enum class PinFlow { NONE, SET_NEW, CHECK_FOR_CHANGE, CHECK_FOR_REMOVE }

@Composable
fun SecurityScreen(onBack: () -> Unit, vm: SecurityViewModel = viewModel(factory = AppViewModelProvider.Factory)) {
    val context = LocalContext.current
    val security by vm.security.collectAsStateWithLifecycle()
    var flow by remember { mutableStateOf(PinFlow.NONE) }
    val biometricAvailable = remember { Biometrics.isAvailable(context) }

    ArcScaffold(topBar = { ArcTopBar("App lock & privacy", onBack) }) { padding ->
        Column(
            Modifier
                .padding(padding)
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            val s = security
            if (s == null) {
                SkeletonCard(lines = 3)
            } else {
                LockStatusHero(on = s.lockEnabled)
                if (!s.lockEnabled) {
                    InfoCard("Set up app lock") {
                        Text("Protect ARC LIFE with a PIN (and fingerprint or face if your phone supports it).")
                        ArcButton("Set a PIN", onClick = { flow = PinFlow.SET_NEW }, icon = Icons.Default.Lock, modifier = Modifier.fillMaxWidth())
                    }
                } else {
                    InfoCard("Lock options") {
                        ChoiceDropdown("Lock again", s.timeout.label, LockTimeout.entries.toList(), { it.label }, { vm.setTimeout(it) })
                        if (biometricAvailable) {
                            SwitchRow("Unlock with fingerprint / face", "Your PIN still works as a backup.", s.biometricEnabled) {
                                vm.setBiometric(it)
                            }
                        } else {
                            SmallNote("Fingerprint/face unlock needs Android 10+ and a fingerprint or face set up in Android settings.")
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            ArcButton(
                                "Change PIN",
                                onClick = { flow = PinFlow.CHECK_FOR_CHANGE },
                                style = ArcButtonStyle.SECONDARY,
                                icon = Icons.Default.Edit,
                                compact = true,
                                modifier = Modifier.weight(1f)
                            )
                            ArcButton(
                                "Turn off app lock",
                                onClick = { flow = PinFlow.CHECK_FOR_REMOVE },
                                style = ArcButtonStyle.DANGER,
                                compact = true,
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                }
                InfoCard("Privacy") {
                    SwitchRow(
                        "Hide content in recent apps",
                        "Also blocks screenshots and screen recording of ARC LIFE.",
                        s.secureWindow
                    ) { vm.setSecureWindow(it) }
                }
            }
            GlassCard {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Default.Warning, contentDescription = null, tint = Arc.colors.warning)
                    Spacer(Modifier.width(10.dp))
                    Text("If you forget your PIN", style = MaterialTheme.typography.titleMedium, color = Arc.colors.heading)
                }
                Text(
                    "There is no PIN recovery (the PIN never leaves this phone). You would have to clear " +
                        "ARC LIFE's storage in Android settings, which deletes the data on this phone; sign in again to download your cloud copy."
                )
            }
            Spacer(Modifier.height(24.dp))
        }
    }

    when (flow) {
        PinFlow.SET_NEW -> NewPinDialog(
            onDismiss = { flow = PinFlow.NONE },
            onSave = { pin, confirm, done -> vm.setNewPin(pin, confirm, done) },
            onSaved = { flow = PinFlow.NONE }
        )
        PinFlow.CHECK_FOR_CHANGE -> CurrentPinDialog(
            title = "Enter your current PIN",
            onDismiss = { flow = PinFlow.NONE },
            onCheck = { pin, done -> vm.checkPin(pin, done) },
            onOk = { flow = PinFlow.SET_NEW }
        )
        PinFlow.CHECK_FOR_REMOVE -> CurrentPinDialog(
            title = "Enter your PIN to turn off the lock",
            onDismiss = { flow = PinFlow.NONE },
            onCheck = { pin, done -> vm.checkPin(pin, done) },
            onOk = {
                vm.removePin()
                flow = PinFlow.NONE
            }
        )
        PinFlow.NONE -> Unit
    }
}

/** Status hero: a glowing shield-like lock badge that reads "on" or "off". */
@Composable
private fun LockStatusHero(on: Boolean) {
    val t = Arc.tokens
    val c = t.colors
    val tint = if (on) c.success else c.muted
    GlassCard(highlight = on, modifier = Modifier.semantics(mergeDescendants = true) { }) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                Modifier
                    .size(56.dp)
                    .then(if (on) Modifier.glow(tint, t.glow, 28.dp, 12.dp) else Modifier)
                    .clip(CircleShape)
                    .background(tint.copy(alpha = 0.18f)),
                contentAlignment = Alignment.Center
            ) { Icon(Icons.Default.Lock, contentDescription = null, tint = tint, modifier = Modifier.size(28.dp)) }
            Spacer(Modifier.width(16.dp))
            Column(Modifier.weight(1f)) {
                Text(
                    if (on) "App lock is on" else "App lock is off",
                    style = MaterialTheme.typography.titleLarge,
                    color = c.heading
                )
                Hint(if (on) "A PIN is needed to open ARC LIFE." else "Anyone with your phone can open ARC LIFE.")
            }
        }
    }
}

@Composable
private fun PinField(label: String, value: String, onChange: (String) -> Unit) {
    OutlinedTextField(
        value = value,
        onValueChange = { v -> if (v.length <= SecurityRules.MAX_PIN && v.all { it.isDigit() }) onChange(v) },
        label = { Text(label) },
        singleLine = true,
        shape = Arc.tokens.shapeSmall,
        colors = arcFieldColors(),
        visualTransformation = PasswordVisualTransformation(),
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword)
    )
}

@Composable
private fun NewPinDialog(
    onDismiss: () -> Unit,
    onSave: (String, String, (String?) -> Unit) -> Unit,
    onSaved: () -> Unit
) {
    var pin by remember { mutableStateOf("") }
    var confirm by remember { mutableStateOf("") }
    var error by remember { mutableStateOf<String?>(null) }
    var saving by remember { mutableStateOf(false) }
    val t = Arc.tokens
    AlertDialog(
        onDismissRequest = onDismiss,
        shape = t.shape,
        containerColor = t.colors.surfaceHigh,
        titleContentColor = t.colors.heading,
        textContentColor = t.colors.onBackground,
        title = { Text("Set a PIN") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("${SecurityRules.MIN_PIN}–${SecurityRules.MAX_PIN} digits. Avoid easy PINs like 1234 or your birthday.")
                PinField("New PIN", pin) { pin = it; error = null }
                PinField("Repeat PIN", confirm) { confirm = it; error = null }
                error?.let { Text(it, color = t.colors.danger) }
            }
        },
        confirmButton = {
            TextButton(enabled = !saving, onClick = {
                saving = true
                onSave(pin, confirm) { problem ->
                    saving = false
                    if (problem == null) onSaved() else error = problem
                }
            }) { Text(if (saving) "Saving…" else "Save", color = t.colors.primary) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel", color = t.colors.muted) } }
    )
}

@Composable
private fun CurrentPinDialog(
    title: String,
    onDismiss: () -> Unit,
    onCheck: (String, (String?) -> Unit) -> Unit,
    onOk: () -> Unit
) {
    var pin by remember { mutableStateOf("") }
    var error by remember { mutableStateOf<String?>(null) }
    var checking by remember { mutableStateOf(false) }
    val t = Arc.tokens
    val canContinue = !checking && pin.length >= SecurityRules.MIN_PIN
    AlertDialog(
        onDismissRequest = onDismiss,
        shape = t.shape,
        containerColor = t.colors.surfaceHigh,
        titleContentColor = t.colors.heading,
        textContentColor = t.colors.onBackground,
        title = { Text(title) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                PinField("Current PIN", pin) { pin = it; error = null }
                error?.let { Text(it, color = t.colors.danger) }
            }
        },
        confirmButton = {
            TextButton(enabled = canContinue, onClick = {
                checking = true
                onCheck(pin) { problem ->
                    checking = false
                    if (problem == null) onOk() else error = problem
                }
            }) { Text("Continue", color = if (canContinue) t.colors.primary else t.colors.muted) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel", color = t.colors.muted) } }
    )
}
