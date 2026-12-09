package com.arclife.app.domain

import kotlin.math.abs
import kotlin.math.max
import kotlin.math.roundToInt

/** Size rules for photos sent to the vision model (long side at most 1024 px). */
object ImageSizing {
    const val MAX_LONG_SIDE = 1024

    /** Target width/height keeping the aspect ratio; never upscales. */
    fun targetSize(width: Int, height: Int, maxLong: Int = MAX_LONG_SIDE): Pair<Int, Int> {
        require(width > 0 && height > 0 && maxLong > 0) { "Sizes must be positive" }
        val long = max(width, height)
        if (long <= maxLong) return width to height
        val scale = maxLong.toDouble() / long
        return max(1, (width * scale).roundToInt()) to max(1, (height * scale).roundToInt())
    }

    /** Largest power-of-two decode subsample that still leaves the long side >= [maxLong]. */
    fun sampleSize(width: Int, height: Int, maxLong: Int = MAX_LONG_SIDE): Int {
        if (width <= 0 || height <= 0) return 1
        val long = max(width, height)
        var s = 1
        while (long / (s * 2) >= maxLong) s *= 2
        return s
    }
}

enum class ScanConfidence(val label: String) {
    LOW("Low confidence"), MEDIUM("Medium confidence"), HIGH("High confidence");

    companion object {
        fun from(v: Any?): ScanConfidence {
            if (v is Double) return fromScore(v)
            val s: String = (v as? String)?.trim()?.lowercase() ?: return LOW
            return when (s) {
                "high" -> HIGH
                "medium", "med", "moderate" -> MEDIUM
                "low" -> LOW
                else -> s.toDoubleOrNull()?.let { fromScore(it) } ?: LOW
            }
        }

        private fun fromScore(d: Double): ScanConfidence = if (d >= 0.75) HIGH else if (d >= 0.45) MEDIUM else LOW
    }
}

enum class PortionUnit(val short: String, val question: String) {
    GRAMS("g", "How many grams?"),
    PIECES("pieces", "How many pieces?");

    companion object {
        fun from(s: String?): PortionUnit {
            val v = s?.trim()?.lowercase() ?: return GRAMS
            return if (v.startsWith("piece") || v.startsWith("pc") || v == "item" || v == "items" ||
                v.startsWith("slice") || v.startsWith("serving") || v == "unit" || v == "units"
            ) PIECES else GRAMS
        }
    }
}

/** One food the vision model saw. [macros] are for [amount] [unit]. All values are estimates. */
data class ScannedFood(
    val name: String,
    val amount: Double,
    val unit: PortionUnit,
    val macros: Macros,
    val confidence: ScanConfidence,
    /** "Database" when matched to the bundled food list, otherwise "AI estimate". */
    val source: String = FoodMatcher.SOURCE_AI,
    /** Other likely dishes when the AI was unsure ("Dosa" vs "Uttapam"). */
    val alternatives: List<String> = emptyList()
)

sealed interface FoodScanResult {
    data class Items(val items: List<ScannedFood>, val note: String?) : FoodScanResult
    data class Unreadable(val reason: String) : FoodScanResult
}

/** Linear portion scaling ("150 g -> 220 g", "per 100 g -> 35 g"). */
object PortionScaler {
    const val MAX_AMOUNT = 5000.0

    fun scale(macros: Macros, fromAmount: Double, toAmount: Double): Macros {
        if (fromAmount <= 0.0 || toAmount < 0.0 || fromAmount.isNaN() || toAmount.isNaN()) return macros
        val f = toAmount / fromAmount
        return Macros(
            kcal = (macros.kcal * f).roundToInt(),
            proteinG = r1(macros.proteinG * f),
            carbsG = r1(macros.carbsG * f),
            fatG = r1(macros.fatG * f)
        )
    }

    fun fromPer100g(per100: Macros, grams: Double): Macros = scale(per100, 100.0, grams)

