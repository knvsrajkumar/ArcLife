package com.arclife.app.ui.security

import android.app.Activity
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Face
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.arclife.app.data.prefs.Biometrics
import com.arclife.app.data.prefs.UnlockResult
import com.arclife.app.domain.SecurityRules
import com.arclife.app.ui.design.ArcBackdrop
import com.arclife.app.ui.design.ArcButton
import com.arclife.app.ui.design.ArcButtonStyle
import com.arclife.app.ui.design.BrandLogo
import com.arclife.app.ui.design.Hint
import com.arclife.app.ui.design.LocalBranding
import com.arclife.app.ui.design.arcClickable
import com.arclife.app.ui.design.glow
import com.arclife.app.ui.theme.Arc
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

@Composable
fun LockScreen(vm: LockViewModel) {
    val context = LocalContext.current
    val activity = context as? Activity
    val security by vm.security.collectAsStateWithLifecycle()
    val scope = rememberCoroutineScope()
    var pin by remember { mutableStateOf("") }
    var message by remember { mutableStateOf<String?>(null) }
    var checking by remember { mutableStateOf(false) }
    var now by remember { mutableLongStateOf(System.currentTimeMillis()) }
    val t = Arc.tokens
    val c = t.colors
    val branding = LocalBranding.current

    val lockedUntil = security?.lockedUntil ?: 0L
    val waiting = lockedUntil > now
    val canBiometric = security?.biometricEnabled == true && activity != null && Biometrics.isAvailable(context)
    val inputEnabled = !waiting && !checking

    // Tick once a second while a lockout is running.
    LaunchedEffect(lockedUntil) {
        while (lockedUntil > System.currentTimeMillis()) {
            now = System.currentTimeMillis()
            delay(1000)
        }
        now = System.currentTimeMillis()
    }

    fun tryBiometric() {
        // On fallback the keypad below is already on screen, ready for the PIN.
        if (activity != null) Biometrics.authenticate(activity, onSuccess = vm::onBiometricSuccess, onFallback = {})
    }

    LaunchedEffect(canBiometric) {
        if (canBiometric) tryBiometric()
    }

    fun submit() {
        if (pin.length < SecurityRules.MIN_PIN || checking || waiting) return
        checking = true
        val entered = pin
        scope.launch {
            val result = vm.submitPin(entered)
            checking = false
            pin = ""
            message = when (result) {
                is UnlockResult.Success -> null
                is UnlockResult.Wrong -> "Wrong PIN. ${result.attemptsBeforeWait} attempt(s) before a short wait."
                is UnlockResult.LockedOut -> "Too many wrong attempts."
            }
        }
    }

    fun type(d: Char) {
        if (inputEnabled && pin.length < SecurityRules.MAX_PIN) pin += d
    }

    fun delete() {
        if (inputEnabled && pin.isNotEmpty()) pin = pin.dropLast(1)
    }

    // Opaque Surface: covers the app underneath and takes every touch.
    Surface(Modifier.fillMaxSize(), color = c.background, contentColor = c.onBackground) {
        Box(Modifier.fillMaxSize()) {
            ArcBackdrop()
            Column(
                Modifier
                    .fillMaxSize()
                    .safeDrawingPadding()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 24.dp, vertical = 24.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center
            ) {
                Box(
                    Modifier
                        .size(112.dp)
                        .glow(c.primary, t.glow, 56.dp, 18.dp)
                        .clip(CircleShape)
                        .border(1.5.dp, t.accentGradient, CircleShape),
                    contentAlignment = Alignment.Center
                ) { BrandLogo(size = 84.dp) }
                Spacer(Modifier.height(16.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Default.Lock, contentDescription = null, tint = c.primary, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.size(6.dp))
                    Text(
                        "${branding.displayName} is locked",
                        style = MaterialTheme.typography.headlineSmall,
                        color = c.heading,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.semantics { heading() }
                    )
                }
                Spacer(Modifier.height(6.dp))
                Hint("Enter your PIN", textAlign = TextAlign.Center)
                Spacer(Modifier.height(20.dp))

                PinDots(pin.length)

                Spacer(Modifier.height(12.dp))
                Box(Modifier.heightIn(min = 40.dp).semantics { liveRegion = LiveRegionMode.Polite }, contentAlignment = Alignment.Center) {
                    if (waiting) {
                        val secs = ((lockedUntil - now + 999) / 1000).coerceAtLeast(1)
                        Text("Try again in $secs s", color = c.danger, style = MaterialTheme.typography.bodyMedium, textAlign = TextAlign.Center)
                    } else if (checking) {
                        Hint("Checking…")
                    } else {
                        message?.let { Text(it, color = c.danger, style = MaterialTheme.typography.bodyMedium, textAlign = TextAlign.Center) }
                    }
                }
                Spacer(Modifier.height(8.dp))

                Keypad(
                    enabled = inputEnabled,
                    canSubmit = inputEnabled && pin.length >= SecurityRules.MIN_PIN,
                    onDigit = ::type,
                    onDelete = ::delete,
                    onSubmit = ::submit
                )

                if (canBiometric) {
                    Spacer(Modifier.height(16.dp))
                    ArcButton(
                        "Use fingerprint / face",
                        onClick = { tryBiometric() },
                        style = ArcButtonStyle.SECONDARY,
                        icon = Icons.Default.Face,
                        modifier = Modifier.widthIn(min = 220.dp)
                    )
                }
                Spacer(Modifier.height(24.dp))
                Hint(
                    "Forgot your PIN? The only way back in is Android Settings → Apps → ARC LIFE → Clear storage, " +
                        "which deletes all ARC LIFE data. Restore from a backup afterwards.",
                    textAlign = TextAlign.Center,
                    modifier = Modifier.widthIn(max = 420.dp)
                )
            }
        }
    }
}

