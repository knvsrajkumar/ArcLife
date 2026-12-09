package com.arclife.app.ui.settings

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.arclife.app.data.prefs.AppSettings
import com.arclife.app.data.prefs.SettingsRepository
import com.arclife.app.data.db.ProfileEntity
import com.arclife.app.data.repo.CycleRepository
import com.arclife.app.data.repo.ProfileRepository
import com.arclife.app.data.update.CheckOutcome
import com.arclife.app.data.update.UpdateChecker
import com.arclife.app.domain.UpdateDecision
import com.arclife.app.ui.PendingUpdate
import com.arclife.app.domain.AccentColor
import com.arclife.app.domain.TextScale
import com.arclife.app.domain.ThemeMode
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class SettingsViewModel(
    private val settingsRepo: SettingsRepository,
    private val cycle: CycleRepository,
    private val updateChecker: UpdateChecker,
    profileRepo: ProfileRepository
) : ViewModel() {
    /** Women's Health options only exist for Female profiles. */
    val profile: StateFlow<ProfileEntity?> =
        profileRepo.profile.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    val updatesConfigured: Boolean get() = updateChecker.isConfigured()

    private val _updateMessage = MutableStateFlow<String?>(null)
    val updateMessage: StateFlow<String?> = _updateMessage.asStateFlow()
    private val _checking = MutableStateFlow(false)
    val checking: StateFlow<Boolean> = _checking.asStateFlow()
    private val _found = MutableStateFlow<PendingUpdate?>(null)
    val found: StateFlow<PendingUpdate?> = _found.asStateFlow()

    fun setUpdateChecks(on: Boolean) {
        viewModelScope.launch { settingsRepo.setUpdateChecks(on) }
    }

    /** A manual check: the tap itself is the user's consent for this one request. */
    fun checkNow() {
        if (_checking.value) return
        _checking.value = true
        _updateMessage.value = null
        viewModelScope.launch {
            _updateMessage.value = when (val outcome = updateChecker.check(userInitiated = true)) {
                is CheckOutcome.NotConfigured -> "This build has no update source (it was not built by GitHub Actions)."
                is CheckOutcome.Failed -> outcome.message
                is CheckOutcome.Result -> when (val d = outcome.decision) {
                    is UpdateDecision.UpToDate -> "You have the latest version."
                    is UpdateDecision.Skipped -> "You have the latest version."
                    is UpdateDecision.Invalid -> d.reason
                    is UpdateDecision.Available -> {
                        _found.value = PendingUpdate(d.manifest, d.required)
                        "Version ${d.manifest.versionName} is available."
                    }
                }
            }
            _checking.value = false
        }
    }

    fun dismissFound() {
        _found.value = null
    }

    fun skipFound() {
        val code = _found.value?.manifest?.versionCode ?: return
        _found.value = null
        viewModelScope.launch { settingsRepo.skipVersion(code) }
    }

    val settings: StateFlow<AppSettings?> =
        settingsRepo.settings.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    fun setWomensHealth(enabled: Boolean) {
        viewModelScope.launch { settingsRepo.setWomensHealthEnabled(enabled) }
    }

    fun setCycleOnHome(show: Boolean) {
        viewModelScope.launch { settingsRepo.setCycleOnHome(show) }
    }

    fun deleteCycleData() {
        viewModelScope.launch { cycle.deleteAll() }
    }

    fun setThemeMode(m: ThemeMode) {
        viewModelScope.launch { settingsRepo.setThemeMode(m) }
    }

    fun setAccent(a: AccentColor) {
        viewModelScope.launch { settingsRepo.setAccent(a) }
    }

    fun setDynamicColor(on: Boolean) {
        viewModelScope.launch { settingsRepo.setDynamicColor(on) }
    }

    fun setAmoled(on: Boolean) {
        viewModelScope.launch { settingsRepo.setAmoled(on) }
    }

    fun setTextScale(s: TextScale) {
        viewModelScope.launch { settingsRepo.setTextScale(s) }
    }
}
