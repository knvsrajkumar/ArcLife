package com.arclife.app.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.CreationExtras
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.arclife.app.ArcLifeApp
import com.arclife.app.data.db.ProfileEntity
import com.arclife.app.data.prefs.AppSettings
import com.arclife.app.data.prefs.Appearance
import com.arclife.app.data.prefs.AppearanceRepository
import com.arclife.app.data.branding.BrandingManager
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import com.arclife.app.data.prefs.SettingsRepository
import com.arclife.app.data.db.WeightEntryEntity
import com.arclife.app.data.repo.ProfileRepository
import com.arclife.app.data.update.CheckOutcome
import com.arclife.app.data.update.UpdateChecker
import com.arclife.app.domain.UpdateDecision
import com.arclife.app.domain.UpdateManifest
import com.arclife.app.domain.UpdateRules
import com.arclife.app.ui.appearance.BrandingViewModel
import com.arclife.app.ui.appearance.TextStyleViewModel
import com.arclife.app.ui.appearance.ThemeStudioViewModel
import com.arclife.app.ui.analytics.AnalyticsViewModel
import com.arclife.app.ui.assistant.AiSettingsViewModel
import com.arclife.app.ui.assistant.AssistantViewModel
import com.arclife.app.ui.backup.BackupViewModel
import com.arclife.app.ui.home.HomeViewModel
import com.arclife.app.ui.settings.SettingsViewModel
import com.arclife.app.ui.women.CycleViewModel
import com.arclife.app.ui.planner.CalendarViewModel
import com.arclife.app.ui.planner.ChecklistViewModel
import com.arclife.app.ui.planner.RemindersViewModel
import com.arclife.app.ui.planner.TimetableViewModel
import com.arclife.app.ui.profile.DataSafetyViewModel
import com.arclife.app.ui.profile.ProfileFormViewModel
import com.arclife.app.ui.profile.SetupViewModel
import com.arclife.app.ui.security.LockViewModel
import com.arclife.app.ui.security.SecurityViewModel
import com.arclife.app.ui.tracking.DietViewModel
import com.arclife.app.ui.diet.FoodScanViewModel
import com.arclife.app.ui.tracking.SleepViewModel
import com.arclife.app.ui.tracking.WaterViewModel
import com.arclife.app.ui.tracking.WorkoutViewModel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

sealed interface MainUiState {
    data object Loading : MainUiState
    data class Ready(val profile: ProfileEntity?, val weights: List<WeightEntryEntity>) : MainUiState
}

data class PendingUpdate(val manifest: UpdateManifest, val required: Boolean)

class MainViewModel(
    private val repo: ProfileRepository,
    private val settingsRepo: SettingsRepository,
    private val updateChecker: UpdateChecker,
    appearanceRepo: AppearanceRepository,
    branding: BrandingManager,
    auth: com.arclife.app.data.cloud.AuthRepository
) : ViewModel() {
    /** Signed in with Firebase (phone + OTP). The login screen shows after the splash while false. */
    val signedIn: StateFlow<Boolean> = auth.user.map { it != null }
        .stateIn(viewModelScope, SharingStarted.Eagerly, auth.uid != null)

    /** Theme, text and branding; null until DataStore answers (the splash waits for it). */
    val appearance: StateFlow<Appearance?> =
        appearanceRepo.appearance.stateIn(viewModelScope, SharingStarted.Eagerly, null)

    /** The custom logo, decoded off the main thread whenever it changes. */
    val logo: StateFlow<ImageBitmap?> = appearanceRepo.appearance
        .map { it.branding.logoVersion }
        .distinctUntilChanged()
        .map { v -> if (v > 0L) branding.loadLogo()?.asImageBitmap() else null }
        .stateIn(viewModelScope, SharingStarted.Eagerly, null)

    /** null until DataStore answers (the default theme is used meanwhile). */
    val settings: StateFlow<AppSettings?> =
        settingsRepo.settings.stateIn(viewModelScope, SharingStarted.Eagerly, null)

    private val _update = MutableStateFlow<PendingUpdate?>(null)
    val update: StateFlow<PendingUpdate?> = _update.asStateFlow()

    init {
        // Carry over 1.1 text-size and pure-black settings into the new design engine (once).
        viewModelScope.launch { appearanceRepo.migrateLegacy(settingsRepo.current()) }
        // At most once a day, and only if the user turned update checks on.
        viewModelScope.launch {
            val s = settingsRepo.current()
            if (UpdateRules.shouldAutoCheck(s.updateChecksEnabled, s.lastUpdateCheckAt, System.currentTimeMillis())) {
                val outcome = updateChecker.check(userInitiated = false)
                val decision = (outcome as? CheckOutcome.Result)?.decision
                if (decision is UpdateDecision.Available) _update.value = PendingUpdate(decision.manifest, decision.required)
            }
        }
    }

    fun dismissUpdate() {
        _update.value = null
    }

    fun skipUpdate() {
        val code = _update.value?.manifest?.versionCode ?: return
        _update.value = null
        viewModelScope.launch { settingsRepo.skipVersion(code) }
    }

    private val combined: Flow<MainUiState> =
        combine(repo.profile, repo.weights) { p, w -> MainUiState.Ready(p, w) }

    val uiState: StateFlow<MainUiState> =
        combined.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), MainUiState.Loading)

    fun addWeight(weightKg: Float, epochDay: Long, note: String) {
        viewModelScope.launch { repo.addWeight(weightKg, epochDay, note) }
    }

    fun deleteWeight(id: String) {
        viewModelScope.launch { repo.deleteWeight(id) }
    }
}

