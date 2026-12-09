package com.arclife.app.domain

/** Email + password checks for the login screen (pure, unit tested). */
object EmailRules {
    // Raw string: \. is a literal dot in the regex.
    private val EMAIL = Regex("""^[A-Za-z0-9._%+'-]+@[A-Za-z0-9-]+(\.[A-Za-z0-9-]+)*\.[A-Za-z]{2,}$""")
    const val MIN_PASSWORD = 8

    fun normalize(email: String): String = email.trim()

    /** null when the email looks valid, otherwise a short message. */
    fun emailError(email: String): String? {
        val e = normalize(email)
        return when {
            e.isEmpty() -> "Enter your email."
            e.length > 254 || !EMAIL.matches(e) || ".." in e -> "That email doesn't look right."
            else -> null
        }
    }

    /** Sign-in only needs a password; sign-up needs [MIN_PASSWORD]+ characters with a letter and a number. */
    fun passwordError(password: String, signUp: Boolean): String? = when {
        password.isEmpty() -> "Enter your password."
        !signUp -> null
        password.length < MIN_PASSWORD -> "Use at least $MIN_PASSWORD characters."
        password.none { it.isLetter() } || password.none { it.isDigit() } -> "Use at least one letter and one number."
        else -> null
    }

    fun confirmError(password: String, confirm: String): String? =
        if (password != confirm) "The passwords don't match." else null
}

/** Friendly text for Firebase Auth error codes used by Google, Email and account linking. */
object AuthErrors {
    const val DIFFERENT_METHOD =
        "This email is already used with another sign-in method. Sign in with that method, then link this one in Settings > Account."

    fun messageFor(errorCode: String?, fallback: String? = null): String = when (errorCode) {
        "ERROR_INVALID_EMAIL" -> "That email doesn't look right."
        "ERROR_WRONG_PASSWORD", "ERROR_INVALID_CREDENTIAL", "ERROR_INVALID_LOGIN_CREDENTIALS" -> "Wrong email or password."
        "ERROR_USER_NOT_FOUND" -> "No account with that email. Tap Create account."
        "ERROR_EMAIL_ALREADY_IN_USE" -> "An account with this email already exists. Sign in instead, or use Forgot password."
        "ERROR_WEAK_PASSWORD" -> "That password is too weak. Use at least ${EmailRules.MIN_PASSWORD} characters with a letter and a number."
        "ERROR_ACCOUNT_EXISTS_WITH_DIFFERENT_CREDENTIAL" -> DIFFERENT_METHOD
        "ERROR_CREDENTIAL_ALREADY_IN_USE" -> "That sign-in is already linked to a different ARC LIFE account."
        "ERROR_PROVIDER_ALREADY_LINKED" -> "That method is already linked to your account."
        "ERROR_REQUIRES_RECENT_LOGIN" -> "For your safety, please confirm it's you and try again."
        "ERROR_OPERATION_NOT_ALLOWED" -> "This sign-in method isn't turned on yet. Please use another option."
        else -> OtpMachine.messageFor(errorCode, fallback)
    }
}

/** Remote Config flags with safe defaults (the app works the same when Remote Config can't be reached). */
object LoginFlags {
    const val PHONE_LOGIN_ENABLED = "phone_login_enabled"
    const val PHONE_LOGIN_DEFAULT = true

    /** [raw] is the Remote Config string value, or null when it isn't set or couldn't be fetched. */
    fun phoneLoginEnabled(raw: String?): Boolean = when (raw?.trim()?.lowercase()) {
        "false", "0", "no", "off" -> false
        "true", "1", "yes", "on" -> true
        else -> PHONE_LOGIN_DEFAULT
    }
}
