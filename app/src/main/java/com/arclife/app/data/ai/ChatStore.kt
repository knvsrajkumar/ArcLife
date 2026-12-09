package com.arclife.app.data.ai

import android.content.Context
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.File

/** One saved line of a direct/options chat. Photos are never stored, only a marker. */
data class StoredChatLine(val fromUser: Boolean, val text: String, val at: Long, val hadImage: Boolean = false, val error: Boolean = false)

/**
 * Conversation history for "Chat directly" and each "Go with options" category, kept as
 * small JSON files in app-private storage (files/chats/<id>.json). No database change needed.
 */
class ChatStore(context: Context) {
    private val dir = File(context.filesDir, "chats")

    private fun file(id: String) = File(dir, id.filter { it.isLetterOrDigit() || it == '_' }.ifBlank { "direct" } + ".json")

    suspend fun load(id: String): List<StoredChatLine> = withContext(Dispatchers.IO) {
        val f = file(id)
        if (!f.isFile) return@withContext emptyList()
        try {
            val arr = JSONArray(f.readText())
            List(arr.length()) { i ->
                val o = arr.getJSONObject(i)
                StoredChatLine(o.optBoolean("u"), o.optString("t"), o.optLong("at"), o.optBoolean("img"), o.optBoolean("err"))
            }
        } catch (e: Exception) {
            emptyList()
        }
    }

    suspend fun save(id: String, lines: List<StoredChatLine>) = withContext(Dispatchers.IO) {
        dir.mkdirs()
        val arr = JSONArray()
        lines.takeLast(MAX_LINES).forEach {
            arr.put(JSONObject().put("u", it.fromUser).put("t", it.text).put("at", it.at).put("img", it.hadImage).put("err", it.error))
        }
        val tmp = File(dir, "chat.tmp")
        tmp.writeText(arr.toString())
        val target = file(id)
        if (!tmp.renameTo(target)) {
            target.delete()
            tmp.renameTo(target)
        }
        Unit
    }

    suspend fun clear(id: String) {
        withContext(Dispatchers.IO) { file(id).delete() }
    }

    companion object {
        const val MAX_LINES = 200
    }
}
