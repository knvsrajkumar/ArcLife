package com.arclife.app.data.cloud

import android.content.Context
import com.arclife.app.BuildConfig
import com.arclife.app.data.ai.isOnline
import com.arclife.app.data.backup.BackupManager
import com.arclife.app.domain.SyncPlanner
import com.google.firebase.firestore.DocumentReference
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreSettings
import com.google.firebase.firestore.PersistentCacheSettings
import com.google.firebase.firestore.SetOptions
import com.google.firebase.firestore.Source
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import org.json.JSONObject
import java.io.File

sealed interface SyncStatus {
    data object SignedOut : SyncStatus
    data object Idle : SyncStatus
    data object Syncing : SyncStatus
    data class Done(val at: Long, val changes: Int) : SyncStatus
    data class Offline(val lastAt: Long) : SyncStatus
    data class Failed(val message: String) : SyncStatus
    /** This phone's data belongs to another account; nothing is synced until the user chooses. */
    data object OtherAccount : SyncStatus
}

/**
 * Firestore sync: users/{uid} (profile, plan) plus one subcollection per log.
 * Each record is merged three-way by content hash ([SyncPlanner]) so edits and deletions
 * travel both ways. Cycle data syncs only when the user turns on "Sync cycle data".
 * Firestore's offline cache is on; the app keeps working from Room when offline.
 */
