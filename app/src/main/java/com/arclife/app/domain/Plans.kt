package com.arclife.app.domain

import java.util.Locale

/*
 * Plans, prices and limits: ONE place to edit. Daily AI limits must match functions/src/quota.ts
 * (the server is the one that enforces them; these are only shown in the app).
 */

enum class Plan { FREE, PREMIUM_MONTHLY, PREMIUM_YEARLY }

enum class Currency(val symbol: String) { INR("₹"), USD("$") }

data class Price(val inr: Int, val usd: Int)

object PlanLimits {
    const val FREE_CHAT = 15
    const val FREE_PHOTOS = 3
    const val FREE_THEMES = 3
    const val PREMIUM_CHAT = 300
    const val PREMIUM_PHOTOS = 100
    const val PREMIUM_THEMES = 50
}

object PlanPrices {
    val MONTHLY = Price(inr = 99, usd = 1)
    val YEARLY = Price(inr = 899, usd = 9)

    fun of(plan: Plan): Price? = when (plan) {
        Plan.FREE -> null
        Plan.PREMIUM_MONTHLY -> MONTHLY
        Plan.PREMIUM_YEARLY -> YEARLY
    }

    /** INR for India (by device region), USD elsewhere; the paywall has a manual switch too. */
    fun defaultCurrency(locale: Locale = Locale.getDefault()): Currency =
        if (locale.country.equals("IN", ignoreCase = true)) Currency.INR else Currency.USD

    fun format(price: Price, currency: Currency): String = when (currency) {
        Currency.INR -> "₹" + price.inr
        Currency.USD -> "$" + price.usd
    }

    /** "Save 24%" for yearly vs 12 × monthly. */
    fun yearlySavingPercent(currency: Currency): Int {
        val m = if (currency == Currency.INR) MONTHLY.inr else MONTHLY.usd
        val y = if (currency == Currency.INR) YEARLY.inr else YEARLY.usd
        return (100 - (y * 100.0 / (m * 12))).toInt().coerceAtLeast(0)
    }
}

/** Every premium feature gate (each shows a small lock badge and opens the paywall). */
enum class PremiumFeature(val label: String) {
    UNLIMITED_CHAT("Unlimited ARC chat (fair use)"),
    UNLIMITED_PHOTOS("Unlimited food photo scans"),
    AI_THEMES("Web theme search & AI theme generation"),
    CHARACTER_THEMES("All character & premium theme packs"),
    CUSTOM_FONTS("Custom font import"),
    ADVANCED_ANALYTICS("Advanced analytics & reports"),
    BACKUP_HISTORY("Cloud backup history (30 days)"),
    CUSTOM_ALARMS("Custom alarm sounds with trimming"),
    WIDGET_THEMES("Home-screen widget themes"),
    STREAK_FREEZE("Streak freeze (1 per week)")
}

/**
 * Entitlement from users/{uid}.plan and planExpiry (server-written). Pure and unit tested.
 * [plan] is the raw Firestore value ("premium", "premium_monthly", "premium_yearly" or anything else = free).
 */
object Entitlement {
    fun isPremium(plan: String?, planExpiryMs: Long?, nowMs: Long, debugOverride: Boolean = false): Boolean {
        if (debugOverride) return true
        val p = plan?.lowercase() ?: return false
        if (!p.startsWith("premium")) return false
        return planExpiryMs == null || planExpiryMs > nowMs
    }

    fun planOf(plan: String?, planExpiryMs: Long?, nowMs: Long): Plan = when {
        !isPremium(plan, planExpiryMs, nowMs) -> Plan.FREE
        plan?.lowercase()?.contains("year") == true -> Plan.PREMIUM_YEARLY
        else -> Plan.PREMIUM_MONTHLY
    }

    /** Free users can use the feature (with the daily limit) or must open the paywall. */
    fun allowed(feature: PremiumFeature, premium: Boolean): Boolean = premium || feature in FREE_WITH_LIMITS

    /** Features free users get in a limited form (the server enforces the daily caps). */
    val FREE_WITH_LIMITS = setOf(PremiumFeature.UNLIMITED_CHAT, PremiumFeature.UNLIMITED_PHOTOS, PremiumFeature.AI_THEMES)
}
