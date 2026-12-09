package com.arclife.app.data.prefs

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import com.arclife.app.domain.FontCatalog
import androidx.datastore.preferences.preferencesDataStore
import com.arclife.app.domain.BrandingRules
import com.arclife.app.domain.LogoShape
import com.arclife.app.domain.TextScale
import com.arclife.app.domain.TextSpec
import com.arclife.app.domain.ThemeCodec
import com.arclife.app.domain.ThemePacks
import com.arclife.app.domain.ThemeSpec
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import java.io.IOException

private val Context.appearanceStore: DataStore<Preferences> by preferencesDataStore(name = "appearance")

/** The user's own app name and logo. [logoVersion] changes whenever the logo file changes. */
data class Branding(
    /** Null = the default name. Use [displayName] to show it. */
    val customName: String? = null,
    val logoShape: LogoShape = LogoShape.CIRCLE,
    /** 0 = no custom logo. */
    val logoVersion: Long = 0L
) {
    val displayName: String get() = BrandingRules.displayName(customName)
    val hasLogo: Boolean get() = logoVersion > 0L
}

data class FontPrefs(val favourites: Set<String> = emptySet(), val recent: List<String> = emptyList())

data class Appearance(
    val theme: ThemeSpec = ThemePacks.default,
    /** Id of the saved theme the active theme came from (null = a pack or unsaved edit). */
    val activeSavedId: String? = null,
    val text: TextSpec = TextSpec(),
    val branding: Branding = Branding()
)

/**
 * Theme, text and branding settings. Stored in DataStore (kept across app updates) and
 * included in backups. Themes the user saves by name live in Room (saved_themes).
 */
class AppearanceRepository(context: Context) {
    private val store = context.applicationContext.appearanceStore

    private object Keys {
        val THEME = stringPreferencesKey("theme_spec")
        val ACTIVE_SAVED_ID = stringPreferencesKey("active_saved_theme_id")
        val TEXT = stringPreferencesKey("text_spec")
        val BRAND_NAME = stringPreferencesKey("brand_name")
        val LOGO_SHAPE = stringPreferencesKey("logo_shape")
        val LOGO_VERSION = longPreferencesKey("logo_version")
        val LAUNCHER = stringPreferencesKey("launcher_preset")
        val LEGACY_MIGRATED = booleanPreferencesKey("legacy_migrated")
        val FONT_FAVS = stringSetPreferencesKey("font_favourites")
        val FONT_RECENT = stringPreferencesKey("font_recent")
    }

    /** Font picker favourites and recently used fonts (ids). */
    val fontPrefs: Flow<FontPrefs> = store.data
        .catch { e -> if (e is IOException) emit(emptyPreferences()) else throw e }
        .map { p ->
            FontPrefs(
                favourites = p[Keys.FONT_FAVS] ?: emptySet(),
                recent = p[Keys.FONT_RECENT]?.split(',')?.filter { it.isNotBlank() } ?: emptyList()
            )
        }

    suspend fun toggleFavouriteFont(id: String) {
        store.edit {
            val cur = it[Keys.FONT_FAVS] ?: emptySet()
            it[Keys.FONT_FAVS] = if (id in cur) cur - id else cur + id
        }
    }

    suspend fun markFontUsed(id: String) {
        store.edit {
            val cur = it[Keys.FONT_RECENT]?.split(',')?.filter { x -> x.isNotBlank() } ?: emptyList()
            it[Keys.FONT_RECENT] = FontCatalog.pushRecent(cur, id).joinToString(",")
        }
    }

    val appearance: Flow<Appearance> = store.data
        .catch { e -> if (e is IOException) emit(emptyPreferences()) else throw e }
        .map { p ->
            Appearance(
                theme = p[Keys.THEME]?.let { ThemeCodec.decode(it) } ?: ThemePacks.default,
                activeSavedId = p[Keys.ACTIVE_SAVED_ID],
                text = p[Keys.TEXT]?.let { ThemeCodec.decodeText(it) } ?: TextSpec(),
                branding = Branding(
                    customName = p[Keys.BRAND_NAME],
                    logoShape = LogoShape.from(p[Keys.LOGO_SHAPE]),
                    logoVersion = p[Keys.LOGO_VERSION] ?: 0L
                )
            )
        }

    suspend fun current(): Appearance = appearance.first()

    suspend fun setTheme(spec: ThemeSpec, savedId: String? = null) {
        store.edit {
            it[Keys.THEME] = ThemeCodec.encode(spec)
            if (savedId != null) it[Keys.ACTIVE_SAVED_ID] = savedId else it.remove(Keys.ACTIVE_SAVED_ID)
        }
    }

    suspend fun setText(spec: TextSpec) {
        store.edit { it[Keys.TEXT] = ThemeCodec.encodeText(spec) }
    }

    /** Null or blank = back to the default name. */
    suspend fun setBrandName(name: String?) {
        val clean = name?.let { BrandingRules.cleanName(it) }
        store.edit {
            if (clean.isNullOrEmpty() || clean == BrandingRules.DEFAULT_NAME) it.remove(Keys.BRAND_NAME)
            else it[Keys.BRAND_NAME] = clean.take(BrandingRules.MAX_NAME)
        }
    }

    suspend fun setLogo(version: Long, shape: LogoShape) {
        store.edit {
            it[Keys.LOGO_VERSION] = version
            it[Keys.LOGO_SHAPE] = shape.name
        }
    }

    suspend fun setLogoShape(shape: LogoShape) {
        store.edit { it[Keys.LOGO_SHAPE] = shape.name }
    }

    suspend fun clearLogo() {
        store.edit { it.remove(Keys.LOGO_VERSION) }
    }

    /** Clears the old (removed) launcher-preset setting. */
    suspend fun clearLauncherPreset() {
        store.edit { it.remove(Keys.LAUNCHER) }
    }

    /**
     * One-time carry-over from the 1.1 appearance settings (text size and pure-black dark
     * mode) so nobody loses their choices when updating.
     */
    suspend fun migrateLegacy(old: AppSettings) {
        store.edit {
            if (it[Keys.LEGACY_MIGRATED] == true) return@edit
            if (it[Keys.TEXT] == null && old.textScale != TextScale.NORMAL) {
                it[Keys.TEXT] = ThemeCodec.encodeText(TextSpec(scale = old.textScale.factor))
            }
            if (it[Keys.THEME] == null && old.amoledBlack) {
                it[Keys.THEME] = ThemeCodec.encode(ThemePacks.default.copy(pureBlack = true))
            }
            it[Keys.LEGACY_MIGRATED] = true
        }
    }

    /** Restore from a backup: theme, text and name. The logo file is written by the caller. */
    suspend fun restore(theme: ThemeSpec?, text: TextSpec?, brandName: String?, logoShape: LogoShape?) {
        store.edit {
            if (theme != null) {
                it[Keys.THEME] = ThemeCodec.encode(theme)
                it.remove(Keys.ACTIVE_SAVED_ID)
            }
            if (text != null) it[Keys.TEXT] = ThemeCodec.encodeText(text)
            val clean = brandName?.let { n -> BrandingRules.cleanName(n) }
            if (clean.isNullOrEmpty() || clean == BrandingRules.DEFAULT_NAME) it.remove(Keys.BRAND_NAME)
            else it[Keys.BRAND_NAME] = clean.take(BrandingRules.MAX_NAME)
            if (logoShape != null) it[Keys.LOGO_SHAPE] = logoShape.name
        }
    }
}
