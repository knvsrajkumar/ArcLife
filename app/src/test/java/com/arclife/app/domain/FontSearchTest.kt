package com.arclife.app.domain

import kotlinx.coroutines.delay
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class FontSearchTest {

    @Test fun onlyTheLastQueryRunsAfterTheQuietTime() = runBlocking {
        val ran = mutableListOf<String>()
        val d = Debouncer(this, Debouncer.FONT_SEARCH_MS)
        for (q in listOf("r", "ra", "raj")) {
            d.submit { ran += q }
            delay(20)
        }
        assertTrue("nothing may run before the quiet time", ran.isEmpty())
        delay(Debouncer.FONT_SEARCH_MS + 150)
        assertEquals(listOf("raj"), ran)
    }

    @Test fun cancelStopsAPendingSearch() = runBlocking {
        var ran = false
        val d = Debouncer(this, 50)
        d.submit { ran = true }
        d.cancel()
        delay(120)
        assertTrue(!ran)
    }

    @Test fun filterFindsByNameCategoryAndKeepsSourceOrder() {
        val source = FontCatalog.all
        val hits = FontCatalog.search("raj", null, source)
        assertTrue(hits.any { it.id == FontCatalog.RAJDHANI })
        assertEquals(hits, source.filter { it in hits })
        assertEquals(source, FontCatalog.search("", null, source))
        assertTrue(FontCatalog.search("zzzz-no-font", null, source).isEmpty())
    }
}
