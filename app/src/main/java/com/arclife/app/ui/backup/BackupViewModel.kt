package com.arclife.app.ui.backup

import android.app.Application
import android.content.Intent
import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.arclife.app.data.backup.AutoBackup
import com.arclife.app.data.backup.BackupException
import com.arclife.app.data.backup.BackupManager
import com.arclife.app.data.backup.ParsedBackup
import com.arclife.app.data.db.ProfileEntity
import com.arclife.app.data.prefs.AppSettings
import com.arclife.app.data.repo.ProfileRepository
import com.arclife.app.data.prefs.SettingsRepository
import com.arclife.app.domain.RestoreMode
import com.arclife.app.ui.common.womensHealthAvailable
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class BackupUiState(
    val busy: Boolean = false,
    val message: String? = null,
    val isError: Boolean = false,
    /** A file that has been read and is waiting for the user to choose how to restore. */
    val pending: ParsedBackup? = null,
    val hasSafetyCopy: Boolean = false
)

class BackupViewModel(
    private val app: Application,
    private val backup: BackupManager,
    private val settingsRepo: SettingsRepository,
    profileRepo: ProfileRepository
) : ViewModel() {
    /** Cycle-data options are offered only to Female profiles. */
    val profile: StateFlow<ProfileEntity?> =
        profileRepo.profile.stateIn(viewModelScope, SharingStarted.Eagerly, null)

    private val _state = MutableStateFlow(BackupUiState(hasSafetyCopy = backup.hasSafetyCopy()))
    val state: StateFlow<BackupUiState> = _state.asStateFlow()

    val settings: StateFlow<AppSettings?> =
        settingsRepo.settings.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    private fun launchTask(block: suspend () -> String) {
        if (_state.value.busy) return
        _state.value = _state.value.copy(busy = true, message = null, isError = false)
        viewModelScope.launch {
            try {
                val msg = block()
                _state.value = _state.value.copy(busy = false, message = msg, isError = false)
            } catch (e: BackupException) {
                _state.value = _state.value.copy(busy = false, message = e.message, isError = true, pending = null)
            } catch (e: Exception) {
                _state.value = _state.value.copy(
                    busy = false, isError = true, pending = null,
                    message = "Something went wrong (${e.javaClass.simpleName}). Your data was not changed."
                )
            }
        }
    }

    fun exportTo(uri: Uri, includeCycle: Boolean) = launchTask {
        backup.writeBackup(uri, includeCycle && womensHealthAvailable(profile.value))
        "Backup saved. Keep a copy somewhere other than this phone (e.g. your computer or cloud drive)."
    }

    fun exportCsv(uri: Uri) = launchTask {
        backup.writeCsv(uri)
        "Daily summary exported. Open it in any spreadsheet app."
    }

    fun readFile(uri: Uri) = launchTask {
        val parsed = backup.readBackup(uri)
        _state.value = _state.value.copy(pending = parsed)
        "Backup file read. Choose how to restore it."
    }

    fun readSafetyCopy() = launchTask {
        val parsed = backup.readSafetyCopy()
        _state.value = _state.value.copy(pending = parsed)
        "This is the copy saved automatically before your last restore."
    }

    fun restorePending(mode: RestoreMode) = launchTask {
        val p = _state.value.pending ?: throw BackupException("Choose a backup file first.")
        val result = backup.restore(p, mode)
        _state.value = _state.value.copy(pending = null, hasSafetyCopy = backup.hasSafetyCopy())
        buildString {
            append("Restore complete: ${result.inserted} record(s) added")
            if (result.skipped > 0) append(", ${result.skipped} already present")
            append(".")
            if (result.safetyCopySaved) append(" Your previous data was saved, so you can undo this from this screen.")
            if (result.appearanceRestored) append(" Your theme, text style, app name and logo were restored too.")
        }
    }

    fun cancelPending() {
        _state.value = _state.value.copy(pending = null, message = null)
    }

    fun dismissMessage() {
        _state.value = _state.value.copy(message = null)
    }

    // ---- Automatic backup ----

    fun chooseAutoFolder(uri: Uri) {
        try {
            app.contentResolver.takePersistableUriPermission(
                uri, Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION
            )
        } catch (e: SecurityException) {
            _state.value = _state.value.copy(message = "ARC LIFE could not keep access to that folder. Try another one.", isError = true)
            return
        }
        val s = settings.value ?: AppSettings()
        updateAuto(true, uri.toString(), s.autoBackupWeekly, s.autoBackupIncludeCycle, runNow = true)
        _state.value = _state.value.copy(message = "Automatic backup is on. A first backup is being written now.", isError = false)
    }

    fun setAutoEnabled(enabled: Boolean) {
        val s = settings.value ?: return
        updateAuto(enabled && s.autoBackupUri != null, s.autoBackupUri, s.autoBackupWeekly, s.autoBackupIncludeCycle)
    }

    fun setAutoWeekly(weekly: Boolean) {
        val s = settings.value ?: return
        updateAuto(s.autoBackupEnabled, s.autoBackupUri, weekly, s.autoBackupIncludeCycle)
    }

    fun setAutoIncludeCycle(include: Boolean) {
        val s = settings.value ?: return
        updateAuto(s.autoBackupEnabled, s.autoBackupUri, s.autoBackupWeekly, include)
    }

    fun backupNow() {
        AutoBackup.runNow(app)
        _state.value = _state.value.copy(message = "Backing up in the background…", isError = false)
    }

    private fun updateAuto(enabled: Boolean, uri: String?, weekly: Boolean, includeCycle: Boolean, runNow: Boolean = false) {
        viewModelScope.launch {
            settingsRepo.setAutoBackup(enabled, uri, weekly, includeCycle)
            AutoBackup.schedule(app, enabled, weekly)
            // Only after the settings are saved, so the worker sees the new folder.
            if (runNow) AutoBackup.runNow(app)
        }
    }
}
