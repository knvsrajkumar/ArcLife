package com.arclife.app.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class MovieThemesTest {

    @Test fun movieThemesComeFirstAndCoverAllPacksWithOthers() {
        assertEquals(31, ThemePacks.movies.size)
        assertTrue(ThemePacks.movies.any { it.packId == ThemePacks.DOOM })
        assertEquals(ThemePacks.all.size, ThemePacks.movies.size + ThemePacks.others.size)
        assertTrue(ThemePacks.others.none { it.packId in ThemePacks.movieIds })
        assertEquals(ThemePacks.default, ThemePacks.movies.first())
    }
}
