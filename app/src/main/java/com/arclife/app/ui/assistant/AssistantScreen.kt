package com.arclife.app.ui.assistant

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.arclife.app.data.repo.CardState
import com.arclife.app.domain.TextSpec
import com.arclife.app.domain.ThemeMode
import com.arclife.app.ui.AppViewModelProvider
import com.arclife.app.ui.appearance.ThemePreview
import com.arclife.app.ui.common.ArcTopBar
import com.arclife.app.ui.common.ConfirmDialog
import com.arclife.app.ui.common.arcFieldColors
import com.arclife.app.ui.design.ArcButton
import com.arclife.app.ui.design.ArcButtonStyle
import com.arclife.app.ui.design.ArcChip
import com.arclife.app.ui.design.ArcScaffold
import com.arclife.app.ui.design.BrandLogo
import com.arclife.app.ui.design.Hint
import com.arclife.app.ui.design.LocalBranding
import com.arclife.app.ui.design.arcClickable
import com.arclife.app.ui.design.glow
import com.arclife.app.ui.theme.Arc
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter

class AssistantNav(
    val analytics: () -> Unit,
    val timetable: () -> Unit,
    val branding: () -> Unit,
    val themeStudio: () -> Unit,
    val aiSettings: () -> Unit,
    val foodScan: () -> Unit = {},
    val premium: () -> Unit = {}
)

