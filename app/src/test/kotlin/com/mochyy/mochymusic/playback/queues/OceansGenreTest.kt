package com.mochyy.mochymusic.playback.queues

import org.junit.Assert.*
import org.junit.Test

class OceansGenreTest {
    private val catalog = RadioCatalog(mapOf(
        "Reguetón" to listOf("a", "shared"), "Salsa" to listOf("b", "shared")
    ))

    @Test fun mismatchedStationsAndUnknownTracks() {
        val urban = catalog.style("a", "Sol", null, "")
        val salsa = catalog.style("b", "Mar", null, "")
        assertEquals(RadioStyle.REGGAETON, urban)
        assertEquals(RadioStyle.SALSA, salsa)
        assertFalse(urban.accepts(salsa))
        assertFalse(salsa.accepts(urban))
        assertTrue(urban.accepts(RadioStyle.RAP))
        assertNull(catalog.style("shared", "Azul", null, ""))
        assertTrue(urban.accepts(null))
    }

    @Test fun versionOverridesArtistAndLookupHandlesAccents() {
        assertEquals(RadioStyle.SALSA, catalog.style("a", "Sol (Versión salsa)", null, "Feid"))
        assertEquals(RadioStyle.REGGAETON, catalog.style("x", "Reggaeton", null, ""))
        assertEquals(RadioStyle.SALSA, catalog.style("y", "Periódico de ayer", null, "Héctor Lavoe"))
        assertEquals(RadioStyle.REGGAETON, catalog.style("z", "Luna", null, "Feid, ATL Jacob"))
    }

    @Test fun repeatedArtistEvidenceGeneralizesOnlyForConsistentStyles() {
        val buckets = mapOf("Jazz" to listOf("one", "two"), "Metal" to listOf("three"))
        val consistent = RadioCatalog(buckets, mapOf("one" to "Río", "two" to "Rio"))
        assertEquals(RadioStyle.SOUL, consistent.style("new", "Olas", null, "Río"))
        val ambiguous = RadioCatalog(buckets, mapOf("one" to "Río", "three" to "Rio"))
        assertNull(ambiguous.style("new", "Olas", null, "Río"))
    }

    @Test fun cachedStyleRespectsMetadataAndCatalogChanges() {
        val other = RadioCatalog(mapOf("Salsa" to listOf("a")))
        assertEquals(RadioStyle.REGGAETON, catalog.style("a", "Sol", null, ""))
        assertEquals(RadioStyle.SALSA, catalog.style("a", "Sol (salsa)", null, ""))
        assertEquals(RadioStyle.SALSA, other.style("a", "Sol", null, ""))
        repeat(180) { catalog.style("unknown-$it", "Mar", null, "") }
        assertEquals(RadioStyle.REGGAETON, catalog.style("a", "Sol", null, ""))
    }

    @Test fun automaticMixStaysWithTheFirstRecognizedStyle() {
        val list = listOf(null, RadioStyle.REGGAETON, RadioStyle.SALSA, RadioStyle.REGGAETON)
        assertEquals(listOf(RadioStyle.REGGAETON, RadioStyle.REGGAETON, null), list.stationMix(3) { it })
        assertEquals(listOf(1, 2), listOf(1, 2, 3).stationMix(2) { null })
    }
}
