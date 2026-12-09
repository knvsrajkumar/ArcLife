package com.arclife.app.ui.diet

import android.app.Application
import android.graphics.Bitmap
import android.net.Uri
import androidx.camera.core.ImageProxy
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.arclife.app.data.ai.GroqClient
import com.arclife.app.data.ai.isOnline
import com.arclife.app.data.food.FoodScanner
import com.arclife.app.data.food.LabelOutcome
import com.arclife.app.data.food.scanMessage
import com.arclife.app.data.media.ImageTools
import com.arclife.app.data.repo.TrackingRepository
import com.arclife.app.domain.FoodScanResult
import com.arclife.app.domain.LabelNutrition
import com.arclife.app.domain.Macros
import com.arclife.app.domain.MealType
import com.arclife.app.domain.ScanFailure
import com.arclife.app.domain.ScannedFood
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

enum class ScanMode(val label: String, val hint: String) {
    MEAL("Meal photo", "Point at your plate. The photo is sent to Groq with your key and analysed in the app."),
    BARCODE("Barcode", "Fill the frame with the barcode. Read on your phone, then looked up on Open Food Facts."),
    LABEL("Nutrition label", "Photograph the nutrition table flat and in good light. Read on your phone.")
}

sealed interface ScanUi {
    data object Camera : ScanUi
    data class Analysing(val text: String) : ScanUi
    data class Meal(val items: List<ScannedFood>, val note: String?) : ScanUi
    data class Label(val label: LabelNutrition, val source: String) : ScanUi
    data class Problem(val message: String, val canRetry: Boolean) : ScanUi
}

class FoodScanViewModel(
    private val app: Application,
    private val scanner: FoodScanner,
    private val groq: GroqClient,
    private val tracking: TrackingRepository
) : ViewModel() {
    var mode by mutableStateOf(ScanMode.MEAL)
        private set
    var ui by mutableStateOf<ScanUi>(ScanUi.Camera)
        private set
    /** Downscaled photo shown next to the result (never logged or stored). */
    var photo by mutableStateOf<Bitmap?>(null)
        private set
    var hasGroqKey by mutableStateOf(true)
        private set
    var saved by mutableStateOf(false)
        private set

    private var job: Job? = null

    init {
        viewModelScope.launch { hasGroqKey = groq.hasKey() }
    }

    fun selectMode(m: ScanMode) {
        mode = m
    }

    fun retake() {
        job?.cancel()
        ui = ScanUi.Camera
        photo = null
    }

    fun fail(message: String) {
        ui = ScanUi.Problem(message, canRetry = true)
    }

    /** CameraX capture. The proxy is always closed here. */
    fun onCaptured(image: ImageProxy) {
        ui = ScanUi.Analysing("Preparing photo…")
        job = viewModelScope.launch {
            val bmp = withContext(Dispatchers.Default) {
                try {
                    val rot = image.imageInfo.rotationDegrees
                    val raw = image.toBitmap()
                    ImageTools.downscale(ImageTools.rotate(raw, rot), 1600)
                } catch (e: Throwable) {
                    null
                } finally {
                    image.close()
                }
            }
            if (bmp == null) fail(ScanFailure.UNREADABLE_IMAGE.message) else analyse(bmp)
        }
    }

    /** Photo Picker result. */
    fun onPicked(uri: Uri) {
        ui = ScanUi.Analysing("Opening image…")
        job = viewModelScope.launch {
            val bmp = withContext(Dispatchers.IO) { ImageTools.decode(app.contentResolver, uri, 1600) }
            if (bmp == null) fail(ScanFailure.UNREADABLE_IMAGE.message) else analyse(bmp)
        }
    }

    private suspend fun analyse(bmp: Bitmap) {
        photo = bmp
        try {
            when (mode) {
                ScanMode.MEAL -> {
                    if (!groq.hasKey()) {
                        ui = ScanUi.Problem(ScanFailure.NO_KEY.message, canRetry = false); return
                    }
                    if (!app.isOnline()) {
                        ui = ScanUi.Problem(ScanFailure.OFFLINE.message, canRetry = true); return
                    }
                    ui = ScanUi.Analysing("Analysing…")
                    ui = when (val r = scanner.analyseMeal(bmp)) {
                        is FoodScanResult.Items -> ScanUi.Meal(r.items, r.note)
                        is FoodScanResult.Unreadable -> ScanUi.Problem(r.reason, canRetry = true)
                    }
                }
                ScanMode.BARCODE -> {
                    ui = ScanUi.Analysing("Reading barcode…")
                    ui = labelUi(scanner.scanBarcode(bmp))
                }
                ScanMode.LABEL -> {
                    ui = ScanUi.Analysing("Reading label…")
                    ui = labelUi(scanner.scanLabel(bmp))
                }
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Throwable) {
            ui = ScanUi.Problem(e.scanMessage(), canRetry = true)
        }
    }

    private fun labelUi(o: LabelOutcome): ScanUi = when (o) {
        is LabelOutcome.Found -> ScanUi.Label(o.label, o.source)
        is LabelOutcome.Problem -> ScanUi.Problem(o.message, canRetry = true)
    }

    /** Saves the confirmed foods to [day]'s log. Servings = 1 because totals are already scaled. */
    fun save(day: Long, meal: MealType, foods: List<Pair<String, Macros>>, onDone: () -> Unit) {
        if (foods.isEmpty()) {
            fail("Nothing selected to save."); return
        }
        viewModelScope.launch {
            try {
                foods.forEach { (name, m) -> tracking.addFood(day, meal, name, 1.0, m) }
                saved = true
                onDone()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                ui = ScanUi.Problem("Could not save to the food log (${e.javaClass.simpleName}).", canRetry = false)
            }
        }
    }
}
