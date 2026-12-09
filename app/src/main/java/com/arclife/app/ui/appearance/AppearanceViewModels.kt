package com.arclife.app.ui.appearance

import android.graphics.Bitmap
import android.net.Uri
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.arclife.app.data.backup.BackupManager
import com.arclife.app.data.branding.BrandingManager
import com.arclife.app.data.branding.PinResult
import com.arclife.app.data.prefs.Appearance
import com.arclife.app.data.prefs.FontPrefs
import com.arclife.app.data.media.UserFontStore
import com.arclife.app.data.prefs.AppearanceRepository
import com.arclife.app.data.prefs.AppSettings
import com.arclife.app.data.prefs.SettingsRepository
import com.arclife.app.data.repo.SavedTheme
import com.arclife.app.data.repo.ThemeRepository
import com.arclife.app.data.ai.GroqClient
import com.arclife.app.data.ai.ThemeLookupService
import com.arclife.app.domain.ImagePalette
import com.arclife.app.domain.ThemeLookup
import com.arclife.app.data.ai.GroqException
import com.arclife.app.data.media.ThemeImageStore
import com.arclife.app.domain.BrandingRules
import com.arclife.app.domain.DesignRules
import com.arclife.app.domain.FontCatalog
import com.arclife.app.domain.FontCategory
import com.arclife.app.domain.ThemeGenerator
import com.arclife.app.domain.ThemePrompt
import com.arclife.app.domain.CropRect
import com.arclife.app.domain.LogoShape
import com.arclife.app.domain.TextSpec
import com.arclife.app.domain.ThemeCodec
import com.arclife.app.domain.ThemeMode
import com.arclife.app.domain.ThemePacks
import com.arclife.app.domain.ThemeSpec
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

/** Runs [block]; failures become a message instead of a crash. */
private fun ViewModel.safeLaunch(onError: (String) -> Unit, block: suspend () -> Unit) {
    viewModelScope.launch {
        try {
            block()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            onError(e.message ?: e.javaClass.simpleName)
        }
    }
}

