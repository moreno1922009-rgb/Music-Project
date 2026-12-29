package com.mochyy.mochymusic.ui.oceans

import com.music.innertube.models.ArtistItem
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class OceansTasteTest {
    private val artists = (1..5).map { ArtistItem("id$it", "Artist $it", null, shuffleEndpoint = null, radioEndpoint = null) }
    private val genres = listOf("Reguetón", "Pop", "Salsa")

    @Test fun threeDistinctArtistsAndGenresCompleteOnboarding() {
        assertFalse(OceansTaste(artists.take(2) + artists.first(), genres).complete)
        assertFalse(OceansTaste(artists, genres.take(2) + genres.first()).complete)
        assertTrue(OceansTaste(artists.take(3), genres).complete)
    }

    @Test fun cloudAcceptsThreeOrMoreDistinctArtistsAndGenres() {
        for (count in 3..5) assertTrue(OceansTaste(artists.take(count), genres).canSync)
        assertFalse(OceansTaste(artists.take(2), genres).canSync)
        assertFalse(OceansTaste(artists, genres.take(2)).canSync)
    }

    @Test fun cloudRejectsDuplicateSelections() {
        assertFalse(OceansTaste(artists.take(3) + artists.first(), genres).canSync)
        assertFalse(OceansTaste(artists, genres + genres.first()).canSync)
    }
}
