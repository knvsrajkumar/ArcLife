package com.arclife.app.domain

/** A country in the login picker. [minLen]/[maxLen] are national number lengths (digits only). */
data class PhoneCountry(val iso: String, val name: String, val dialCode: String, val minLen: Int, val maxLen: Int)

/** Pure phone-number rules for the OTP login (unit tested). */
object PhoneRules {
    val INDIA = PhoneCountry("IN", "India", "+91", 10, 10)

    /** India first (the default), then common countries alphabetically. */
    val countries: List<PhoneCountry> = listOf(INDIA) + listOf(
        PhoneCountry("AE", "United Arab Emirates", "+971", 8, 9),
        PhoneCountry("AU", "Australia", "+61", 9, 9),
        PhoneCountry("BD", "Bangladesh", "+880", 10, 10),
        PhoneCountry("CA", "Canada", "+1", 10, 10),
        PhoneCountry("DE", "Germany", "+49", 10, 11),
        PhoneCountry("FR", "France", "+33", 9, 9),
        PhoneCountry("GB", "United Kingdom", "+44", 10, 10),
        PhoneCountry("ID", "Indonesia", "+62", 9, 12),
        PhoneCountry("JP", "Japan", "+81", 10, 10),
        PhoneCountry("KW", "Kuwait", "+965", 8, 8),
        PhoneCountry("LK", "Sri Lanka", "+94", 9, 9),
        PhoneCountry("MY", "Malaysia", "+60", 9, 10),
        PhoneCountry("NP", "Nepal", "+977", 10, 10),
        PhoneCountry("NZ", "New Zealand", "+64", 8, 10),
        PhoneCountry("OM", "Oman", "+968", 8, 8),
        PhoneCountry("PK", "Pakistan", "+92", 10, 10),
        PhoneCountry("QA", "Qatar", "+974", 8, 8),
        PhoneCountry("SA", "Saudi Arabia", "+966", 9, 9),
        PhoneCountry("SG", "Singapore", "+65", 8, 8),
        PhoneCountry("US", "United States", "+1", 10, 10),
        PhoneCountry("ZA", "South Africa", "+27", 9, 9)
    )

    fun byIso(iso: String?): PhoneCountry = countries.firstOrNull { it.iso.equals(iso, ignoreCase = true) } ?: INDIA

    /** Digits the user typed, without spaces, dashes, a leading 0 trunk prefix or a pasted dial code. */
    fun normalise(input: String, country: PhoneCountry): String {
        var d = input.filter { it.isDigit() }
        val code = country.dialCode.removePrefix("+")
        if (input.trim().startsWith("+") && d.startsWith(code)) d = d.removePrefix(code)
        else if (d.length > country.maxLen && d.startsWith(code)) d = d.removePrefix(code)
        if (d.length > country.maxLen && d.startsWith("0")) d = d.trimStart('0')
        if (d.length == country.maxLen + 1 && d.startsWith("0")) d = d.substring(1)
        return d
    }

    /** null when valid, otherwise a short message for the user. */
    fun validate(input: String, country: PhoneCountry): String? {
        if (input.isBlank()) return "Enter your mobile number."
        if (input.any { it.isLetter() }) return "A mobile number has digits only."
        val d = normalise(input, country)
        if (d.length < country.minLen) return "That number is too short for ${country.name}."
        if (d.length > country.maxLen) return "That number is too long for ${country.name}."
        if (country.iso == "IN" && d.first() !in "6789") return "Indian mobile numbers start with 6, 7, 8 or 9."
        if (d.all { it == d.first() }) return "Please check the number."
        return null
    }

    /** E.164 form ("+919876543210") or null when invalid. */
    fun e164(input: String, country: PhoneCountry): String? =
        if (validate(input, country) == null) country.dialCode + normalise(input, country) else null

    /** "+91 98765 43210" style display (masked middle when [mask]). */
    fun display(e164: String, mask: Boolean = false): String {
        val c = countries.sortedByDescending { it.dialCode.length }.firstOrNull { e164.startsWith(it.dialCode) }
            ?: return e164
        val n = e164.removePrefix(c.dialCode)
        val shown = if (mask && n.length > 4) n.take(2) + "•".repeat(n.length - 4) + n.takeLast(2) else n
        val grouped = if (shown.length == 10) shown.substring(0, 5) + " " + shown.substring(5) else shown
        return c.dialCode + " " + grouped
    }

    fun isValidOtp(code: String): Boolean = code.length == 6 && code.all { it.isDigit() }
}
