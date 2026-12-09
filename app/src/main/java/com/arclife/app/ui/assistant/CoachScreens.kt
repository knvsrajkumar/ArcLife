package com.arclife.app.ui.assistant

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.slideInVertically
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Create
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.arclife.app.data.ai.AiService
import com.arclife.app.domain.AiCategory
import com.arclife.app.ui.AppViewModelProvider
import com.arclife.app.ui.common.ArcTopBar
import com.arclife.app.ui.common.ConfirmDialog
import com.arclife.app.ui.common.arcFieldColors
import com.arclife.app.ui.design.ArcButton
import com.arclife.app.ui.design.ArcScaffold
import com.arclife.app.ui.design.BrandLogo
import com.arclife.app.ui.design.GlassCard
import com.arclife.app.ui.design.Hint
import com.arclife.app.ui.design.LocalBranding
import com.arclife.app.ui.design.arcClickable
import com.arclife.app.ui.design.glow
import com.arclife.app.ui.design.rememberSnackbar
import com.arclife.app.ui.theme.Arc

/** Chat Coach entry: two separate paths, nothing else. */
@Composable
fun CoachHubScreen(onDirect: () -> Unit, onOptions: () -> Unit) {
    val t = Arc.tokens
    val brand = LocalBranding.current.displayName
    LazyColumn(
        Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 120.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        item {
            Row(Modifier.fillMaxWidth().statusBarsPadding().padding(top = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                BrandLogo(44.dp)
                Spacer(Modifier.width(12.dp))
                Column {
                    Text("$brand Coach", style = MaterialTheme.typography.headlineSmall, color = t.colors.heading)
                    Hint("Choose how you want to talk.")
                }
            }
        }
        item { HubCard("Chat directly", "A clean chat with your AI assistant. Type anything, attach a photo, and keep your history.", primary = true, onClick = onDirect) }
        item { HubCard("Go with options", "Pick a helper: writing, coding, learning, relationships, creative ideas, productivity, or the app coach.", primary = false, onClick = onOptions) }
    }
}

@Composable
private fun HubCard(title: String, body: String, primary: Boolean, onClick: () -> Unit) {
    val t = Arc.tokens
    val c = t.colors
    val shape = RoundedCornerShape(28.dp)
    Column(
        Modifier
            .fillMaxWidth()
            .then(if (primary) Modifier.glow(c.primary, t.glow * 0.5f, 28.dp, 12.dp) else Modifier)
            .clip(shape)
            .arcClickable(onClick = onClick, corner = 28.dp, onClickLabel = title)
            .background(if (primary) t.primaryGradient else androidx.compose.ui.graphics.SolidColor(t.glassFillHigh))
            .padding(22.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Text(title, style = MaterialTheme.typography.titleLarge, color = if (primary) c.onPrimary else c.heading)
        Text(body, style = MaterialTheme.typography.bodyMedium, color = if (primary) c.onPrimary.copy(alpha = 0.9f) else c.onBackground)
    }
}

/** "Go with options": helper categories plus the existing app coach. */
@Composable
fun CoachOptionsScreen(onBack: () -> Unit, onPick: (AiCategory) -> Unit, onAppCoach: () -> Unit) {
    ArcScaffold(topBar = { ArcTopBar("Go with options", onBack) }) { padding ->
        LazyColumn(
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = padding.calculateTopPadding() + 4.dp, bottom = padding.calculateBottomPadding() + 32.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            itemsIndexed(AiCategory.options, key = { _, it -> it.id }) { i, cat ->
                var shown by remember { mutableStateOf(false) }
                LaunchedEffect(Unit) { shown = true }
                AnimatedVisibility(shown, enter = fadeIn() + slideInVertically { it / 4 * (1 + i % 3) }) {
                    GlassCard(onClick = { onPick(cat) }, onClickLabel = "Open ${cat.title}") {
                        Text(cat.title, style = MaterialTheme.typography.titleMedium, color = Arc.colors.heading)
                        Hint(cat.blurb)
                    }
                }
            }
            item {
                GlassCard(onClick = onAppCoach, onClickLabel = "Open app coach", highlight = true) {
                    Text("App coach", style = MaterialTheme.typography.titleMedium, color = Arc.colors.heading)
                    Hint("Plans, timetables, logging, reminders and theme changes from your own data. Works offline.")
                }
            }
        }
    }
}

/** Clean AI chat: no suggestion cards or preset prompts, just the conversation and the input. */
@Composable
fun DirectChatScreen(categoryId: String, onBack: () -> Unit, onAiSettings: () -> Unit) {
    val vm: DirectChatViewModel = viewModel(key = "chat-$categoryId", factory = AppViewModelProvider.Factory)
    LaunchedEffect(categoryId) { vm.open(categoryId) }
    val t = Arc.tokens
    val c = t.colors
    var input by rememberSaveable { mutableStateOf("") }
    var confirmNew by remember { mutableStateOf(false) }
    val listState = rememberLazyListState()
    val snackbar = rememberSnackbar()
    val notice = vm.notice
    LaunchedEffect(notice) {
        if (notice != null) {
            snackbar.showSnackbar(notice)
            vm.clearNotice()
        }
    }
    val status = vm.status
    val canPhoto = (status as? AiService.Status.Ready)?.canSeeImages == true
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri -> if (uri != null) vm.attach(uri) }
    // Follows new messages and the streaming reply without recomposing the whole screen.
    LaunchedEffect(vm) {
        androidx.compose.runtime.snapshotFlow { Triple(vm.lines.size, vm.busy, (vm.partial?.length ?: 0) / 200) }
            .collect { (size, busy, _) ->
                val count = size + if (busy) 1 else 0
                if (count > 0) listState.animateScrollToItem(count - 1)
            }
    }

    ArcScaffold(
        topBar = {
            ArcTopBar(if (vm.category == AiCategory.DIRECT) "Chat" else vm.category.title, onBack) {
                Box(Modifier.size(48.dp).arcClickable(onClick = { confirmNew = true }, corner = 24.dp, onClickLabel = "New conversation"), contentAlignment = Alignment.Center) {
                    Icon(Icons.Default.Create, contentDescription = "New conversation")
                }
                Box(Modifier.size(48.dp).arcClickable(onClick = onAiSettings, corner = 24.dp, onClickLabel = "AI settings"), contentAlignment = Alignment.Center) {
                    Icon(Icons.Default.Settings, contentDescription = "AI settings")
                }
            }
        },
        snackbarHost = snackbar,
        bottomBar = {
            Column(Modifier.background(t.glassFillHigh).navigationBarsPadding().imePadding().padding(top = 6.dp)) {
                vm.attachment?.let { bmp ->
                    Row(Modifier.padding(horizontal = 14.dp, vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                        Image(
                            bmp.asImageBitmap(), contentDescription = "Attached photo", contentScale = ContentScale.Crop,
                            modifier = Modifier.size(56.dp).clip(RoundedCornerShape(14.dp))
                        )
                        Spacer(Modifier.width(8.dp))
                        Box(Modifier.size(40.dp).arcClickable(onClick = vm::removeAttachment, corner = 20.dp, onClickLabel = "Remove photo"), contentAlignment = Alignment.Center) {
                            Icon(Icons.Default.Close, contentDescription = "Remove photo")
                        }
                    }
                }
                Row(Modifier.fillMaxWidth().padding(start = 8.dp, end = 8.dp, bottom = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                    if (canPhoto) {
                        Box(
                            Modifier.size(48.dp).arcClickable(
                                onClick = { picker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) },
                                corner = 24.dp, enabled = !vm.busy, onClickLabel = "Attach a photo"
                            ),
                            contentAlignment = Alignment.Center
                        ) { Icon(Icons.Default.Add, contentDescription = "Attach a photo") }
                    } else Spacer(Modifier.width(6.dp))
                    OutlinedTextField(
                        value = input,
                        onValueChange = { input = it },
                        placeholder = { Text("Message") },
                        shape = RoundedCornerShape(26.dp),
                        colors = arcFieldColors(),
                        maxLines = 5,
                        modifier = Modifier.weight(1f).semantics { contentDescription = "Message" }
                    )
                    Spacer(Modifier.width(8.dp))
                    val canSend = (input.isNotBlank() || vm.attachment != null) && !vm.busy
                    Box(
                        Modifier
                            .size(52.dp)
                            .then(if (canSend) Modifier.glow(c.primary, t.glow, 26.dp, 10.dp) else Modifier)
                            .alpha(if (canSend) 1f else 0.5f)
                            .clip(RoundedCornerShape(26.dp))
                            .arcClickable(onClick = { vm.send(input); input = "" }, corner = 26.dp, enabled = canSend, onClickLabel = "Send")
                            .background(t.primaryGradient),
                        contentAlignment = Alignment.Center
                    ) { Icon(Icons.AutoMirrored.Filled.Send, contentDescription = "Send", tint = c.onPrimary) }
                }
            }
        }
    ) { padding ->
        LazyColumn(
            state = listState,
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(start = 12.dp, end = 12.dp, top = padding.calculateTopPadding() + 8.dp, bottom = padding.calculateBottomPadding() + 12.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            if (status == AiService.Status.NotConfigured) {
                item {
                    GlassCard(highlight = true) {
                        Text("Connect an AI to start", style = MaterialTheme.typography.titleMedium, color = c.heading)
                        Hint(AiService.NOT_CONFIGURED)
                        ArcButton("Open AI settings", onAiSettings, compact = true)
                    }
                }
            } else if (vm.lines.isEmpty() && !vm.busy) {
                item {
                    Column(Modifier.fillMaxWidth().padding(top = 64.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                        BrandLogo(72.dp)
                        Spacer(Modifier.height(14.dp))
                        Text(vm.category.blurb, style = MaterialTheme.typography.titleMedium, color = c.muted, textAlign = TextAlign.Center)
                    }
                }
            }
            val lines = vm.lines
            items(lines.size, key = { i -> "m" + lines[i].at + "_" + i }) { i ->
                val l = lines[i]
                Bubble(l.fromUser, l.text, l.hadImage, l.error)
            }
            if (vm.busy) item(key = "streaming") { Bubble(false, vm.partial?.takeIf { it.isNotEmpty() } ?: "…", false, false) }
        }
    }

    if (confirmNew) {
        ConfirmDialog("Start a new conversation?", "This chat's history is deleted from this phone.", "New chat",
            onConfirm = { vm.newConversation(); confirmNew = false }, onDismiss = { confirmNew = false })
    }
}

@Composable
private fun Bubble(fromUser: Boolean, text: String, hadImage: Boolean, error: Boolean) {
    val t = Arc.tokens
    val c = t.colors
    val shape = if (fromUser) RoundedCornerShape(22.dp, 22.dp, 6.dp, 22.dp) else RoundedCornerShape(22.dp, 22.dp, 22.dp, 6.dp)
    Column(Modifier.fillMaxWidth(), horizontalAlignment = if (fromUser) Alignment.End else Alignment.Start) {
        Box(
            Modifier
                .widthIn(max = 320.dp)
                .then(if (fromUser) Modifier.glow(c.primary, t.glow * 0.3f, 22.dp, 8.dp) else Modifier)
                .clip(shape)
                .background(if (fromUser) t.primaryGradient else androidx.compose.ui.graphics.SolidColor(if (error) c.danger.copy(alpha = 0.18f) else t.glassFillHigh))
                .padding(horizontal = 16.dp, vertical = 11.dp)
        ) {
            SelectionContainer {
                if (fromUser || error) {
                    Text(
                        (if (hadImage) "📷 " else "") + text,
                        style = MaterialTheme.typography.bodyLarge,
                        color = if (fromUser) c.onPrimary else c.onBackground
                    )
                } else {
                    MarkdownText(text, c.onBackground, c.primary, t.glassFill)
                }
            }
        }
    }
}
