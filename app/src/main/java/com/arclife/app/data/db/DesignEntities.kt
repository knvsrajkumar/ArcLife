package com.arclife.app.data.db

import androidx.room.Dao
import androidx.room.Entity
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.PrimaryKey
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

/**
 * A theme the user saved in Theme Studio. [spec] is a ThemeCodec text ("ARC-THEME 1"), so
 * new theme tokens can be added later without another schema change.
 */
@Entity(tableName = "saved_themes")
data class SavedThemeEntity(
    @PrimaryKey val id: String,
    val name: String,
    val spec: String,
    val createdAt: Long,
    val updatedAt: Long
)

@Dao
interface SavedThemeDao {
    @Query("SELECT * FROM saved_themes ORDER BY updatedAt DESC")
    fun observeAll(): Flow<List<SavedThemeEntity>>

    @Query("SELECT * FROM saved_themes")
    suspend fun all(): List<SavedThemeEntity>

    @Query("SELECT * FROM saved_themes WHERE id = :id")
    suspend fun get(id: String): SavedThemeEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(theme: SavedThemeEntity)

    @Query("DELETE FROM saved_themes WHERE id = :id")
    suspend fun delete(id: String)
}

/**
 * Cached AI theme lookup ("Bahubali", "KGF", "Diwali night"). [query] is the normalised search
 * text; [json] is the validated theme JSON; [source] is "web" (Groq browser search) or "ai"
 * (model knowledge only). Lets repeated searches load instantly and offline.
 */
@Entity(tableName = "theme_lookups")
data class ThemeLookupEntity(
    @PrimaryKey val query: String,
    val json: String,
    val source: String,
    val model: String,
    val createdAt: Long
)

@Dao
interface ThemeLookupDao {
    @Query("SELECT * FROM theme_lookups WHERE `query` = :query")
    suspend fun get(query: String): ThemeLookupEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(entry: ThemeLookupEntity)

    @Query("DELETE FROM theme_lookups WHERE `query` = :query")
    suspend fun delete(query: String)

    /** Keeps the cache small: removes everything but the newest [keep] lookups. */
    @Query("DELETE FROM theme_lookups WHERE `query` NOT IN (SELECT `query` FROM theme_lookups ORDER BY createdAt DESC LIMIT :keep)")
    suspend fun trim(keep: Int)
}