    fun isValidAmount(a: Double?): Boolean = a != null && a > 0.0 && a <= MAX_AMOUNT

    private fun r1(v: Double) = (v * 10.0).roundToInt() / 10.0
}

/**
 * Validates the vision model's JSON. Anything malformed or out of range is dropped; a
 * reply with no usable item becomes [FoodScanResult.Unreadable]. Never throws.
 *
 * Expected: {"readable":true,"note":"…","items":[{"name":"Idli","amount":2,"unit":"piece",
 * "kcal":116,"protein_g":4,"carbs_g":24,"fat_g":0.4,"confidence":"high"}]}
 */
object FoodScanParser {
    const val MAX_ITEMS = 10
    const val MAX_NAME = 60

    fun parse(reply: String): FoodScanResult {
        val root = MiniJson.extractObject(reply)
            ?: return FoodScanResult.Unreadable("The AI reply could not be read. Please try again.")
        val note = root.str("note")?.take(200)
        val rawItems = root.list("items").orEmpty()
        val items = rawItems.mapNotNull { (it as? Map<*, *>)?.let { m -> item(m) } }.take(MAX_ITEMS)
        if (items.isEmpty()) {
            val readable = root["readable"] as? Boolean
            return FoodScanResult.Unreadable(
                note ?: if (readable == false) "The photo is unclear. Try again with better light, closer to the food."
                else "No food was recognised in this photo."
            )
        }
        return FoodScanResult.Items(items, note)
    }

    @Suppress("UNCHECKED_CAST")
    private fun item(raw: Map<*, *>): ScannedFood? {
        val m = raw as Map<String, Any?>
        val name = cleanName(m.str("name")) ?: return null
        val amount = m.num("amount") ?: m.num("grams") ?: return null
        if (!PortionScaler.isValidAmount(amount)) return null
        val kcal = m.num("kcal") ?: m.num("calories") ?: return null
        val p = m.num("protein_g") ?: m.num("protein") ?: 0.0
        val c = m.num("carbs_g") ?: m.num("carbs") ?: 0.0
        val f = m.num("fat_g") ?: m.num("fat") ?: 0.0
        val macros = Macros(kcal.roundToInt(), p, c, f)
        if (!NutritionCalculator.isValidMacros(macros)) return null
        var conf = ScanConfidence.from(m["confidence"])
        // Calories that don't match the macros (4/4/9 kcal per g) mean a shaky estimate.
        val fromMacros = 4 * p + 4 * c + 9 * f
        if (fromMacros > 50 && abs(kcal - fromMacros) / fromMacros > 0.5) conf = ScanConfidence.LOW
        return ScannedFood(name, amount, PortionUnit.from(m.str("unit")), macros, conf)
    }

    fun cleanName(s: String?): String? =
        s?.replace(Regex("[\\r\\n\\t]+"), " ")?.trim()?.take(MAX_NAME)?.takeIf { it.isNotBlank() }
}

/** Values read from a nutrition label or product database, per 100 g (or ml). */
data class LabelNutrition(val name: String, val per100: Macros)

/**
 * Best-effort reader for on-device OCR text of a nutrition label. Returns null when no
 * energy value is found. The user always sees and can fix the values before saving.
 */
object NutritionLabelParser {
    private val number = "(\\d+(?:[.,]\\d+)?)"

    fun parse(text: String): Macros? {
        if (text.isBlank()) return null
        val lower = text.lowercase()
        val kcal = Regex("$number\\s*kcal").find(lower)?.groupValues?.get(1)?.toD()
            ?: Regex("$number\\s*kj").find(lower)?.groupValues?.get(1)?.toD()?.let { it / 4.184 }
            ?: return null
        val protein = grams(lower, listOf("protein"))
        val carbs = grams(lower, listOf("carbohydrate", "carbs", "total carb"))
        val fat = grams(lower, listOf("total fat", "fat"), exclude = listOf("saturated", "trans", "mono", "poly"))
        val m = Macros(kcal.roundToInt(), protein ?: 0.0, carbs ?: 0.0, fat ?: 0.0)
        return if (NutritionCalculator.isValidMacros(m)) m else null
    }

