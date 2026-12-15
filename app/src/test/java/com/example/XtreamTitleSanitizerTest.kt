package com.example

import com.example.data.remote.tmdb.XtreamTitleSanitizer
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class XtreamTitleSanitizerTest {

    @Test
    fun `strips country prefix, quality tags, and extracts parenthesized year`() {
        val result = XtreamTitleSanitizer.sanitize("IT | Dune: Part Two (2024) 4K HEVC")
        assertEquals("Dune: Part Two", result.cleanTitle)
        assertEquals(2024, result.year)
        assertTrue(result.detectedTags.contains("4K"))
        assertTrue(result.detectedTags.contains("HEVC"))
    }

    @Test
    fun `strips multi bracket tags and english prefix`() {
        val result = XtreamTitleSanitizer.sanitize("[MULTI] EN - Oppenheimer [2023] FHD 1080p H265")
        assertEquals("Oppenheimer", result.cleanTitle)
        assertEquals(2023, result.year)
        assertTrue(result.detectedTags.contains("MULTI"))
        assertTrue(result.detectedTags.contains("FHD"))
    }

    @Test
    fun `preserves numeric movie titles while extracting release year`() {
        val result = XtreamTitleSanitizer.sanitize("SKY CINEMA | 1917 (2019) [SUB ITA]")
        assertEquals("1917", result.cleanTitle)
        assertEquals(2019, result.year)
        assertTrue(result.detectedTags.contains("SUB ITA"))
    }

    @Test
    fun `extracts trailing release year when not parenthesized`() {
        val result = XtreamTitleSanitizer.sanitize("IT-TOP | Interstellar 2014 2160p BluRay")
        assertEquals("Interstellar", result.cleanTitle)
        assertEquals(2014, result.year)
    }

    @Test
    fun `uses fallback year when stream title omits year`() {
        val result = XtreamTitleSanitizer.sanitize("US: Breaking Bad UHD HDR10", fallbackYear = "2008-01-20")
        assertEquals("Breaking Bad", result.cleanTitle)
        assertEquals(2008, result.year)
    }

    @Test
    fun `returns null year when neither title nor fallback contains year`() {
        val result = XtreamTitleSanitizer.sanitize("EN - Severance 4K")
        assertEquals("Severance", result.cleanTitle)
        assertNull(result.year)
    }
}