/** Theme Studio: pick a pack, tweak every token on a draft, preview live, save/apply/export. */
class ThemeStudioViewModel(
    private val appearance: AppearanceRepository,
    private val themes: ThemeRepository,
    private val files: BackupManager,
    settings: SettingsRepository,
    private val images: ThemeImageStore,
    private val groq: GroqClient,
    private val lookup: ThemeLookupService
) : ViewModel() {
    val active: StateFlow<Appearance?> = appearance.appearance.stateIn(viewModelScope, SharingStarted.Eagerly, null)
    val saved: StateFlow<List<SavedTheme>> = themes.saved.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())
    val appSettings: StateFlow<AppSettings?> = settings.settings.stateIn(viewModelScope, SharingStarted.Eagerly, null)

    var draft by mutableStateOf(ThemePacks.default)
        private set
    /** The saved theme the draft was loaded from (so "Update" can overwrite it). */
    var editingId by mutableStateOf<String?>(null)
        private set
    var message by mutableStateOf<String?>(null)
        private set
    private var loaded = false

    init {
        viewModelScope.launch {
            // A theme handed over from the coach chat ("Tweak") takes precedence.
            val handed = com.arclife.app.ui.assistant.ThemeHandoff.pending
            com.arclife.app.ui.assistant.ThemeHandoff.pending = null
            val a = appearance.current()
            if (!loaded) {
                draft = handed ?: a.theme
                editingId = if (handed != null) null else a.activeSavedId
                loaded = true
            }
        }
    }

    fun update(transform: (ThemeSpec) -> ThemeSpec) {
        loaded = true
        draft = transform(draft).normalized()
    }

    /** Tapping a pack applies it to the whole app straight away (colours, fonts, background, emblem). */
    fun pickPack(pack: ThemeSpec) {
        loaded = true
        draft = pack
        editingId = null
        safeLaunch({ message = "Could not apply: $it" }) {
            appearance.setTheme(pack, null)
            applyPairing(pack)
            message = "\"${pack.name}\" applied to the whole app."
        }
    }

    fun resetToPack() {
        draft = ThemePacks.byId(draft.packId) ?: ThemePacks.default
    }

    fun clearMessage() {
        message = null
    }

    fun apply() = safeLaunch({ message = "Could not apply: $it" }) {
        appearance.setTheme(draft, editingId)
        applyPairing(draft)
        message = "\"${draft.name}\" is now your theme."
    }

    /** A pack's typography pairing becomes the text fonts; size and spacing stay yours. */
    private suspend fun applyPairing(spec: ThemeSpec) {
        if (spec.headingFont == null && spec.bodyFont == null) return
        val t = appearance.current().text
        appearance.setText(t.copy(headingFont = spec.headingFont ?: t.headingFont, bodyFont = spec.bodyFont ?: t.bodyFont))
    }

    // ---------------------------------------------------------------- own images

    fun pickImage(uri: Uri, kind: ThemeImageStore.Kind) = safeLaunch({ message = it }) {
        val name = images.import(uri, kind)
        val preview = aiResult
        if (preview != null) {
            aiResult = if (kind == ThemeImageStore.Kind.EMBLEM) preview.copy(emblemImage = name) else preview.copy(backgroundImage = name)
        } else {
            update { if (kind == ThemeImageStore.Kind.EMBLEM) it.copy(emblemImage = name) else it.copy(backgroundImage = name) }
        }
        message = if (kind == ThemeImageStore.Kind.EMBLEM) "Emblem added. Tap Apply to use it." else "Background added. Tap Apply to use it."
    }

    fun clearImage(kind: ThemeImageStore.Kind) {
        update { if (kind == ThemeImageStore.Kind.EMBLEM) it.copy(emblemImage = null) else it.copy(backgroundImage = null) }
    }

    // ---------------------------------------------------------------- theme by prompt

    var aiBusy by mutableStateOf(false)
        private set
    /** The generated theme waiting for Apply / Tweak / Regenerate. */
    var aiResult by mutableStateOf<ThemeSpec?>(null)
        private set
    var aiNote by mutableStateOf<String?>(null)
        private set
    private var lastPrompt = ""

    /** Full lookup result behind [aiResult]: description, elements found and where it came from. */
    var aiLookup by mutableStateOf<ThemeLookup.Result?>(null)
        private set

    /** Searches any title ("Bahubali Kattappa", "KGF", "Diwali night") and builds a brand-new theme. */
    fun generate(prompt: String, refresh: Boolean = false) {
        val p = prompt.trim().take(ThemeLookup.MAX_QUERY)
        if (p.isEmpty()) { message = "Type a movie, series, character, festival or idea, for example \"Bahubali\"."; return }
        lastPrompt = p
        aiBusy = true
        aiNote = null
        safeLaunch({ aiBusy = false; message = "Could not make a theme: $it" }) {
            val r = lookup.lookup(p, ThemePacks.default, refresh)
            aiLookup = r
            aiResult = r.spec
            aiNote = listOfNotNull(
                r.notice,
                r.source.label + (if (r.fromCache) " (saved search, instant)" else "") + ".",
                r.fixes.takeIf { it.isNotEmpty() }?.let { "Fixed for readability: " + it.joinToString(", ").lowercase() + "." }
            ).joinToString(" ")
            aiBusy = false
        }
    }

    /**
     * "Theme from my image": any picture (from the gallery, or one saved from the web) becomes the
     * background, and the whole theme is built from it: colours on the phone, plus fonts, pattern
     * and mood from the Groq vision model when a key is set.
     */
    fun themeFromImage(uri: Uri) {
        if (aiBusy) return
        aiBusy = true
        aiNote = null
        safeLaunch({ aiBusy = false; message = "Could not use that picture: $it" }) {
            val bg = images.import(uri, ThemeImageStore.Kind.BACKGROUND)
            val bmp = images.load(bg) ?: throw java.io.IOException("That image could not be read.")
            val pixels = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.Default) {
                val small = com.arclife.app.data.media.ImageTools.downscale(bmp, 256, recycleSource = false)
                IntArray(small.width * small.height).also { small.getPixels(it, 0, small.width, 0, 0, small.width, small.height) }
            }
            val colours = ImagePalette.extract(pixels) ?: throw java.io.IOException("That image has no visible colours.")
            val offline = ImagePalette.theme(colours, ThemePacks.default, "My picture theme", bg)
            var result = ThemeLookup.Result(offline, "Colours taken from your picture, which is now the background.", emptyList(), "minimal", ThemeLookup.Source.OFFLINE)
            if (groq.hasKey()) {
                try {
                    val b64 = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.Default) {
                        val m = com.arclife.app.data.media.ImageTools.downscale(bmp, 768, recycleSource = false)
                        com.arclife.app.data.media.ImageTools.base64(com.arclife.app.data.media.ImageTools.jpeg(m, 80))
                    }
                    val fonts = FontCatalog.all.filter { it.category != FontCategory.SYSTEM }.map { it.id } + listOf(FontCatalog.SYSTEM, FontCatalog.SERIF)
                    val reply = groq.vision(ThemeLookup.imagePrompt(fonts), b64)
                    ThemeLookup.parse(reply, ThemePacks.default, ThemeLookup.Source.AI, "my picture")?.let { r ->
                        result = r.copy(spec = r.spec.copy(packId = "image", backgroundImage = bg, backgroundOpacity = 0.5f).normalized())
                    }
                } catch (e: GroqException) {
                    result = result.copy(notice = (e.message ?: e.failure.message) + " Colours were taken on the phone instead.")
                }
            } else {
                result = result.copy(notice = "Sign in to let ARC AI also pick fonts, pattern and mood from the picture.")
            }
            aiLookup = result
            aiResult = result.spec
            aiNote = listOfNotNull(result.notice, if (result.source == ThemeLookup.Source.AI) "Designed by AI from your picture." else "Made on the phone from your picture.").joinToString(" ")
            aiBusy = false
        }
    }

    /** Saves the previewed result into "My themes" without applying it. */
    fun saveAi() {
        val r = aiResult ?: return
        safeLaunch({ message = "Could not save: $it" }) {
            themes.save(r, r.name)
            message = "Saved \"${r.name}\" to My themes."
        }
    }

    fun regenerate() = generate(lastPrompt, refresh = true)

    fun applyAi() {
        val r = aiResult ?: return
        loaded = true
        draft = r
        editingId = null
        aiResult = null
        apply()
    }

    fun tweakAi() {
        val r = aiResult ?: return
        loaded = true
        draft = r
        editingId = null
        aiResult = null
        message = "Loaded into the editor. Adjust it below, then Apply."
    }

    fun dismissAi() {
        aiResult = null
    }

    fun saveAsNew(name: String) = safeLaunch({ message = "Could not save: $it" }) {
        val id = themes.save(draft, name)
        draft = draft.copy(name = name).normalized()
        editingId = id
        message = "Saved \"${draft.name}\"."
    }

    fun updateSaved() = safeLaunch({ message = "Could not save: $it" }) {
        val id = editingId ?: return@safeLaunch
        themes.save(draft, draft.name, id)
        message = "Updated \"${draft.name}\"."
    }

    fun edit(t: SavedTheme) {
        loaded = true
        draft = t.spec
        editingId = t.id
    }

    fun applySaved(t: SavedTheme) = safeLaunch({ message = "Could not apply: $it" }) {
        appearance.setTheme(t.spec, t.id)
        applyPairing(t.spec)
        draft = t.spec
        editingId = t.id
        message = "\"${t.name}\" is now your theme."
    }

    fun rename(t: SavedTheme, name: String) = safeLaunch({ message = "Could not rename: $it" }) {
        themes.rename(t.id, name)
        if (editingId == t.id) draft = draft.copy(name = name).normalized()
    }

    fun delete(t: SavedTheme) = safeLaunch({ message = "Could not delete: $it" }) {
        themes.delete(t.id)
        if (editingId == t.id) editingId = null
        message = "Deleted \"${t.name}\"."
    }

    fun exportTo(uri: Uri) = safeLaunch({ message = "Export failed: $it" }) {
        val text = buildString {
            append(ThemeCodec.encode(draft))
            images.base64(draft.emblemImage)?.let { append(ThemeCodec.EMBLEM_DATA).append('=').append(it).append('\n') }
            images.base64(draft.backgroundImage)?.let { append(ThemeCodec.BACKGROUND_DATA).append('=').append(it).append('\n') }
        }
        files.writeText(uri, text)
        message = "Theme file saved."
    }

    fun importFrom(uri: Uri) = safeLaunch({ message = "Import failed: $it" }) {
        val raw = files.readSmallText(uri, ThemeCodec.MAX_FILE_BYTES)
        val (plain, data) = ThemeCodec.splitImages(raw)
        val spec = ThemeCodec.decode(plain)?.let { s ->
            s.copy(
                emblemImage = images.importBase64(data[ThemeCodec.EMBLEM_DATA], ThemeImageStore.Kind.EMBLEM),
                backgroundImage = images.importBase64(data[ThemeCodec.BACKGROUND_DATA], ThemeImageStore.Kind.BACKGROUND)
            )
        }
        if (spec == null) {
            message = "That file is not an ARC LIFE theme."
        } else {
            val id = themes.save(spec, spec.name)
            draft = spec
            editingId = id
            message = "Imported \"${spec.name}\" and added it to your saved themes. Tap Apply to use it."
        }
    }

    fun fileName(): String = draft.name.lowercase().replace(Regex("[^a-z0-9]+"), "-").trim('-').ifBlank { "theme" } +
        "." + ThemeCodec.FILE_EXTENSION

    val themeMode: ThemeMode get() = appSettings.value?.themeMode ?: ThemeMode.SYSTEM
}