object AppViewModelProvider {
    val Factory: ViewModelProvider.Factory = viewModelFactory {
        initializer {
            val c = arcApp().container
            MainViewModel(c.profileRepository, c.settingsRepository, c.updateChecker, c.appearanceRepository, c.brandingManager, c.authRepository)
        }
        initializer { com.arclife.app.ui.premium.PaywallViewModel(arcApp().container.premiumRepository) }
        initializer { com.arclife.app.ui.auth.LoginViewModel(arcApp().container.authRepository, arcApp().container.cloudSync, arcApp().container.remoteFlags, arcApp().appScope) }
        initializer {
            val app = arcApp()
            com.arclife.app.ui.settings.AccountViewModel(app.container.authRepository, app.container.cloudSync, app.appScope)
        }
        initializer { ProfileFormViewModel(arcApp().container.profileRepository, arcApp().container.cycleRepository) }
        initializer { SetupViewModel(arcApp().container.profileRepository) }
        initializer { DataSafetyViewModel(arcApp().container.backupManager, arcApp().container.settingsRepository) }
        initializer {
            val c = arcApp().container
            HomeViewModel(c.trackingRepository, c.plannerRepository, c.cycleRepository, c.settingsRepository)
        }
        initializer {
            val c = arcApp().container
            CycleViewModel(c.cycleRepository, c.profileRepository, c.settingsRepository)
        }
        initializer {
            val c = arcApp().container
            SettingsViewModel(c.settingsRepository, c.cycleRepository, c.updateChecker, c.profileRepository)
        }
        initializer { AnalyticsViewModel(arcApp().container.profileRepository, arcApp().container.trackingRepository) }
        initializer {
            val c = arcApp().container
            AssistantViewModel(
                c.profileRepository, c.trackingRepository, c.plannerRepository, c.chatRepository, c.appearanceRepository,
                c.themeRepository, c.brandingManager, c.backupManager, c.aiSettings, c.serverAi, c.aiService, c.groqClient, c.themeLookupService
            )
        }
        initializer { LockViewModel(arcApp().container.securityRepository) }
        initializer { SecurityViewModel(arcApp().container.securityRepository) }
        initializer {
            val app = arcApp()
            BackupViewModel(app, app.container.backupManager, app.container.settingsRepository, app.container.profileRepository)
        }
        initializer { TimetableViewModel(arcApp().container.plannerRepository) }
        initializer { CalendarViewModel(arcApp().container.plannerRepository, arcApp().container.trackingRepository) }
        initializer { RemindersViewModel(arcApp().container.plannerRepository) }
        initializer { ChecklistViewModel(arcApp().container.plannerRepository) }
        initializer { DietViewModel(arcApp().container.trackingRepository, arcApp().container.profileRepository) }
        initializer { WorkoutViewModel(arcApp().container.trackingRepository, arcApp().container.profileRepository) }
        initializer { WaterViewModel(arcApp().container.trackingRepository, arcApp().container.profileRepository) }
        initializer { SleepViewModel(arcApp().container.trackingRepository, arcApp().container.profileRepository) }
        initializer {
            val c = arcApp().container
            ThemeStudioViewModel(c.appearanceRepository, c.themeRepository, c.backupManager, c.settingsRepository, c.themeImageStore, c.groqClient, c.themeLookupService)
        }
        initializer { TextStyleViewModel(arcApp().container.appearanceRepository, arcApp().container.userFontStore, arcApp().container.httpClient) }
        initializer { AiSettingsViewModel(arcApp().container.aiSettings, arcApp().container.groqKeyStore, arcApp().container.serverAi) }
        initializer {
            val c = arcApp().container
            FoodScanViewModel(arcApp(), c.foodScanner, c.groqClient, c.trackingRepository)
        }
        initializer { com.arclife.app.ui.assistant.DirectChatViewModel(arcApp(), arcApp().container.aiService, arcApp().container.chatStore) }
        initializer { BrandingViewModel(arcApp().container.appearanceRepository, arcApp().container.brandingManager) }
    }
}

private fun CreationExtras.arcApp(): ArcLifeApp =
    this[ViewModelProvider.AndroidViewModelFactory.APPLICATION_KEY] as ArcLifeApp
