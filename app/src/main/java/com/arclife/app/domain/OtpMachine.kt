package com.arclife.app.domain

/**
 * Login state machine for phone + OTP (pure, unit tested). The Firebase callbacks and the UI
 * both only send [OtpEvent]s; [OtpMachine.reduce] decides the next [OtpState].
 */
sealed interface OtpState {
    data class EnterPhone(val error: String? = null) : OtpState
    data class Sending(val phone: String, val resends: Int = 0) : OtpState
    /** Code sent; [resendAt] is the epoch ms when "Resend" becomes available. */
    data class EnterCode(
        val phone: String,
        val verificationId: String,
        val resendAt: Long,
        val error: String? = null,
        val verifying: Boolean = false,
        /** Resends used so far (max [OtpMachine.MAX_RESENDS]). */
        val resends: Int = 0
    ) : OtpState
    data class Verifying(val phone: String) : OtpState
    data object SignedIn : OtpState
}

sealed interface OtpEvent {
    data class Submit(val phone: String) : OtpEvent
    data class CodeSent(val verificationId: String, val now: Long) : OtpEvent
    /** Android read the SMS (or instant verification): sign-in starts without typing. */
    data object AutoVerified : OtpEvent
    data class EnterCode(val code: String) : OtpEvent
    data class Resend(val now: Long) : OtpEvent
    data class Failed(val message: String) : OtpEvent
    data object Success : OtpEvent
    data object ChangeNumber : OtpEvent
}

object OtpMachine {
    const val RESEND_SECONDS = 60
    const val MAX_RESENDS = 3
    const val CODE_TIMEOUT_SECONDS = 60L

    fun secondsUntilResend(state: OtpState, now: Long): Int =
        if (state is OtpState.EnterCode) (((state.resendAt - now) + 999) / 1000).toInt().coerceAtLeast(0) else 0

    fun canResend(state: OtpState, now: Long): Boolean =
        state is OtpState.EnterCode && !state.verifying && now >= state.resendAt && state.resends < MAX_RESENDS

    fun reduce(state: OtpState, event: OtpEvent): OtpState = when (event) {
        is OtpEvent.Submit -> when (state) {
            is OtpState.EnterPhone -> OtpState.Sending(event.phone)
            else -> state
        }
        is OtpEvent.CodeSent -> when (state) {
            is OtpState.Sending -> OtpState.EnterCode(state.phone, event.verificationId, event.now + RESEND_SECONDS * 1000L, resends = state.resends)
            // A resend: new id, timer restarts, old error cleared.
            is OtpState.EnterCode -> state.copy(verificationId = event.verificationId, resendAt = event.now + RESEND_SECONDS * 1000L, error = null, verifying = false)
            else -> state
        }
        OtpEvent.AutoVerified -> when (state) {
            is OtpState.Sending -> OtpState.Verifying(state.phone)
            is OtpState.EnterCode -> state.copy(verifying = true, error = null)
            else -> state
        }
        is OtpEvent.EnterCode -> when (state) {
            is OtpState.EnterCode ->
                if (!PhoneRules.isValidOtp(event.code)) state.copy(error = "Enter the 6-digit code from the SMS.")
                else state.copy(verifying = true, error = null)
            else -> state
        }
        is OtpEvent.Resend -> when (state) {
            is OtpState.EnterCode -> if (canResend(state, event.now)) OtpState.Sending(state.phone, state.resends + 1) else state
            else -> state
        }
        is OtpEvent.Failed -> when (state) {
            is OtpState.EnterCode -> state.copy(error = event.message, verifying = false)
            is OtpState.Sending, is OtpState.Verifying, is OtpState.EnterPhone -> OtpState.EnterPhone(event.message)
            OtpState.SignedIn -> state
        }
        OtpEvent.Success -> OtpState.SignedIn
        OtpEvent.ChangeNumber -> OtpState.EnterPhone()
    }

    /** Friendly text for Firebase error codes (FirebaseAuthException.errorCode) and common failures. */
    fun messageFor(errorCode: String?, fallback: String? = null): String = when (errorCode) {
        "ERROR_INVALID_VERIFICATION_CODE" -> "That code is wrong. Check the SMS and try again."
        "ERROR_SESSION_EXPIRED", "ERROR_CODE_EXPIRED" -> "The code expired. Tap Resend to get a new one."
        "ERROR_INVALID_PHONE_NUMBER", "ERROR_MISSING_PHONE_NUMBER" -> "That mobile number isn't valid. Check the country code and number."
        "ERROR_TOO_MANY_REQUESTS" -> "Too many attempts from this phone. Please wait a while and try again, or use Google or Email."
        "ERROR_QUOTA_EXCEEDED", "ERROR_OPERATION_NOT_ALLOWED", "BILLING_NOT_ENABLED" -> PHONE_UNAVAILABLE
        "ERROR_INVALID_SESSION_INFO", "ERROR_MISSING_VERIFICATION_CODE" -> "That code is wrong or expired. Tap Resend to get a new one."
        "ERROR_NETWORK_REQUEST_FAILED", "NETWORK" -> "No internet connection. Connect and try again."
        "ERROR_APP_NOT_AUTHORIZED", "ERROR_MISSING_CLIENT_IDENTIFIER" ->
            "This app build isn't authorised for phone login yet (add its SHA fingerprints in Firebase)."
        "ERROR_USER_DISABLED" -> "This account has been disabled."
        else -> if (isPhoneUnavailable(fallback)) PHONE_UNAVAILABLE
            else fallback?.takeIf { it.isNotBlank() } ?: "Something went wrong. Please try again."
    }

    const val PHONE_UNAVAILABLE = "Mobile OTP isn't available right now. Please use Google or Email."

    /** Billing, quota or "operation not allowed" text in a raw Firebase message (SMS can't be sent). */
    fun isPhoneUnavailable(message: String?): Boolean {
        val m = message?.uppercase() ?: return false
        return listOf("BILLING", "QUOTA", "OPERATION_NOT_ALLOWED", "OPERATION NOT ALLOWED", "SMS UNABLE", "REGION_DISABLED", "REGION IS NOT ENABLED")
            .any { it in m }
    }
}
