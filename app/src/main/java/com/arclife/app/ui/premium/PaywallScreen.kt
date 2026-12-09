package com.arclife.app.ui.premium

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.compose.viewModel
import com.arclife.app.data.billing.PaymentResult
import com.arclife.app.data.billing.PremiumRepository
import com.arclife.app.data.billing.PremiumState
import com.arclife.app.domain.Currency
import com.arclife.app.domain.Plan
import com.arclife.app.domain.PlanLimits
import com.arclife.app.domain.PlanPrices
import com.arclife.app.domain.PremiumFeature
import com.arclife.app.ui.AppViewModelProvider
import com.arclife.app.ui.common.ArcTopBar
import com.arclife.app.ui.design.ArcButton
import com.arclife.app.ui.design.ArcButtonStyle
import com.arclife.app.ui.design.ArcChip
import com.arclife.app.ui.design.ArcScaffold
import com.arclife.app.ui.design.ArcSwitchRow
import com.arclife.app.ui.design.CardTitle
import com.arclife.app.ui.design.GlassCard
import com.arclife.app.ui.design.Hint
import com.arclife.app.ui.theme.Arc
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch

class PaywallViewModel(private val repo: PremiumRepository) : ViewModel() {
    val state: StateFlow<PremiumState> = repo.state
    var paying by mutableStateOf(false)
        private set
    var result by mutableStateOf<String?>(null)
        private set

    init {
        viewModelScope.launch { repo.refresh() }
    }

    fun setNotify(on: Boolean) = viewModelScope.launch { repo.setNotifyMe(on) }

    fun payDemo(plan: Plan, currency: Currency, method: String) {
        if (paying) return
        paying = true
        viewModelScope.launch {
            result = when (val r = repo.provider.checkout(plan, currency, method)) {
                is PaymentResult.Success -> { repo.activateDemo(plan); "Demo payment successful (ref ${r.reference}). Premium is on for this phone." }
                is PaymentResult.Failed -> r.message
                PaymentResult.Cancelled -> null
            }
            paying = false
        }
    }

    fun endDemo() = viewModelScope.launch { repo.endDemo() }
    fun clearResult() { result = null }
}

/** Plan comparison, currency switch, Subscribe (demo checkout until Razorpay) and "Notify me". */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun PaywallScreen(onBack: () -> Unit, vm: PaywallViewModel = viewModel(factory = AppViewModelProvider.Factory)) {
    val s by vm.state.collectAsStateWithLifecycle()
    var currency by remember { mutableStateOf(PlanPrices.defaultCurrency()) }
    var plan by remember { mutableStateOf(Plan.PREMIUM_YEARLY) }
    var checkout by remember { mutableStateOf(false) }
    val c = Arc.colors

    ArcScaffold(topBar = { ArcTopBar("Premium", onBack) }) { padding ->
        Column(
            Modifier.padding(padding).verticalScroll(rememberScrollState()).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            GlassCard(highlight = true) {
                CardTitle(if (s.premium) "You're Premium" + (if (s.demo) " (demo)" else "") else "Unlock everything")
                Text(
                    if (s.premium) "Thanks! All premium features are on." + (s.expiresAt?.let { " Until " + java.text.DateFormat.getDateInstance().format(java.util.Date(it)) + "." } ?: "")
                    else "Unlimited ARC, unlimited food scans, every theme pack, custom fonts and more."
                )
                if (s.demo) ArcButton("End demo premium", { vm.endDemo() }, style = ArcButtonStyle.GHOST, compact = true)
            }

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                Text("Currency", style = MaterialTheme.typography.bodyLarge, color = c.heading)
                Currency.entries.forEach { cur -> ArcChip(cur.name, currency == cur, { currency = cur }) }
            }

            PlanCard(
                "Premium Yearly", PlanPrices.format(PlanPrices.YEARLY, currency) + " / year",
                "Save ${PlanPrices.yearlySavingPercent(currency)}%", plan == Plan.PREMIUM_YEARLY
            ) { plan = Plan.PREMIUM_YEARLY }
            PlanCard("Premium Monthly", PlanPrices.format(PlanPrices.MONTHLY, currency) + " / month", null, plan == Plan.PREMIUM_MONTHLY) { plan = Plan.PREMIUM_MONTHLY }

            ArcButton(if (s.premium) "Change plan" else "Subscribe", { checkout = true }, modifier = Modifier.fillMaxWidth())
            Hint("Payments launching soon. Until then, Subscribe opens a demo checkout: no money is charged and Premium is unlocked on this phone only.")

            GlassCard {
                CardTitle("Compare plans")
                CompareRow("Feature", "Free", "Premium", header = true)
                CompareRow("ARC chat", "${PlanLimits.FREE_CHAT}/day", "Unlimited*")
                CompareRow("Food photo scans", "${PlanLimits.FREE_PHOTOS}/day", "Unlimited*")
                CompareRow("AI theme prompts & web search", "${PlanLimits.FREE_THEMES}/day", "Unlimited*")
                PremiumFeature.entries.drop(3).forEach { f -> CompareRow(f.label, "—", "✓") }
                CompareRow("Logging, plans, reminders, sync", "✓", "✓")
                Hint("*Fair use: up to ${PlanLimits.PREMIUM_CHAT} chats, ${PlanLimits.PREMIUM_PHOTOS} photos and ${PlanLimits.PREMIUM_THEMES} theme prompts a day.")
            }

            GlassCard {
                ArcSwitchRow("Notify me when payments launch", "Saved to your account.", s.notifyMe) { vm.setNotify(it) }
            }
            Spacer(Modifier.height(24.dp))
        }
    }

    if (checkout) {
        DemoCheckout(plan, currency, vm, onClose = { checkout = false; vm.clearResult() })
    }
}