/** Text & fonts: edits apply app-wide as soon as a control is released. */
class TextStyleViewModel(
    private val appearance: AppearanceRepository,
    private val userFonts: UserFontStore,
    private val http: okhttp3.OkHttpClient
) : ViewModel() {
    var draft by mutableStateOf(TextSpec())
        private set
    private var loaded = false

    val fontPrefs: StateFlow<FontPrefs> = appearance.fontPrefs.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), FontPrefs())
    /** Imported fonts ("My fonts"). */
    var myFonts by mutableStateOf<List<String>>(emptyList())
        private set
    var fontMessage by mutableStateOf<String?>(null)
        private set

    /** Picker results for the current search (null = show the unfiltered list). */
    var fontResults by mutableStateOf<List<com.arclife.app.domain.FontDef>?>(null)
        private set
    private val fontDebouncer = com.arclife.app.domain.Debouncer(viewModelScope, com.arclife.app.domain.Debouncer.FONT_SEARCH_MS)

    fun searchFonts(query: String, source: List<com.arclife.app.domain.FontDef>) {
        if (query.isBlank()) {
            fontDebouncer.cancel()
            fontResults = null
            return
        }
        fontDebouncer.submit {
            val found = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.Default) { FontCatalog.search(query, null, source) }
            fontResults = found
        }
    }

    fun clearFontMessage() {
        fontMessage = null
    }

    private fun refreshMyFonts() {
        viewModelScope.launch { myFonts = try { userFonts.list() } catch (e: Exception) { emptyList() } }
    }

    /** Picks a font for headings or body text and remembers it as recently used. */
    fun pickFont(heading: Boolean, id: String) {
        change { if (heading) it.copy(headingFont = id) else it.copy(bodyFont = id) }
        viewModelScope.launch { appearance.markFontUsed(id) }
    }

    fun toggleFavourite(id: String) {
        viewModelScope.launch { appearance.toggleFavouriteFont(id) }
    }

    fun importFont(uri: Uri) = safeLaunch({ fontMessage = it }) {
        val id = userFonts.import(uri)
        refreshMyFonts()
        fontMessage = "Added \"${FontCatalog.displayName(id)}\" to My fonts."
    }

    /** Newest font added from the web or a file (the picker highlights it). */
    var lastAddedFont by mutableStateOf<String?>(null)
        private set
    var downloadingFont by mutableStateOf(false)
        private set

    /** Font from the web: a Google Fonts name ("Orbitron") or a direct .ttf/.otf link. */
    fun downloadFont(input: String) {
        if (downloadingFont) return
        downloadingFont = true
        fontMessage = null
        safeLaunch({ fontMessage = it; downloadingFont = false }) {
            val id = userFonts.download(input, http)
            refreshMyFonts()
            lastAddedFont = id
            downloadingFont = false
            fontMessage = "Downloaded \"${FontCatalog.displayName(id)}\" into My fonts. Tap \"Use this font\" to apply it everywhere."
        }
    }

    fun deleteFont(id: String) = safeLaunch({ fontMessage = it }) {
        userFonts.delete(id)
        val d = draft
        if (d.headingFont == id || d.bodyFont == id) {
            change { it.copy(headingFont = if (it.headingFont == id) TextSpec().headingFont else it.headingFont, bodyFont = if (it.bodyFont == id) TextSpec().bodyFont else it.bodyFont) }
        }
        refreshMyFonts()
        fontMessage = "Removed \"${FontCatalog.displayName(id)}\"."
    }

    init {
        refreshMyFonts()
        viewModelScope.launch {
            val t = appearance.current().text
            if (!loaded) {
                draft = t
                loaded = true
            }
        }
    }

    /** Changes the preview only (used while dragging a slider). */
    fun preview(transform: (TextSpec) -> TextSpec) {
        loaded = true
        draft = transform(draft).normalized()
    }

    /** Applies the draft to the whole app. */
    fun commit() {
        val d = draft
        viewModelScope.launch { appearance.setText(d) }
    }

    fun change(transform: (TextSpec) -> TextSpec) {
        preview(transform)
        commit()
    }

    fun reset() = change { TextSpec() }
}