/** Full-screen coach chat: bubbles, typing indicator, timestamps, quick replies and action cards. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AssistantScreen(
    onBack: () -> Unit,
    navTo: AssistantNav,
    vm: AssistantViewModel = viewModel(factory = AppViewModelProvider.Factory)
) {
    val messages by vm.messages.collectAsStateWithLifecycle()
    val ai by vm.aiSettings.collectAsStateWithLifecycle()
    val t = Arc.tokens
    val c = t.colors
    val brand = LocalBranding.current.displayName
    var input by rememberSaveable { mutableStateOf("") }
    var confirmClear by remember { mutableStateOf(false) }
    val listState = rememberLazyListState()
    val exportLauncher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri ->
        if (uri != null) vm.exportTo(uri)
    }

    LaunchedEffect(Unit) {
        vm.nav.collect { n ->
            when (n) {
                ChatNav.Analytics -> navTo.analytics()
                ChatNav.Timetable -> navTo.timetable()
                ChatNav.Branding -> navTo.branding()
                ChatNav.ThemeStudio -> navTo.themeStudio()
                ChatNav.AiSettings -> navTo.aiSettings()
                ChatNav.FoodScan -> navTo.foodScan()
                ChatNav.Premium -> navTo.premium()
                is ChatNav.Export -> exportLauncher.launch(n.fileName)
            }
        }
    }
    val draft = vm.draft
    LaunchedEffect(draft) {
        if (draft != null) {
            input = draft
            vm.consumeDraft()
        }
    }
    LaunchedEffect(messages.size, vm.busy) {
        if (messages.isNotEmpty()) listState.animateScrollToItem(messages.size + if (vm.busy) 1 else 0)
    }

    ArcScaffold(
        topBar = {
            ArcTopBar("ARC · $brand", onBack) {
                Box(Modifier.size(48.dp).arcClickable(onClick = navTo.aiSettings, corner = 24.dp, onClickLabel = "ARC AI settings"), contentAlignment = Alignment.Center) {
                    Icon(Icons.Default.Settings, contentDescription = "ARC AI settings")
                }
                Box(Modifier.size(48.dp).arcClickable(onClick = { confirmClear = true }, corner = 24.dp, onClickLabel = "Clear chat"), contentAlignment = Alignment.Center) {
                    Icon(Icons.Default.Delete, contentDescription = "Clear chat")
                }
            }
        },
        bottomBar = {
            Column(Modifier.background(t.glassFillHigh).navigationBarsPadding().imePadding()) {
                val last = messages.lastOrNull()
                val chips = if (last == null) ARC_START else if (!last.fromUser && !vm.busy) last.options else emptyList()
                if (chips.isNotEmpty()) {
                    FlowRow(
                        Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 6.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        chips.forEach { o ->
                            ArcChip(o, selected = false, onClick = {
                                if (o == "Open AI settings") navTo.aiSettings() else if (o == SEE_PREMIUM) navTo.premium()
                                else if (o == "Open Text & fonts" || o == "Open timetable" || o == "Open analytics") {
                                    when (o) { "Open timetable" -> navTo.timetable(); "Open analytics" -> navTo.analytics(); else -> navTo.themeStudio() }
                                } else vm.send(o)
                            })
                        }
                    }
                }
                Row(Modifier.fillMaxWidth().padding(start = 12.dp, end = 8.dp, bottom = 8.dp, top = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                    OutlinedTextField(
                        value = input,
                        onValueChange = { input = it },
                        placeholder = { Text("Ask or tell me what to do…") },
                        shape = RoundedCornerShape(26.dp),
                        colors = arcFieldColors(),
                        maxLines = 4,
                        modifier = Modifier.weight(1f).semantics { contentDescription = "Message" }
                    )
                    Spacer(Modifier.width(8.dp))
                    val canSend = input.isNotBlank() && !vm.busy
                    Box(
                        Modifier
                            .size(52.dp)
                            .then(if (canSend) Modifier.glow(c.primary, t.glow, 26.dp, 10.dp) else Modifier)
                            .alpha(if (canSend) 1f else 0.5f)
                            .arcClickable(onClick = { vm.send(input); input = "" }, corner = 26.dp, enabled = canSend, onClickLabel = "Send")
                            .background(t.primaryGradient),
                        contentAlignment = Alignment.Center
                    ) { Icon(Icons.AutoMirrored.Filled.Send, contentDescription = "Send", tint = c.onPrimary) }
                }
                Hint(
                    "ARC: quick commands work offline; open questions use ARC AI. Wellness guidance only, not medical advice.",
                    Modifier.fillMaxWidth().padding(bottom = 6.dp), textAlign = TextAlign.Center
                )
            }
        }
    ) { padding ->
        LazyColumn(
            state = listState,
            contentPadding = PaddingValues(start = 12.dp, end = 12.dp, top = padding.calculateTopPadding() + 8.dp, bottom = padding.calculateBottomPadding() + 12.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            items(messages, key = { it.id }) { m ->
                if (m.fromUser) UserBubble(m) else AssistantBubble(m, vm)
            }
            if (vm.busy) item(key = "typing") { TypingIndicator() }
        }
    }

    if (confirmClear) {
        ConfirmDialog("Clear this chat?", "Messages are deleted from this phone. Your logs, plan and theme are not affected.", "Clear",
            onConfirm = { vm.clearHistory(); confirmClear = false }, onDismiss = { confirmClear = false })
    }
}

private val TIME = DateTimeFormatter.ofPattern("h:mm a")

private fun stamp(ms: Long): String = Instant.ofEpochMilli(ms).atZone(ZoneId.systemDefault()).format(TIME)

@Composable
private fun UserBubble(m: ChatMessage) {
    val t = Arc.tokens
    val c = t.colors
    Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.End) {
        Text(
            m.text, color = c.onPrimary, style = MaterialTheme.typography.bodyLarge,
            modifier = Modifier
                .widthIn(max = 300.dp)
                .glow(c.primary, t.glow * 0.35f, 20.dp, 8.dp)
                .clip(RoundedCornerShape(20.dp, 20.dp, 6.dp, 20.dp))
                .background(t.primaryGradient)
                .padding(horizontal = 14.dp, vertical = 10.dp)
                .semantics { contentDescription = "You said: ${m.text}" }
        )
        Hint(stamp(m.createdAt), Modifier.padding(top = 2.dp, end = 4.dp))
    }
}

@Composable
private fun AssistantBubble(m: ChatMessage, vm: AssistantViewModel) {
    val t = Arc.tokens
    val c = t.colors
    val brand = LocalBranding.current.displayName
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.Bottom) {
        BrandLogo(28.dp)
        Spacer(Modifier.width(8.dp))
        Column(Modifier.weight(1f), horizontalAlignment = Alignment.Start) {
            Text(
                rememberReveal(m, vm), style = MaterialTheme.typography.bodyLarge,
                modifier = Modifier
                    .widthIn(max = 320.dp)
                    .clip(RoundedCornerShape(20.dp, 20.dp, 20.dp, 6.dp))
                    .background(t.glassFillHigh)
                    .border(1.dp, t.glassBorder, RoundedCornerShape(20.dp, 20.dp, 20.dp, 6.dp))
                    .padding(horizontal = 14.dp, vertical = 10.dp)
                    .semantics { contentDescription = "ARC said: ${m.text}" }
            )
            if (m.hasCard) ActionCard(m, vm)
            Hint((if (m.online) "ARC AI · " else "ARC · ") + stamp(m.createdAt), Modifier.padding(top = 2.dp, start = 4.dp))
        }
    }
}

/** Preview card with Apply / Edit (Tweak) / Regenerate / Cancel; shows its state afterwards. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ActionCard(m: ChatMessage, vm: AssistantViewModel) {
    val t = Arc.tokens
    val c = t.colors
    val pending = m.cardState == CardState.PENDING
    val theme = m.themeSpec
    Column(
        Modifier
            .fillMaxWidth()
            .padding(top = 8.dp)
            .then(if (pending) Modifier.glow(c.accent, t.glow * 0.6f, t.corner) else Modifier)
            .clip(t.shape)
            .background(t.glassFill)
            .border(1.dp, if (pending) t.accentGradient else t.glassBorder, t.shape)
            .alpha(if (m.cardState == CardState.CANCELLED) 0.6f else 1f)
            .padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(m.cardTitle.orEmpty(), style = MaterialTheme.typography.titleMedium, color = c.heading, modifier = Modifier.weight(1f))
            val tag = when (m.cardState) { CardState.APPLIED -> "APPLIED" to c.success; CardState.CANCELLED -> "CANCELLED" to c.muted; else -> "PREVIEW" to c.accent }
            Text(tag.first, style = MaterialTheme.typography.labelMedium, color = tag.second)
        }
        if (theme != null) ThemePreview(theme, TextSpec(), ThemeMode.SYSTEM, height = 300.dp)
        m.cardBody?.let { Text(it, style = MaterialTheme.typography.bodyMedium) }
        if (pending) {
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                ArcButton("Apply", { vm.apply(m.id) }, compact = true, enabled = !vm.busy)
                ArcButton(if (theme != null) "Tweak" else "Edit", { vm.edit(m.id) }, style = ArcButtonStyle.SECONDARY, compact = true, enabled = !vm.busy)
                ArcButton("Regenerate", { vm.regenerate(m.id) }, style = ArcButtonStyle.SECONDARY, compact = true, enabled = !vm.busy)
                ArcButton("Cancel", { vm.cancel(m.id) }, style = ArcButtonStyle.GHOST, compact = true, enabled = !vm.busy)
            }
        }
    }
}

@Composable
private fun TypingIndicator() {
    val t = Arc.tokens
    val c = t.colors
    val phase: State<Float> = if (t.animate) {
        rememberInfiniteTransition(label = "typing").animateFloat(0f, 1f, infiniteRepeatable(tween(900, easing = LinearEasing)), label = "dots")
    } else remember { mutableFloatStateOf(0f) }
    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.semantics { contentDescription = "ARC is typing" }) {
        BrandLogo(28.dp)
        Spacer(Modifier.width(8.dp))
        Row(
            Modifier
                .clip(RoundedCornerShape(20.dp))
                .background(t.glassFillHigh)
                .border(1.dp, t.glassBorder, RoundedCornerShape(20.dp))
                .padding(horizontal = 14.dp, vertical = 12.dp),
            horizontalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            repeat(3) { i ->
                val p = ((phase.value * 3f - i) % 3f + 3f) % 3f
                val a = if (p < 1f) 0.35f + 0.65f * p else if (p < 2f) 1f - 0.65f * (p - 1f) else 0.35f
                Box(Modifier.size(8.dp).alpha(a).clip(RoundedCornerShape(50)).background(c.primary))
            }
        }
    }
}

/** Streaming-style text: the newest ARC reply is typed out word by word, then shown whole. */
@Composable
private fun rememberReveal(m: ChatMessage, vm: AssistantViewModel): String {
    val revealing = vm.revealingId == m.id && Arc.tokens.animate
    var shown by remember(m.id) { mutableStateOf(if (revealing) "" else m.text) }
    LaunchedEffect(m.id, revealing) {
        if (!revealing) {
            shown = m.text
            return@LaunchedEffect
        }
        val words = Regex("""\S+\s*""").findAll(m.text).map { it.value }.toList()
        val sb = StringBuilder()
        val step = (words.size / 60).coerceAtLeast(1)
        words.chunked(step).forEach { chunk ->
            chunk.forEach { sb.append(it) }
            shown = sb.toString()
            kotlinx.coroutines.delay(22)
        }
        shown = m.text
        vm.revealDone(m.id)
    }
    return shown
}
