package com.arclife.app.data.ai

import com.arclife.app.data.cloud.AuthRepository
import com.arclife.app.data.cloud.await
import com.arclife.app.domain.CloudAiFallback
import com.google.firebase.functions.FirebaseFunctions
import com.google.firebase.functions.FirebaseFunctionsException
import kotlinx.coroutines.CancellationException
import java.util.concurrent.TimeUnit

/** One tool call ARC asked the app to run. [arguments] is a JSON object as text. */
data class ToolCall(val id: String, val name: String, val arguments: String)

data class ArcReply(val content: String, val toolCalls: List<ToolCall>, val model: String, val remaining: Int)

/**
 * "ARC AI": Firebase callable functions (region asia-south1) that hold the Groq key on the
 * server and enforce the daily quotas. No user ever needs a key.
 */
class ServerAi(private val auth: AuthRepository) {
    private val functions: FirebaseFunctions? by lazy {
        try {
            FirebaseFunctions.getInstance(REGION)
        } catch (e: Exception) {
            null
        }
    }

    /** Signed in and Firebase is configured. */
    val available: Boolean get() = auth.uid != null && functions != null

    /** Chat turn. [messages]: role user/assistant/tool maps in OpenAI format, oldest first. */
    suspend fun chat(messages: List<Map<String, Any?>>, context: String?, appName: String?, tools: Boolean): ArcReply {
        val data = call(
            "aiChat",
            mapOf("messages" to messages, "context" to context?.take(2000), "appName" to appName?.take(30), "tools" to tools)
        )
        val calls = (data["toolCalls"] as? List<*>).orEmpty().mapNotNull { raw ->
            val m = raw as? Map<*, *> ?: return@mapNotNull null
            val name = m["name"] as? String ?: return@mapNotNull null
            ToolCall((m["id"] as? String).orEmpty(), name, (m["arguments"] as? String) ?: "{}")
        }
        return ArcReply((data["content"] as? String).orEmpty(), calls, (data["model"] as? String).orEmpty(), remaining(data))
    }

    /** Photos (1-3 base64 JPEGs). mode "food" returns the item JSON; "ask" answers [question]. */
    suspend fun vision(imagesB64: List<String>, mode: String, question: String?): String =
        text(call("aiVision", mapOf("images" to imagesB64.take(3), "mode" to mode, "question" to question)))

    suspend fun theme(prompt: String, system: String?): String =
        text(call("aiTheme", mapOf("prompt" to prompt.take(2000), "system" to system)))

    /** kind: "food", "exercise" or "theme" (web lookup with groq/compound). */
    suspend fun lookup(query: String, kind: String, system: String?): String =
        text(call("aiLookup", mapOf("query" to query.take(2000), "kind" to kind, "system" to system)))

    private fun text(data: Map<String, Any?>): String =
        (data["content"] as? String)?.takeIf { it.isNotBlank() } ?: throw AiException("ARC AI sent an empty reply. Please try again.")

    private fun remaining(data: Map<String, Any?>): Int = (data["remaining"] as? Number)?.toInt() ?: -1

    private suspend fun call(name: String, data: Map<String, Any?>): Map<String, Any?> {
        val f = functions ?: throw AiException("ARC AI isn't set up in this build (google-services.json is missing).")
        if (auth.uid == null) throw AiException("Sign in to use ARC AI.")
        val payload = data.filterValues { it != null }
        val result = try {
            f.getHttpsCallable(name).apply { setTimeout(TIMEOUT_S, TimeUnit.SECONDS) }.call(payload).await()
        } catch (e: CancellationException) {
            throw e
        } catch (e: FirebaseFunctionsException) {
            throw errorFor(e)
        } catch (e: Exception) {
            throw AiException("Couldn't reach ARC AI. Check your connection and try again.")
        }
        @Suppress("UNCHECKED_CAST")
        return (result.data as? Map<String, Any?>) ?: throw AiException("ARC AI sent an empty reply. Please try again.")
    }

    private fun errorFor(e: FirebaseFunctionsException): AiException {
        if (CloudAiFallback.isNotDeployed(e.code.name, e.details != null, e.message)) return AiServerMissingException()
        val server = e.message?.takeIf { it.isNotBlank() && it.uppercase() != e.code.name }
        return when (e.code) {
            FirebaseFunctionsException.Code.RESOURCE_EXHAUSTED ->
                AiQuotaException(server ?: "You've used today's free ARC AI. Upgrade to Premium for more, or try again tomorrow.")
            FirebaseFunctionsException.Code.UNAUTHENTICATED -> AiException("Please sign in again to use ARC AI.")
            FirebaseFunctionsException.Code.INVALID_ARGUMENT -> AiException(server ?: "ARC AI couldn't use that request.")
            FirebaseFunctionsException.Code.UNAVAILABLE, FirebaseFunctionsException.Code.DEADLINE_EXCEEDED ->
                AiException(server ?: "ARC AI is busy or offline right now. Please try again shortly.")
            FirebaseFunctionsException.Code.NOT_FOUND -> AiException("ARC AI isn't deployed yet (functions not found).")
            else -> AiException(server ?: "ARC AI had a problem. Please try again.")
        }
    }

    companion object {
        const val REGION = "asia-south1"
        private const val TIMEOUT_S = 120L
    }
}
