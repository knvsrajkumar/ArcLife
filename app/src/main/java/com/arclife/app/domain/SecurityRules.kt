package com.arclife.app.domain

import java.security.MessageDigest
import java.security.SecureRandom
import java.util.Base64
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.PBEKeySpec

/** A stored PIN: never the PIN itself, only a salted PBKDF2 hash. */
data class PinHash(val hashB64: String, val saltB64: String, val iterations: Int)

enum class LockTimeout(val label: String, val seconds: Int) {
    IMMEDIATE("Immediately", 0),
    ONE_MINUTE("After 1 minute", 60),
    FIVE_MINUTES("After 5 minutes", 300),
    FIFTEEN_MINUTES("After 15 minutes", 900);

    companion object {
        fun from(name: String?): LockTimeout = entries.firstOrNull { it.name == name } ?: ONE_MINUTE
    }
}

object SecurityRules {
    const val MIN_PIN = 4
    const val MAX_PIN = 8
    const val ITERATIONS = 100_000
    private const val KEY_BITS = 256
    const val FREE_ATTEMPTS = 5
    private const val BASE_LOCKOUT_MS = 30_000L
    private const val MAX_LOCKOUT_MS = 15 * 60_000L

    /** Returns why a new PIN is not acceptable, or null. */
    fun validateNewPin(pin: String): String? = when {
        pin.length < MIN_PIN || pin.length > MAX_PIN -> "Use $MIN_PIN to $MAX_PIN digits"
        !pin.all { it in '0'..'9' } -> "Use digits only"
        pin.toSet().size == 1 -> "Don't use the same digit repeated"
        isSequence(pin) -> "Don't use a simple sequence like 1234"
        else -> null
    }

    private fun isSequence(pin: String): Boolean {
        val d = pin.map { it - '0' }
        val up = d.zipWithNext().all { (a, b) -> b == (a + 1) % 10 }
        val down = d.zipWithNext().all { (a, b) -> b == (a + 9) % 10 }
        return up || down
    }

    fun newSalt(): ByteArray = ByteArray(16).also { SecureRandom().nextBytes(it) }

    fun hash(pin: String, salt: ByteArray, iterations: Int = ITERATIONS): PinHash {
        val spec = PBEKeySpec(pin.toCharArray(), salt, iterations, KEY_BITS)
        try {
            val bytes = SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256").generateSecret(spec).encoded
            return PinHash(b64(bytes), b64(salt), iterations)
        } finally {
            spec.clearPassword()
        }
    }

    fun verify(pin: String, stored: PinHash): Boolean {
        val salt = Base64.getDecoder().decode(stored.saltB64)
        val candidate = hash(pin, salt, stored.iterations)
        return MessageDigest.isEqual(
            Base64.getDecoder().decode(candidate.hashB64),
            Base64.getDecoder().decode(stored.hashB64)
        )
    }

    /**
     * Wait time after [failedAttempts] wrong PINs in a row: none for the first 5, then
     * 30 s, doubling every further 5 attempts, capped at 15 minutes.
     */
    fun lockoutMillis(failedAttempts: Int): Long {
        if (failedAttempts < FREE_ATTEMPTS) return 0L
        val steps = (failedAttempts - FREE_ATTEMPTS) / FREE_ATTEMPTS
        val ms = BASE_LOCKOUT_MS shl minOf(steps, 10)
        return minOf(ms, MAX_LOCKOUT_MS)
    }

    /** True when the app should ask for the PIN again after being in the background. */
    fun shouldRelock(backgroundSinceMs: Long?, nowMs: Long, timeout: LockTimeout): Boolean {
        if (backgroundSinceMs == null) return false
        return nowMs - backgroundSinceMs >= timeout.seconds * 1000L
    }

    private fun b64(bytes: ByteArray): String = Base64.getEncoder().encodeToString(bytes)
}