/** Glowing dots: one per digit entered (at least the minimum PIN length is shown). */
@Composable
private fun PinDots(count: Int) {
    val t = Arc.tokens
    val c = t.colors
    val slots = maxOf(SecurityRules.MIN_PIN, count)
    val desc = if (count == 1) "1 digit entered" else "$count digits entered"
    Row(
        Modifier
            .heightIn(min = 28.dp)
            .semantics { contentDescription = desc; liveRegion = LiveRegionMode.Polite },
        horizontalArrangement = Arrangement.spacedBy(14.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        repeat(slots) { i ->
            val filled = i < count
            val scale by animateFloatAsState(if (filled) 1f else 0.75f, tween(t.duration(160)), label = "dot")
            Box(
                Modifier
                    .size(16.dp)
                    .graphicsLayer { scaleX = scale; scaleY = scale }
                    .then(if (filled) Modifier.glow(c.accent, t.glow, 8.dp, 10.dp) else Modifier)
                    .clip(CircleShape)
                    .then(if (filled) Modifier.background(t.primaryGradient) else Modifier)
                    .border(1.5.dp, if (filled) c.accent else c.muted, CircleShape)
            )
        }
    }
}

@Composable
private fun Keypad(
    enabled: Boolean,
    canSubmit: Boolean,
    onDigit: (Char) -> Unit,
    onDelete: () -> Unit,
    onSubmit: () -> Unit
) {
    val rows = listOf("123", "456", "789")
    Column(
        Modifier.widthIn(max = 320.dp).fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        rows.forEach { r ->
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
                r.forEach { d -> DigitKey(d, enabled) { onDigit(d) } }
            }
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
            IconKey(Icons.AutoMirrored.Filled.ArrowBack, "Delete", enabled, highlight = false, onClick = onDelete)
            DigitKey('0', enabled) { onDigit('0') }
            IconKey(Icons.Default.Check, "Unlock", canSubmit, highlight = true, onClick = onSubmit)
        }
    }
}

@Composable
private fun DigitKey(digit: Char, enabled: Boolean, onClick: () -> Unit) {
    val t = Arc.tokens
    Box(
        Modifier
            .size(72.dp)
            .arcClickable(onClick = onClick, corner = 36.dp, enabled = enabled)
            .background(t.glassFillHigh)
            .border(1.dp, t.glassBorder, CircleShape)
            .clearAndSetSemantics { contentDescription = digit.toString() },
        contentAlignment = Alignment.Center
    ) {
        Text(digit.toString(), style = MaterialTheme.typography.headlineSmall, color = t.colors.heading)
    }
}

@Composable
private fun IconKey(icon: ImageVector, label: String, enabled: Boolean, highlight: Boolean, onClick: () -> Unit) {
    val t = Arc.tokens
    val c = t.colors
    val active = highlight && enabled
    Box(
        Modifier
            .size(72.dp)
            .then(if (active) Modifier.glow(c.primary, t.glow * 0.8f, 36.dp, 10.dp) else Modifier)
            .arcClickable(onClick = onClick, corner = 36.dp, enabled = enabled, onClickLabel = label)
            .then(if (active) Modifier.background(t.primaryGradient) else Modifier)
            .graphicsLayer { alpha = if (enabled) 1f else 0.45f },
        contentAlignment = Alignment.Center
    ) {
        Icon(icon, contentDescription = label, tint = if (active) c.onPrimary else c.onBackground)
    }
}
