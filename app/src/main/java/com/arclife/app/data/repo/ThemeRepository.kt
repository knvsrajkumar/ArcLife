package com.arclife.app.data.repo

import com.arclife.app.data.db.ArcDatabase
import com.arclife.app.data.db.SavedThemeEntity
import com.arclife.app.domain.DesignRules
import com.arclife.app.domain.ThemeCodec
import com.arclife.app.domain.ThemeSpec
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import java.util.UUID

/** A saved theme, decoded. Rows whose text can't be read are skipped, never crash. */
data class SavedTheme(val id: String, val name: String, val spec: ThemeSpec, val updatedAt: Long)

/** Themes the user saved by name in Theme Studio (Room table saved_themes). */
class ThemeRepository(db: ArcDatabase) {
    private val dao = db.savedThemeDao()

    val saved: Flow<List<SavedTheme>> = dao.observeAll().map { rows -> rows.mapNotNull { it.decode() } }

    suspend fun get(id: String): SavedTheme? = dao.get(id)?.decode()

    /** Saves [spec] as a new theme (or overwrites [id]). Returns the id. */
    suspend fun save(spec: ThemeSpec, name: String, id: String? = null): String {
        val clean = DesignRules.cleanName(name).ifBlank { "My theme" }
        val now = System.currentTimeMillis()
        val existing = id?.let { dao.get(it) }
        val rowId = existing?.id ?: UUID.randomUUID().toString()
        val named = spec.copy(name = clean).normalized()
        dao.upsert(
            SavedThemeEntity(
                id = rowId,
                name = clean,
                spec = ThemeCodec.encode(named),
                createdAt = existing?.createdAt ?: now,
                updatedAt = now
            )
        )
        return rowId
    }

    suspend fun rename(id: String, name: String) {
        val row = dao.get(id) ?: return
        val spec = ThemeCodec.decode(row.spec) ?: return
        save(spec, name, id)
    }

    suspend fun delete(id: String) = dao.delete(id)

    private fun SavedThemeEntity.decode(): SavedTheme? =
        ThemeCodec.decode(spec)?.let { SavedTheme(id, name, it.copy(name = name), updatedAt) }
}
