package com.arclife.app.data.food

import android.content.Context
import android.graphics.Bitmap
import com.arclife.app.data.ai.GroqClient
import com.arclife.app.data.ai.GroqException
import com.arclife.app.data.ai.await
import com.arclife.app.data.ai.isOnline
import com.arclife.app.data.media.ImageTools
import com.arclife.app.domain.FoodScanParser
import com.arclife.app.domain.FoodScanPrompts
import com.arclife.app.domain.FoodScanResult
import com.arclife.app.domain.LabelNutrition
import com.arclife.app.domain.Macros
import com.arclife.app.domain.NutritionCalculator
import com.arclife.app.domain.NutritionLabelParser
import com.arclife.app.domain.ScanFailure
import com.google.android.gms.tasks.Task
import com.google.android.gms.common.ConnectionResult
import com.google.android.gms.common.GoogleApiAvailability
import com.google.mlkit.vision.barcode.BarcodeScannerOptions
import com.google.mlkit.vision.barcode.BarcodeScanning
import com.google.mlkit.vision.barcode.common.Barcode
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.text.TextRecognition
import com.google.mlkit.vision.text.latin.TextRecognizerOptions
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONObject
import java.io.IOException
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException
import kotlin.math.roundToInt

/** Outcome of a barcode or label scan. */
sealed interface LabelOutcome {
    data class Found(val label: LabelNutrition, val source: String) : LabelOutcome
    data class Problem(val message: String) : LabelOutcome
}

/**
 * In-app food scanning: Groq vision for meals, ML Kit (on-device) for barcodes and label
 * text, Open Food Facts for barcode lookups. Never opens a browser or another app.
 */
