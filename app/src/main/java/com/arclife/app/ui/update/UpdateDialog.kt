package com.arclife.app.ui.update

import android.content.ActivityNotFoundException
import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.arclife.app.BuildConfig
import com.arclife.app.domain.UpdateManifest
import com.arclife.app.ui.design.Hint
import com.arclife.app.ui.theme.Arc

/**
 * "Update available" popup. Download opens the APK link (this app's own GitHub
 * Release) in the browser; Android then asks before installing it.
 */
@Composable
fun UpdateDialog(manifest: UpdateManifest, required: Boolean, onLater: () -> Unit, onSkip: (() -> Unit)?) {
    val context = LocalContext.current
    val t = Arc.tokens
    val c = t.colors
    AlertDialog(
        onDismissRequest = onLater,
        shape = t.shape,
        containerColor = c.surfaceHigh,
        titleContentColor = c.heading,
        textContentColor = c.onBackground,
        title = { Text(if (required) "Update needed" else "Update available") },
        text = {
            Column(
                Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    "ARC LIFE ${manifest.versionName} is available. You have ${BuildConfig.VERSION_NAME}.",
                    style = MaterialTheme.typography.bodyLarge
                )
                if (required) {
                    Text(
                        "This version is too old to keep working reliably with new data formats. Please update.",
                        color = c.warning
                    )
                }
                if (manifest.notes.isNotBlank()) {
                    Column(
                        Modifier
                            .fillMaxWidth()
                            .clip(t.shapeSmall)
                            .background(t.glassFill)
                            .padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Text("What's new", style = MaterialTheme.typography.titleSmall, color = c.primary)
                        Text(manifest.notes, style = MaterialTheme.typography.bodySmall)
                    }
                }
                Hint(
                    "Your data stays on the phone when you install the update over this version. " +
                        "Make a backup first to be safe."
                )
                if (manifest.sha256.isNotBlank()) {
                    Text("SHA-256: ${manifest.sha256}", style = MaterialTheme.typography.labelSmall, color = c.muted)
                }
            }
        },
        confirmButton = {
            TextButton(onClick = {
                try {
                    context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(manifest.apkUrl)))
                } catch (e: ActivityNotFoundException) {
                    // No browser installed; nothing else we can do.
                }
                onLater()
            }) { Text("Download", color = c.primary) }
        },
        dismissButton = {
            Column {
                if (onSkip != null && !required) TextButton(onClick = onSkip) { Text("Skip this version", color = c.muted) }
                TextButton(onClick = onLater) { Text("Later", color = c.muted) }
            }
        }
    )
}
