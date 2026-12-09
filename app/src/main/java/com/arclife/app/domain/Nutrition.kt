package com.arclife.app.domain

import kotlin.math.roundToInt

/** Nutrition values are ESTIMATES. Real foods vary by recipe, brand and portion. */
data class Macros(val kcal: Int, val proteinG: Double, val carbsG: Double, val fatG: Double) {
    operator fun plus(o: Macros) = Macros(kcal + o.kcal, proteinG + o.proteinG, carbsG + o.carbsG, fatG + o.fatG)

    companion object {
        val ZERO = Macros(0, 0.0, 0.0, 0.0)
    }
}

data class FoodItem(
    val name: String,
    val serving: String,
    val per: Macros,
    /** true when the food contains meat or fish. */
    val nonVeg: Boolean = false,
    val egg: Boolean = false,
    /** true when the food contains dairy, honey or other animal products (not vegan). */
    val animalProduct: Boolean = false
)

object NutritionCalculator {
    const val MIN_SERVINGS = 0.25
    const val MAX_SERVINGS = 20.0
    const val MAX_KCAL_PER_SERVING = 5000

    fun scale(per: Macros, servings: Double): Macros = Macros(
        kcal = (per.kcal * servings).roundToInt(),
        proteinG = round1(per.proteinG * servings),
        carbsG = round1(per.carbsG * servings),
        fatG = round1(per.fatG * servings)
    )

    fun total(items: List<Macros>): Macros = items.fold(Macros.ZERO) { acc, m -> acc + m }

    /**
     * General protein guide for healthy adults: 0.8 g per kg body weight.
     * Returns null for minors and during pregnancy/breastfeeding (needs differ; ask a professional).
     */
    fun proteinGuideG(weightKg: Double, ageYears: Int?, pregnantOrBreastfeeding: Boolean): Int? {
        if (ageYears != null && ageYears < 18) return null
        if (pregnantOrBreastfeeding || weightKg <= 0.0) return null
        return (weightKg * 0.8).roundToInt()
    }

    /** null when there is no target (safety rules decided not to give one). */
    fun remainingKcal(target: Int?, eaten: Int): Int? = target?.let { it - eaten }

    fun isValidServings(s: Double?): Boolean = s != null && s >= MIN_SERVINGS && s <= MAX_SERVINGS

    fun isValidMacros(m: Macros): Boolean =
        m.kcal in 0..MAX_KCAL_PER_SERVING && m.proteinG in 0.0..500.0 && m.carbsG in 0.0..1000.0 && m.fatG in 0.0..500.0

    private fun round1(v: Double) = (v * 10.0).roundToInt() / 10.0
}

