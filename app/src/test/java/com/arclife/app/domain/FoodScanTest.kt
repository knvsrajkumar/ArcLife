package com.arclife.app.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class FoodScanTest {

    // ---- Image downscale sizing ----
    @Test fun landscapeLongSideBecomes1024() {
        assertEquals(1024 to 768, ImageSizing.targetSize(4000, 3000))
    }

    @Test fun portraitLongSideBecomes1024() {
        assertEquals(576 to 1024, ImageSizing.targetSize(2160, 3840))
    }

    @Test fun smallImageIsNeverUpscaled() {
        assertEquals(800 to 600, ImageSizing.targetSize(800, 600))
        assertEquals(1024 to 1024, ImageSizing.targetSize(1024, 1024))
    }

    @Test fun extremeAspectKeepsAtLeastOnePixel() {
        val (w, h) = ImageSizing.targetSize(10000, 3)
        assertEquals(1024, w)
        assertEquals(1, h)
    }

    @Test fun sampleSizeKeepsLongSideAboveTarget() {
        assertEquals(2, ImageSizing.sampleSize(4000, 3000))   // 2000 >= 1024, 1000 < 1024
        assertEquals(1, ImageSizing.sampleSize(1500, 1000))
        assertEquals(4, ImageSizing.sampleSize(4096, 4096))
        assertTrue(4000 / ImageSizing.sampleSize(4000, 3000) >= 1024)
    }

    // ---- Response validation ----
    @Test fun parsesValidReplyInsideFences() {
        val reply = """Here you go:
            ```json
            {"readable":true,"note":"","items":[
              {"name":"Idli","amount":2,"unit":"piece","kcal":116,"protein_g":4,"carbs_g":24,"fat_g":0.4,"confidence":"high"},
              {"name":"Sambar","amount":150,"unit":"g","kcal":105,"protein_g":5,"carbs_g":15,"fat_g":3,"confidence":"medium"}
            ]}
            ```"""
        val r = FoodScanParser.parse(reply) as FoodScanResult.Items
        assertEquals(2, r.items.size)
        assertEquals("Idli", r.items[0].name)
        assertEquals(PortionUnit.PIECES, r.items[0].unit)
        assertEquals(ScanConfidence.HIGH, r.items[0].confidence)
        assertEquals(PortionUnit.GRAMS, r.items[1].unit)
        assertEquals(ScanConfidence.MEDIUM, r.items[1].confidence)
    }

    @Test fun dropsInvalidItemsKeepsGoodOnes() {
        val reply = """{"items":[
            {"name":"","amount":100,"kcal":100},
            {"name":"Rock","amount":-5,"kcal":100},
            {"name":"Huge","amount":100,"kcal":999999},
            {"name":"Apple","amount":182,"unit":"g","kcal":95,"protein_g":0.5,"carbs_g":25,"fat_g":0.3}
        ]}"""
        val r = FoodScanParser.parse(reply) as FoodScanResult.Items
        assertEquals(listOf("Apple"), r.items.map { it.name })
    }

    @Test fun unreadableWhenNoJsonOrNoItems() {
        assertTrue(FoodScanParser.parse("sorry, I can't help") is FoodScanResult.Unreadable)
        assertTrue(FoodScanParser.parse("""{"readable":false,"items":[]}""") is FoodScanResult.Unreadable)
        assertTrue(FoodScanParser.parse("{broken json") is FoodScanResult.Unreadable)
    }

    @Test fun mismatchedCaloriesLowerConfidence() {
        // 10 g protein + 10 g carbs = 80 kcal, but the model said 900.
        val r = FoodScanParser.parse("""{"items":[{"name":"X","amount":100,"kcal":900,"protein_g":10,"carbs_g":10,"fat_g":0,"confidence":"high"}]}""")
        assertEquals(ScanConfidence.LOW, (r as FoodScanResult.Items).items[0].confidence)
    }

    @Test fun numericConfidenceAndStringNumbersAccepted() {
        val r = FoodScanParser.parse("""{"items":[{"name":"Rice","amount":"160","kcal":"205","protein_g":4.3,"carbs_g":45,"fat_g":0.4,"confidence":0.9}]}""")
        val item = (r as FoodScanResult.Items).items[0]
        assertEquals(160.0, item.amount, 0.0)
        assertEquals(205, item.macros.kcal)
        assertEquals(ScanConfidence.HIGH, item.confidence)
    }

    @Test fun namesAreCleanedAndCapped() {
        assertEquals("Paneer tikka", FoodScanParser.cleanName("  Paneer\ntikka "))
        assertEquals(FoodScanParser.MAX_NAME, FoodScanParser.cleanName("x".repeat(200))!!.length)
        assertNull(FoodScanParser.cleanName("   "))
    }

    @Test fun miniJsonHandlesEscapesAndNesting() {
        @Suppress("UNCHECKED_CAST")
        val m = MiniJson.parse("""{"a":"x\"yA","b":[1,2,{"c":null}],"d":true}""") as Map<String, Any?>
        assertEquals("x\"yA", m["a"])
        assertEquals(true, m["d"])
        assertEquals(3, (m["b"] as List<*>).size)
    }

    // ---- Portion scaling ----
    @Test fun portionScalesLinearly() {
        val m = PortionScaler.scale(Macros(200, 10.0, 20.0, 5.0), 100.0, 150.0)
        assertEquals(Macros(300, 15.0, 30.0, 7.5), m)
    }

    @Test fun per100gScaling() {
        val per100 = Macros(500, 6.0, 60.0, 20.0)
        assertEquals(Macros(175, 2.1, 21.0, 7.0), PortionScaler.fromPer100g(per100, 35.0))
    }

    @Test fun invalidFromAmountReturnsOriginal() {
        val m = Macros(100, 1.0, 1.0, 1.0)
        assertEquals(m, PortionScaler.scale(m, 0.0, 50.0))
        assertFalse(PortionScaler.isValidAmount(0.0))
        assertFalse(PortionScaler.isValidAmount(null))
        assertTrue(PortionScaler.isValidAmount(250.0))
    }

    // ---- Label text ----
    @Test fun labelParserReadsPer100g() {
        val text = """Nutrition information
            Typical values per 100 g
            Energy 2100 kJ / 502 kcal
            Fat 25 g
            of which saturates 12 g
            Carbohydrate 60 g
            Protein 6.5 g"""
        val m = NutritionLabelParser.parse(text)
        assertNotNull(m)
        assertEquals(502, m!!.kcal)
        assertEquals(25.0, m.fatG, 0.0)
        assertEquals(60.0, m.carbsG, 0.0)
        assertEquals(6.5, m.proteinG, 0.0)
        assertTrue(NutritionLabelParser.isPer100(text))
    }

    @Test fun labelParserConvertsKj() {
        val m = NutritionLabelParser.parse("Energy 418 kJ\nProtein 3 g")
        assertEquals(100, m!!.kcal)
    }

    @Test fun labelParserNullWithoutEnergy() {
        assertNull(NutritionLabelParser.parse("Ingredients: wheat, sugar"))
    }

    // ---- Errors ----
    @Test fun httpCodesMapToFriendlyFailures() {
        assertEquals(ScanFailure.UNAUTHORIZED, ScanFailure.fromHttp(401))
        assertEquals(ScanFailure.RATE_LIMITED, ScanFailure.fromHttp(429))
        assertEquals(ScanFailure.UNREADABLE_IMAGE, ScanFailure.fromHttp(400))
        assertEquals(ScanFailure.TIMEOUT, ScanFailure.fromHttp(504))
        assertEquals(ScanFailure.SERVER, ScanFailure.fromHttp(500))
        ScanFailure.entries.forEach { assertTrue(it.message.isNotBlank()) }
        assertTrue(ScanFailure.UNAUTHORIZED.message.contains("ARC AI"))
        assertTrue(ScanFailure.RATE_LIMITED.message.contains("Premium"))
    }
}
