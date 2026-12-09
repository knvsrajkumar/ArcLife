package com.arclife.app.ui.assistant

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.compose.viewModel
import com.arclife.app.BuildConfig
import com.arclife.app.data.ai.AiKeyStore
import com.arclife.app.data.ai.AiSettings
import com.arclife.app.data.ai.AiSettingsRepository
import com.arclife.app.data.ai.ServerAi
import com.arclife.app.domain.AiModels
import com.arclife.app.domain.PlanLimits
import com.arclife.app.ui.AppViewModelProvider
import com.arclife.app.ui.common.ArcTopBar
import com.arclife.app.ui.common.arcFieldColors
import com.arclife.app.ui.design.ArcButton
import com.arclife.app.ui.design.ArcButtonStyle
import com.arclife.app.ui.design.ArcScaffold
import com.arclife.app.ui.design.ArcSwitchRow
import com.arclife.app.ui.design.CardTitle
import com.arclife.app.ui.design.GlassCard
import com.arclife.app.ui.design.Hint
import com.arclife.app.ui.design.rememberSnackbar
import com.arclife.app.ui.theme.Arc
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class AiSettingsViewModel(
    private val repo: AiSettingsRepository,
    private val devKeys: AiKeyStore,
    private val server: ServerAi
) : ViewModel() {
    val settings: StateFlow<AiSettings?> = repo.settings.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)
    var message by mutableStateOf<String?>(null)
        private set
    var maskedDevKey by mutableStateOf<String?>(null)
        private set
    val serverReady: Boolean get() = server.available

    init {
        viewModelScope.launch { maskedDevKey = devKeys.load()?.let { devKeys.mask(it) } }
    }

    fun clearMessage() {
        message = null
    }

    private fun run(block: suspend () -> Unit) {
        viewModelScope.launch {
            try {
                block()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                message = "Could not save (${e.javaClass.simpleName})."
            }
        }
    }

    fun setShareSummary(on: Boolean) = run { repo.setShareSummary(on) }

    fun saveDevKey(key: String) = run {
        if (key.isBlank()) { message = "Paste a key first."; return@run }
        repo.saveGroqKey(key)
        maskedDevKey = devKeys.mask(key.trim())
        message = "Test key stored (encrypted). Requests now skip ARC AI on the server."
    }

    fun clearDevKey() = run {
        repo.clearGroqKey()
        maskedDevKey = null
        message = "Test key removed. Back to ARC AI."
    }

    fun setDevModels(chat: String, vision: String, text: String) = run {
        repo.setDevChatModel(chat)
        repo.setGroqModels(vision, text)
        message = "Model overrides saved (used only with the test key)."
    }

    fun setDevPremium(on: Boolean) = run { repo.setDevPremium(on) }
    fun leaveDevMode() = run { repo.setDevMode(false); message = "Developer settings hidden." }
}