class CloudSync(
    private val context: Context,
    private val auth: AuthRepository,
    private val backup: BackupManager
) {
    val firestore: FirebaseFirestore? by lazy {
        try {
            FirebaseFirestore.getInstance().also { fs ->
                try {
                    fs.firestoreSettings = FirebaseFirestoreSettings.Builder()
                        .setLocalCacheSettings(PersistentCacheSettings.newBuilder().build())
                        .build()
                } catch (e: IllegalStateException) {
                    // Already in use: the default (persistent cache on) applies.
                }
            }
        } catch (e: Exception) {
            null
        }
    }

    private val prefs = context.getSharedPreferences("cloud_sync", Context.MODE_PRIVATE)
    private val mutex = Mutex()
    private val _status = MutableStateFlow<SyncStatus>(if (auth.uid == null) SyncStatus.SignedOut else SyncStatus.Idle)
    val status: StateFlow<SyncStatus> = _status.asStateFlow()

    private val _syncCycle = MutableStateFlow(prefs.getBoolean(KEY_SYNC_CYCLE, false))
    val syncCycle: StateFlow<Boolean> = _syncCycle.asStateFlow()

    val lastSyncAt: Long get() = prefs.getLong(KEY_LAST_AT, 0L)

    fun setSyncCycle(on: Boolean) {
        prefs.edit().putBoolean(KEY_SYNC_CYCLE, on).apply()
        _syncCycle.value = on
    }

    fun onSignedOut() {
        _status.value = SyncStatus.SignedOut
    }

    /** Sync unless one ran within [minGapMs] (automatic triggers: app start, going to background). */
    suspend fun syncIfDue(minGapMs: Long = 2 * 60_000L) {
        if (System.currentTimeMillis() - lastSyncAt < minGapMs) return
        sync()
    }

    /** Replaces this phone's data with the signed-in account's cloud data (after a safety copy). */
    suspend fun adoptSignedInAccount() {
        val uid = auth.uid ?: return
        backup.clearForAccountSwitch()
        prefs.edit().putString(KEY_OWNER, uid).apply()
        File(context.filesDir, baseFile(uid)).delete()
        sync()
    }

    /**
     * Deletes everything this account stored in Firestore (all subcollections, then users/{uid}).
     * AI usage counters are server-only and expire on their own. Data on this phone is kept.
     */
    suspend fun deleteCloudData() = mutex.withLock {
        val uid = auth.uid ?: return@withLock
        val fs = firestore ?: return@withLock
        withContext(Dispatchers.IO) {
            val userDoc = fs.collection("users").document(uid)
            for (name in COLLECTIONS.values + "settings") {
                val docs = userDoc.collection(name).get(Source.SERVER).await().documents
                docs.chunked(400).forEach { chunk ->
                    val batch = fs.batch()
                    chunk.forEach { batch.delete(it.reference) }
                    batch.commit().await()
                }
            }
            userDoc.delete().await()
        }
        prefs.edit().remove(KEY_OWNER).remove(KEY_LAST_AT).apply()
        File(context.filesDir, baseFile(uid)).delete()
        _status.value = SyncStatus.SignedOut
    }

    suspend fun sync() = mutex.withLock {
        val uid = auth.uid
        val fs = firestore
        if (uid == null || fs == null) {
            _status.value = SyncStatus.SignedOut
            return@withLock
        }
        val owner = prefs.getString(KEY_OWNER, null)
        if (owner != null && owner != uid) {
            _status.value = SyncStatus.OtherAccount
            return@withLock
        }
        if (!context.isOnline()) {
            _status.value = SyncStatus.Offline(lastSyncAt)
            return@withLock
        }
        _status.value = SyncStatus.Syncing
        try {
            val changes = withTimeout(120_000L) { runSync(fs, uid) }
            if (owner == null) prefs.edit().putString(KEY_OWNER, uid).apply()
            val now = System.currentTimeMillis()
            prefs.edit().putLong(KEY_LAST_AT, now).apply()
            _status.value = SyncStatus.Done(now, changes)
        } catch (e: CancellationException) {
            _status.value = SyncStatus.Failed("Sync took too long. It will try again later.")
            if (e !is kotlinx.coroutines.TimeoutCancellationException) throw e
        } catch (e: Exception) {
            _status.value = SyncStatus.Failed(
                if (e is com.google.firebase.firestore.FirebaseFirestoreException &&
                    e.code == com.google.firebase.firestore.FirebaseFirestoreException.Code.PERMISSION_DENIED
                ) "The cloud refused access (check firestore.rules are deployed)."
                else "Sync failed (${e.javaClass.simpleName}). Your data is safe on this phone."
            )
        }
    }

    private suspend fun runSync(fs: FirebaseFirestore, uid: String): Int = withContext(Dispatchers.IO) {
        val userDoc = fs.collection("users").document(uid)
        val base = loadBase(uid)
        var changes = 0

        // users/{uid}: profile + metadata (plan and planExpiry are server-only and never written here).
        val userSnap = userDoc.get(Source.SERVER).await()
        val meta = HashMap<String, Any?>()
        meta["phone"] = auth.phone
        meta["email"] = auth.email
        meta["appVersion"] = BuildConfig.VERSION_NAME
        meta["lastSyncAt"] = System.currentTimeMillis()
        if (!userSnap.exists()) meta["createdAt"] = System.currentTimeMillis()
        userDoc.set(meta, SetOptions.merge()).await()

        for ((table, isCycle) in backup.cloudTables()) {
            if (isCycle && !_syncCycle.value) continue
            changes += if (table == PROFILE) syncProfile(userDoc, userSnap.get("profile"), base)
            else syncTable(userDoc, table, base)
        }
        changes += syncAppearance(userDoc, base)
        saveBase(uid, base)
        changes
    }

    private suspend fun syncTable(userDoc: DocumentReference, table: String, base: HashMap<String, String>): Int {
        val col = userDoc.collection(COLLECTIONS[table] ?: table)
        val local = backup.cloudRecords(table)
        val remoteDocs = col.get(Source.SERVER).await().documents.associate { it.id to (it.data ?: emptyMap<String, Any?>()) }
        val prefix = "$table/"
        val localH = local.mapValues { SyncPlanner.hash(it.value) }
        val remoteH = remoteDocs.mapValues { SyncPlanner.hash(clean(it.value)) }
        val baseH = base.filterKeys { it.startsWith(prefix) }.mapKeys { it.key.removePrefix(prefix) }
        val plan = SyncPlanner.plan(localH, remoteH, baseH)
        if (plan.isEmpty) {
            rememberBase(base, prefix, localH)
            return 0
        }

        // Cloud -> phone.
        if (plan.download.isNotEmpty() || plan.deleteLocal.isNotEmpty()) {
            backup.cloudApply(table, plan.download.mapNotNull { remoteDocs[it] }, plan.deleteLocal)
        }
        // Phone -> cloud, in batches (Firestore allows 500 writes per batch).
        val writes = plan.upload.map { k -> k to local.getValue(k) } + plan.deleteRemote.map { k -> k to null }
        writes.chunked(400).forEach { chunk ->
            val batch = col.firestore.batch()
            chunk.forEach { (k, data) ->
                val ref = col.document(k)
                if (data == null) batch.delete(ref) else batch.set(ref, data)
            }
            batch.commit().await()
        }
        rememberBase(base, prefix, backup.cloudRecords(table).mapValues { SyncPlanner.hash(it.value) })
        return plan.upload.size + plan.download.size + plan.deleteLocal.size + plan.deleteRemote.size
    }

    @Suppress("UNCHECKED_CAST")
    private suspend fun syncProfile(userDoc: DocumentReference, remoteRaw: Any?, base: HashMap<String, String>): Int {
        val local = backup.cloudRecords(PROFILE).values.firstOrNull()
        val remote = (remoteRaw as? Map<String, Any?>)?.let { clean(it) }
        val l = local?.let { SyncPlanner.hash(it) }
        val r = remote?.let { SyncPlanner.hash(it) }
        val b = base["$PROFILE/1"]
        var n = 0
        when {
            l == r -> Unit
            remote != null && (local == null || l == b) -> { backup.cloudApply(PROFILE, listOf(remote), emptySet()); n = 1 }
            local != null -> { userDoc.set(mapOf("profile" to local), SetOptions.merge()).await(); n = 1 }
        }
        backup.cloudRecords(PROFILE).values.firstOrNull()?.let { base["$PROFILE/1"] = SyncPlanner.hash(it) }
        return n
    }

    private suspend fun syncAppearance(userDoc: DocumentReference, base: HashMap<String, String>): Int {
        val ref = userDoc.collection("settings").document("appearance")
        val local = backup.cloudAppearance()
        val remote = ref.get(Source.SERVER).await().data?.let { clean(it) }
        val l = SyncPlanner.hash(local)
        val r = remote?.let { SyncPlanner.hash(it) }
        val b = base[APPEARANCE]
        var n = 0
        when {
            l == r -> Unit
            remote != null && (l == b || b == null && lastSyncAt == 0L) -> { backup.applyCloudAppearance(remote); n = 1 }
            else -> { ref.set(local).await(); n = 1 }
        }
        base[APPEARANCE] = SyncPlanner.hash(backup.cloudAppearance())
        return n
    }

    private fun rememberBase(base: HashMap<String, String>, prefix: String, hashes: Map<String, String>) {
        base.keys.removeAll { it.startsWith(prefix) }
        hashes.forEach { (k, h) -> base[prefix + k] = h }
    }

    private fun clean(m: Map<String, Any?>): Map<String, Any?> = m.filterKeys { !it.startsWith("_") }

    private fun baseFile(uid: String) = "sync_base_" + uid.filter { it.isLetterOrDigit() } + ".json"

    private fun loadBase(uid: String): HashMap<String, String> {
        val out = HashMap<String, String>()
        try {
            val f = File(context.filesDir, baseFile(uid))
            if (f.exists()) {
                val o = JSONObject(f.readText())
                o.keys().forEach { k -> out[k] = o.getString(k) }
            }
        } catch (e: Exception) {
            // A damaged base only means the next sync behaves like a first sync (nothing is deleted).
        }
        return out
    }

    private fun saveBase(uid: String, base: Map<String, String>) {
        val o = JSONObject()
        base.forEach { (k, v) -> o.put(k, v) }
        File(context.filesDir, baseFile(uid)).writeText(o.toString())
    }

    companion object {
        private const val KEY_SYNC_CYCLE = "sync_cycle"
        private const val KEY_LAST_AT = "last_sync_at"
        private const val KEY_OWNER = "owner_uid"
        private const val PROFILE = "profile"
        private const val APPEARANCE = "settings/appearance"

        /** Room table -> Firestore subcollection under users/{uid}. */
        val COLLECTIONS = mapOf(
            "weight_entries" to "weight",
            "food_entries" to "food",
            "workout_entries" to "workouts",
            "water_entries" to "water",
            "sleep_entries" to "sleep",
            "timetable_blocks" to "timetable",
            "calendar_events" to "calendar",
            "reminders" to "reminders",
            "checklist_items" to "checklist",
            "checklist_checks" to "checklist_checks",
            "saved_themes" to "themes",
            "period_entries" to "cycle_periods",
            "cycle_day_logs" to "cycle_days"
        )
    }
}
