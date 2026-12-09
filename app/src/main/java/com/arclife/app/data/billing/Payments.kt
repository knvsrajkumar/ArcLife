package com.arclife.app.data.billing

import android.content.Context
import com.arclife.app.data.ai.AiSettingsRepository
import com.arclife.app.data.cloud.AuthRepository
import com.arclife.app.data.cloud.CloudSync
import com.arclife.app.data.cloud.await
import com.arclife.app.domain.Currency
import com.arclife.app.domain.Entitlement
import com.arclife.app.domain.Plan
import com.google.firebase.firestore.SetOptions
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first

/** Result of a checkout. */
sealed interface PaymentResult {
    data class Success(val plan: Plan, val reference: String) : PaymentResult
    data class Failed(val message: String) : PaymentResult
    data object Cancelled : PaymentResult
}

/**
 * Payment gateway seam. Real payments must be confirmed on the SERVER (order + webhook), which
 * then writes users/{uid}.plan and planExpiry. See docs/PAYMENTS_TODO.md.
 */
interface PaymentProvider {
    val name: String
    val isLive: Boolean
    suspend fun checkout(plan: Plan, currency: Currency, method: String): PaymentResult
}

/** TODO (not wired): Razorpay Checkout. Needs a server-created order id and webhook verification. */
class RazorpayProvider : PaymentProvider {
    override val name = "Razorpay"
    override val isLive = false
    override suspend fun checkout(plan: Plan, currency: Currency, method: String): PaymentResult =
        PaymentResult.Failed("Payments launching soon.")
}

/**
 * Demo checkout for testing the flow before Razorpay: no money moves, no card details are
 * collected. A successful demo payment unlocks Premium on THIS phone only (clearly marked "Demo").
 */
class DemoPaymentProvider : PaymentProvider {
    override val name = "Demo"
    override val isLive = false
    override suspend fun checkout(plan: Plan, currency: Currency, method: String): PaymentResult {
        delay(1_400)
        return PaymentResult.Success(plan, "DEMO-" + System.currentTimeMillis().toString(36).uppercase())
    }
}

data class PremiumState(
    val premium: Boolean = false,
    val plan: Plan = Plan.FREE,
    /** Premium comes from the demo checkout (local only), not from Firestore. */
    val demo: Boolean = false,
    val expiresAt: Long? = null,
    val notifyMe: Boolean = false
)

/** Entitlement from users/{uid}.plan / planExpiry (server-written), plus demo and debug overrides. */
class PremiumRepository(
    context: Context,
    private val auth: AuthRepository,
    private val sync: CloudSync,
    private val aiSettings: AiSettingsRepository
) {
    private val prefs = context.getSharedPreferences("premium", Context.MODE_PRIVATE)
    private val _state = MutableStateFlow(PremiumState())
    val state: StateFlow<PremiumState> = _state.asStateFlow()
    val provider: PaymentProvider = DemoPaymentProvider()

    suspend fun refresh() {
        val now = System.currentTimeMillis()
        var plan: String? = null
        var expiry: Long? = null
        var notify = prefs.getBoolean(KEY_NOTIFY, false)
        val uid = auth.uid
        val fs = sync.firestore
        if (uid != null && fs != null) {
            try {
                val doc = fs.collection("users").document(uid).get().await()
                plan = doc.getString("plan")
                expiry = doc.getTimestamp("planExpiry")?.toDate()?.time
                doc.getBoolean("notifyPremium")?.let { notify = it }
            } catch (e: Exception) {
                // Offline and not cached: stay with the last known state.
            }
        }
        val debug = aiSettings.settings.first().devPremium
        val demoUntil = prefs.getLong(KEY_DEMO_UNTIL, 0L).takeIf { it > now }
        val demoPlan = prefs.getString(KEY_DEMO_PLAN, null)
        val server = Entitlement.isPremium(plan, expiry, now, debugOverride = debug)
        _state.value = when {
            server -> PremiumState(true, Entitlement.planOf(plan ?: "premium_monthly", expiry, now), false, expiry, notify)
            demoUntil != null -> PremiumState(true, if (demoPlan == Plan.PREMIUM_YEARLY.name) Plan.PREMIUM_YEARLY else Plan.PREMIUM_MONTHLY, true, demoUntil, notify)
            else -> PremiumState(notifyMe = notify)
        }
    }

    /** Demo checkout success: Premium on this phone for 30 or 365 days. */
    suspend fun activateDemo(plan: Plan) {
        val days = if (plan == Plan.PREMIUM_YEARLY) 365L else 30L
        prefs.edit().putLong(KEY_DEMO_UNTIL, System.currentTimeMillis() + days * 86_400_000L).putString(KEY_DEMO_PLAN, plan.name).apply()
        refresh()
    }

    suspend fun endDemo() {
        prefs.edit().remove(KEY_DEMO_UNTIL).remove(KEY_DEMO_PLAN).apply()
        refresh()
    }

    /** "Notify me when payments launch", saved in Firestore (users/{uid}.notifyPremium). */
    suspend fun setNotifyMe(on: Boolean) {
        prefs.edit().putBoolean(KEY_NOTIFY, on).apply()
        _state.value = _state.value.copy(notifyMe = on)
        val uid = auth.uid ?: return
        try {
            sync.firestore?.collection("users")?.document(uid)
                ?.set(mapOf("notifyPremium" to on, "notifyPremiumAt" to System.currentTimeMillis()), SetOptions.merge())
        } catch (e: Exception) {
            // Saved locally; Firestore's offline cache sends it later.
        }
    }

    /** Streak freeze (premium): one per ISO week. Returns true when used. */
    fun useStreakFreeze(weekKey: String): Boolean {
        if (!_state.value.premium || prefs.getString(KEY_FREEZE_WEEK, null) == weekKey) return false
        prefs.edit().putString(KEY_FREEZE_WEEK, weekKey).apply()
        return true
    }

    fun freezeUsedThisWeek(weekKey: String): Boolean = prefs.getString(KEY_FREEZE_WEEK, null) == weekKey

    private companion object {
        const val KEY_DEMO_UNTIL = "demo_until"
        const val KEY_DEMO_PLAN = "demo_plan"
        const val KEY_NOTIFY = "notify_me"
        const val KEY_FREEZE_WEEK = "freeze_week"
    }
}
