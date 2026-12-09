package com.arclife.app.data.ai

import android.content.Context
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay
import java.io.IOException

/**
 * One place the UI goes to for AI answers. Normal users talk to "ARC AI" (Firebase callable
 * functions holding the Groq key on the server, with daily quotas). A personal Groq key in the
 * hidden Developer AI settings bypasses the server for testing. No key is ever in the app.
 */
class AiService(
    private val context: Context,
    private val settings: AiSettingsRepository,
    private val groq: GroqClient,
    private val server: ServerAi
) {
    sealed interface Status {
        data class Ready(val label: String, val canSeeImages: Boolean) : Status
        data object NotConfigured : Status
    }

    suspend fun status(): Status {
        if (!groq.usesServer()) return Status.Ready("Developer key · " + devModel(), canSeeImages = true)
        return if (server.available) Status.Ready("ARC AI", canSeeImages = true) else Status.NotConfigured
    }

    private suspend fun devModel(): String = settings.current().devChatModel.ifBlank { com.arclife.app.domain.AiModels.CHAT.first() }

    /**
     * A normal chat turn (no app tools). [history] is (fromUser, text), oldest first, without [user].
     * [system] is the screen's own instructions; it reaches ARC as context.
     */
    suspend fun chat(
        system: String,
        history: List<Pair<Boolean, String>>,
        user: String,
        onDelta: ((String) -> Unit)? = null
    ): String {
        if (!context.isOnline()) throw AiException("You're offline. Connect to the internet and try again.")
        val recent = history.takeLast(MAX_HISTORY)
        return try {
            val devKey = groq.apiKey()
            val reply = if (devKey != null) {
                val today = java.time.LocalDate.now()
                val s = AiSettings(
                    enabled = true, kind = AiProviderKind.OPENAI_COMPATIBLE, baseUrl = GROQ_BASE_URL,
                    model = devModel(), consentGiven = true, hasKey = true
                )
                val provider = HttpAiProvider(s, devKey)
                val full = "$system\n\nToday is $today."
                if (onDelta != null) provider.stream(full, recent, user, onDelta) else provider.complete(full, recent, user)
            } else {
                val messages = recent.map { (u, t) -> mapOf<String, Any?>("role" to if (u) "user" else "assistant", "content" to t.take(3900)) } +
                    mapOf<String, Any?>("role" to "user", "content" to user.take(3900))
                val text = server.chat(messages, context = system, appName = null, tools = false).content
                if (onDelta != null) revealGradually(text, onDelta)
                text
            }
            reply.trim().ifBlank { throw AiException("The AI sent an empty reply. Please try again.") }
        } catch (e: CancellationException) {
            throw e
        } catch (e: AiException) {
            throw e
        } catch (e: IOException) {
            throw AiException("Couldn't reach ARC AI (${e.javaClass.simpleName}). Check your connection and try again.")
        } catch (e: Exception) {
            throw AiException("ARC AI had a problem (${e.javaClass.simpleName}). Please try again.")
        }
    }

    /** A question about a photo. The image is sent only for this request. */
    suspend fun askAboutImage(system: String, history: List<Pair<Boolean, String>>, user: String, jpegBase64: String): String {
        if (!groq.hasKey()) throw AiException("Sign in to use ARC AI with photos.")
        val recent = history.takeLast(6).joinToString("\n") { (u, t) -> (if (u) "User: " else "Assistant: ") + t.take(600) }
        val prompt = buildString {
            append(system.take(1500)).append("\n\n")
            if (recent.isNotBlank()) append("Conversation so far:\n").append(recent).append("\n\n")
            append("User: ").append(user.ifBlank { "What is in this picture?" })
        }
        return try {
            groq.vision(prompt.take(MAX_VISION_QUESTION), jpegBase64).trim()
        } catch (e: CancellationException) {
            throw e
        } catch (e: GroqException) {
            if (e.quota) throw AiQuotaException(e.message ?: "Daily photo limit reached.")
            throw AiException(e.message ?: e.failure.message)
        } catch (e: Exception) {
            throw AiException("Couldn't analyse the photo (${e.javaClass.simpleName}). Please try again.")
        }
    }

    companion object {
        const val GROQ_BASE_URL = "https://api.groq.com/openai/v1"
        const val MAX_HISTORY = 20
        const val MAX_VISION_QUESTION = 7500
        const val NOT_CONFIGURED = "ARC AI needs you to be signed in. Sign in from Settings > Account."

        /** Streaming-style reveal of a finished reply (callable functions return the whole text). */
        suspend fun revealGradually(text: String, onDelta: (String) -> Unit) {
            val words = Regex("\\S+\\s*").findAll(text).map { it.value }.toList()
            if (words.isEmpty()) return
            val step = (words.size / 40).coerceAtLeast(1)
            words.chunked(step).forEach { chunk ->
                onDelta(chunk.joinToString(""))
                delay(18)
            }
        }
    }
}