/** "ARC AI": built in, no keys. Developer AI settings appear only after 7 taps on the version in About. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AiSettingsScreen(onBack: () -> Unit, onPremium: () -> Unit = {}, vm: AiSettingsViewModel = viewModel(factory = AppViewModelProvider.Factory)) {
    val s by vm.settings.collectAsStateWithLifecycle()
    val snackbar = rememberSnackbar()
    val msg = vm.message
    LaunchedEffect(msg) { if (msg != null) { snackbar.showSnackbar(msg); vm.clearMessage() } }

    ArcScaffold(topBar = { ArcTopBar("ARC AI", onBack) }, snackbarHost = snackbar) { padding ->
        Column(
            Modifier.padding(padding).verticalScroll(rememberScrollState()).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            GlassCard(highlight = true) {
                CardTitle("ARC AI is built in")
                Text(if (vm.serverReady) "Ready. No key or setup needed." else "Sign in (Settings > Account) to use ARC AI.")
                Hint(
                    "Free plan each day: ${PlanLimits.FREE_CHAT} ARC chat messages, ${PlanLimits.FREE_PHOTOS} food photos and " +
                        "${PlanLimits.FREE_THEMES} theme prompts. Premium raises these to fair-use limits."
                )
                ArcButton("See Premium", onPremium, style = ArcButtonStyle.SECONDARY, compact = true)
            }
            GlassCard {
                CardTitle("What ARC receives")
                Text(
                    "Your message and the last 10 messages of the chat. With \"Share today's summary\" on, also today's water, food calories, " +
                        "workouts, sleep length, habits and your goals. Photos you scan are sent only for that scan. " +
                        "Never your cycle data, notes or weight history.",
                    style = MaterialTheme.typography.bodyMedium
                )
                ArcSwitchRow(
                    "Share today's summary with ARC",
                    "Better, personal answers. You can turn this off any time.",
                    s?.shareSummary == true
                ) { vm.setShareSummary(it) }
            }
            GlassCard {
                CardTitle("Built-in models")
                Hint("Chosen on the server; if one is unavailable the next is used automatically.")
                ModelList("Chat", AiModels.CHAT)
                ModelList("Food photos", AiModels.VISION)
                ModelList("Web lookups", AiModels.SEARCH)
            }
            if (s?.devMode == true) DeveloperCard(s!!, vm)
            Spacer(Modifier.height(24.dp))
        }
    }
}

@Composable
private fun ModelList(title: String, models: List<String>) {
    Column {
        Text(title, style = MaterialTheme.typography.titleSmall, color = Arc.colors.heading)
        models.forEachIndexed { i, m -> Hint((if (i == 0) "• $m (default)" else "• $m")) }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun DeveloperCard(s: AiSettings, vm: AiSettingsViewModel) {
    var key by remember { mutableStateOf("") }
    var chat by remember { mutableStateOf(s.devChatModel) }
    var vision by remember { mutableStateOf(s.groqVisionModel) }
    var text by remember { mutableStateOf(s.groqTextModel) }
    GlassCard {
        CardTitle("Developer AI settings")
        Hint("For testing only. A personal Groq key here sends requests straight to Groq from this phone, skipping ARC AI and its quotas.")
        Hint(vm.maskedDevKey?.let { "Test key stored: $it" } ?: "No test key stored.")
        OutlinedTextField(
            value = key, onValueChange = { key = it }, label = { Text("Personal Groq key (testing)") }, singleLine = true,
            visualTransformation = PasswordVisualTransformation(), colors = arcFieldColors(), shape = Arc.tokens.shapeSmall, modifier = Modifier.fillMaxWidth()
        )
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            ArcButton("Store test key", { vm.saveDevKey(key); key = "" }, compact = true, enabled = key.isNotBlank())
            if (vm.maskedDevKey != null) ArcButton("Remove test key", { vm.clearDevKey() }, style = ArcButtonStyle.DANGER, compact = true)
        }
        OutlinedTextField(value = chat, onValueChange = { chat = it }, label = { Text("Chat model override (blank = ${AiModels.CHAT.first()})") }, singleLine = true, colors = arcFieldColors(), shape = Arc.tokens.shapeSmall, modifier = Modifier.fillMaxWidth())
        OutlinedTextField(value = vision, onValueChange = { vision = it }, label = { Text("Vision model override") }, singleLine = true, colors = arcFieldColors(), shape = Arc.tokens.shapeSmall, modifier = Modifier.fillMaxWidth())
        OutlinedTextField(value = text, onValueChange = { text = it }, label = { Text("Text model override") }, singleLine = true, colors = arcFieldColors(), shape = Arc.tokens.shapeSmall, modifier = Modifier.fillMaxWidth())
        ArcButton("Save overrides", { vm.setDevModels(chat, vision, text) }, style = ArcButtonStyle.SECONDARY, compact = true)
        if (BuildConfig.DEBUG) {
            ArcSwitchRow("Grant premium for testing", "Debug builds only. Release builds read the plan from Firestore.", s.devPremium) { vm.setDevPremium(it) }
        }
        ArcButton("Hide developer settings", { vm.leaveDevMode() }, style = ArcButtonStyle.GHOST, compact = true)
    }
}
