package com.arclife.app.domain

import kotlin.math.roundToInt

/** Portion helpers (with a slider in grams). */
enum class Portion(val label: String, val grams: Double) {
    PIECE("piece", 0.0), // grams per piece come from the food (roti ~40 g) or the AI estimate
    KATORI("katori", 150.0),
    CUP("cup", 240.0),
    PLATE("plate", 350.0),
    GRAMS("g", 1.0)
}

/** One item from the server's food-vision JSON. */
data class VisionItem(
    val name: String,
    val count: Double?,
    val grams: Double,
    val confidence: Double,
    val per100: Macros?,
    val alternatives: List<String>
)

data class VisionReply(val items: List<VisionItem>, val question: String?)

/**
 * Turns the AI's plate description into loggable foods (pure, unit tested): the bundled food
 * database is used first (kcal and macros per 100 g); AI numbers only when there is no match.
 */
object FoodMatcher {
    const val SOURCE_DB = "Database"
    const val SOURCE_AI = "AI estimate"
    private const val MAX_ITEMS = 10

    @Suppress("UNCHECKED_CAST")
    fun parse(reply: String): VisionReply? {
        val root = MiniJson.extractObject(reply) ?: return null
        val items = (root["items"] as? List<*>).orEmpty().mapNotNull { raw ->
            val m = raw as? Map<String, Any?> ?: return@mapNotNull null
            val name = FoodScanParser.cleanName(m["name"] as? String) ?: return@mapNotNull null
            val grams = num(m["grams"])?.takeIf { it > 0 && it <= PortionScaler.MAX_AMOUNT } ?: return@mapNotNull null
            val kcal = num(m["kcal_per_100g"])
            val per100 = kcal?.let {
                Macros(it.roundToInt(), num(m["protein_per_100g"]) ?: 0.0, num(m["carbs_per_100g"]) ?: 0.0, num(m["fat_per_100g"]) ?: 0.0)
            }?.takeIf { it.kcal in 1..950 }
            VisionItem(
                name = name,
                count = num(m["count"])?.takeIf { it > 0 && it < 100 },
                grams = grams,
                confidence = (num(m["confidence"]) ?: 0.5).coerceIn(0.0, 1.0),
                per100 = per100,
                alternatives = (m["alternatives"] as? List<*>).orEmpty().mapNotNull { FoodScanParser.cleanName(it as? String) }.take(2)
            )
        }.take(MAX_ITEMS)
        val q = (root["question"] as? String)?.trim()?.takeIf { it.isNotEmpty() }?.take(120)
        return VisionReply(items, q)
    }

    /** Per-100 g macros of a catalog food, when its serving size has grams in it. */
    fun per100(food: FoodItem): Macros? =
        ArcTools.servingGrams(food.serving)?.let { g -> PortionScaler.scale(food.per, g, 100.0) }

    /** Database match first; AI numbers only without one. [learnedGrams]: the user's usual portion. */
    fun toScanned(item: VisionItem, learnedGrams: Double? = null, catalog: (String) -> FoodItem? = { FoodCatalog.search(it).firstOrNull() }): ScannedFood? {
        val grams = learnedGrams ?: item.grams
        val match = catalog(item.name)
        val dbPer100 = match?.let { per100(it) }
        val (per100, source) = when {
            dbPer100 != null -> dbPer100 to SOURCE_DB
            item.per100 != null -> item.per100 to SOURCE_AI
            else -> return null
        }
        val conf = when {
            item.confidence >= 0.75 -> ScanConfidence.HIGH
            item.confidence >= 0.45 -> ScanConfidence.MEDIUM
            else -> ScanConfidence.LOW
        }
        return ScannedFood(
            name = match?.takeIf { dbPer100 != null }?.name ?: item.name,
            amount = grams,
            unit = PortionUnit.GRAMS,
            macros = PortionScaler.fromPer100g(per100, grams),
            confidence = conf,
            source = source,
            alternatives = item.alternatives
        )
    }

    /** The one quick question for a shaky scan ("Is this dosa or uttapam?", "How many rotis?"). */
    fun question(reply: VisionReply): String? {
        reply.question?.let { return it }
        val unsure = reply.items.firstOrNull { it.confidence < 0.6 } ?: return null
        return if (unsure.alternatives.isNotEmpty()) "Is this ${unsure.name.lowercase()} or ${unsure.alternatives.first().lowercase()}?"
        else if (unsure.count != null) "How many ${unsure.name.lowercase()}?"
        else null
    }

    /** Grams for [amount] of a [portion]; pieces use [pieceGrams]. */
    fun grams(portion: Portion, amount: Double, pieceGrams: Double): Double =
        (if (portion == Portion.PIECE) pieceGrams else portion.grams) * amount

    /** Learns the user's typical portion from corrections (slow-moving average). */
    fun learn(previous: Double?, corrected: Double): Double =
        if (previous == null || previous <= 0) corrected else (previous * 0.7 + corrected * 0.3)

    fun result(reply: VisionReply, learned: (String) -> Double?): FoodScanResult {
        val foods = reply.items.mapNotNull { toScanned(it, learned(it.name.lowercase())) }
        if (foods.isEmpty()) return FoodScanResult.Unreadable("No food was recognised in this photo. Try again closer, in good light.")
        return FoodScanResult.Items(foods, question(reply))
    }

    private fun num(v: Any?): Double? = when (v) {
        is Number -> v.toDouble()
        is String -> v.trim().toDoubleOrNull()
        else -> null
    }?.takeIf { !it.isNaN() && !it.isInfinite() }
}
