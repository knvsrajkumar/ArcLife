package com.arclife.app.data

import android.content.Context
import com.arclife.app.data.branding.BrandingManager
import com.arclife.app.data.ai.AiKeyStore
import com.arclife.app.data.ai.AiSettingsRepository
import com.arclife.app.data.ai.GroqClient
import com.arclife.app.data.food.FoodScanner
import com.arclife.app.data.media.ThemeImageStore
import com.arclife.app.data.media.UserFontStore
import okhttp3.OkHttpClient
import java.util.concurrent.TimeUnit
import com.arclife.app.data.alarm.ReminderScheduler
import com.arclife.app.data.backup.BackupManager
import com.arclife.app.data.db.ArcDatabase
import com.arclife.app.data.prefs.AppearanceRepository
import com.arclife.app.data.prefs.SecurityRepository
import com.arclife.app.data.prefs.SettingsRepository
import com.arclife.app.data.repo.CycleRepository
import com.arclife.app.data.repo.PlannerRepository
import com.arclife.app.data.repo.ChatRepository
import com.arclife.app.data.repo.ProfileRepository
import com.arclife.app.data.repo.ThemeRepository
import com.arclife.app.data.repo.TrackingRepository
import com.arclife.app.data.update.UpdateChecker

/** Simple manual dependency container (no DI framework = fewer moving parts). */
class AppContainer(context: Context) {
    private val appContext = context.applicationContext
    val database: ArcDatabase by lazy { ArcDatabase.build(appContext) }
    val profileRepository: ProfileRepository by lazy { ProfileRepository(database) }
    val trackingRepository: TrackingRepository by lazy { TrackingRepository(database) }
    val reminderScheduler: ReminderScheduler by lazy { ReminderScheduler(appContext, database) }
    val plannerRepository: PlannerRepository by lazy { PlannerRepository(database, reminderScheduler) }
    val cycleRepository: CycleRepository by lazy { CycleRepository(database) }
    val settingsRepository: SettingsRepository by lazy { SettingsRepository(appContext) }
    val securityRepository: SecurityRepository by lazy { SecurityRepository(appContext) }
    val updateChecker: UpdateChecker by lazy { UpdateChecker(settingsRepository) }
    val appearanceRepository: AppearanceRepository by lazy { AppearanceRepository(appContext) }
    val themeRepository: ThemeRepository by lazy { ThemeRepository(database) }
    val chatRepository: ChatRepository by lazy { ChatRepository(database) }
    val aiKeyStore: AiKeyStore by lazy { AiKeyStore(appContext) }
    val groqKeyStore: AiKeyStore by lazy { AiKeyStore(appContext, "groq_key.bin") }
    val httpClient: OkHttpClient by lazy {
        OkHttpClient.Builder()
            .connectTimeout(15, TimeUnit.SECONDS)
            .writeTimeout(30, TimeUnit.SECONDS)
            .readTimeout(45, TimeUnit.SECONDS)
            .callTimeout(75, TimeUnit.SECONDS)
            .build()
    }
    val premiumRepository: com.arclife.app.data.billing.PremiumRepository by lazy { com.arclife.app.data.billing.PremiumRepository(appContext, authRepository, cloudSync, aiSettings) }
    val serverAi: com.arclife.app.data.ai.ServerAi by lazy { com.arclife.app.data.ai.ServerAi(authRepository) }
    val groqClient: GroqClient by lazy { GroqClient(appContext, httpClient, aiSettings, groqKeyStore, serverAi) }
    val aiService: com.arclife.app.data.ai.AiService by lazy { com.arclife.app.data.ai.AiService(appContext, aiSettings, groqClient, serverAi) }
    val themeLookupService: com.arclife.app.data.ai.ThemeLookupService by lazy {
        com.arclife.app.data.ai.ThemeLookupService(groqClient, aiSettings, database.themeLookupDao())
    }
    val chatStore: com.arclife.app.data.ai.ChatStore by lazy { com.arclife.app.data.ai.ChatStore(appContext) }
    val foodScanner: FoodScanner by lazy { FoodScanner(appContext, httpClient, groqClient) }
    val aiSettings: AiSettingsRepository by lazy { AiSettingsRepository(appContext, aiKeyStore, groqKeyStore) }
    val themeImageStore: ThemeImageStore by lazy { ThemeImageStore(appContext) }
    val userFontStore: UserFontStore by lazy { UserFontStore(appContext) }
    val brandingManager: BrandingManager by lazy { BrandingManager(appContext, appearanceRepository) }
    val authRepository: com.arclife.app.data.cloud.AuthRepository by lazy { com.arclife.app.data.cloud.AuthRepository() }
    val remoteFlags: com.arclife.app.data.cloud.RemoteFlags by lazy { com.arclife.app.data.cloud.RemoteFlags() }
    val cloudSync: com.arclife.app.data.cloud.CloudSync by lazy { com.arclife.app.data.cloud.CloudSync(appContext, authRepository, backupManager) }
    val backupManager: BackupManager by lazy {
        BackupManager(appContext, database, reminderScheduler, appearanceRepository, brandingManager, themeImageStore)
    }
}
