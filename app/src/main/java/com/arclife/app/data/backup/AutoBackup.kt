package com.arclife.app.data.backup

import android.content.Context
import android.net.Uri
import android.provider.DocumentsContract
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.ExistingWorkPolicy
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.arclife.app.ArcLifeApp
import com.arclife.app.domain.BackupRules
import com.arclife.app.domain.Gender
import com.arclife.app.domain.WomensHealthRules
import kotlinx.coroutines.CancellationException
import java.time.LocalDate
import java.util.concurrent.TimeUnit

/** Schedules the automatic backup and writes backup files into the user's chosen folder. */
object AutoBackup {
    private const val PERIODIC = "arclife-auto-backup"
    private const val NOW = "arclife-auto-backup-now"

    fun schedule(context: Context, enabled: Boolean, weekly: Boolean) {
        val wm = WorkManager.getInstance(context)
        if (!enabled) {
            wm.cancelUniqueWork(PERIODIC)
            return
        }
        val request = PeriodicWorkRequestBuilder<AutoBackupWorker>(if (weekly) 7L else 1L, TimeUnit.DAYS).build()
        wm.enqueueUniquePeriodicWork(PERIODIC, ExistingPeriodicWorkPolicy.UPDATE, request)
    }

    fun runNow(context: Context) {
        WorkManager.getInstance(context)
            .enqueueUniqueWork(NOW, ExistingWorkPolicy.REPLACE, OneTimeWorkRequestBuilder<AutoBackupWorker>().build())
    }

    /** Writes [json] into the folder [treeUri] and removes old automatic backups. */
    fun writeToFolder(context: Context, treeUri: Uri, json: String) {
        val resolver = context.contentResolver
        val treeId = DocumentsContract.getTreeDocumentId(treeUri)
        val parent = DocumentsContract.buildDocumentUriUsingTree(treeUri, treeId)
        val name = BackupRules.autoFileName(LocalDate.now())

        val existing = listChildren(context, treeUri)
        val target = existing[name]
            ?: DocumentsContract.createDocument(resolver, parent, "application/json", name)
            ?: throw BackupException("Could not create a file in the backup folder.")
        val out = resolver.openOutputStream(target, "wt") ?: throw BackupException("Could not write to the backup folder.")
        out.use { it.write(json.toByteArray(Charsets.UTF_8)) }

        val all = listChildren(context, treeUri)
        BackupRules.autoBackupsToDelete(all.keys.toList()).forEach { old ->
            all[old]?.let {
                try {
                    DocumentsContract.deleteDocument(resolver, it)
                } catch (e: Exception) {
                    // Not fatal: an old copy just stays in the folder.
                }
            }
        }
    }

    /** Display name -> document URI for files directly inside the folder. */
    private fun listChildren(context: Context, treeUri: Uri): Map<String, Uri> {
        val treeId = DocumentsContract.getTreeDocumentId(treeUri)
        val childrenUri = DocumentsContract.buildChildDocumentsUriUsingTree(treeUri, treeId)
        val result = HashMap<String, Uri>()
        context.contentResolver.query(
            childrenUri,
            arrayOf(DocumentsContract.Document.COLUMN_DOCUMENT_ID, DocumentsContract.Document.COLUMN_DISPLAY_NAME),
            null, null, null
        )?.use { c ->
            while (c.moveToNext()) {
                val id = c.getString(0) ?: continue
                val name = c.getString(1) ?: continue
                result[name] = DocumentsContract.buildDocumentUriUsingTree(treeUri, id)
            }
        }
        return result
    }
}

class AutoBackupWorker(appContext: Context, params: WorkerParameters) : CoroutineWorker(appContext, params) {
    override suspend fun doWork(): Result {
        val app = applicationContext as ArcLifeApp
        val settingsRepo = app.container.settingsRepository
        val s = settingsRepo.current()
        val uriString = s.autoBackupUri
        if (!s.autoBackupEnabled || uriString == null) return Result.success()
        return try {
            val gender = Gender.from(app.container.profileRepository.getProfile()?.gender)
            val includeCycle = s.autoBackupIncludeCycle && WomensHealthRules.isAvailable(gender)
            val json = app.container.backupManager.exportJson(includeCycle)
            AutoBackup.writeToFolder(applicationContext, Uri.parse(uriString), json)
            settingsRepo.recordAutoBackup(System.currentTimeMillis(), null)
            Result.success()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            val msg = when (e) {
                is BackupException -> e.message ?: "Backup failed"
                is SecurityException -> "ARC LIFE no longer has access to the backup folder. Choose it again."
                else -> "Backup failed (${e.javaClass.simpleName})"
            }
            settingsRepo.recordAutoBackup(System.currentTimeMillis(), msg)
            if (runAttemptCount < 2) Result.retry() else Result.failure()
        }
    }
}
