package com.arclife.app.data.ai

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL

private val Context.aiStore: DataStore<Preferences> by preferencesDataStore(name = "ai")

/** Which kind of HTTP API the user's provider speaks. */
enum class AiProviderKind(val label: String, val defaultBaseUrl: String, val defaultModel: String) {
    OPENAI_COMPATIBLE("OpenAI-compatible (chat/completions)", "https://api.openai.com/v1", "gpt-4o-mini");

    companion object {
        fun from(name: String?): AiProviderKind = entries.firstOrNull { it.name == name } ?: OPENAI_COMPATIBLE
    }
}

/**
 * Online AI settings. OFF by default: the app works fully offline without it. Even when on,
 * only the typed message (and, with [shareSummary], a plain daily summary of water, food
 * kcal, workouts and sleep) is sent. Menstrual data is never sent, ever.
 */
data class AiSettings(
    val enabled: Boolean = false,
    val kind: AiProviderKind = AiProviderKind.OPENAI_COMPATIBLE,
    val baseUrl: String = AiProviderKind.OPENAI_COMPATIBLE.defaultBaseUrl,
    val model: String = AiProviderKind.OPENAI_COMPATIBLE.defaultModel,
    /** User agreed to the disclosure (what is sent, possible cost). */
    val consentGiven: Boolean = false,
    /** Also send a short non-sensitive daily summary for better answers. */
    val shareSummary: Boolean = false,
    val hasKey: Boolean = false,
    /** Separate Groq key for food photos and theme prompts (stored encrypted, never in code). */
    val hasGroqKey: Boolean = false,
    val groqVisionModel: String = DEFAULT_GROQ_VISION_MODEL,
    val groqTextModel: String = DEFAULT_GROQ_TEXT_MODEL,
    /** Hidden developer settings (7 taps on the version in About). */
    val devMode: Boolean = false,
    /** Developer chat-model override used only with a personal test key (blank = default). */
    val devChatModel: String = "",
    /** Debug builds only: pretend the plan is Premium on this phone. */
    val devPremium: Boolean = false
)

const val DEFAULT_GROQ_VISION_MODEL = "meta-llama/llama-4-maverick-17b-128e-instruct"
const val DEFAULT_GROQ_TEXT_MODEL = "llama-3.3-70b-versatile"

class AiSettingsRepository(context: Context, private val keys: AiKeyStore, private val groqKeys: AiKeyStore) {
    private val store = context.applicationContext.aiStore

    private object K {
        val ENABLED = booleanPreferencesKey("enabled")
        val KIND = stringPreferencesKey("kind")
        val BASE_URL = stringPreferencesKey("base_url")
        val MODEL = stringPreferencesKey("model")
        val CONSENT = booleanPreferencesKey("consent")
        val SHARE_SUMMARY = booleanPreferencesKey("share_summary")
        val HAS_KEY = booleanPreferencesKey("has_key")
        val HAS_GROQ_KEY = booleanPreferencesKey("has_groq_key")
        val GROQ_VISION = stringPreferencesKey("groq_vision_model")
        val GROQ_TEXT = stringPreferencesKey("groq_text_model")
        val DEV_MODE = booleanPreferencesKey("dev_mode")
        val DEV_CHAT_MODEL = stringPreferencesKey("dev_chat_model")
        val DEV_PREMIUM = booleanPreferencesKey("dev_premium")
    }

    suspend fun setDevMode(on: Boolean) = store.edit { it[K.DEV_MODE] = on; if (!on) it[K.DEV_PREMIUM] = false }
    suspend fun setDevChatModel(model: String) = store.edit { it[K.DEV_CHAT_MODEL] = model.trim() }
    suspend fun setDevPremium(on: Boolean) = store.edit { it[K.DEV_PREMIUM] = on && com.arclife.app.BuildConfig.DEBUG }

