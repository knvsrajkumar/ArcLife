package com.arclife.app.data.ai

import android.content.Context
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import com.arclife.app.domain.ScanFailure
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import okhttp3.Call
import okhttp3.Callback
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import okhttp3.Response
import org.json.JSONArray
import org.json.JSONObject
import java.io.IOException
import java.io.InterruptedIOException
import java.net.ConnectException
import java.net.SocketTimeoutException
import java.net.UnknownHostException
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

/** A Groq / ARC AI call failed; [failure] picks the kind, the message is friendly. Never contains the key or image. */
class GroqException(val failure: ScanFailure, val httpCode: Int = 0, detail: String? = null) : Exception(detail ?: failure.message) {
    /** True when the daily ARC AI quota is used up (the UI offers Premium). */
    val quota: Boolean get() = httpCode == QUOTA_CODE

    companion object {
        const val QUOTA_CODE = -429
    }
}

/** Suspends on an OkHttp call; cancelling the coroutine cancels the request. */
suspend fun Call.await(): Response = suspendCancellableCoroutine { cont ->
    cont.invokeOnCancellation { cancel() }
    enqueue(object : Callback {
        override fun onFailure(call: Call, e: IOException) {
            if (cont.isActive) cont.resumeWithException(e)
        }

        override fun onResponse(call: Call, response: Response) {
            if (cont.isActive) cont.resume(response) else response.close()
        }
    })
}

fun Context.isOnline(): Boolean {
    val cm = getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager ?: return true
    val caps = cm.getNetworkCapabilities(cm.activeNetwork) ?: return false
    return caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
}

/**
 * Groq (OpenAI-compatible) client used silently in-app for food photos and theme prompts.
 * The key comes from Settings > AI (Android Keystore); it is sent only in the
 * Authorization header and never logged. Nothing here opens a browser.
 */
