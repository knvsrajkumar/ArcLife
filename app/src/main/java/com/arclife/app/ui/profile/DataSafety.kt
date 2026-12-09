package com.arclife.app.ui.profile

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.AlertDialog
import com.arclife.app.ui.design.ArcButton
import com.arclife.app.ui.design.ArcButtonStyle
import com.arclife.app.ui.theme.Arc
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.compose.viewModel
import com.arclife.app.data.backup.BackupManager
import com.arclife.app.data.prefs.SettingsRepository
import com.arclife.app.domain.BackupRules
import com.arclife.app.domain.UninstallRules
import com.arclife.app.ui.AppViewModelProvider
import com.arclife.app.ui.common.InfoCard
import com.arclife.app.ui.common.SmallNote
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import java.time.LocalDate

/** What the uninstall gate knows about the last full export. */
data class ExportStatus(
    val busy: Boolean = false,
    val lastExportAt: Long = 0L,
    /** Size of the exported file when read back; null = missing / not checked. */
    val verifiedBytes: Long? = null,
    val message: String? = null,
    val isError: Boolean = false
)

class DataSafetyViewModel(
    private val backup: BackupManager,
    private val settings: SettingsRepository
) : ViewModel() {
    private val _status = MutableStateFlow(ExportStatus())
    val status: StateFlow<ExportStatus> = _status.asStateFlow()

    init {
        viewModelScope.launch { recheck() }
    }

    /** Re-reads the last exported file so a deleted or empty file never unlocks Uninstall. */
    suspend fun recheck() {
        val s = settings.current()
        val uri = s.lastFullExportUri
        val bytes = if (uri != null && s.lastFullExportAt > 0L) backup.exportedFileSize(Uri.parse(uri)) else null
        _status.value = _status.value.copy(lastExportAt = s.lastFullExportAt, verifiedBytes = bytes)
    }

    /** Full export (everything, including private data) to [uri], then read it back to verify. */
    fun exportTo(uri: Uri, onVerified: () -> Unit) {
        if (_status.value.busy) return
        _status.value = _status.value.copy(busy = true, message = null, isError = false)
        viewModelScope.launch {
            try {
                backup.writeFullBackup(uri)
                val bytes = backup.exportedFileSize(uri)
                if (bytes == null || bytes <= 0L) {
                    _status.value = _status.value.copy(
                        busy = false, isError = true, verifiedBytes = null,
                        message = "The export could not be verified (the file is missing or empty). Please try again."
                    )
                    return@launch
                }
                val now = System.currentTimeMillis()
                settings.recordFullExport(now, uri.toString())
                _status.value = _status.value.copy(
                    busy = false, lastExportAt = now, verifiedBytes = bytes, isError = false,
                    message = "Export saved and checked ($bytes bytes). Keep this file somewhere other than this phone."
                )
                onVerified()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _status.value = _status.value.copy(
                    busy = false, isError = true,
                    message = "Export failed (${e.javaClass.simpleName}). Nothing was deleted."
                )
            }
        }
    }
}

/** Opens Android's own uninstall confirmation for ARC LIFE (falls back to the app's settings page). */
fun launchSystemUninstall(context: Context) {
    val pkg = Uri.parse("package:" + context.packageName)
    try {
        context.startActivity(Intent(Intent.ACTION_DELETE, pkg))
    } catch (e: ActivityNotFoundException) {
        context.startActivity(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, pkg))
    }
}

/** Profile section: "Export my data" and "Uninstall ARC LIFE" (guarded by a recent verified export). */
@Composable
fun DataSafetySection(vm: DataSafetyViewModel = viewModel(factory = AppViewModelProvider.Factory)) {
    val context = LocalContext.current
    val status by vm.status.collectAsStateWithLifecycle()
    var showUninstall by remember { mutableStateOf(false) }
    var uninstallAfterExport by remember { mutableStateOf(false) }
    var now by remember { mutableLongStateOf(System.currentTimeMillis()) }

    // Tick only while an export's 5-minute window is open, so it closes on time.
    val exportAt = status.lastExportAt
    LaunchedEffect(exportAt) {
        now = System.currentTimeMillis()
        while (UninstallRules.secondsLeft(exportAt, System.currentTimeMillis()) > 0) {
            delay(1000)
            now = System.currentTimeMillis()
        }
    }

    val exportLauncher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri: Uri? ->
        if (uri == null) {
            uninstallAfterExport = false
        } else {
            vm.exportTo(uri) {
                if (uninstallAfterExport) {
                    uninstallAfterExport = false
                    showUninstall = false
                    launchSystemUninstall(context)
                }
            }
        }
    }
    val startExport = { exportLauncher.launch(BackupRules.manualFileName(LocalDate.now())) }

    val canUninstall = UninstallRules.canUninstall(
        status.lastExportAt, now, status.verifiedBytes != null, status.verifiedBytes ?: 0L
    )

    InfoCard("Your data") {
        Text("Export a full copy of everything ARC LIFE has stored on this phone.")
        ArcButton(
            if (status.busy) "Exporting…" else "Export my data",
            onClick = { uninstallAfterExport = false; startExport() },
            style = ArcButtonStyle.PRIMARY,
            enabled = !status.busy,
            modifier = Modifier.fillMaxWidth()
        )
        status.message?.let {
            Text(it, color = if (status.isError) Arc.colors.danger else Arc.colors.success, style = MaterialTheme.typography.bodyMedium)
        }
        ArcButton(
            "Uninstall ARC LIFE",
            onClick = { showUninstall = true },
            style = ArcButtonStyle.DANGER,
            modifier = Modifier.fillMaxWidth()
        )
        SmallNote(
            "Uninstalling from the phone's own settings or home screen can't be stopped by any app, " +
                "so export your data first."
        )
    }

    if (showUninstall) {
        LaunchedEffect(Unit) { vm.recheck() }
        val t = Arc.tokens
        AlertDialog(
            onDismissRequest = { showUninstall = false },
            shape = t.shape,
            containerColor = t.colors.surfaceHigh,
            titleContentColor = t.colors.heading,
            textContentColor = t.colors.onBackground,
            title = { Text("Uninstall ARC LIFE?") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("Export your data first. Uninstalling deletes everything on this phone.")
                    if (canUninstall) {
                        val left = UninstallRules.secondsLeft(status.lastExportAt, now)
                        SmallNote("Export checked. Uninstall is available for ${left / 60}:${"%02d".format(left % 60)} more.")
                    } else {
                        SmallNote("Uninstall unlocks for 5 minutes after a full export that was saved and checked.")
                    }
                    ArcButton(
                        "Export my data, then uninstall",
                        onClick = { uninstallAfterExport = true; startExport() },
                        style = ArcButtonStyle.PRIMARY,
                        enabled = !status.busy,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        showUninstall = false
                        launchSystemUninstall(context)
                    },
                    enabled = canUninstall
                ) { Text("Uninstall", color = if (canUninstall) t.colors.danger else t.colors.muted) }
            },
            dismissButton = { TextButton(onClick = { showUninstall = false }) { Text("Cancel", color = t.colors.muted) } }
        )
    }
}
