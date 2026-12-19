package com.mochyy.mochymusic.ui.oceans

import org.junit.Assert.assertEquals
import org.junit.Test

class OceanMixTest {
    @Test fun tracksShareSpaceEvenWithSparseSources() {
        assertEquals(listOf("A1", "B1", "A2", "A3"),
            weaveTracks(listOf(listOf("A1", "A2", "A3"), emptyList(), listOf("B1"))))
        assertEquals(emptyList<String>(), weaveTracks<String>(emptyList()))
    }

    private val pool = (0..3).flatMap { group ->
        (1..12).map { MixCandidate("$group-$it", group, "artist-$it", it, "") }
    }

    @Test fun quotasAndDiscovery() {
        fun counts(explore: Boolean) = oceanMix(pool, explore).take(20).groupingBy { it.group }.eachCount().toSortedMap().values.toList()
        assertEquals(listOf(9, 6, 3, 2), counts(false))
        assertEquals(listOf(2, 6, 8, 4), counts(true))
    }

    @Test fun emptyAndSparsePoolsPreserveTracks() {
        assertEquals(emptyList<MixCandidate<String>>(), oceanMix<String>(emptyList(), true))
        val one = pool.filter { it.group == 3 }
        assertEquals(one.reversed(), oceanMix(one, false))
        assertEquals(pool.map { it.track }.toSet(), oceanMix(pool, true).map { it.track }.toSet())
    }

    @Test fun separatesRepeatArtistsWithoutDroppingTracks() {
        val tracks = listOf("A", "B", "A", "C", "B", "D", "A")
            .mapIndexed { i, artist -> MixCandidate(i, 0, artist, 10 - i, "") }
        val mix = oceanMix(tracks, false)
        assertEquals(listOf("A", "B", "C", "D"), mix.take(4).map { it.artist })
        assertEquals(tracks.map { it.track }, mix.map { it.track }.sorted())
    }

    @Test fun searchCanShowFortyFromFirstLetter() {
        val items = (1..100).map { "Luna $it" }
        assertEquals(items.take(40), OceanSearchIndex(items.asSequence()) { it }.matches("l", 40))
    }
}
