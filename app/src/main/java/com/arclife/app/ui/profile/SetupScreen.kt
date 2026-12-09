package com.arclife.app.ui.profile

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.compose.viewModel
import com.arclife.app.data.repo.ProfileRepository
import com.arclife.app.domain.Gender
import com.arclife.app.domain.OnboardingRules
import com.arclife.app.ui.AppViewModelProvider
import com.arclife.app.ui.common.SmallNote
import com.arclife.app.ui.common.TextInput
import com.arclife.app.ui.design.ArcButton
import com.arclife.app.ui.design.ArcButtonStyle
import com.arclife.app.ui.design.ArcScaffold
import com.arclife.app.ui.design.BrandLogo
import com.arclife.app.ui.design.CardTitle
import com.arclife.app.ui.design.GlassCard
import com.arclife.app.ui.design.Hint
import com.arclife.app.ui.design.LocalBranding
import com.arclife.app.ui.design.arcClickable
import com.arclife.app.ui.design.glow
import com.arclife.app.ui.theme.Arc
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch

/** First launch: only a name and a gender option. Everything else is optional, later, in Profile. */
class SetupViewModel(private val repo: ProfileRepository) : ViewModel() {
    var name by mutableStateOf("")
        private set
    var gender by mutableStateOf<Gender?>(null)
        private set
    var nameError by mutableStateOf<String?>(null)
        private set
    var genderError by mutableStateOf<String?>(null)
        private set
    var saving by mutableStateOf(false)
        private set

    fun onName(v: String) {
        name = v
        nameError = null
    }

    fun onGender(g: Gender) {
        gender = g
        genderError = null
    }

    fun save(onDone: () -> Unit) {
        nameError = OnboardingRules.validateName(name)
        genderError = OnboardingRules.validateGender(gender)
        val g = gender
        if (nameError != null || genderError != null || g == null || saving) return
        saving = true
        viewModelScope.launch {
            val ok = try {
                repo.createMinimalProfile(name, g)
                true
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                nameError = "Could not save (${e.javaClass.simpleName}). Please try again."
                false
            } finally {
                saving = false
            }
            if (ok) onDone()
        }
    }
}

@Composable
fun SetupScreen(onDone: () -> Unit, vm: SetupViewModel = viewModel(factory = AppViewModelProvider.Factory)) {
    val t = Arc.tokens
    val c = t.colors
    val branding = LocalBranding.current
    ArcScaffold { padding ->
        Column(
            Modifier
                .padding(padding)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 16.dp)
                .imePadding(),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // Hero: the logo inside a soft halo and a thin glowing ring.
            Spacer(Modifier.height(12.dp))
            Box(
                Modifier
                    .size(168.dp)
                    .glow(c.primary, t.glow, 84.dp, 22.dp)
                    .clip(CircleShape)
                    .background(Brush.radialGradient(listOf(c.primary.copy(alpha = 0.22f), Color.Transparent)))
                    .border(1.5.dp, t.accentGradient, CircleShape),
                contentAlignment = Alignment.Center
            ) {
                BrandLogo(size = 120.dp)
            }
            Text(
                "Welcome to",
                style = MaterialTheme.typography.labelLarge.copy(letterSpacing = 3.sp),
                color = c.muted,
                textAlign = TextAlign.Center
            )
            Text(
                branding.displayName,
                style = MaterialTheme.typography.headlineMedium,
                color = c.heading,
                textAlign = TextAlign.Center,
                modifier = Modifier.semantics { heading() }
            )
            Text(
                "Just two quick things to start.",
                style = MaterialTheme.typography.titleMedium,
                color = c.onBackground,
                textAlign = TextAlign.Center
            )

            GlassCard(Modifier.widthIn(max = 560.dp)) {
                CardTitle("What should we call you?")
                TextInput("Name or nickname", vm.name, vm::onName, error = vm.nameError)
            }

            GlassCard(Modifier.widthIn(max = 560.dp)) {
                CardTitle("Gender")
                Column(Modifier.selectableGroup(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Gender.entries.forEach { g ->
                        GenderOption(g.label, vm.gender == g) { vm.onGender(g) }
                    }
                }
                vm.genderError?.let { Text(it, color = c.danger, style = MaterialTheme.typography.bodyMedium) }
                SmallNote(
                    "Gender is used only to choose a calorie-estimate formula and to offer optional Women's Health " +
                        "tracking if you choose Female. You can change it later."
                )
            }

            Hint(
                "Height, weight, date of birth and goals are optional. Add them later in Profile to see BMI and daily targets.",
                textAlign = TextAlign.Center
            )
            ArcButton(
                "Start using ARC LIFE",
                onClick = { vm.save(onDone) },
                style = ArcButtonStyle.PRIMARY,
                enabled = !vm.saving,
                modifier = Modifier.fillMaxWidth().widthIn(max = 560.dp)
            )
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Default.Lock, contentDescription = null, tint = c.muted, modifier = Modifier.size(14.dp))
                Spacer(Modifier.width(6.dp))
                Hint("Cloud-synced to your private account, works offline too. General wellness guidance only, not medical advice.")
            }
            Spacer(Modifier.height(24.dp))
        }
    }
}

/** Glass radio row: the whole row selects; a glowing ring fills when chosen. */
@Composable
private fun GenderOption(label: String, selected: Boolean, onClick: () -> Unit) {
    val t = Arc.tokens
    val c = t.colors
    Row(
        Modifier
            .fillMaxWidth()
            .heightIn(min = 52.dp)
            .arcClickable(onClick = onClick, corner = t.cornerSmall, role = Role.RadioButton)
            .semantics { this.selected = selected }
            .background(if (selected) c.primary.copy(alpha = 0.14f) else t.glassFillHigh)
            .border(1.dp, if (selected) c.primary else c.outline, t.shapeSmall)
            .padding(horizontal = 14.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            Modifier
                .size(24.dp)
                .then(if (selected) Modifier.glow(c.primary, t.glow, 12.dp, 8.dp) else Modifier)
                .clip(CircleShape)
                .then(if (selected) Modifier.background(t.primaryGradient) else Modifier)
                .border(1.5.dp, if (selected) c.primary else c.muted, CircleShape),
            contentAlignment = Alignment.Center
        ) {
            if (selected) Icon(Icons.Default.Check, contentDescription = null, tint = c.onPrimary, modifier = Modifier.size(16.dp))
        }
        Spacer(Modifier.width(14.dp))
        Text(label, style = MaterialTheme.typography.bodyLarge, color = if (selected) c.heading else c.onBackground)
    }
}
