package com.mochyy.mochymusic.ui.oceans

import org.junit.Assert.assertEquals
import org.junit.Test

class OceanSearchIndexTest {
    private val songs = listOf("Días de sol", "Sol", "Soledad", "Sol de verano", "La música", "Viento del mar")
    private val index = OceanSearchIndex(songs.asSequence()) { it }

    @Test fun firstLetterAndShortTitles() {
        assertEquals(listOf("Días de sol", "Sol", "Soledad", "Sol de verano"), index.matches("s"))
        assertEquals("Soledad", index.matches("soled").first())
    }

    @Test fun ignoresAccentsAndCaseAndMatchesAllTerms() {
        assertEquals(listOf("Días de sol"), index.matches("SOL dias"))
        assertEquals(listOf("La música"), index.matches("MUSICA"))
        assertEquals(emptyList<String>(), index.matches("sol lluvia"))
        assertEquals(emptyList<String>(), index.matches("…"))
    }

    @Test fun correctsOneMissingExtraOrTransposedLetter() {
        for (q in listOf("msica", "mussica", "muic", "muscia", "musika")) {
            assertEquals(q, "La música", index.matches(q).first())
        }
    }

    @Test fun keepsBestFiveInStableOrderEvenIfExactMatchIsLast() {
        val many = (1..100).map { "Lunares $it" } + "Luna"
        val results = OceanSearchIndex(many.asSequence()) { it }.matches("luna")
        assertEquals(listOf("Luna") + many.take(4), results)
    }

    @Test fun normalizationIsReusedAcrossKeystrokes() {
        var normalized = 0
        val ready = OceanSearchIndex(songs.asSequence()) { normalized++; it }
        for (q in listOf("s", "so", "sol", "sole", "soled")) ready.matches(q)
        assertEquals(songs.size, normalized)
    }
}
