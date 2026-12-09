package com.arclife.app.ui.assistant

import android.app.Application
import android.graphics.Bitmap
import android.net.Uri
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.arclife.app.data.ai.AiException
import com.arclife.app.data.ai.AiService
import com.arclife.app.data.ai.ChatStore
import com.arclife.app.data.ai.StoredChatLine
import com.arclife.app.data.media.ImageTools
import com.arclife.app.domain.AiCategory
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** Plain AI chat used by "Chat directly" and by each "Go with options" category. */
class DirectChatViewModel(
    private val app: Application,
    private val ai: AiService,
    private val store: ChatStore
) : ViewModel() {
    var category by mutableStateOf(AiCategory.DIRECT)
        private set
    var lines by mutableStateOf<List<StoredChatLine>>(emptyList())
        private set
    var busy by mutableStateOf(false)
        private set
    var status by mutableStateOf<AiService.Status?>(null)
        private set
    /** Photo attached to the next message (downscaled; never stored). */
    var attachment by mutableStateOf<Bitmap?>(null)
        private set
    var notice by mutableStateOf<String?>(null)
        private set
    /** The reply as it streams in (null when nothing is streaming). */
    var partial by mutableStateOf<String?>(null)
        private set

    private var opened = false
    private var job: Job? = null

    fun open(id: String) {
        if (opened) return
        opened = true
        category = AiCategory.from(id)
        viewModelScope.launch {
            lines = store.load(category.id)
            refreshStatus()
        }
    }

    fun refreshStatus() {
        viewModelScope.launch { status = ai.status() }
    }

    fun clearNotice() {
        notice = null
    }

    fun attach(uri: Uri) {
        viewModelScope.launch {
            val bmp = withContext(Dispatchers.IO) {
                try {
                    ImageTools.decode(app.contentResolver, uri, 1280)
                } catch (e: Exception) {
                    null
                }
            }
            if (bmp == null) notice = "Couldn't open that picture. Try a PNG, JPG or WebP." else attachment = bmp
        }
    }

    fun removeAttachment() {
        attachment = null
    }

    fun newConversation() {
        job?.cancel()
        busy = false
        partial = null
        lines = emptyList()
        attachment = null
        viewModelScope.launch { store.clear(category.id) }
    }

    fun send(text: String) {
        val msg = text.trim()
        val photo = attachment
        if ((msg.isEmpty() && photo == null) || busy) return
        val history = lines.filter { !it.error }.map { it.fromUser to it.text }
        lines = lines + StoredChatLine(true, msg.ifEmpty { "(photo)" }, System.currentTimeMillis(), hadImage = photo != null)
        attachment = null
        busy = true
        job = viewModelScope.launch {
            val reply = try {
                val answer = if (photo != null) {
                    val b64 = withContext(Dispatchers.Default) { ImageTools.base64(ImageTools.jpeg(photo, 85)) }
                    ai.askAboutImage(category.system, history, msg, b64)
                } else {
                    partial = ""
                    ai.chat(category.system, history, msg) { piece -> partial = (partial ?: "") + piece }
                }
                StoredChatLine(false, answer, System.currentTimeMillis())
            } catch (e: CancellationException) {
                throw e
            } catch (e: AiException) {
                StoredChatLine(false, e.message ?: AiService.NOT_CONFIGURED, System.currentTimeMillis(), error = true)
            } catch (e: Exception) {
                StoredChatLine(false, "Something went wrong (${e.javaClass.simpleName}). Please try again.", System.currentTimeMillis(), error = true)
            }
            partial = null
            lines = lines + reply
            busy = false
            try {
                store.save(category.id, lines)
            } catch (e: Exception) {
                notice = "Couldn't save this chat on the phone."
            }
        }
    }
}
