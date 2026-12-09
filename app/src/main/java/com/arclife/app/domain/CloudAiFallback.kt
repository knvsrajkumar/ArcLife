package com.arclife.app.domain

/**
 * Decides when ARC AI's Cloud Functions are simply not there yet (not deployed or not reachable),
 * so the app falls back quietly instead of showing an error (pure, unit tested).
 */
object CloudAiFallback {
    const val NOT_READY = "Cloud AI isn't set up yet. Try again later."

    /**
     * [code] is FirebaseFunctionsException.Code.name. NOT_FOUND and UNAVAILABLE mean the function
     * isn't deployed or reachable; INTERNAL with no details and no real message means the callable
     * answered without a function behind it.
     */
    fun isNotDeployed(code: String, hasDetails: Boolean, message: String?): Boolean = when (code) {
        "NOT_FOUND", "UNAVAILABLE" -> true
        "INTERNAL" -> !hasDetails && (message.isNullOrBlank() || message.trim().equals("INTERNAL", ignoreCase = true))
        else -> false
    }
}
