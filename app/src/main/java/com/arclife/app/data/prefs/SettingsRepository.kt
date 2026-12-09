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
import com.arclife.app.domain.AccentColor
import com.arclife.app.domain.TextScale
import com.arclife.app.domain.ThemeMode
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import java.io.IOException

private val Context.settingsStore: DataStore<Preferences> by preferencesDataStore(name = "settings")

/** App preferences (not health data). Defaults are the privacy-safe choice. */
data class AppSettings(
    /** Menstrual tracking: OFF by default, turned on only by the user. */
    val womensHealthEnabled: Boolean = false,
    /** Show a cycle summary on the Home screen (off by default for privacy). */
    val cycleOnHome: Boolean = false,
    val themeMode: ThemeMode = ThemeMode.SYSTEM,
    val accent: AccentColor = AccentColor.INDIGO,
    /** Material You colours from the wallpaper (Android 12+). */
    val dynamicColor: Boolean = false,
    /** Pure black backgrounds in dark mode (saves power on OLED screens). */
    val amoledBlack: Boolean = false,
    val textScale: TextScale = TextScale.NORMAL,
    // ---- Automatic backup (Phase 6): off until the user picks a folder ----
    val autoBackupEnabled: Boolean = false,
    /** Folder the user chose (a Storage Access Framework tree URI). */
    val autoBackupUri: String? = null,
    val autoBackupWeekly: Boolean = true,
    val autoBackupIncludeCycle: Boolean = false,
    val lastAutoBackupAt: Long = 0L,
    val lastAutoBackupError: String? = null
,
    // ---- GitHub update checks (Phase 8): OFF until the user turns them on ----
    val updateChecksEnabled: Boolean = false,
    val lastUpdateCheckAt: Long = 0L,
    val skippedVersionCode: Int = 0
,
    // ---- Export before uninstall: the last verified full export (file URI + time) ----
    val lastFullExportAt: Long = 0L,
    val lastFullExportUri: String? = null
)

class SettingsRepository(context: Context) {
    private val store = context.applicationContext.settingsStore

    private object Keys {
        val WOMENS_HEALTH = booleanPreferencesKey("womens_health_enabled")
        val CYCLE_ON_HOME = booleanPreferencesKey("cycle_on_home")
        val THEME_MODE = stringPreferencesKey("theme_mode")
        val ACCENT = stringPreferencesKey("accent")
        val DYNAMIC_COLOR = booleanPreferencesKey("dynamic_color")
        val AMOLED = booleanPreferencesKey("amoled_black")
        val TEXT_SCALE = stringPreferencesKey("text_scale")
        val AUTO_BACKUP = booleanPreferencesKey("auto_backup_enabled")
        val AUTO_BACKUP_URI = stringPreferencesKey("auto_backup_uri")
        val AUTO_BACKUP_WEEKLY = booleanPreferencesKey("auto_backup_weekly")
        val AUTO_BACKUP_CYCLE = booleanPreferencesKey("auto_backup_include_cycle")
        val LAST_AUTO_BACKUP_AT = longPreferencesKey("last_auto_backup_at")
        val LAST_AUTO_BACKUP_ERROR = stringPreferencesKey("last_auto_backup_error")
        val UPDATE_CHECKS = booleanPreferencesKey("update_checks_enabled")
        val LAST_UPDATE_CHECK = longPreferencesKey("last_update_check_at")
        val SKIPPED_VERSION = intPreferencesKey("skipped_version_code")
        val LAST_FULL_EXPORT_AT = longPreferencesKey("last_full_export_at")
        val LAST_FULL_EXPORT_URI = stringPreferencesKey("last_full_export_uri")
    }