@Composable
private fun PlanCard(title: String, price: String, badge: String?, selected: Boolean, onClick: () -> Unit) {
    val t = Arc.tokens
    GlassCard(
        Modifier.fillMaxWidth().then(if (selected) Modifier.border(2.dp, t.colors.primary, t.shape) else Modifier),
        onClick = onClick, onClickLabel = "Choose $title", highlight = selected
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(title, style = MaterialTheme.typography.titleMedium, color = t.colors.heading)
                Text(price, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
            }
            if (badge != null) {
                Text(
                    badge, color = t.colors.onPrimary, style = MaterialTheme.typography.labelMedium,
                    modifier = Modifier.clip(RoundedCornerShape(50)).background(t.primaryGradient).padding(horizontal = 10.dp, vertical = 4.dp)
                )
            }
            if (selected) Icon(Icons.Default.Check, contentDescription = "Selected", tint = t.colors.primary, modifier = Modifier.padding(start = 8.dp))
        }
    }
}

@Composable
private fun CompareRow(feature: String, free: String, premium: String, header: Boolean = false) {
    val style = if (header) MaterialTheme.typography.labelLarge else MaterialTheme.typography.bodyMedium
    Row(Modifier.fillMaxWidth().padding(vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(feature, style = style, modifier = Modifier.weight(1.8f))
        Text(free, style = style, modifier = Modifier.weight(0.8f))
        Text(premium, style = style, color = Arc.colors.primary, modifier = Modifier.weight(0.9f))
    }
}

/** Dummy payment page: pick a method, "Pay", fake processing, success. No card details are asked for. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun DemoCheckout(plan: Plan, currency: Currency, vm: PaywallViewModel, onClose: () -> Unit) {
    var method by remember { mutableStateOf("UPI") }
    val price = PlanPrices.of(plan)?.let { PlanPrices.format(it, currency) }.orEmpty()
    AlertDialog(
        onDismissRequest = { if (!vm.paying) onClose() },
        title = { Text(if (vm.result != null) "Payment" else "Checkout (demo)") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                val r = vm.result
                when {
                    r != null -> Text(r)
                    vm.paying -> Row(verticalAlignment = Alignment.CenterVertically) {
                        CircularProgressIndicator(Modifier.size(24.dp))
                        Spacer(Modifier.size(12.dp))
                        Text("Processing demo payment…")
                    }
                    else -> {
                        Text((if (plan == Plan.PREMIUM_YEARLY) "Premium Yearly" else "Premium Monthly") + " · $price")
                        Text("Pay with", style = MaterialTheme.typography.labelLarge)
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            listOf("UPI", "Card", "Net banking", "Wallet").forEach { m -> ArcChip(m, method == m, { method = m }) }
                        }
                        Box(Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).background(Arc.colors.primary.copy(alpha = 0.12f)).padding(10.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Default.Lock, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.size(8.dp))
                                Text("Demo mode: no money is charged and no payment details are collected.", style = MaterialTheme.typography.bodySmall)
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            when {
                vm.result != null -> TextButton(onClick = onClose) { Text("Done") }
                !vm.paying -> TextButton(onClick = { vm.payDemo(plan, currency, method) }) { Text("Pay $price (demo)") }
            }
        },
        dismissButton = { if (!vm.paying && vm.result == null) TextButton(onClick = onClose) { Text("Cancel") } }
    )
}

/** Small lock badge for premium-only items. */
@Composable
fun LockBadge(modifier: Modifier = Modifier) {
    Icon(Icons.Default.Lock, contentDescription = "Premium", tint = Arc.colors.accent, modifier = modifier.size(16.dp))
}
