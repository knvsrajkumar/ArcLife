package com.arclife.app.data.repo

import com.arclife.app.data.db.ArcDatabase
import com.arclife.app.data.db.ChatMessageEntity
import kotlinx.coroutines.flow.Flow
import java.util.UUID

enum class CardState { PENDING, APPLIED, CANCELLED }

/** Coach chat history (Room). Keeps the latest [MAX_MESSAGES]; older ones are trimmed. */
class ChatRepository(db: ArcDatabase) {
    private val dao = db.chatDao()

    val messages: Flow<List<ChatMessageEntity>> = dao.observeAll()

    suspend fun addUser(text: String): ChatMessageEntity = add(fromUser = true, text = text)

    suspend fun addAssistant(
        text: String,
        options: List<String> = emptyList(),
        cardTitle: String? = null,
        cardBody: String? = null,
        cardPayload: String? = null,
        online: Boolean = false
    ): ChatMessageEntity = add(false, text, options, cardTitle, cardBody, if (cardTitle != null) CardState.PENDING else null, cardPayload, online)

    private suspend fun add(
        fromUser: Boolean,
        text: String,
        options: List<String> = emptyList(),
        cardTitle: String? = null,
        cardBody: String? = null,
        cardState: CardState? = null,
        cardPayload: String? = null,
        online: Boolean = false
    ): ChatMessageEntity {
        val m = ChatMessageEntity(
            id = UUID.randomUUID().toString(),
            fromUser = fromUser,
            text = text,
            cardTitle = cardTitle,
            cardBody = cardBody,
            cardState = cardState?.name,
            cardPayload = cardPayload,
            options = options.joinToString(SEP),
            online = online,
            createdAt = System.currentTimeMillis()
        )
        dao.upsert(m)
        val n = dao.count()
        if (n > MAX_MESSAGES) dao.deleteOldest(n - MAX_MESSAGES)
        return m
    }

    suspend fun setCardState(id: String, state: CardState) = dao.setCardState(id, state.name)

    /** Only one card can be pending at a time (a new one supersedes older ones). */
    suspend fun cancelPending() = dao.cancelAllPending()

    suspend fun get(id: String): ChatMessageEntity? = dao.get(id)

    suspend fun clear() = dao.deleteAll()

    companion object {
        const val SEP = "\u001F"
        const val MAX_MESSAGES = 400

        fun optionsOf(m: ChatMessageEntity): List<String> = if (m.options.isEmpty()) emptyList() else m.options.split(SEP)
    }
}