    val settings: Flow<AppSettings> = store.data
        .catch { e -> if (e is IOException) emit(emptyPreferences()) else throw e }
        .map { p ->
            AppSettings(
                womensHealthEnabled = p[Keys.WOMENS_HEALTH] ?: false,
                cycleOnHome = p[Keys.CYCLE_ON_HOME] ?: false,
                themeMode = ThemeMode.from(p[Keys.THEME_MODE]),
                accent = AccentColor.from(p[Keys.ACCENT]),
                dynamicColor = p[Keys.DYNAMIC_COLOR] ?: false,
                amoledBlack = p[Keys.AMOLED] ?: false,
                textScale = TextScale.from(p[Keys.TEXT_SCALE]),
                autoBackupEnabled = p[Keys.AUTO_BACKUP] ?: false,
                autoBackupUri = p[Keys.AUTO_BACKUP_URI],
                autoBackupWeekly = p[Keys.AUTO_BACKUP_WEEKLY] ?: true,
                autoBackupIncludeCycle = p[Keys.AUTO_BACKUP_CYCLE] ?: false,
                lastAutoBackupAt = p[Keys.LAST_AUTO_BACKUP_AT] ?: 0L,
                lastAutoBackupError = p[Keys.LAST_AUTO_BACKUP_ERROR],
                updateChecksEnabled = p[Keys.UPDATE_CHECKS] ?: false,
                lastUpdateCheckAt = p[Keys.LAST_UPDATE_CHECK] ?: 0L,
                skippedVersionCode = p[Keys.SKIPPED_VERSION] ?: 0,
                lastFullExportAt = p[Keys.LAST_FULL_EXPORT_AT] ?: 0L,
                lastFullExportUri = p[Keys.LAST_FULL_EXPORT_URI]
            )
        }

    suspend fun current(): AppSettings = settings.first()

    suspend fun setWomensHealthEnabled(enabled: Boolean) {
        store.edit {
            it[Keys.WOMENS_HEALTH] = enabled
            if (!enabled) it[Keys.CYCLE_ON_HOME] = false
        }
    }

    suspend fun setCycleOnHome(show: Boolean) {
        store.edit { it[Keys.CYCLE_ON_HOME] = show }
    }

    suspend fun setThemeMode(mode: ThemeMode) {
        store.edit { it[Keys.THEME_MODE] = mode.name }
    }

    suspend fun setAccent(accent: AccentColor) {
        store.edit { it[Keys.ACCENT] = accent.name }
    }

    suspend fun setDynamicColor(on: Boolean) {
        store.edit { it[Keys.DYNAMIC_COLOR] = on }
    }

    suspend fun setAmoled(on: Boolean) {
        store.edit { it[Keys.AMOLED] = on }
    }

    suspend fun setTextScale(scale: TextScale) {
        store.edit { it[Keys.TEXT_SCALE] = scale.name }
    }

    suspend fun setAutoBackup(enabled: Boolean, uri: String?, weekly: Boolean, includeCycle: Boolean) {
        store.edit {
            it[Keys.AUTO_BACKUP] = enabled
            if (uri != null) it[Keys.AUTO_BACKUP_URI] = uri else it.remove(Keys.AUTO_BACKUP_URI)
            it[Keys.AUTO_BACKUP_WEEKLY] = weekly
            it[Keys.AUTO_BACKUP_CYCLE] = includeCycle
        }
    }

    suspend fun recordAutoBackup(atMillis: Long, error: String?) {
        store.edit {
            if (error == null) {
                it[Keys.LAST_AUTO_BACKUP_AT] = atMillis
                it.remove(Keys.LAST_AUTO_BACKUP_ERROR)
            } else {
                it[Keys.LAST_AUTO_BACKUP_ERROR] = error
            }
        }
    }

    suspend fun setUpdateChecks(enabled: Boolean) {
        store.edit { it[Keys.UPDATE_CHECKS] = enabled }
    }

    suspend fun recordUpdateCheck(atMillis: Long) {
        store.edit { it[Keys.LAST_UPDATE_CHECK] = atMillis }
    }

    suspend fun skipVersion(versionCode: Int) {
        store.edit { it[Keys.SKIPPED_VERSION] = versionCode }
    }

    suspend fun recordFullExport(atMillis: Long, uri: String) {
        store.edit {
            it[Keys.LAST_FULL_EXPORT_AT] = atMillis
            it[Keys.LAST_FULL_EXPORT_URI] = uri
        }
    }
}
