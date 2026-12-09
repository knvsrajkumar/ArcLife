package com.arclife.app.ui.appearance

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.colorResource
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.arclife.app.R
import com.arclife.app.data.prefs.Branding
import com.arclife.app.domain.BrandingRules
import com.arclife.app.domain.LogoShape
import com.arclife.app.ui.AppViewModelProvider
import com.arclife.app.ui.common.ArcTopBar
import com.arclife.app.ui.common.errorText
import com.arclife.app.ui.design.ArcButton
import com.arclife.app.ui.design.ArcButtonStyle
import com.arclife.app.ui.design.ArcChip
import com.arclife.app.ui.design.ArcScaffold
import com.arclife.app.ui.design.ArcSplash
import com.arclife.app.ui.design.BrandLogo
import com.arclife.app.ui.design.CardTitle
import com.arclife.app.ui.design.GlassCard
import com.arclife.app.ui.design.Hint
import com.arclife.app.ui.design.arcClickable
import com.arclife.app.ui.design.rememberSnackbar
import com.arclife.app.ui.theme.Arc

/** App name, logo (gallery + crop), launcher icon presets and the custom pinned shortcut. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun BrandingScreen(onBack: () -> Unit, vm: BrandingViewModel = viewModel(factory = AppViewModelProvider.Factory)) {
    val current by vm.current.collectAsStateWithLifecycle()
    val branding = current?.branding ?: Branding()
    val snackbar = rememberSnackbar()
    val msg = vm.message
    LaunchedEffect(msg) {
        if (msg != null) {
            snackbar.showSnackbar(msg)
            vm.clearMessage()
        }
    }
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) vm.onImagePicked(uri)
    }
    // Fallback for galleries the photo picker does not show (file managers, some OEM galleries).
    val filePicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) vm.onImagePicked(uri)
    }
    val iconExport = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("image/png")) { uri ->
        if (uri != null) vm.exportIcon(uri)
    }
    var splashPreview by remember { mutableStateOf(false) }

    ArcScaffold(topBar = { ArcTopBar("App name & logo", onBack) }, snackbarHost = snackbar) { padding ->
        LazyColumn(
            contentPadding = PaddingValues(
                start = 16.dp, end = 16.dp,
                top = padding.calculateTopPadding() + 4.dp, bottom = padding.calculateBottomPadding() + 32.dp
            ),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                GlassCard(highlight = true) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        BrandLogo(64.dp, decorative = false)
                        Spacer(Modifier.width(14.dp))
                        Column(Modifier.weight(1f)) {
                            Text(branding.displayName, style = MaterialTheme.typography.headlineSmall)
                            Hint("This is how your header looks.")
                        }
                    }
                    ArcButton("Preview splash screen", { splashPreview = true }, style = ArcButtonStyle.SECONDARY, compact = true)
                }
            }
            item {
                GlassCard {
                    CardTitle("App name")
                    OutlinedTextField(
                        value = vm.name,
                        onValueChange = vm::onName,
                        label = { Text("Name") },
                        isError = vm.nameError != null,
                        supportingText = errorText(vm.nameError),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Hint("Shown in the header, splash screen, notifications and chat. Up to 24 characters.")
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        ArcButton("Save name", vm::saveName, enabled = !vm.busy, compact = true)
                        ArcButton("Use \"${BrandingRules.DEFAULT_NAME}\"", vm::resetName, style = ArcButtonStyle.GHOST, enabled = !vm.busy, compact = true)
                    }
                }
            }
            item {
                GlassCard {
                    CardTitle("Logo")
                    Hint("PNG, JPG or WebP from your gallery or files. You preview and crop it before it is saved (512 px, so it stays small). It is stored only inside ARC LIFE on this phone.")
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        ArcButton(
                            if (branding.hasLogo) "Change logo" else "Choose logo from gallery",
                            { picker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) },
                            enabled = !vm.busy, compact = true
                        )
                        ArcButton(
                            "Choose from files",
                            { filePicker.launch(arrayOf("image/png", "image/jpeg", "image/webp")) },
                            style = ArcButtonStyle.SECONDARY, enabled = !vm.busy, compact = true
                        )
                        if (branding.hasLogo) ArcButton("Remove logo", vm::removeLogo, style = ArcButtonStyle.GHOST, enabled = !vm.busy, compact = true)
                    }
                    if (branding.hasLogo) {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            LogoShape.entries.forEach { s -> ArcChip(s.label, selected = branding.logoShape == s, onClick = { vm.setShape(s) }) }
                        }
                    }
                }
            }
            item {
                GlassCard {
                    CardTitle("Installed app name and icon")
                    Hint(
                        "Android sets the installed app's own icon and name when it is installed. To change them, use the " +
                            "shortcut below, or set them in the repo's branding folder (branding/icon.png and branding/app_name.txt) and rebuild. " +
                            "\"Save icon for rebuild\" exports your cropped logo as icon.png for that folder."
                    )
                    ArcButton("Save icon for rebuild (icon.png)", { iconExport.launch("icon.png") }, style = ArcButtonStyle.SECONDARY, enabled = branding.hasLogo && !vm.busy, compact = true)
                    if (!branding.hasLogo) Hint("Choose a logo above first.")
                }
            }
            item {
                GlassCard {
                    CardTitle("Custom home-screen shortcut")
                    Hint(
                        "Want your own name and logo on the home screen? Add a shortcut. Your launcher asks you to confirm. " +
                            "The app drawer keeps the launcher name chosen above; this shortcut uses \"${branding.displayName}\"" +
                            (if (branding.hasLogo) " and your logo." else " and the app icon.") +
                            " Renaming the app later updates the shortcut too."
                    )
                    ArcButton("Add to home screen", vm::pinShortcut, enabled = vm.canPin && !vm.busy)
                    if (!vm.canPin) Hint("Your launcher doesn't support shortcuts added by apps.")
                    Hint(
                        "Want only your shortcut on the home screen? Long-press the original icon and choose " +
                            "\"Remove\" (not \"Uninstall\"). The app stays in the app drawer and your data is kept."
                    )
                }
            }
        }
    }

    vm.cropSource?.let { src ->
        LogoCropDialog(
            source = src, shape = vm.cropShape, busy = vm.busy,
            onShape = { vm.cropShape = it },
            onSave = vm::saveCrop,
            onCancel = vm::cancelCrop
        )
    }
    if (splashPreview) {
        Dialog(onDismissRequest = { splashPreview = false }, properties = DialogProperties(usePlatformDefaultWidth = false)) {
            Box(Modifier.fillMaxSize().background(Arc.colors.background)) {
                ArcSplash(onFinished = { splashPreview = false }, minMillis = 2600)
            }
        }
    }
}