    val settings: Flow<AiSettings> = store.data
        .catch { e -> if (e is IOException) emit(emptyPreferences()) else throw e }
        .map { p ->
            val kind = AiProviderKind.from(p[K.KIND])
            AiSettings(
                enabled = p[K.ENABLED] ?: false,
                kind = kind,
                baseUrl = p[K.BASE_URL]?.takeIf { it.isNotBlank() } ?: kind.defaultBaseUrl,
                model = p[K.MODEL]?.takeIf { it.isNotBlank() } ?: kind.defaultModel,
                consentGiven = p[K.CONSENT] ?: false,
                shareSummary = p[K.SHARE_SUMMARY] ?: false,
                hasKey = (p[K.HAS_KEY] ?: false) && keys.hasKey(),
                hasGroqKey = (p[K.HAS_GROQ_KEY] ?: false) && groqKeys.hasKey(),
                groqVisionModel = p[K.GROQ_VISION]?.takeIf { it.isNotBlank() } ?: DEFAULT_GROQ_VISION_MODEL,
                groqTextModel = p[K.GROQ_TEXT]?.takeIf { it.isNotBlank() } ?: DEFAULT_GROQ_TEXT_MODEL,
                devMode = p[K.DEV_MODE] ?: false,
                devChatModel = p[K.DEV_CHAT_MODEL].orEmpty(),
                // Never in release behaviour: the flag is ignored unless this is a debug build.
                devPremium = (p[K.DEV_PREMIUM] ?: false) && com.arclife.app.BuildConfig.DEBUG
            )
        }

    suspend fun current(): AiSettings = settings.first()

    suspend fun setEnabled(on: Boolean) = store.edit { it[K.ENABLED] = on }
    suspend fun setConsent(on: Boolean) = store.edit { it[K.CONSENT] = on; if (!on) it[K.ENABLED] = false }
    suspend fun setShareSummary(on: Boolean) = store.edit { it[K.SHARE_SUMMARY] = on }

    suspend fun setProvider(kind: AiProviderKind, baseUrl: String, model: String) = store.edit {
        it[K.KIND] = kind.name
        it[K.BASE_URL] = baseUrl.trim().trimEnd('/')
        it[K.MODEL] = model.trim()
    }

    suspend fun saveKey(apiKey: String) {
        keys.save(apiKey)
        store.edit { it[K.HAS_KEY] = true }
    }

    suspend fun saveGroqKey(apiKey: String) {
        groqKeys.save(apiKey)
        store.edit { it[K.HAS_GROQ_KEY] = true }
    }

    suspend fun clearGroqKey() {
        groqKeys.clear()
        store.edit { it[K.HAS_GROQ_KEY] = false }
    }

    suspend fun setGroqModels(vision: String, text: String) = store.edit {
        it[K.GROQ_VISION] = vision.trim().ifBlank { DEFAULT_GROQ_VISION_MODEL }
        it[K.GROQ_TEXT] = text.trim().ifBlank { DEFAULT_GROQ_TEXT_MODEL }
    }

    suspend fun clearKey() {
        keys.clear()
        store.edit { it[K.HAS_KEY] = false; it[K.ENABLED] = false }
    }
}

open class AiException(message: String) : Exception(message)

/** Daily ARC AI quota used up: the UI offers the Premium paywall. */
class AiQuotaException(message: String) : AiException(message)

/** ARC AI's Cloud Functions aren't deployed or reachable: callers fall back to offline features. */
class AiServerMissingException : AiException(com.arclife.app.domain.CloudAiFallback.NOT_READY)

/** Minimal provider interface; add another API by implementing [complete]. */
interface AiProvider {
    suspend fun complete(system: String, history: List<Pair<Boolean, String>>, user: String): String

    /** Like [complete], but calls [onDelta] with each new piece of text as it arrives. */
    suspend fun stream(system: String, history: List<Pair<Boolean, String>>, user: String, onDelta: (String) -> Unit): String =
        complete(system, history, user).also(onDelta)
}

/**
 * Talks to the user's own provider over HTTPS with their own key. Nothing else is contacted.
 * Supports OpenAI-style chat/completions (OpenAI, Groq, Gemini's OpenAI endpoint, OpenRouter…)
 * with streaming and one automatic retry when the service is busy.
 */
class HttpAiProvider(private val settings: AiSettings, private val apiKey: String) : AiProvider {

    override suspend fun complete(system: String, history: List<Pair<Boolean, String>>, user: String): String =
        request(system, history, user, null)

    override suspend fun stream(system: String, history: List<Pair<Boolean, String>>, user: String, onDelta: (String) -> Unit): String =
        request(system, history, user, onDelta)