/** Small built-in list of common foods with approximate values per serving. */
object FoodCatalog {
    val items: List<FoodItem> = listOf(
        FoodItem("Rice, cooked", "1 cup (160 g)", Macros(205, 4.3, 45.0, 0.4)),
        FoodItem("Brown rice, cooked", "1 cup (195 g)", Macros(218, 4.5, 46.0, 1.6)),
        FoodItem("Chapati / roti", "1 medium (40 g)", Macros(120, 3.1, 18.0, 3.7)),
        FoodItem("Bread, whole wheat", "1 slice (32 g)", Macros(80, 4.0, 14.0, 1.1)),
        FoodItem("Oats, cooked in water", "1 cup (234 g)", Macros(166, 5.9, 28.0, 3.6)),
        FoodItem("Idli", "2 pieces (80 g)", Macros(116, 4.0, 24.0, 0.4)),
        FoodItem("Dosa, plain", "1 medium (90 g)", Macros(168, 3.9, 29.0, 3.7)),
        FoodItem("Upma", "1 cup (200 g)", Macros(250, 6.0, 38.0, 8.0)),
        FoodItem("Poha", "1 cup (160 g)", Macros(250, 5.0, 45.0, 6.0)),
        FoodItem("Dal, cooked", "1 cup (200 g)", Macros(230, 15.0, 35.0, 3.0)),
        FoodItem("Rajma / kidney beans curry", "1 cup (240 g)", Macros(260, 13.0, 40.0, 5.0)),
        FoodItem("Chana / chickpea curry", "1 cup (240 g)", Macros(270, 12.0, 40.0, 7.0)),
        FoodItem("Mixed vegetable curry", "1 cup (200 g)", Macros(150, 4.0, 15.0, 8.0)),
        FoodItem("Paneer", "100 g", Macros(265, 18.0, 4.0, 20.0), animalProduct = true),
        FoodItem("Tofu, firm", "100 g", Macros(144, 17.0, 3.0, 9.0)),
        FoodItem("Curd / plain yogurt", "1 cup (245 g)", Macros(150, 8.5, 11.4, 8.0), animalProduct = true),
        FoodItem("Milk, toned", "1 glass (250 ml)", Macros(145, 7.5, 12.0, 7.5), animalProduct = true),
        FoodItem("Egg, boiled", "1 large (50 g)", Macros(78, 6.3, 0.6, 5.3), egg = true, animalProduct = true),
        FoodItem("Omelette (2 eggs)", "1 serving", Macros(190, 13.0, 1.0, 15.0), egg = true, animalProduct = true),
        FoodItem("Chicken breast, cooked", "100 g", Macros(165, 31.0, 0.0, 3.6), nonVeg = true, animalProduct = true),
        FoodItem("Chicken curry", "1 cup (240 g)", Macros(300, 25.0, 8.0, 18.0), nonVeg = true, animalProduct = true),
        FoodItem("Fish, grilled", "100 g", Macros(150, 26.0, 0.0, 5.0), nonVeg = true, animalProduct = true),
        FoodItem("Mutton curry", "1 cup (240 g)", Macros(400, 30.0, 6.0, 28.0), nonVeg = true, animalProduct = true),
        FoodItem("Banana", "1 medium (118 g)", Macros(105, 1.3, 27.0, 0.4)),
        FoodItem("Apple", "1 medium (182 g)", Macros(95, 0.5, 25.0, 0.3)),
        FoodItem("Orange", "1 medium (131 g)", Macros(62, 1.2, 15.0, 0.2)),
        FoodItem("Mango", "1 cup (165 g)", Macros(99, 1.4, 25.0, 0.6)),
        FoodItem("Peanuts", "30 g", Macros(170, 7.7, 4.8, 14.8)),
        FoodItem("Almonds", "30 g", Macros(173, 6.4, 6.5, 15.0)),
        FoodItem("Peanut butter", "1 tbsp (16 g)", Macros(94, 3.6, 3.2, 8.1)),
        FoodItem("Salad, mixed greens", "1 bowl (100 g)", Macros(20, 1.5, 3.5, 0.2)),
        FoodItem("Sprouts salad", "1 cup (100 g)", Macros(100, 7.0, 15.0, 1.0)),
        FoodItem("Samosa", "1 piece (60 g)", Macros(260, 4.0, 24.0, 17.0)),
        FoodItem("Biryani, vegetable", "1 cup (200 g)", Macros(290, 6.0, 45.0, 9.0)),
        FoodItem("Biryani, chicken", "1 cup (200 g)", Macros(330, 15.0, 40.0, 12.0), nonVeg = true, animalProduct = true),
        FoodItem("Tea with milk and sugar", "1 cup (150 ml)", Macros(70, 2.0, 10.0, 2.5), animalProduct = true),
        FoodItem("Coffee with milk and sugar", "1 cup (150 ml)", Macros(80, 2.5, 11.0, 3.0), animalProduct = true),
        FoodItem("Soft drink", "1 can (330 ml)", Macros(140, 0.0, 39.0, 0.0)),
        FoodItem("Whey protein shake (in water)", "1 scoop (30 g)", Macros(120, 24.0, 3.0, 1.5), animalProduct = true),
        FoodItem("Potato, boiled", "1 medium (150 g)", Macros(130, 3.0, 30.0, 0.2)),
        FoodItem("Sweet potato, boiled", "1 medium (150 g)", Macros(130, 2.4, 30.0, 0.2))
    )

    fun search(query: String, diet: DietPreference = DietPreference.NO_PREFERENCE): List<FoodItem> {
        val q = query.trim().lowercase()
        return items.filter { suits(it, diet) && (q.isEmpty() || it.name.lowercase().contains(q)) }
    }

    /** Hides foods that clash with the user's diet preference. */
    fun suits(item: FoodItem, diet: DietPreference): Boolean = when (diet) {
        DietPreference.VEGAN -> !item.animalProduct && !item.nonVeg && !item.egg
        DietPreference.VEGETARIAN -> !item.nonVeg && !item.egg
        DietPreference.EGGETARIAN -> !item.nonVeg
        else -> true
    }
}