    /** True when the label states values per 100 g / 100 ml. */
    fun isPer100(text: String): Boolean = Regex("(per|/)\\s*100\\s*(g|ml)|100\\s*(g|ml)").containsMatchIn(text.lowercase())

    private fun grams(text: String, keys: List<String>, exclude: List<String> = emptyList()): Double? {
        for (line in text.lines()) {
            if (exclude.any { line.contains(it) }) continue
            val k = keys.firstOrNull { line.contains(it) } ?: continue
            val after = line.substring(line.indexOf(k) + k.length)
            Regex("$number\\s*g\\b").find(after)?.groupValues?.get(1)?.toD()?.let { return it }
            Regex(number).find(after)?.groupValues?.get(1)?.toD()?.let { return it }
        }
        return null
    }

    private fun String.toD(): Double? = replace(',', '.').toDoubleOrNull()
}

/** Why an online scan failed, with a friendly message for each case. */
enum class ScanFailure {
    NO_KEY, OFFLINE, UNAUTHORIZED, RATE_LIMITED, TIMEOUT, UNREADABLE_IMAGE, SERVER, BAD_REPLY;

    val message: String
        get() = when (this) {
            NO_KEY -> "Sign in to use ARC AI for photos. You can still enter food by hand or search the offline food list."
            OFFLINE -> "No internet connection. Enter the food by hand or search the offline food list, then try the photo again later."
            UNAUTHORIZED -> "ARC AI refused the request. Sign in again and retry."
            RATE_LIMITED -> "ARC AI is busy or today's quota is used up. Try again later or upgrade to Premium."
            TIMEOUT -> "ARC AI took too long to answer. Check your connection and try again."
            UNREADABLE_IMAGE -> "This image could not be read. Retake the photo in good light, with the food filling the frame."
            SERVER -> "ARC AI had a problem answering. Please try again in a moment."
            BAD_REPLY -> "The AI reply could not be understood. Please try again."
        }

    companion object {
        fun fromHttp(code: Int): ScanFailure = when (code) {
            401, 403 -> UNAUTHORIZED
            429 -> RATE_LIMITED
            400, 413, 415, 422 -> UNREADABLE_IMAGE
            408, 504 -> TIMEOUT
            else -> SERVER
        }
    }
}

/** Prompts for the vision model. Plain text; no user data besides the photo. */
object FoodScanPrompts {
    const val MEAL = "You are a nutrition estimator. Look at this food photo and list each distinct food item. " +
        "Reply with ONLY a JSON object, no prose: {\"readable\":true|false,\"note\":\"short tip or empty\"," +
        "\"items\":[{\"name\":\"common English food name\",\"amount\":number,\"unit\":\"g\" or \"piece\"," +
        "\"kcal\":number,\"protein_g\":number,\"carbs_g\":number,\"fat_g\":number,\"confidence\":\"low\"|\"medium\"|\"high\"}]}. " +
        "Values are for the visible portion (amount). Use \"piece\" for countable foods like idli, roti, eggs, fruit. " +
        "If the image is not food or too blurry, set readable to false and items to []."

    const val LABEL = "This is a photo of a food package nutrition label. Reply with ONLY a JSON object: " +
        "{\"readable\":true|false,\"note\":\"product name or empty\",\"items\":[{\"name\":\"product name\",\"amount\":100,\"unit\":\"g\"," +
        "\"kcal\":number,\"protein_g\":number,\"carbs_g\":number,\"fat_g\":number,\"confidence\":\"low\"|\"medium\"|\"high\"}]}. " +
        "Give values per 100 g (or 100 ml). If unreadable, set readable to false and items to []."
}