    private suspend fun request(
        system: String,
        history: List<Pair<Boolean, String>>,
        user: String,
        onDelta: ((String) -> Unit)?
    ): String = withContext(Dispatchers.IO) {
        if (!settings.baseUrl.startsWith("https://")) throw AiException("The provider address must start with https://")
        val streaming = onDelta != null
        val (url, body, headers) = when (settings.kind) {
            AiProviderKind.OPENAI_COMPATIBLE -> {
                val msgs = JSONArray().put(JSONObject().put("role", "system").put("content", system))
                history.forEach { (fromUser, text) -> msgs.put(JSONObject().put("role", if (fromUser) "user" else "assistant").put("content", text)) }
                msgs.put(JSONObject().put("role", "user").put("content", user))
                Triple(
                    settings.baseUrl.trimEnd('/') + "/chat/completions",
                    JSONObject().put("model", settings.model).put("messages", msgs)
                        .put("max_tokens", MAX_TOKENS).put("temperature", TEMPERATURE).put("top_p", 0.95)
                        .put("stream", streaming),
                    mapOf("Authorization" to "Bearer $apiKey")
                )
            }
        }
        var attempt = 0
        while (true) {
            attempt++
            val conn = URL(url).openConnection() as HttpURLConnection
            try {
                conn.requestMethod = "POST"
                conn.connectTimeout = 15_000
                conn.readTimeout = 90_000
                conn.doOutput = true
                conn.setRequestProperty("Content-Type", "application/json")
                conn.setRequestProperty("Accept", if (streaming) "text/event-stream" else "application/json")
                headers.forEach { (k, v) -> conn.setRequestProperty(k, v) }
                conn.outputStream.use { it.write(body.toString().toByteArray(Charsets.UTF_8)) }
                val code = conn.responseCode
                if (code !in 200..299) {
                    val text = conn.errorStream?.bufferedReader(Charsets.UTF_8)?.use { it.readText() } ?: ""
                    if (attempt == 1 && code in RETRY_CODES) {
                        delay(1_500)
                        continue
                    }
                    val detail = try { JSONObject(text).optJSONObject("error")?.optString("message") } catch (e: Exception) { null }
                    throw AiException(
                        when (code) {
                            401, 403 -> "The provider rejected the API key. Check it in Settings > AI."
                            404 -> "The model \"${settings.model}\" wasn't found. Pick another model in Settings > AI."
                            429 -> "The AI is busy or your free quota is used up. Wait a minute and try again."
                            in 500..599 -> "The AI service is having trouble right now. Please try again shortly."
                            else -> "The provider answered with error $code" + (detail?.takeIf { it.isNotBlank() }?.let { ": $it" } ?: ".")
                        }
                    )
                }
                val isSse = conn.contentType?.contains("event-stream", ignoreCase = true) == true
                val result = if (streaming && isSse) {
                    val out = StringBuilder()
                    conn.inputStream.bufferedReader(Charsets.UTF_8).use { reader ->
                        while (true) {
                            ensureActive()
                            val line = reader.readLine() ?: break
                            if (!line.startsWith("data:")) continue
                            val data = line.removePrefix("data:").trim()
                            if (data.isEmpty() || data == "[DONE]") continue
                            val piece = try { deltaOf(JSONObject(data)) } catch (e: Exception) { null }
                            if (!piece.isNullOrEmpty()) {
                                out.append(piece)
                                onDelta?.invoke(piece)
                            }
                        }
                    }
                    out.toString()
                } else {
                    val text = conn.inputStream.bufferedReader(Charsets.UTF_8).use { it.readText() }
                    parseReply(text).also { onDelta?.invoke(it) }
                }
                return@withContext result.trim().ifBlank { throw AiException("The provider sent an empty reply.") }
            } finally {
                conn.disconnect()
            }
        }
        @Suppress("UNREACHABLE_CODE")
        throw AiException("No reply.")
    }

    /** The new text in one streamed event, or null. */
    private fun deltaOf(o: JSONObject): String? = when (settings.kind) {
        AiProviderKind.OPENAI_COMPATIBLE -> o.optJSONArray("choices")?.optJSONObject(0)?.optJSONObject("delta")
            ?.takeIf { it.has("content") && !it.isNull("content") }?.optString("content")
    }

    private fun parseReply(text: String): String {
        val root = JSONObject(text)
        return when (settings.kind) {
            AiProviderKind.OPENAI_COMPATIBLE -> root.getJSONArray("choices").getJSONObject(0).getJSONObject("message").getString("content")
        }.trim().ifBlank { throw AiException("The provider sent an empty reply.") }
    }

    private companion object {
        const val MAX_TOKENS = 2048
        const val TEMPERATURE = 0.7
        val RETRY_CODES = setOf(429, 500, 502, 503, 504)
    }
}
