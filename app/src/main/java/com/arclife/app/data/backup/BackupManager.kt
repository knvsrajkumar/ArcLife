package com.arclife.app.data.backup

import android.content.Context
import android.util.Base64
import android.net.Uri
import androidx.room.withTransaction
import com.arclife.app.BuildConfig
import com.arclife.app.data.branding.BrandingManager
import com.arclife.app.data.alarm.ReminderScheduler
import com.arclife.app.data.db.ArcDatabase
import com.arclife.app.data.db.CalendarEventEntity
import com.arclife.app.data.db.ChecklistCheckEntity
import com.arclife.app.data.db.ChecklistItemEntity
import com.arclife.app.data.db.CycleDayLogEntity
import com.arclife.app.data.db.FoodEntryEntity
import com.arclife.app.data.db.PeriodEntryEntity
import com.arclife.app.data.db.ProfileEntity
import com.arclife.app.data.db.ReminderEntity
import com.arclife.app.data.db.SavedThemeEntity
import com.arclife.app.data.db.SleepEntryEntity
import com.arclife.app.data.db.TimetableBlockEntity
import com.arclife.app.data.db.WaterEntryEntity
import com.arclife.app.data.db.WeightEntryEntity
import com.arclife.app.data.db.WorkoutEntryEntity
import com.arclife.app.data.prefs.AppearanceRepository
import com.arclife.app.domain.BackupHeader
import com.arclife.app.domain.BackupRules
import com.arclife.app.domain.CsvRules
import com.arclife.app.domain.DailySummaryRow
import com.arclife.app.domain.LogoShape
import com.arclife.app.data.media.ThemeImageStore
import com.arclife.app.domain.RestoreMode
import com.arclife.app.domain.ThemeCodec
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.File

/** A parsed backup, ready to preview and restore. */
class ParsedBackup(
    val header: BackupHeader,
    /** Table name -> number of records. */
    val counts: Map<String, Int>,
    internal val root: JSONObject
)

data class RestoreResult(
    val inserted: Int,
    val skipped: Int,
    val safetyCopySaved: Boolean,
    /** True when the theme, text style, app name and logo were restored too (Replace only). */
    val appearanceRestored: Boolean = false
)

class BackupException(message: String) : Exception(message)

/**
 * JSON backup / restore and CSV export. Everything is local: files go only where the
 * user chooses (Storage Access Framework), nothing is uploaded.
 */