/** App name, logo, launcher icon preset and the pinned home-screen shortcut. */
class BrandingViewModel(
    private val appearance: AppearanceRepository,
    private val branding: BrandingManager
) : ViewModel() {
    val current: StateFlow<Appearance?> = appearance.appearance.stateIn(viewModelScope, SharingStarted.Eagerly, null)

    var name by mutableStateOf("")
        private set
    var nameError by mutableStateOf<String?>(null)
        private set
    var message by mutableStateOf<String?>(null)
        private set
    var busy by mutableStateOf(false)
        private set

    /** Image being cropped (null when the crop dialog is closed). */
    var cropSource by mutableStateOf<Bitmap?>(null)
        private set
    var cropShape by mutableStateOf(LogoShape.CIRCLE)

    init {
        viewModelScope.launch {
            val b = appearance.current().branding
            name = b.displayName
            cropShape = b.logoShape
        }
    }

    val canPin: Boolean get() = branding.canPinShortcut()

    fun onName(v: String) {
        name = v
        nameError = null
    }

    fun clearMessage() {
        message = null
    }

    private fun task(label: String, block: suspend () -> Unit) {
        if (busy) return
        busy = true
        safeLaunch({ message = "$label failed: $it"; busy = false }) {
            block()
            busy = false
        }
    }

    fun saveName() {
        nameError = BrandingRules.nameError(name)
        if (nameError != null) return
        task("Saving the name") {
            appearance.setBrandName(name)
            branding.refreshPinnedShortcut()
            message = "App name saved. It shows in the header, splash screen, notifications and chat."
        }
    }

    fun resetName() {
        name = BrandingRules.DEFAULT_NAME
        task("Resetting the name") {
            appearance.setBrandName(null)
            branding.refreshPinnedShortcut()
            message = "Back to ${BrandingRules.DEFAULT_NAME}."
        }
    }

    fun onImagePicked(uri: Uri) {
        if (busy) return
        busy = true
        viewModelScope.launch {
            try {
                cropSource = branding.loadForCrop(uri)
            } catch (e: CancellationException) {
                throw e
            } catch (e: SecurityException) {
                message = "The app wasn't allowed to open that picture. Pick it again from the gallery or Files."
            } catch (e: OutOfMemoryError) {
                message = "That picture is too large to open. Try a smaller one (under 20 MB)."
            } catch (e: Exception) {
                message = "Couldn't open the picture: " + (e.message ?: e.javaClass.simpleName) + " Use a PNG, JPG or WebP."
            } finally {
                busy = false
            }
        }
    }

    fun cancelCrop() {
        cropSource = null
    }

    fun saveCrop(rect: CropRect) {
        val src = cropSource ?: return
        task("Saving the logo") {
            branding.saveLogo(src, rect, cropShape)
            cropSource = null
            message = "Logo saved."
        }
    }

    fun setShape(shape: LogoShape) {
        cropShape = shape
        task("Changing the shape") {
            appearance.setLogoShape(shape)
            branding.refreshPinnedShortcut()
        }
    }

    fun removeLogo() = task("Removing the logo") {
        branding.removeLogo()
        message = "Logo removed. The theme's emblem is used instead."
    }

    fun exportIcon(uri: Uri) = task("Saving icon.png") {
        message = if (branding.exportIcon(uri)) "Saved icon.png. Put it in the repo's branding folder (with your name in app_name.txt), push, and install the new APK."
        else "Choose a logo first."
    }

    fun pinShortcut() = task("Adding the shortcut") {
        message = when (branding.pinShortcut()) {
            PinResult.REQUESTED -> "Your launcher will ask you to confirm the new shortcut."
            PinResult.UPDATED -> "Your home-screen shortcut was updated with the new name and logo."
            PinResult.UNSUPPORTED -> "Your launcher doesn't support adding shortcuts from apps."
            PinResult.FAILED -> "The launcher refused the shortcut. Please try again."
        }
    }
}
