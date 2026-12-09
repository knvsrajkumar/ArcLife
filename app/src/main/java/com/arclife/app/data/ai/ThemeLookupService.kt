package com.arclife.app.data.ai

import com.arclife.app.data.db.ThemeLookupDao
import com.arclife.app.data.db.ThemeLookupEntity
import com.arclife.app.domain.FontCatalog
import com.arclife.app.domain.FontCategory
import com.arclife.app.domain.ScanFailure
import com.arclife.app.domain.ThemeLookup
import com.arclife.app.domain.ThemeSpec
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject

/**
 * Turns any title into a theme with a silent Groq lookup. Uses a model with Groq's built-in
 * browser search when this key can use one (GET /models), otherwise the text model's own
 * knowledge. Results are cached in Room; every failure falls back to the offline generator.
 */
class ThemeLookupService(
    private val groq: GroqClient,
    private val settings: AiSettingsRepository,
    private val cache: ThemeLookupDao
) {
    @Volatile private var modelIds: List<String>? = null

    suspend fun lookup(query: String, base: ThemeSpec, refresh: Boolean = false): ThemeLookup.Result {
        val key = ThemeLookup.normalizeQuery(query)
        if (key.isEmpty()) return ThemeLookup.offline(query, base, "Type a movie, series, character, festival or idea.")
        if (!refresh) {
            val hit = withContext(Dispatchers.IO) { cache.get(key) }
            if (hit != null) {
                val src = if (hit.source == "web") ThemeLookup.Source.WEB else ThemeLookup.Source.AI
                ThemeLookup.parse(hit.json, base, src, key)?.let { return it.copy(fromCache = true) }
            }
        }
        if (!groq.hasKey()) return ThemeLookup.offline(key, base, THEME_NO_KEY)
        return try {
            val (reply, source, model) = ask(key)
            val result = withContext(Dispatchers.Default) { ThemeLookup.parse(reply, base, source, key) }
                ?: return ThemeLookup.offline(key, base, "The AI reply could not be used, so this theme was made offline.")
            withContext(Dispatchers.IO) {
                cache.upsert(ThemeLookupEntity(key, reply.take(MAX_REPLY), if (source == ThemeLookup.Source.WEB) "web" else "ai", model, System.currentTimeMillis()))
                cache.trim(KEEP)
            }
            result
        } catch (e: CancellationException) {
            throw e
        } catch (e: GroqException) {
            ThemeLookup.offline(key, base, message(e) + " Made offline instead.")
        } catch (e: Exception) {
            ThemeLookup.offline(key, base, "The theme search failed (${e.javaClass.simpleName}). Made offline instead.")
        }
    }

    private suspend fun ask(query: String): Triple<String, ThemeLookup.Source, String> {
        val fonts = FontCatalog.all.filter { it.category != FontCategory.SYSTEM }.map { it.id } + listOf(FontCatalog.SYSTEM, FontCatalog.SERIF)
        // ARC AI: the server runs the web lookup (groq/compound) with its own key.
        if (groq.usesServer()) return Triple(groq.lookup(query, "theme", ThemeLookup.systemPrompt(fonts, web = true)), ThemeLookup.Source.WEB, "groq/compound")
        val ids = modelIds ?: try { groq.models().also { modelIds = it } } catch (e: GroqException) {
            if (e.failure == ScanFailure.UNAUTHORIZED || e.failure == ScanFailure.OFFLINE) throw e
            emptyList()
        }
        val searchModel = SEARCH_MODELS.firstOrNull { it in ids }
        if (searchModel != null) {
            try {
                val body = request(searchModel, ThemeLookup.systemPrompt(fonts, web = true), query)
                    .put("tools", JSONArray().put(JSONObject().put("type", "browser_search")))
                return Triple(groq.chatRaw(body), ThemeLookup.Source.WEB, searchModel)
            } catch (e: GroqException) {
                // Search tool refused (400/404/422) or the reply had no content: use model knowledge instead.
                if (e.failure == ScanFailure.UNAUTHORIZED || e.failure == ScanFailure.OFFLINE || e.failure == ScanFailure.RATE_LIMITED) throw e
            }
        }
        val textModel = settings.current().groqTextModel
        val body = request(textModel, ThemeLookup.systemPrompt(fonts, web = false), query)
            .put("response_format", JSONObject().put("type", "json_object"))
        return Triple(groq.chatRaw(body), ThemeLookup.Source.AI, textModel)
    }

    private fun request(model: String, system: String, query: String): JSONObject = JSONObject()
        .put("model", model)
        .put("temperature", 0.6)
        .put("max_completion_tokens", 1800)
        .put(
            "messages", JSONArray()
                .put(JSONObject().put("role", "system").put("content", system))
                .put(JSONObject().put("role", "user").put("content", "Theme request: $query"))
        )

    private fun message(e: GroqException): String = if (e.quota || e.httpCode == 0 && e.message != e.failure.message) e.message.orEmpty() else when (e.failure) {
        ScanFailure.NO_KEY -> THEME_NO_KEY
        ScanFailure.OFFLINE -> "No internet connection."
        ScanFailure.UNAUTHORIZED -> "Groq rejected the API key (401). Check it in Settings > AI (Groq)."
        ScanFailure.RATE_LIMITED -> "Groq is busy or the free quota is used up (429)."
        ScanFailure.TIMEOUT -> "Groq took too long to answer (timeout)."
        else -> "Groq could not make the theme" + (if (e.httpCode > 0) " (error ${e.httpCode})." else ".")
    }

    companion object {
        /** Groq models with the built-in browser_search tool, best first. */
        val SEARCH_MODELS = listOf("openai/gpt-oss-120b", "openai/gpt-oss-20b")
        const val KEEP = 100
        const val MAX_REPLY = 8_000
        const val THEME_NO_KEY = "Sign in to use ARC AI web theme search."
    }
}
