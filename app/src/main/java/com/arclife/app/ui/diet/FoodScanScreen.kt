package com.arclife.app.ui.diet

import android.Manifest
import android.content.pm.PackageManager
import android.util.Size
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.camera.core.CameraSelector
import androidx.camera.core.ImageCapture
import androidx.camera.core.ImageCaptureException
import androidx.camera.core.ImageProxy
import androidx.camera.core.Preview
import androidx.camera.core.resolutionselector.ResolutionSelector
import androidx.camera.core.resolutionselector.ResolutionStrategy
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.lifecycle.viewmodel.compose.viewModel
import com.arclife.app.domain.Macros
import com.arclife.app.domain.MealType
import com.arclife.app.domain.PortionScaler
import com.arclife.app.domain.PortionUnit
import com.arclife.app.domain.ScanConfidence
import com.arclife.app.ui.AppViewModelProvider
import com.arclife.app.ui.common.ArcTopBar
import com.arclife.app.ui.common.ChoiceDropdown
import com.arclife.app.ui.common.NumberInput
import com.arclife.app.ui.common.SmallNote
import com.arclife.app.ui.common.TextInput
import com.arclife.app.ui.common.parseDecimal
import com.arclife.app.ui.common.parseInt
import com.arclife.app.ui.design.ArcButton
import com.arclife.app.ui.design.ArcButtonStyle
import com.arclife.app.ui.design.ArcChip
import com.arclife.app.ui.design.ArcScaffold
import com.arclife.app.ui.design.CardTitle
import com.arclife.app.ui.design.GlassCard
import com.arclife.app.ui.design.Hint
import com.arclife.app.ui.design.arcClickable
import com.arclife.app.ui.theme.Arc

