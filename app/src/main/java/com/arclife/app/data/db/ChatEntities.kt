package com.arclife.app.data.db

import androidx.room.Dao
import androidx.room.Entity
import androidx.room.Index
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.PrimaryKey
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

/**
 * One chat message (added in database version 7). Assistant replies may carry an action
 * card ([cardTitle]/[cardBody]/[cardState]) and quick-reply [options] (separated by '\u001F').
 * The chat never stores menstrual data: the engine has no cycle topic at all.
 */
@Entity(tableName = "chat_messages", indices = [Index("createdAt")])
data class ChatMessageEntity(
    @PrimaryKey val id: String,
    val fromUser: Boolean,
    val text: String,
    val cardTitle: String?,
    val cardBody: String?,
    /** PENDING, APPLIED, CANCELLED or null when the message has no card. */
    val cardState: String?,
    /** Serialised ChatIntent for pending cards (ChatActionCodec), or null. */
    val cardPayload: String?,
    val options: String,
    /** True when the reply came from the user's own online AI provider. */
    val online: Boolean,
    val createdAt: Long
)

@Dao
interface ChatDao {
    @Query("SELECT * FROM chat_messages ORDER BY createdAt ASC, rowid ASC")
    fun observeAll(): Flow<List<ChatMessageEntity>>

    @Query("SELECT * FROM chat_messages")
    suspend fun all(): List<ChatMessageEntity>

    @Query("SELECT * FROM chat_messages WHERE id = :id")
    suspend fun get(id: String): ChatMessageEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(m: ChatMessageEntity)

    @Query("UPDATE chat_messages SET cardState = :state WHERE id = :id")
    suspend fun setCardState(id: String, state: String)

    @Query("UPDATE chat_messages SET cardState = 'CANCELLED' WHERE cardState = 'PENDING'")
    suspend fun cancelAllPending()

    @Query("DELETE FROM chat_messages")
    suspend fun deleteAll()

    @Query("SELECT COUNT(*) FROM chat_messages")
    suspend fun count(): Int

    @Query("DELETE FROM chat_messages WHERE id IN (SELECT id FROM chat_messages ORDER BY createdAt ASC LIMIT :n)")
    suspend fun deleteOldest(n: Int)
}