class GroqClient(
    private val context: Context,
    private val http: OkHttpClient,
    private val settings: AiSettingsRepository,
    private val groqKeys: AiKeyStore,
    private val server: ServerAi
) {
    /**
     * A personal Groq key typed in the hidden Developer AI settings (for testing only).
     * Normal users never have one: their requests go to ARC AI on the server.
     */
    suspend fun apiKey(): String? =
        if (settings.current().devMode) groqKeys.load()?.takeIf { it.isNotBlank() } else null

    /** ARC AI (server) or a developer key can be used. */
    suspend fun hasKey(): Boolean = server.available || apiKey() != null

    /** True when requests go to the server (no developer key). */
    suspend fun usesServer(): Boolean = apiKey() == null

    /** Sends a JPEG (base64, no data: prefix) with [prompt]; returns the model's text reply. */
    suspend fun vision(prompt: String, jpegBase64: String): String {
        if (usesServer()) return viaServer { server.vision(listOf(jpegBase64), "ask", prompt) }
        val model = settings.current().groqVisionModel
        val content = JSONArray()
            .put(JSONObject().put("type", "text").put("text", prompt))
            .put(
                JSONObject().put("type", "image_url")
                    .put("image_url", JSONObject().put("url", "data:image/jpeg;base64,$jpegBase64"))
            )
        val body = JSONObject()
            .put("model", model)
            .put("temperature", 0.2)
            .put("max_completion_tokens", 1200)
            .put("messages", JSONArray().put(JSONObject().put("role", "user").put("content", content)))
        return post(body)
    }

    /** Meal photos (1-3 of the same plate) with the server's food prompt; returns the items JSON. */
    suspend fun foodVision(imagesB64: List<String>, note: String?, devPrompt: String): String {
        if (usesServer()) return viaServer { server.vision(imagesB64, "food", note) }
        val content = JSONArray().put(JSONObject().put("type", "text").put("text", devPrompt + (note?.let { "\n\nUser note: $it" } ?: "")))
        imagesB64.take(3).forEach { b64 ->
            content.put(JSONObject().put("type", "image_url").put("image_url", JSONObject().put("url", "data:image/jpeg;base64,$b64")))
        }
        val body = JSONObject()
            .put("model", settings.current().groqVisionModel)
            .put("temperature", 0.2)
            .put("max_completion_tokens", 1200)
            .put("response_format", JSONObject().put("type", "json_object"))
            .put("messages", JSONArray().put(JSONObject().put("role", "user").put("content", content)))
        return post(body)
    }

    /** Text-only JSON request (theme prompts). */
    suspend fun text(system: String, user: String): String {
        if (usesServer()) return viaServer { server.theme(user, system) }
        val model = settings.current().groqTextModel
        val body = JSONObject()
            .put("model", model)
            .put("temperature", 0.7)
            .put("max_completion_tokens", 900)
            .put("response_format", JSONObject().put("type", "json_object"))
            .put(
                "messages", JSONArray()
                    .put(JSONObject().put("role", "system").put("content", system))
                    .put(JSONObject().put("role", "user").put("content", user))
            )
        return post(body)
    }

    /** Web lookup on the server (groq/compound): kind "food", "exercise" or "theme". */
    suspend fun lookup(query: String, kind: String, system: String?): String = viaServer { server.lookup(query, kind, system) }

    /** Any chat/completions request (developer key only). Returns the message content. */
    suspend fun chatRaw(body: JSONObject): String = post(body)

    /** Server errors become [GroqException] so existing screens keep their friendly messages. */
    private suspend fun viaServer(block: suspend () -> String): String {
        if (!context.isOnline()) throw GroqException(ScanFailure.OFFLINE)
        return try {
            block()
        } catch (e: AiServerMissingException) {
            throw GroqException(ScanFailure.SERVER, 0, e.message)
        } catch (e: AiQuotaException) {
            throw GroqException(ScanFailure.RATE_LIMITED, GroqException.QUOTA_CODE, e.message)
        } catch (e: AiException) {
            throw GroqException(ScanFailure.SERVER, 0, e.message)
        }
    }

    /** Ids of the models this key can use (GET /models). Empty when it cannot be read. */
    suspend fun models(): List<String> {
        if (usesServer()) return com.arclife.app.domain.AiModels.CHAT + com.arclife.app.domain.AiModels.VISION + com.arclife.app.domain.AiModels.SEARCH
        val key = apiKey() ?: throw GroqException(ScanFailure.NO_KEY)
        if (!context.isOnline()) throw GroqException(ScanFailure.OFFLINE)
        val request = Request.Builder().url(MODELS).header("Authorization", "Bearer " + key).get().build()
        val response = try {
            http.newCall(request).await()
        } catch (e: IOException) {
            return emptyList()
        }
        return withContext(Dispatchers.IO) {
            response.use { r ->
                if (!r.isSuccessful) throw GroqException(ScanFailure.fromHttp(r.code), r.code)
                try {
                    val arr = JSONObject(r.body?.string().orEmpty()).getJSONArray("data")
                    (0 until arr.length()).mapNotNull { arr.optJSONObject(it)?.optString("id")?.takeIf { id -> id.isNotBlank() } }
                } catch (e: Exception) {
                    emptyList()
                }
            }
        }
    }

    private suspend fun post(body: JSONObject): String {
        val key = apiKey() ?: throw GroqException(ScanFailure.NO_KEY)
        if (!context.isOnline()) throw GroqException(ScanFailure.OFFLINE)
        val request = Request.Builder()
            .url(ENDPOINT)
            .header("Authorization", "Bearer $key")
            .header("Accept", "application/json")
            .post(body.toString().toRequestBody(JSON))
            .build()
        val response = try {
            http.newCall(request).await()
        } catch (e: SocketTimeoutException) {
            throw GroqException(ScanFailure.TIMEOUT)
        } catch (e: InterruptedIOException) {
            throw GroqException(ScanFailure.TIMEOUT)
        } catch (e: UnknownHostException) {
            throw GroqException(ScanFailure.OFFLINE)
        } catch (e: ConnectException) {
            throw GroqException(ScanFailure.OFFLINE)
        } catch (e: IOException) {
            throw GroqException(ScanFailure.OFFLINE)
        }
        val text = withContext(Dispatchers.IO) {
            response.use { r ->
                if (!r.isSuccessful) throw GroqException(ScanFailure.fromHttp(r.code), r.code)
                try {
                    r.body?.string().orEmpty()
                } catch (e: SocketTimeoutException) {
                    throw GroqException(ScanFailure.TIMEOUT)
                } catch (e: IOException) {
                    throw GroqException(ScanFailure.OFFLINE)
                }
            }
        }
        return try {
            JSONObject(text).getJSONArray("choices").getJSONObject(0).getJSONObject("message").getString("content")
        } catch (e: Exception) {
            throw GroqException(ScanFailure.BAD_REPLY)
        }
    }

    companion object {
        private const val ENDPOINT = "https://api.groq.com/openai/v1/chat/completions"
        private const val MODELS = "https://api.groq.com/openai/v1/models"
        private val JSON = "application/json; charset=utf-8".toMediaType()
    }
}