class FoodScanner(
    private val context: Context,
    private val http: OkHttpClient,
    private val groq: GroqClient
) {
    /** Meal photo -> list of foods. Throws [GroqException] with a friendly message. */
    suspend fun analyseMeal(photo: Bitmap): FoodScanResult = analyseMeal(listOf(photo))

    /**
     * Up to 3 photos of the same meal. Each is centre-cropped to the plate, brightness/contrast
     * normalised and resized to 1280 px (JPEG 85) before upload. Items are matched to the bundled
     * food database first; AI numbers are used only without a match.
     */
    suspend fun analyseMeal(photos: List<Bitmap>): FoodScanResult {
        val b64s = withContext(Dispatchers.Default) {
            photos.take(3).map { ImageTools.base64(ImageTools.jpeg(prepareMealPhoto(it), 85)) }
        }
        val reply = withContext(Dispatchers.IO) { groq.foodVision(b64s, null, MEAL_PROMPT) }
        val parsed = withContext(Dispatchers.Default) { com.arclife.app.domain.FoodMatcher.parse(reply) }
            ?: return FoodScanParser.parse(reply) // older reply shape (developer models)
        return com.arclife.app.domain.FoodMatcher.result(parsed) { name -> learnedPortion(name) }
    }

    private val portions = context.getSharedPreferences("food_portions", Context.MODE_PRIVATE)

    /** The user's typical grams for [name] (learned from corrections), or null. */
    fun learnedPortion(name: String): Double? =
        portions.getFloat(name.lowercase().trim(), -1f).takeIf { it > 0f }?.toDouble()

    /** Call when the user corrects a portion before logging. */
    fun rememberPortion(name: String, grams: Double) {
        val key = name.lowercase().trim()
        val next = com.arclife.app.domain.FoodMatcher.learn(learnedPortion(key), grams)
        portions.edit().putFloat(key, next.toFloat()).apply()
    }

    /** Centre crop (keeps 90 %, trims the table edge), auto levels, 1280 px long side. Never recycles [src]. */
    private fun prepareMealPhoto(src: Bitmap): Bitmap {
        val cropW = (src.width * 0.9f).toInt().coerceAtLeast(1)
        val cropH = (src.height * 0.9f).toInt().coerceAtLeast(1)
        val cropped = Bitmap.createBitmap(src, (src.width - cropW) / 2, (src.height - cropH) / 2, cropW, cropH)
        val scaled = ImageTools.downscale(cropped, 1280, recycleSource = cropped !== src)
        return autoLevels(scaled)
    }

    /** Stretches brightness so the darkest 1 % is black and the brightest 1 % is white (gentle, capped). */
    private fun autoLevels(bmp: Bitmap): Bitmap {
        val w = bmp.width
        val h = bmp.height
        val px = IntArray(w * h)
        bmp.getPixels(px, 0, w, 0, 0, w, h)
        val hist = IntArray(256)
        for (p in px) hist[((p shr 16 and 0xFF) * 3 + (p shr 8 and 0xFF) * 6 + (p and 0xFF)) / 10]++
        val cut = px.size / 100
        var lo = 0
        var acc = 0
        while (lo < 255 && acc + hist[lo] <= cut) { acc += hist[lo]; lo++ }
        var hi = 255
        acc = 0
        while (hi > 0 && acc + hist[hi] <= cut) { acc += hist[hi]; hi-- }
        if (hi - lo < 40 || (lo < 8 && hi > 247)) return bmp // already fine or too flat to fix safely
        val scale = (255f / (hi - lo)).coerceAtMost(1.6f)
        fun ch(v: Int) = ((v - lo) * scale).roundToInt().coerceIn(0, 255)
        for (i in px.indices) {
            val p = px[i]
            px[i] = (p and 0xFF000000.toInt()) or (ch(p shr 16 and 0xFF) shl 16) or (ch(p shr 8 and 0xFF) shl 8) or ch(p and 0xFF)
        }
        val out = if (bmp.isMutable) bmp else bmp.copy(Bitmap.Config.ARGB_8888, true)
        out.setPixels(px, 0, w, 0, 0, w, h)
        return out
    }

    private companion object {
        const val NO_PLAY_SERVICES = "Google Play services are not available on this phone, so on-device barcode and label reading is off. Use a meal photo with ARC AI or enter the food by hand."
        /** Same rules as the server prompt (used only with a developer test key). */
        const val MEAL_PROMPT = "Identify each food item on the plate. Give the likely Indian or regional dish name. " +
            "Estimate count or portion using: plate ~25 cm, katori ~150 g, roti ~40 g each, glass ~250 ml. " +
            "Several photos are the same meal; do not double count. Return ONLY JSON: {\"items\":[{\"name\":string," +
            "\"count\":number|null,\"grams\":number,\"confidence\":number,\"kcal_per_100g\":number,\"protein_per_100g\":number," +
            "\"carbs_per_100g\":number,\"fat_per_100g\":number,\"alternatives\":[string]}],\"question\":string|null}"
    }

    /** Barcode on a package -> per-100 g values from Open Food Facts. */
    suspend fun scanBarcode(photo: Bitmap): LabelOutcome {
        if (!playServicesReady()) return LabelOutcome.Problem(NO_PLAY_SERVICES)
        val code = try {
            readBarcode(photo)
        } catch (e: Exception) {
            null
        } ?: return LabelOutcome.Problem("No barcode found. Hold the barcode flat, fill the frame and try again, or scan the nutrition label instead.")
        if (!context.isOnline()) {
            return LabelOutcome.Problem("Barcode $code was read, but looking it up needs internet. Scan the nutrition label instead (works offline) or enter it by hand.")
        }
        return try {
            lookup(code)?.let { LabelOutcome.Found(it, "Open Food Facts, barcode $code") }
                ?: LabelOutcome.Problem("Product $code was not found. Scan the nutrition label instead, or enter it by hand.")
        } catch (e: IOException) {
            LabelOutcome.Problem("The product lookup failed (no connection or timeout). Try again, or scan the label instead.")
        } catch (e: Exception) {
            LabelOutcome.Problem("The product data could not be read. Scan the label instead, or enter it by hand.")
        }
    }

    /** Nutrition label -> per-100 g values. On-device OCR first, Groq vision as a fallback. */
    suspend fun scanLabel(photo: Bitmap): LabelOutcome {
        val small = withContext(Dispatchers.Default) { ImageTools.downscale(photo, 1600, recycleSource = false) }
        val text = try {
            readText(small)
        } catch (e: Exception) {
            ""
        }
        NutritionLabelParser.parse(text)?.let { m ->
            val basis = if (NutritionLabelParser.isPer100(text)) "label (per 100 g)" else "label (check: may be per serving)"
            return LabelOutcome.Found(LabelNutrition("Packaged food", m), "Read on your phone from the $basis")
        }
        if (!groq.hasKey()) {
            return LabelOutcome.Problem((if (!playServicesReady()) "$NO_PLAY_SERVICES " else "") + "The label text could not be read on the phone. Retake it flat and in good light, sign in to use ARC AI reading, or enter it by hand.")
        }
        return try {
            val b64 = withContext(Dispatchers.Default) { ImageTools.base64(ImageTools.jpeg(ImageTools.downscale(small, recycleSource = false))) }
            when (val r = withContext(Dispatchers.Default) { FoodScanParser.parse(groq.vision(FoodScanPrompts.LABEL, b64)) }) {
                is FoodScanResult.Items -> {
                    val first = r.items.first()
                    val per100 = if (first.amount == 100.0) first.macros
                    else com.arclife.app.domain.PortionScaler.scale(first.macros, first.amount, 100.0)
                    LabelOutcome.Found(LabelNutrition(first.name, per100), "AI reading of the label (estimate)")
                }
                is FoodScanResult.Unreadable -> LabelOutcome.Problem(r.reason)
            }
        } catch (e: GroqException) {
            LabelOutcome.Problem(e.message ?: e.failure.message)
        }
    }

    /** On-device barcode and text reading use Google Play services (unbundled ML Kit models). */
    private fun playServicesReady(): Boolean = try {
        GoogleApiAvailability.getInstance().isGooglePlayServicesAvailable(context) == ConnectionResult.SUCCESS
    } catch (e: Exception) {
        false
    }

    private suspend fun readBarcode(bmp: Bitmap): String? {
        val options = BarcodeScannerOptions.Builder()
            .setBarcodeFormats(Barcode.FORMAT_EAN_13, Barcode.FORMAT_EAN_8, Barcode.FORMAT_UPC_A, Barcode.FORMAT_UPC_E)
            .build()
        val scanner = BarcodeScanning.getClient(options)
        return try {
            scanner.process(InputImage.fromBitmap(bmp, 0)).awaitTask()
                .firstNotNullOfOrNull { it.rawValue?.filter { ch -> ch.isDigit() }?.takeIf { d -> d.length in 8..14 } }
        } finally {
            scanner.close()
        }
    }

    private suspend fun readText(bmp: Bitmap): String {
        val recognizer = TextRecognition.getClient(TextRecognizerOptions.DEFAULT_OPTIONS)
        return try {
            recognizer.process(InputImage.fromBitmap(bmp, 0)).awaitTask().text
        } finally {
            recognizer.close()
        }
    }

    private suspend fun lookup(code: String): LabelNutrition? {
        val req = Request.Builder()
            .url("https://world.openfoodfacts.org/api/v2/product/$code.json?fields=product_name,nutriments")
            .header("User-Agent", "ARCLIFE-Android/1.3 (habit app)")
            .build()
        val text = withContext(Dispatchers.IO) {
            http.newCall(req).await().use { r -> if (r.code == 404) null else if (!r.isSuccessful) throw IOException("HTTP ${r.code}") else r.body?.string() }
        } ?: return null
        val root = JSONObject(text)
        if (root.optInt("status", 0) != 1) return null
        val p = root.optJSONObject("product") ?: return null
        val n = p.optJSONObject("nutriments") ?: return null
        val kcal = n.optDouble("energy-kcal_100g").takeIf { !it.isNaN() }
            ?: n.optDouble("energy_100g").takeIf { !it.isNaN() }?.let { it / 4.184 }
            ?: return null
        val m = Macros(
            kcal.roundToInt(),
            n.optDouble("proteins_100g").let { if (it.isNaN()) 0.0 else it },
            n.optDouble("carbohydrates_100g").let { if (it.isNaN()) 0.0 else it },
            n.optDouble("fat_100g").let { if (it.isNaN()) 0.0 else it }
        )
        if (!NutritionCalculator.isValidMacros(m)) return null
        val name = FoodScanParser.cleanName(p.optString("product_name")) ?: "Product $code"
        return LabelNutrition(name, m)
    }
}

/** Suspends on a Play Services Task (ML Kit). */
suspend fun <T> Task<T>.awaitTask(): T = suspendCancellableCoroutine { cont ->
    addOnSuccessListener { if (cont.isActive) cont.resume(it) }
    addOnFailureListener { if (cont.isActive) cont.resumeWithException(it) }
    addOnCanceledListener { cont.cancel() }
}

/** Friendly text for any failure the screen might see. */
fun Throwable.scanMessage(): String = when (this) {
    is GroqException -> message ?: failure.message
    is OutOfMemoryError -> ScanFailure.UNREADABLE_IMAGE.message
    else -> "Something went wrong (${javaClass.simpleName}). Please try again, or enter the food by hand."
}
