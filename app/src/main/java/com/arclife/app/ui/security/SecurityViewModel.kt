package com.arclife.app.ui.security

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.arclife.app.data.prefs.SecurityRepository
import com.arclife.app.data.prefs.SecuritySettings
import com.arclife.app.data.prefs.UnlockResult
import com.arclife.app.domain.LockTimeout
import com.arclife.app.domain.SecurityRules
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class SecurityViewModel(private val repo: SecurityRepository) : ViewModel() {
    val security: StateFlow<SecuritySettings?> =
        repo.settings.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    /** Sets a new PIN after checking it; [done] gets an error message or null on success. */
    fun setNewPin(pin: String, confirm: String, done: (String?) -> Unit) {
        val problem = SecurityRules.validateNewPin(pin) ?: if (pin != confirm) "The two PINs don't match" else null
        if (problem != null) {
            done(problem)
            return
        }
        viewModelScope.launch {
            repo.setPin(pin)
            done(null)
        }
    }

    /** Checks the current PIN (with the same lockout rules as the lock screen). */
    fun checkPin(pin: String, done: (String?) -> Unit) {
        viewModelScope.launch {
            done(
                when (val r = repo.tryUnlock(pin, System.currentTimeMillis())) {
                    is UnlockResult.Success -> null
                    is UnlockResult.Wrong -> "Wrong PIN"
                    is UnlockResult.LockedOut -> "Too many wrong attempts. Please wait and try again."
                }
            )
        }
    }

    fun removePin() {
        viewModelScope.launch { repo.removePin() }
    }

    fun setBiometric(on: Boolean) {
        viewModelScope.launch { repo.setBiometric(on) }
    }

    fun setTimeout(t: LockTimeout) {
        viewModelScope.launch { repo.setTimeout(t) }
    }

    fun setSecureWindow(on: Boolean) {
        viewModelScope.launch { repo.setSecureWindow(on) }
    }
}