class BackupManager(
    private val context: Context,
    private val db: ArcDatabase,
    private val scheduler: ReminderScheduler,
    private val appearance: AppearanceRepository,
    private val branding: BrandingManager,
    private val themeImages: ThemeImageStore
) {
    private val resolver get() = context.contentResolver
    private val safetyFile: File get() = File(context.filesDir, "pre-restore-backup.json")

    // ------------------------------------------------------------------ export

    suspend fun exportJson(includeCycle: Boolean): String = withContext(Dispatchers.IO) {
        val tables = JSONObject()
        for (codec in codecs()) {
            if (codec.isCycle && !includeCycle) continue
            tables.put(codec.name, codec.export())
        }
        JSONObject()
            .put("format", BackupRules.FORMAT)
            .put("formatVersion", BackupRules.FORMAT_VERSION)
            .put("dbVersion", db.openHelper.readableDatabase.version)
            .put("appVersionCode", BuildConfig.VERSION_CODE)
            .put("appVersionName", BuildConfig.VERSION_NAME)
            .put("createdAt", System.currentTimeMillis())
            .put("includesCycleData", includeCycle)
            .put("appearance", appearanceJson())
            .put("tables", tables)
            .toString()
    }

    suspend fun writeBackup(uri: Uri, includeCycle: Boolean) {
        val json = exportJson(includeCycle)
        writeText(uri, json)
    }

    /**
     * Full export before uninstalling: everything, including private cycle data (it is the
     * user's own copy and the phone's copy is about to be deleted).
     */
    suspend fun writeFullBackup(uri: Uri) = writeBackup(uri, includeCycle = true)

    /**
     * Size in bytes of the file at [uri] read back through the system, or null when it is
     * missing or unreadable. Used to verify an export really exists before uninstalling.
     */
    suspend fun exportedFileSize(uri: Uri): Long? = withContext(Dispatchers.IO) {
        try {
            resolver.openInputStream(uri)?.use { input ->
                var total = 0L
                val buf = ByteArray(16 * 1024)
                while (true) {
                    val n = input.read(buf)
                    if (n < 0) break
                    total += n
                }
                total
            }
        } catch (e: Exception) {
            null
        }
    }

    suspend fun writeText(uri: Uri, text: String) = withContext(Dispatchers.IO) {
        val out = resolver.openOutputStream(uri, "wt") ?: throw BackupException("Could not open the file for writing.")
        out.use { it.write(text.toByteArray(Charsets.UTF_8)) }
    }

    /** Reads a small text file the user picked (theme files); refuses anything over [maxBytes]. */
    suspend fun readSmallText(uri: Uri, maxBytes: Int): String = withContext(Dispatchers.IO) {
        val input = resolver.openInputStream(uri) ?: throw BackupException("Could not open the file.")
        input.use {
            val out = java.io.ByteArrayOutputStream()
            val buf = ByteArray(4096)
            while (true) {
                val n = it.read(buf)
                if (n < 0) break
                out.write(buf, 0, n)
                if (out.size() > maxBytes) throw BackupException("The file is too large.")
            }
            String(out.toByteArray(), Charsets.UTF_8)
        }
    }

    suspend fun writeCsv(uri: Uri) {
        writeText(uri, CsvRules.document(dailySummary()))
    }

    private suspend fun dailySummary(): List<DailySummaryRow> {
        val water = db.waterDao().all().groupBy { it.epochDay }
        val food = db.foodDao().all().groupBy { it.epochDay }
        val workouts = db.workoutDao().all().groupBy { it.epochDay }
        val sleep = db.sleepDao().all().groupBy { it.epochDay }
        val weights = db.weightDao().all().groupBy { it.epochDay }
        val days = (water.keys + food.keys + workouts.keys + sleep.keys + weights.keys).toSortedSet()
        return days.map { d ->
            DailySummaryRow(
                day = d,
                waterMl = water[d].orEmpty().sumOf { it.amountMl },
                kcal = food[d].orEmpty().sumOf { it.kcal },
                proteinG = food[d].orEmpty().sumOf { it.proteinG },
                workoutMin = workouts[d].orEmpty().sumOf { it.durationMin },
                kcalBurned = workouts[d].orEmpty().sumOf { it.kcalEstimate },
                sleepMin = sleep[d]?.sumOf { it.durationMin },
                weightKg = weights[d]?.maxByOrNull { it.createdAt }?.weightKg?.toDouble()
            )
        }
    }

    // ------------------------------------------------------------------ import

    suspend fun readBackup(uri: Uri): ParsedBackup = withContext(Dispatchers.IO) {
        val text = resolver.openInputStream(uri)?.use { input ->
            val bytes = input.readBytes()
            if (bytes.size > BackupRules.MAX_FILE_BYTES) throw BackupException("The file is too large to be an ARC LIFE backup.")
            String(bytes, Charsets.UTF_8)
        } ?: throw BackupException("Could not open the file.")
        parse(text)
    }

    fun hasSafetyCopy(): Boolean = safetyFile.exists()

    suspend fun readSafetyCopy(): ParsedBackup = withContext(Dispatchers.IO) {
        if (!safetyFile.exists()) throw BackupException("There is no copy from before the last restore.")
        parse(safetyFile.readText(Charsets.UTF_8))
    }

    private fun parse(text: String): ParsedBackup {
        val root = try {
            JSONObject(text)
        } catch (e: Exception) {
            throw BackupException("This file is not a valid ARC LIFE backup (it could not be read).")
        }
        val header = BackupHeader(
            format = root.optString("format", ""),
            formatVersion = root.optInt("formatVersion", 0),
            dbVersion = root.optInt("dbVersion", 0),
            appVersionCode = root.optInt("appVersionCode", 0),
            createdAt = root.optLong("createdAt", 0L),
            includesCycleData = root.optBoolean("includesCycleData", false)
        )
        BackupRules.validate(header, db.openHelper.readableDatabase.version)?.let { throw BackupException(it) }
        val tables = root.optJSONObject("tables") ?: throw BackupException("The backup file has no data.")
        val counts = LinkedHashMap<String, Int>()
        for (codec in codecs()) {
            tables.optJSONArray(codec.name)?.let { counts[codec.name] = it.length() }
        }
        return ParsedBackup(header, counts, root)
    }

    /**
     * Restores [backup]. Before REPLACE, the current data is saved to a private safety copy
     * so the restore can be undone. All changes run in one database transaction.
     */
    suspend fun restore(backup: ParsedBackup, mode: RestoreMode, saveSafetyCopy: Boolean = true): RestoreResult {
        if (mode == RestoreMode.REPLACE && (backup.counts["profile"] ?: 0) == 0) {
            throw BackupException("This backup has no profile, so it can't replace your data. Use Merge instead.")
        }
        var saved = false
        if (mode == RestoreMode.REPLACE && saveSafetyCopy) {
            val snapshot = exportJson(includeCycle = true)
            withContext(Dispatchers.IO) { safetyFile.writeText(snapshot, Charsets.UTF_8) }
            saved = true
        }
        val tables = backup.root.getJSONObject("tables")
        var inserted = 0
        var skipped = 0
        try {
            db.withTransaction {
                for (codec in codecs()) {
                    val arr = tables.optJSONArray(codec.name) ?: continue
                    // Tables missing from the backup (e.g. cycle data not included) are left untouched.
                    if (mode == RestoreMode.REPLACE) {
                        db.openHelper.writableDatabase.execSQL("DELETE FROM `${codec.name}`")
                    }
                    val (i, s) = codec.restore(arr, mode)
                    inserted += i
                    skipped += s
                }
            }
        } catch (e: BackupException) {
            throw e
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            throw BackupException("The backup could not be restored (${e.javaClass.simpleName}). Nothing was changed.")
        }
        scheduler.rescheduleAll()
        // Theme, text, app name and logo follow "Replace" only; "Merge" keeps the current look.
        val appearanceRestored = mode == RestoreMode.REPLACE && restoreAppearance(backup.root.optJSONObject("appearance"))
        return RestoreResult(inserted, skipped, saved, appearanceRestored)
    }

    // ------------------------------------------------------------------ cloud sync (see data/cloud/CloudSync.kt)

    /** Every table cloud sync knows: (table name, is cycle data). */
    fun cloudTables(): List<Pair<String, Boolean>> = codecs().map { it.name to it.isCycle }

    /** key -> field map for one table. */
    suspend fun cloudRecords(table: String): Map<String, Map<String, Any?>> = withContext(Dispatchers.IO) {
        codecs().first { it.name == table }.records()
    }

    /** Applies downloaded records and deletions to one table in a single transaction. */
    suspend fun cloudApply(table: String, upserts: List<Map<String, Any?>>, deletes: Set<String>): Int = withContext(Dispatchers.IO) {
        val codec = codecs().first { it.name == table }
        var n = 0
        db.withTransaction {
            for (k in deletes) {
                val (sql, args) = codec.deleteSql(k)
                db.openHelper.writableDatabase.execSQL(sql, args)
            }
            n = codec.applyCloud(upserts)
        }
        if (table == "reminders" && (n > 0 || deletes.isNotEmpty())) scheduler.rescheduleAll()
        n + deletes.size
    }

    /** Saves a private safety copy, then empties every table (switching to another account's cloud data). */
    suspend fun clearForAccountSwitch() {
        val snapshot = exportJson(includeCycle = true)
        withContext(Dispatchers.IO) { File(context.filesDir, "pre-account-switch-backup.json").writeText(snapshot, Charsets.UTF_8) }
        db.withTransaction {
            for (codec in codecs()) db.openHelper.writableDatabase.execSQL("DELETE FROM `${codec.name}`")
        }
        scheduler.rescheduleAll()
    }

    /** Theme, text style and app name for the cloud (the logo image stays on the phone). */
    suspend fun cloudAppearance(): Map<String, Any?> {
        val a = appearance.current()
        return mapOf(
            "theme" to ThemeCodec.encode(a.theme.copy(emblemImage = null, backgroundImage = null)),
            "text" to ThemeCodec.encodeText(a.text),
            "brandName" to a.branding.customName,
            "logoShape" to a.branding.logoShape.name
        )
    }

    suspend fun applyCloudAppearance(m: Map<String, Any?>) {
        try {
            val current = appearance.current()
            val theme = (m["theme"] as? String)?.let { ThemeCodec.decode(it) }
                ?.copy(emblemImage = current.theme.emblemImage, backgroundImage = current.theme.backgroundImage)
            val text = (m["text"] as? String)?.let { ThemeCodec.decodeText(it) }
            appearance.restore(theme, text, m["brandName"] as? String, LogoShape.from(m["logoShape"] as? String))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            // A damaged cloud value must never break the app; the local look is kept.
        }
    }

    // ------------------------------------------------------------------ appearance (DataStore + logo file)

    private suspend fun appearanceJson(): JSONObject {
        val a = appearance.current()
        val logo = branding.logoBytes()
        return JSONObject()
            .put("theme", ThemeCodec.encode(a.theme))
            .put("text", ThemeCodec.encodeText(a.text))
            .put("brandName", nullable(a.branding.customName))
            .put("logoShape", a.branding.logoShape.name)
            .put("logoPng", if (logo != null) Base64.encodeToString(logo, Base64.NO_WRAP) else JSONObject.NULL)
            // The active theme's own images ("Use my own image") travel with the backup.
            .put("themeEmblemData", nullable(themeImages.base64(a.theme.emblemImage)))
            .put("themeBackgroundData", nullable(themeImages.base64(a.theme.backgroundImage)))
    }

    /** Applies a backup's appearance section; anything unreadable is skipped, never fatal. */
    private suspend fun restoreAppearance(o: JSONObject?): Boolean {
        if (o == null) return false
        return try {
            val theme = o.stringOrNull("theme")?.let { ThemeCodec.decode(it) }?.let { t ->
                t.copy(
                    emblemImage = themeImages.importBase64(o.stringOrNull("themeEmblemData"), ThemeImageStore.Kind.EMBLEM),
                    backgroundImage = themeImages.importBase64(o.stringOrNull("themeBackgroundData"), ThemeImageStore.Kind.BACKGROUND)
                )
            }
            val text = o.stringOrNull("text")?.let { ThemeCodec.decodeText(it) }
            val shape = LogoShape.from(o.stringOrNull("logoShape"))
            appearance.restore(theme, text, o.stringOrNull("brandName"), shape)
            val png = o.stringOrNull("logoPng")
            if (png != null) {
                val bytes = Base64.decode(png, Base64.DEFAULT)
                if (bytes.size <= 4 * 1024 * 1024) branding.restoreLogo(bytes, shape)
            } else {
                branding.removeLogo()
            }
            true
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            false
        }
    }

    // ------------------------------------------------------------------ table codecs

    private abstract class Codec<E : Any>(val name: String, val isCycle: Boolean = false) {
        abstract suspend fun all(): List<E>
        abstract fun key(e: E): String
        abstract fun toJson(e: E): JSONObject
        abstract fun fromJson(o: JSONObject): E
        abstract suspend fun insert(e: E)

        /** Range checks for values the app relies on (a hand-edited file must not crash screens). */
        open fun isValid(e: E): Boolean = true

        /** SQL that deletes the record with [key] (cloud sync: deleted on another phone). */
        open fun deleteSql(key: String): Pair<String, Array<Any>> = "DELETE FROM `$name` WHERE `id` = ?" to arrayOf<Any>(key)

        /** key -> plain field map (cloud sync). */
        suspend fun records(): Map<String, Map<String, Any?>> = all().associate { key(it) to jsonToMap(toJson(it)) }

        /** Inserts/replaces cloud records; invalid ones are skipped. Returns how many were applied. */
        suspend fun applyCloud(maps: List<Map<String, Any?>>): Int {
            var n = 0
            for (m in maps) {
                val record = try {
                    fromJson(mapToJson(m))
                } catch (e: Exception) {
                    continue
                }
                if (!isValid(record)) continue
                insert(record)
                n++
            }
            return n
        }

        suspend fun export(): JSONArray {
            val arr = JSONArray()
            all().forEach { arr.put(toJson(it)) }
            return arr
        }

        suspend fun restore(arr: JSONArray, mode: RestoreMode): Pair<Int, Int> {
            val incoming = (0 until arr.length()).map {
                val record = try {
                    fromJson(arr.getJSONObject(it))
                } catch (e: Exception) {
                    throw BackupException("The backup file is damaged (table $name, record ${it + 1}).")
                }
                if (!isValid(record)) throw BackupException("The backup file has an invalid value (table $name, record ${it + 1}).")
                record
            }
            val existing = if (mode == RestoreMode.MERGE) all().map { key(it) }.toSet() else emptySet()
            val byKey = incoming.associateBy { key(it) }
            val plan = BackupRules.plan(existing, incoming.map { key(it) }, mode)
            plan.toInsert.forEach { insert(byKey.getValue(it)) }
            return plan.toInsert.size to plan.skipped
        }
    }

    private fun JSONObject.longOrNull(k: String): Long? = if (isNull(k)) null else getLong(k)
    private fun JSONObject.intOrNull(k: String): Int? = if (isNull(k)) null else getInt(k)
    private fun JSONObject.stringOrNull(k: String): String? = if (isNull(k)) null else getString(k)
    private fun JSONObject.floatOrNull(k: String): Float? = if (isNull(k)) null else getDouble(k).toFloat()
    private fun JSONObject.text(k: String): String = optString(k, "")
    private fun nullable(v: Any?): Any = v ?: JSONObject.NULL
    private fun minuteOk(m: Int): Boolean = m in 0..1439

    private fun codecs(): List<Codec<*>> = listOf(
        object : Codec<ProfileEntity>("profile") {
            override suspend fun all() = listOfNotNull(db.profileDao().get())
            override fun key(e: ProfileEntity) = e.id.toString()
            override suspend fun insert(e: ProfileEntity) = db.profileDao().upsert(e)
            override fun toJson(e: ProfileEntity) = JSONObject()
                .put("id", e.id).put("name", e.name).put("dobEpochDay", nullable(e.dobEpochDay))
                .put("gender", nullable(e.gender)).put("heightCm", nullable(e.heightCm?.toDouble()))
                .put("currentWeightKg", nullable(e.currentWeightKg?.toDouble())).put("targetWeightKg", nullable(e.targetWeightKg?.toDouble()))
                .put("activityLevel", e.activityLevel).put("fitnessExperience", e.fitnessExperience)
                .put("dietPreference", e.dietPreference).put("restrictions", e.restrictions)
                .put("workoutLimitations", e.workoutLimitations).put("lifestyleGoals", e.lifestyleGoals)
                .put("notes", e.notes).put("bedtimeMinutes", nullable(e.bedtimeMinutes))
                .put("wakeMinutes", nullable(e.wakeMinutes)).put("waterTargetMl", nullable(e.waterTargetMl))
                .put("pregnantOrBreastfeeding", e.pregnantOrBreastfeeding).put("hasHealthCondition", e.hasHealthCondition)
                .put("createdAt", e.createdAt).put("updatedAt", e.updatedAt)
            override fun fromJson(o: JSONObject) = ProfileEntity(
                id = 1, name = o.getString("name"), dobEpochDay = o.longOrNull("dobEpochDay"),
                gender = o.stringOrNull("gender"), heightCm = o.floatOrNull("heightCm"),
                currentWeightKg = o.floatOrNull("currentWeightKg"), targetWeightKg = o.floatOrNull("targetWeightKg"),
                activityLevel = o.text("activityLevel"), fitnessExperience = o.text("fitnessExperience"),
                dietPreference = o.text("dietPreference"), restrictions = o.text("restrictions"),
                workoutLimitations = o.text("workoutLimitations"), lifestyleGoals = o.text("lifestyleGoals"),
                notes = o.text("notes"), bedtimeMinutes = o.intOrNull("bedtimeMinutes"),
                wakeMinutes = o.intOrNull("wakeMinutes"), waterTargetMl = o.intOrNull("waterTargetMl"),
                pregnantOrBreastfeeding = o.optBoolean("pregnantOrBreastfeeding", false),
                hasHealthCondition = o.optBoolean("hasHealthCondition", false),
                createdAt = o.optLong("createdAt", 0L), updatedAt = o.optLong("updatedAt", 0L)
            )
        },
        object : Codec<WeightEntryEntity>("weight_entries") {
            override suspend fun all() = db.weightDao().all()
            override fun key(e: WeightEntryEntity) = e.id
            override suspend fun insert(e: WeightEntryEntity) = db.weightDao().upsert(e)
            override fun toJson(e: WeightEntryEntity) = JSONObject()
                .put("id", e.id).put("epochDay", e.epochDay).put("weightKg", e.weightKg.toDouble())
                .put("note", e.note).put("createdAt", e.createdAt)
            override fun fromJson(o: JSONObject) = WeightEntryEntity(
                o.getString("id"), o.getLong("epochDay"), o.getDouble("weightKg").toFloat(), o.text("note"), o.getLong("createdAt")
            )
        },
        object : Codec<FoodEntryEntity>("food_entries") {
            override suspend fun all() = db.foodDao().all()
            override fun key(e: FoodEntryEntity) = e.id
            override suspend fun insert(e: FoodEntryEntity) = db.foodDao().upsert(e)
            override fun toJson(e: FoodEntryEntity) = JSONObject()
                .put("id", e.id).put("epochDay", e.epochDay).put("meal", e.meal).put("name", e.name)
                .put("servings", e.servings).put("kcal", e.kcal).put("proteinG", e.proteinG)
                .put("carbsG", e.carbsG).put("fatG", e.fatG).put("createdAt", e.createdAt)
            override fun fromJson(o: JSONObject) = FoodEntryEntity(
                o.getString("id"), o.getLong("epochDay"), o.text("meal"), o.text("name"), o.getDouble("servings"),
                o.getInt("kcal"), o.getDouble("proteinG"), o.getDouble("carbsG"), o.getDouble("fatG"), o.getLong("createdAt")
            )
        },
        object : Codec<WorkoutEntryEntity>("workout_entries") {
            override suspend fun all() = db.workoutDao().all()
            override fun key(e: WorkoutEntryEntity) = e.id
            override suspend fun insert(e: WorkoutEntryEntity) = db.workoutDao().upsert(e)
            override fun toJson(e: WorkoutEntryEntity) = JSONObject()
                .put("id", e.id).put("epochDay", e.epochDay).put("type", e.type).put("title", e.title)
                .put("durationMin", e.durationMin).put("intensity", e.intensity).put("kcalEstimate", e.kcalEstimate)
                .put("note", e.note).put("createdAt", e.createdAt)
            override fun fromJson(o: JSONObject) = WorkoutEntryEntity(
                o.getString("id"), o.getLong("epochDay"), o.text("type"), o.text("title"), o.getInt("durationMin"),
                o.text("intensity"), o.getInt("kcalEstimate"), o.text("note"), o.getLong("createdAt")
            )
        },
        object : Codec<WaterEntryEntity>("water_entries") {
            override suspend fun all() = db.waterDao().all()
            override fun key(e: WaterEntryEntity) = e.id
            override suspend fun insert(e: WaterEntryEntity) = db.waterDao().upsert(e)
            override fun toJson(e: WaterEntryEntity) = JSONObject()
                .put("id", e.id).put("epochDay", e.epochDay).put("amountMl", e.amountMl).put("createdAt", e.createdAt)
            override fun fromJson(o: JSONObject) = WaterEntryEntity(
                o.getString("id"), o.getLong("epochDay"), o.getInt("amountMl"), o.getLong("createdAt")
            )
        },
        object : Codec<SleepEntryEntity>("sleep_entries") {
            override suspend fun all() = db.sleepDao().all()
            override fun key(e: SleepEntryEntity) = e.id
            override fun isValid(e: SleepEntryEntity) = minuteOk(e.bedMinutes) && minuteOk(e.wakeMinutes)
            override suspend fun insert(e: SleepEntryEntity) = db.sleepDao().upsert(e)
            override fun toJson(e: SleepEntryEntity) = JSONObject()
                .put("id", e.id).put("epochDay", e.epochDay).put("bedMinutes", e.bedMinutes)
                .put("wakeMinutes", e.wakeMinutes).put("durationMin", e.durationMin).put("quality", e.quality)
                .put("note", e.note).put("createdAt", e.createdAt)
            override fun fromJson(o: JSONObject) = SleepEntryEntity(
                o.getString("id"), o.getLong("epochDay"), o.getInt("bedMinutes"), o.getInt("wakeMinutes"),
                o.getInt("durationMin"), o.getInt("quality"), o.text("note"), o.getLong("createdAt")
            )
        },
        object : Codec<TimetableBlockEntity>("timetable_blocks") {
            override suspend fun all() = db.timetableDao().all()
            override fun key(e: TimetableBlockEntity) = e.id
            override fun isValid(e: TimetableBlockEntity) =
                e.dayOfWeek in 1..7 && e.startMinutes in 0..1439 && e.endMinutes in 1..1440 && e.endMinutes > e.startMinutes
            override suspend fun insert(e: TimetableBlockEntity) = db.timetableDao().upsert(e)
            override fun toJson(e: TimetableBlockEntity) = JSONObject()
                .put("id", e.id).put("dayOfWeek", e.dayOfWeek).put("startMinutes", e.startMinutes)
                .put("endMinutes", e.endMinutes).put("title", e.title).put("note", e.note).put("createdAt", e.createdAt)
            override fun fromJson(o: JSONObject) = TimetableBlockEntity(
                o.getString("id"), o.getInt("dayOfWeek"), o.getInt("startMinutes"), o.getInt("endMinutes"),
                o.text("title"), o.text("note"), o.getLong("createdAt")
            )
        },
        object : Codec<CalendarEventEntity>("calendar_events") {
            override suspend fun all() = db.calendarEventDao().all()
            override fun key(e: CalendarEventEntity) = e.id
            override fun isValid(e: CalendarEventEntity) =
                (e.startMinutes == null || minuteOk(e.startMinutes)) && (e.endMinutes == null || minuteOk(e.endMinutes))
            override suspend fun insert(e: CalendarEventEntity) = db.calendarEventDao().upsert(e)
            override fun toJson(e: CalendarEventEntity) = JSONObject()
                .put("id", e.id).put("epochDay", e.epochDay).put("startMinutes", nullable(e.startMinutes))
                .put("endMinutes", nullable(e.endMinutes)).put("title", e.title).put("note", e.note)
                .put("notify", e.notify).put("createdAt", e.createdAt)
            override fun fromJson(o: JSONObject) = CalendarEventEntity(
                o.getString("id"), o.getLong("epochDay"), o.intOrNull("startMinutes"), o.intOrNull("endMinutes"),
                o.text("title"), o.text("note"), o.optBoolean("notify", false), o.getLong("createdAt")
            )
        },
        object : Codec<ReminderEntity>("reminders") {
            override suspend fun all() = db.reminderDao().all()
            override fun key(e: ReminderEntity) = e.id
            override fun isValid(e: ReminderEntity) =
                minuteOk(e.timeMinutes) && (e.endMinutes == null || minuteOk(e.endMinutes)) && e.intervalMinutes >= 0
            override suspend fun insert(e: ReminderEntity) = db.reminderDao().upsert(e)
            override fun toJson(e: ReminderEntity) = JSONObject()
                .put("id", e.id).put("title", e.title).put("message", e.message).put("kind", e.kind)
                .put("timeMinutes", e.timeMinutes).put("daysMask", e.daysMask).put("onceEpochDay", nullable(e.onceEpochDay))
                .put("intervalMinutes", e.intervalMinutes).put("endMinutes", nullable(e.endMinutes))
                .put("enabled", e.enabled).put("createdAt", e.createdAt)
            override fun fromJson(o: JSONObject) = ReminderEntity(
                o.getString("id"), o.text("title"), o.text("message"), o.text("kind"), o.getInt("timeMinutes"),
                o.getInt("daysMask"), o.longOrNull("onceEpochDay"), o.optInt("intervalMinutes", 0),
                o.intOrNull("endMinutes"), o.optBoolean("enabled", true), o.getLong("createdAt")
            )
        },
        object : Codec<ChecklistItemEntity>("checklist_items") {
            override suspend fun all() = db.checklistDao().allItems()
            override fun key(e: ChecklistItemEntity) = e.id
            override suspend fun insert(e: ChecklistItemEntity) = db.checklistDao().upsertItem(e)
            override fun toJson(e: ChecklistItemEntity) = JSONObject()
                .put("id", e.id).put("listName", e.listName).put("title", e.title).put("daily", e.daily)
                .put("sortOrder", e.sortOrder).put("createdAt", e.createdAt)
            override fun fromJson(o: JSONObject) = ChecklistItemEntity(
                o.getString("id"), o.text("listName"), o.text("title"), o.optBoolean("daily", true),
                o.optInt("sortOrder", 0), o.getLong("createdAt")
            )
        },
        object : Codec<ChecklistCheckEntity>("checklist_checks") {
            override suspend fun all() = db.checklistDao().allChecks()
            override fun key(e: ChecklistCheckEntity) = "${e.itemId}:${e.epochDay}"
            override fun deleteSql(key: String): Pair<String, Array<Any>> {
                val item = key.substringBeforeLast(':')
                val day = key.substringAfterLast(':').toLongOrNull() ?: -1L
                return "DELETE FROM `checklist_checks` WHERE `itemId` = ? AND `epochDay` = ?" to arrayOf<Any>(item, day)
            }
            override suspend fun insert(e: ChecklistCheckEntity) = db.checklistDao().upsertCheck(e)
            override fun toJson(e: ChecklistCheckEntity) = JSONObject()
                .put("itemId", e.itemId).put("epochDay", e.epochDay).put("checkedAt", e.checkedAt)
            override fun fromJson(o: JSONObject) = ChecklistCheckEntity(
                o.getString("itemId"), o.getLong("epochDay"), o.getLong("checkedAt")
            )
        },
        object : Codec<SavedThemeEntity>("saved_themes") {
            override suspend fun all() = db.savedThemeDao().all()
            override fun key(e: SavedThemeEntity) = e.id
            override fun isValid(e: SavedThemeEntity) = e.name.isNotBlank() && ThemeCodec.decode(e.spec) != null
            override suspend fun insert(e: SavedThemeEntity) = db.savedThemeDao().upsert(e)
            override fun toJson(e: SavedThemeEntity) = JSONObject()
                .put("id", e.id).put("name", e.name).put("spec", e.spec)
                .put("createdAt", e.createdAt).put("updatedAt", e.updatedAt)
            override fun fromJson(o: JSONObject) = SavedThemeEntity(
                o.getString("id"), o.text("name"), o.text("spec"), o.optLong("createdAt", 0L), o.optLong("updatedAt", 0L)
            )
        },
        object : Codec<PeriodEntryEntity>("period_entries", isCycle = true) {
            override suspend fun all() = db.cycleDao().allPeriods()
            override fun key(e: PeriodEntryEntity) = e.id
            override suspend fun insert(e: PeriodEntryEntity) = db.cycleDao().upsertPeriod(e)
            override fun toJson(e: PeriodEntryEntity) = JSONObject()
                .put("id", e.id).put("startDay", e.startDay).put("endDay", nullable(e.endDay))
                .put("note", e.note).put("createdAt", e.createdAt)
            override fun fromJson(o: JSONObject) = PeriodEntryEntity(
                o.getString("id"), o.getLong("startDay"), o.longOrNull("endDay"), o.text("note"), o.getLong("createdAt")
            )
        },
        object : Codec<CycleDayLogEntity>("cycle_day_logs", isCycle = true) {
            override suspend fun all() = db.cycleDao().allDayLogs()
            override fun key(e: CycleDayLogEntity) = e.epochDay.toString()
            override fun deleteSql(key: String): Pair<String, Array<Any>> =
                "DELETE FROM `cycle_day_logs` WHERE `epochDay` = ?" to arrayOf<Any>(key.toLongOrNull() ?: -1L)
            override suspend fun insert(e: CycleDayLogEntity) = db.cycleDao().upsertDayLog(e)
            override fun toJson(e: CycleDayLogEntity) = JSONObject()
                .put("epochDay", e.epochDay).put("flow", e.flow).put("symptoms", e.symptoms)
                .put("note", e.note).put("updatedAt", e.updatedAt)
            override fun fromJson(o: JSONObject) = CycleDayLogEntity(
                o.getLong("epochDay"), o.text("flow"), o.text("symptoms"), o.text("note"), o.getLong("updatedAt")
            )
        }
    )
}

/** org.json -> plain map for Firestore (JSONObject.NULL becomes null). */
internal fun jsonToMap(o: JSONObject): Map<String, Any?> {
    val out = LinkedHashMap<String, Any?>()
    val keys = o.keys()
    while (keys.hasNext()) {
        val k = keys.next()
        out[k] = when (val v = o.opt(k)) {
            null, JSONObject.NULL -> null
            is JSONObject -> jsonToMap(v)
            is JSONArray -> (0 until v.length()).map { v.opt(it).takeUnless { x -> x == JSONObject.NULL } }
            else -> v
        }
    }
    return out
}

/** Firestore map -> org.json; fields starting with "_" are sync metadata and are dropped. */
internal fun mapToJson(m: Map<String, Any?>): JSONObject {
    val o = JSONObject()
    for ((k, v) in m) {
        if (k.startsWith("_")) continue
        o.put(k, v ?: JSONObject.NULL)
    }
    return o
}
