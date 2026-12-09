package com.arclife.app.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test

class FoodMatcherTest {
    private val reply = """{"items":[
        {"name":"Rice, cooked","count":null,"grams":200,"confidence":0.9,"kcal_per_100g":150,"protein_per_100g":3,"carbs_per_100g":30,"fat_per_100g":1},
        {"name":"Zzqx special curry","count":null,"grams":150,"confidence":0.4,"kcal_per_100g":120,"protein_per_100g":4,"carbs_per_100g":10,"fat_per_100g":7,"alternatives":["Kurma"]}
      ],"question":null}"""

    @Test fun databaseFirstThenAi() {
        val r = FoodMatcher.parse(reply)!!
        val rice = FoodMatcher.toScanned(r.items[0])!!
        assertEquals(FoodMatcher.SOURCE_DB, rice.source)
        assertEquals(256, rice.macros.kcal) // 205 kcal per 160 g -> 200 g
        val curry = FoodMatcher.toScanned(r.items[1], catalog = { null })!!
        assertEquals(FoodMatcher.SOURCE_AI, curry.source)
        assertEquals(180, curry.macros.kcal)
        assertEquals(ScanConfidence.LOW, curry.confidence)
    }

    @Test fun lowConfidenceAsksOneQuestion() {
        val r = FoodMatcher.parse(reply)!!
        assertEquals("Is this zzqx special curry or kurma?", FoodMatcher.question(r))
        assertEquals("How many rotis?", FoodMatcher.question(r.copy(question = "How many rotis?")))
    }

    @Test fun portionsAndLearning() {
        assertEquals(300.0, FoodMatcher.grams(Portion.KATORI, 2.0, 0.0), 0.01)
        assertEquals(120.0, FoodMatcher.grams(Portion.PIECE, 3.0, 40.0), 0.01)
        assertEquals(50.0, FoodMatcher.grams(Portion.GRAMS, 50.0, 0.0), 0.01)
        assertEquals(150.0, FoodMatcher.learn(null, 150.0), 0.01)
        assertEquals(135.0, FoodMatcher.learn(120.0, 170.0), 0.01)
        val learned = FoodMatcher.toScanned(FoodMatcher.parse(reply)!!.items[0], learnedGrams = 80.0)!!
        assertEquals(80.0, learned.amount, 0.01)
    }

    @Test fun badRepliesAreSafe() {
        assertNull(FoodMatcher.parse("no json here"))
        assertEquals(0, FoodMatcher.parse("""{"items":[{"name":"x","grams":-5}]}""")!!.items.size)
        assertNotNull(FoodMatcher.per100(FoodCatalog.items.first()))
    }
}
