package com.arclife.app.data.prefs

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.arclife.app.domain.LockTimeout
import com.arclife.app.domain.PinHash
import com.arclife.app.domain.SecurityRules
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext
import java.io.IOException

private val Context.securityStore: DataStore<Preferences> by preferencesDataStore(name = "security")

data class SecuritySettings(
    val pin: PinHash? = null,
    val biometricEnabled: Boolean = false,
    val timeout: LockTimeout = LockTimeout.ONE_MINUTE,
    /** Hides app content in the recent-apps screen and blocks screenshots. */
    val secureWindow: Boolean = false,
    val failedAttempts: Int = 0,
    val lockedUntil: Long = 0L
) {
    val lockEnabled: Boolean get() = pin != null
}

sealed interface UnlockResult {
    data object Success : UnlockResult
    data class Wrong(val attemptsBeforeWait: Int) : UnlockResult
    data class LockedOut(val untilMillis: Long) : UnlockResult
}

/** App-lock settings. Only a salted PBKDF2 hash of the PIN is stored, never the PIN. */
class SecurityRepository(context: Context) {
    private val store = context.applicationContext.securityStore

    private object Keys {
        val HASH = stringPreferencesKey("pin_hash")
        val SALT = stringPreferencesKey("pin_salt")
        val ITERATIONS = intPreferencesKey("pin_iterations")
        val BIOMETRIC = booleanPreferencesKey("biometric_enabled")
        val TIMEOUT = stringPreferencesKey("lock_timeout")
        val SECURE_WINDOW = booleanPreferencesKey("secure_window")
        val FAILED = intPreferencesKey("failed_attempts")
        val LOCKED_UNTIL = longPreferencesKey("locked_until")
    }

    val settings: Flow<SecuritySettings> = store.data
        .catch { e -> if (e is IOException) emit(emptyPreferences()) else throw e }
        .map { p ->
            val hash = p[Keys.HASH]
            val salt = p[Keys.SALT]
            SecuritySettings(
                pin = if (hash != null && salt != null) PinHash(hash, salt, p[Keys.ITERATIONS] ?: SecurityRules.ITERATIONS) else null,
                biometricEnabled = p[Keys.BIOMETRIC] ?: false,
                timeout = LockTimeout.from(p[Keys.TIMEOUT]),
                secureWindow = p[Keys.SECURE_WINDOW] ?: false,
                failedAttempts = p[Keys.FAILED] ?: 0,
                lockedUntil = p[Keys.LOCKED_UNTIL] ?: 0L
            )
        }

    suspend fun current(): SecuritySettings = settings.first()

    /** Hashing is deliberately slow (brute-force protection), so it runs off the main thread. */
    suspend fun setPin(pin: String) {
        val h = withContext(Dispatchers.Default) { SecurityRules.hash(pin, SecurityRules.newSalt()) }
        store.edit {
            it[Keys.HASH] = h.hashB64
            it[Keys.SALT] = h.saltB64
            it[Keys.ITERATIONS] = h.iterations
            it[Keys.FAILED] = 0
            it[Keys.LOCKED_UNTIL] = 0L
            if (it[Keys.SECURE_WINDOW] == null) it[Keys.SECURE_WINDOW] = true
        }
    }

    suspend fun removePin() {
        store.edit {
            it.remove(Keys.HASH)
            it.remove(Keys.SALT)
            it.remove(Keys.ITERATIONS)
            it[Keys.BIOMETRIC] = false
            it[Keys.FAILED] = 0
            it[Keys.LOCKED_UNTIL] = 0L
        }
    }

    /** Checks a PIN and applies the lockout rules. */
    suspend fun tryUnlock(pin: String, nowMillis: Long): UnlockResult {
        val s = current()
        val stored = s.pin ?: return UnlockResult.Success
        if (s.lockedUntil > nowMillis) return UnlockResult.LockedOut(s.lockedUntil)
        val ok = withContext(Dispatchers.Default) { SecurityRules.verify(pin, stored) }
        if (ok) {
            resetFailures()
            return UnlockResult.Success
        }
        val failed = s.failedAttempts + 1
        val wait = SecurityRules.lockoutMillis(failed)
        val until = if (wait > 0) nowMillis + wait else 0L
        store.edit {
            it[Keys.FAILED] = failed
            it[Keys.LOCKED_UNTIL] = until
        }
        return if (wait > 0) UnlockResult.LockedOut(until)
        else UnlockResult.Wrong(SecurityRules.FREE_ATTEMPTS - failed)
    }

    suspend fun resetFailures() {
        store.edit {
            it[Keys.FAILED] = 0
            it[Keys.LOCKED_UNTIL] = 0L
        }
    }

    suspend fun setBiometric(on: Boolean) {
        store.edit { it[Keys.BIOMETRIC] = on }
    }

    suspend fun setTimeout(t: LockTimeout) {
        store.edit { it[Keys.TIMEOUT] = t.name }
    }

    suspend fun setSecureWindow(on: Boolean) {
        store.edit { it[Keys.SECURE_WINDOW] = on }
    }
}
