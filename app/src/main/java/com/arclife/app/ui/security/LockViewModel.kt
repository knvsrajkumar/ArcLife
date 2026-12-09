package com.arclife.app.ui.security

import android.os.SystemClock
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.arclife.app.data.prefs.SecurityRepository
import com.arclife.app.data.prefs.SecuritySettings
import com.arclife.app.data.prefs.UnlockResult
import com.arclife.app.domain.SecurityRules
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

enum class LockState { CHECKING, LOCKED, UNLOCKED }

/** Activity-scoped: decides when the app must show the lock screen. */
class LockViewModel(private val repo: SecurityRepository) : ViewModel() {
    val security: StateFlow<SecuritySettings?> =
        repo.settings.stateIn(viewModelScope, SharingStarted.Eagerly, null)

    private val _state = MutableStateFlow(LockState.CHECKING)
    val state: StateFlow<LockState> = _state.asStateFlow()

    private var backgroundSince: Long? = null

    init {
        viewModelScope.launch {
            _state.value = if (repo.current().lockEnabled) LockState.LOCKED else LockState.UNLOCKED
        }
    }

    /** Called from Activity.onStop (not for rotation / configuration changes). */
    fun onBackground() {
        if (_state.value == LockState.UNLOCKED) backgroundSince = SystemClock.elapsedRealtime()
    }

    /** Called from Activity.onStart. */
    fun onForeground() {
        val s = security.value
        val since = backgroundSince
        backgroundSince = null
        if (s == null || !s.lockEnabled || _state.value != LockState.UNLOCKED) return
        if (SecurityRules.shouldRelock(since, SystemClock.elapsedRealtime(), s.timeout)) {
            _state.value = LockState.LOCKED
        }
    }

    suspend fun submitPin(pin: String): UnlockResult {
        val r = repo.tryUnlock(pin, System.currentTimeMillis())
        if (r is UnlockResult.Success) _state.value = LockState.UNLOCKED
        return r
    }

    fun onBiometricSuccess() {
        _state.value = LockState.UNLOCKED
        viewModelScope.launch { repo.resetFailures() }
    }
}