/**
 * In-app food scanner: CameraX preview, Photo Picker, analysis and an editable result.
 * Nothing here opens a browser, a web view or another camera app.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun FoodScanScreen(
    day: Long,
    onClose: () -> Unit,
    onManual: () -> Unit,
    vm: FoodScanViewModel = viewModel(factory = AppViewModelProvider.Factory)
) {
    val context = LocalContext.current
    BackHandler { if (vm.ui is ScanUi.Camera) onClose() else vm.retake() }
    DisposableEffect(Unit) { onDispose { vm.retake() } }
    var hasCamera by remember {
        mutableStateOf(ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED)
    }
    val permission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        hasCamera = granted
        if (!granted) vm.fail("Camera permission was not given. You can pick a photo from the gallery instead, or allow the camera in Android settings.")
    }
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) vm.onPicked(uri)
    }
    val pickPhoto = { picker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) }

    ArcScaffold(topBar = { ArcTopBar("Scan food", onClose) }) { padding ->
        Column(
            Modifier.padding(padding).verticalScroll(rememberScrollState()).padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            when (val s = vm.ui) {
                is ScanUi.Camera -> {
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        ScanMode.entries.forEach { m -> ArcChip(m.label, vm.mode == m, { vm.selectMode(m) }) }
                    }
                    Hint(vm.mode.hint)
                    if (vm.mode == ScanMode.MEAL && !vm.hasGroqKey) {
                        GlassCard {
                            Text("ARC AI needs sign-in", style = MaterialTheme.typography.titleSmall, color = Arc.colors.heading)
                            SmallNote("Meal photos use ARC AI, which needs you to be signed in. Barcodes and labels work without it.")
                            ArcButton("Enter by hand / offline food list", onManual, style = ArcButtonStyle.SECONDARY, compact = true)
                        }
                    }
                    if (hasCamera) {
                        CameraCapture(
                            onCaptured = vm::onCaptured,
                            onError = vm::fail
                        )
                    } else {
                        GlassCard {
                            CardTitle("Camera")
                            Text("ARC LIFE needs the camera to take the photo inside the app. Nothing is recorded or kept.")
                            ArcButton("Allow camera", { permission.launch(Manifest.permission.CAMERA) })
                        }
                    }
                    ArcButton("Pick from gallery", pickPhoto, style = ArcButtonStyle.SECONDARY, modifier = Modifier.fillMaxWidth())
                }

                is ScanUi.Analysing -> {
                    PhotoThumb(vm)
                    GlassCard {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                            CircularProgressIndicator(color = Arc.colors.primary, modifier = Modifier.size(32.dp))
                            Text(s.text, style = MaterialTheme.typography.titleMedium, color = Arc.colors.heading)
                        }
                    }
                    ArcButton("Cancel", vm::retake, style = ArcButtonStyle.GHOST)
                }

                is ScanUi.Meal -> MealResult(s, vm, day, onClose)

                is ScanUi.Label -> LabelResult(s, vm, day, onClose)

                is ScanUi.Problem -> {
                    PhotoThumb(vm)
                    GlassCard(highlight = true) {
                        CardTitle("Couldn't finish the scan")
                        Text(s.message, color = Arc.colors.onBackground)
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            ArcButton("Retake", vm::retake, icon = Icons.Default.Refresh, compact = true)
                            ArcButton("Enter by hand", onManual, style = ArcButtonStyle.SECONDARY, compact = true)
                            ArcButton("Offline food list", onManual, style = ArcButtonStyle.SECONDARY, compact = true)
                        }
                    }
                }
            }
            Spacer(Modifier.height(32.dp))
        }
    }
}

@Composable
private fun PhotoThumb(vm: FoodScanViewModel) {
    val bmp = vm.photo ?: return
    val img = remember(bmp) { if (bmp.isRecycled) null else bmp.asImageBitmap() } ?: return
    Image(
        img, contentDescription = "Your photo",
        contentScale = ContentScale.Crop,
        modifier = Modifier.fillMaxWidth().height(180.dp).clip(Arc.tokens.shape)
    )
}

@Composable
private fun CameraCapture(onCaptured: (ImageProxy) -> Unit, onError: (String) -> Unit) {
    val context = LocalContext.current
    val owner = LocalLifecycleOwner.current
    val previewView = remember { PreviewView(context).apply { scaleType = PreviewView.ScaleType.FILL_CENTER } }
    val capture = remember {
        ImageCapture.Builder()
            .setCaptureMode(ImageCapture.CAPTURE_MODE_MINIMIZE_LATENCY)
            .setResolutionSelector(
                ResolutionSelector.Builder()
                    .setResolutionStrategy(
                        ResolutionStrategy(Size(1920, 1440), ResolutionStrategy.FALLBACK_RULE_CLOSEST_LOWER_THEN_HIGHER)
                    )
                    .build()
            )
            .build()
    }
    var busy by remember { mutableStateOf(false) }
    DisposableEffect(owner) {
        val future = ProcessCameraProvider.getInstance(context)
        var provider: ProcessCameraProvider? = null
        future.addListener({
            try {
                val p = future.get()
                provider = p
                val preview = Preview.Builder().build().also { it.setSurfaceProvider(previewView.surfaceProvider) }
                p.unbindAll()
                p.bindToLifecycle(owner, CameraSelector.DEFAULT_BACK_CAMERA, preview, capture)
            } catch (e: Exception) {
                onError("The camera could not start (${e.javaClass.simpleName}). Pick a photo from the gallery instead.")
            }
        }, ContextCompat.getMainExecutor(context))
        onDispose {
            try {
                provider?.unbindAll()
            } catch (e: Exception) {
                // already released
            }
        }
    }
    Box(
        Modifier.fillMaxWidth().aspectRatio(3f / 4f).clip(Arc.tokens.shape).border(1.dp, Arc.colors.outline, Arc.tokens.shape)
    ) {
        AndroidView(factory = { previewView }, modifier = Modifier.matchParentSize())
        Box(
            Modifier
                .align(Alignment.BottomCenter)
                .padding(bottom = 20.dp)
                .size(76.dp)
                .border(4.dp, Arc.colors.onPrimary, CircleShape)
                .padding(6.dp)
                .clip(CircleShape)
                .background(Arc.tokens.primaryGradient)
                .semantics { contentDescription = "Take photo" }
                .arcClickable(onClick = {
                    if (!busy) {
                        busy = true
                        capture.takePicture(
                            ContextCompat.getMainExecutor(context),
                            object : ImageCapture.OnImageCapturedCallback() {
                                override fun onCaptureSuccess(image: ImageProxy) {
                                    busy = false
                                    onCaptured(image)
                                }

                                override fun onError(exception: ImageCaptureException) {
                                    busy = false
                                    onError.invoke("The photo could not be taken (camera error ${exception.imageCaptureError}). Try again or pick from the gallery.")
                                }
                            }
                        )
                    }
                }, corner = 38.dp, onClickLabel = "Take photo")
        )
    }
}

private fun fmt(d: Double): String = if (d % 1.0 == 0.0) d.toInt().toString() else "%.1f".format(d)

@Composable
private fun confidenceColor(c: ScanConfidence) = when (c) {
    ScanConfidence.HIGH -> Arc.colors.success
    ScanConfidence.MEDIUM -> Arc.colors.warning
    ScanConfidence.LOW -> Arc.colors.danger
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun MealResult(s: ScanUi.Meal, vm: FoodScanViewModel, day: Long, onClose: () -> Unit) {
    val names = remember(s) { s.items.map { mutableStateOf(it.name) } }
    val amounts = remember(s) { s.items.map { mutableStateOf(fmt(it.amount)) } }
    val included = remember(s) { s.items.map { mutableStateOf(true) } }
    var meal by remember { mutableStateOf(defaultMeal()) }
    var error by remember { mutableStateOf<String?>(null) }
    val c = Arc.colors

    PhotoThumb(vm)
    s.note?.let { Hint(it) }
    s.items.forEachIndexed { i, item ->
        val amount = parseDecimal(amounts[i].value)
        val m = if (PortionScaler.isValidAmount(amount)) PortionScaler.scale(item.macros, item.amount, amount!!) else item.macros
        GlassCard {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Checkbox(
                    checked = included[i].value, onCheckedChange = { included[i].value = it },
                    colors = CheckboxDefaults.colors(checkedColor = c.primary)
                )
                Text("Estimate", style = MaterialTheme.typography.labelMedium, color = c.muted, modifier = Modifier.weight(1f))
                Text(
                    item.confidence.label + " · " + item.source, style = MaterialTheme.typography.labelMedium, color = confidenceColor(item.confidence),
                    modifier = Modifier.background(confidenceColor(item.confidence).copy(alpha = 0.14f), CircleShape).padding(horizontal = 10.dp, vertical = 4.dp)
                )
            }
            TextInput("Food name", names[i].value, { names[i].value = it })
            NumberInput(
                "${item.unit.question} (${item.unit.short})", amounts[i].value, { amounts[i].value = it },
                Modifier.fillMaxWidth(), decimal = true,
                error = if (PortionScaler.isValidAmount(amount)) null else "Enter a number above 0"
            )
            MacroLine(m)
        }
    }
    GlassCard {
        ChoiceDropdown("Meal", meal.label, MealType.entries.toList(), { it.label }, { meal = it })
        SmallNote("All values are AI estimates from a photo. Check them before saving.")
        error?.let { Text(it, color = c.danger) }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            ArcButton("Save to food log", {
                val foods = s.items.indices.filter { included[it].value }.mapNotNull { i ->
                    val a = parseDecimal(amounts[i].value)
                    if (!PortionScaler.isValidAmount(a)) return@mapNotNull null
                    val item = s.items[i]
                    val n = names[i].value.trim().ifBlank { item.name }.take(60)
                    val unit = if (item.unit == PortionUnit.GRAMS) "${fmt(a!!)} g" else "${fmt(a!!)} pc"
                    "$n ($unit)" to PortionScaler.scale(item.macros, item.amount, a!!)
                }
                if (foods.isEmpty()) error = "Tick at least one item with a valid amount." else vm.save(day, meal, foods, onClose)
            }, modifier = Modifier.weight(1f))
            ArcButton("Retake", vm::retake, style = ArcButtonStyle.SECONDARY)
        }
    }
}

@Composable
private fun LabelResult(s: ScanUi.Label, vm: FoodScanViewModel, day: Long, onClose: () -> Unit) {
    val p = s.label.per100
    var name by remember(s) { mutableStateOf(s.label.name) }
    var kcal by remember(s) { mutableStateOf(p.kcal.toString()) }
    var protein by remember(s) { mutableStateOf(fmt(p.proteinG)) }
    var carbs by remember(s) { mutableStateOf(fmt(p.carbsG)) }
    var fat by remember(s) { mutableStateOf(fmt(p.fatG)) }
    var grams by remember(s) { mutableStateOf("") }
    var meal by remember { mutableStateOf(defaultMeal()) }
    val c = Arc.colors
    val per100 = Macros(parseInt(kcal) ?: 0, parseDecimal(protein) ?: 0.0, parseDecimal(carbs) ?: 0.0, parseDecimal(fat) ?: 0.0)
    val g = parseDecimal(grams)

    PhotoThumb(vm)
    GlassCard {
        CardTitle("Per 100 g")
        Hint(s.source)
        TextInput("Food name", name, { name = it })
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            NumberInput("kcal", kcal, { kcal = it }, Modifier.weight(1f))
            NumberInput("Protein g", protein, { protein = it }, Modifier.weight(1f), decimal = true)
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            NumberInput("Carbs g", carbs, { carbs = it }, Modifier.weight(1f), decimal = true)
            NumberInput("Fat g", fat, { fat = it }, Modifier.weight(1f), decimal = true)
        }
    }
    GlassCard(highlight = true) {
        CardTitle("How many grams did you eat?")
        NumberInput("Grams eaten", grams, { grams = it }, Modifier.fillMaxWidth(), decimal = true)
        if (PortionScaler.isValidAmount(g)) MacroLine(PortionScaler.fromPer100g(per100, g!!)) else Hint("Type the amount to see your totals.")
        ChoiceDropdown("Meal", meal.label, MealType.entries.toList(), { it.label }, { meal = it })
        SmallNote("Estimate. Check the values against the pack.")
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            ArcButton(
                "Save to food log",
                {
                    if (g != null && PortionScaler.isValidAmount(g)) {
                        vm.save(day, meal, listOf("${name.trim().ifBlank { "Packaged food" }.take(60)} (${fmt(g)} g)" to PortionScaler.fromPer100g(per100, g)), onClose)
                    }
                },
                enabled = PortionScaler.isValidAmount(g) && parseInt(kcal) != null,
                modifier = Modifier.weight(1f)
            )
            ArcButton("Retake", vm::retake, style = ArcButtonStyle.SECONDARY)
        }
    }
}

@Composable
private fun MacroLine(m: Macros) {
    val c = Arc.colors
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        Text("${m.kcal} kcal", style = MaterialTheme.typography.titleMedium, color = c.primary)
        Text("P ${fmt(m.proteinG)} g", color = c.onBackground)
        Text("C ${fmt(m.carbsG)} g", color = c.onBackground)
        Text("F ${fmt(m.fatG)} g", color = c.onBackground)
    }
}

