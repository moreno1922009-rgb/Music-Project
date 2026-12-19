package com.mochyy.mochymusic.ui.oceans

import kotlinx.serialization.json.Json
import org.junit.Assert.*
import org.junit.Test

class TogetherTest {
    @Test fun aliasesAcceptSharedHandles() {
        assertEquals("mar_7", cleanAlias(" @Mar_7 "))
        assertEquals("a".repeat(24), cleanAlias("a".repeat(25)))
    }

    @Test fun scoreCountsDistinctSharedTastes() {
        assertEquals(33, compatibility("folk,POP, pop", "pop,Rock"))
        assertEquals(100, compatibility("Pop", "pop"))
        assertEquals(0, compatibility("jazz", "folk"))
        assertNull(compatibility("", "rock"))
    }

    @Test fun liveReplyWithoutDirectoryPreservesMilliseconds() {
        val response = """{"active":{"room":"abc","title":"Sol","host":false,"members":2,
            "tracks":[],"live":{"track":{"id":"123456789ab","title":"Sol","artist":"Mar"},
            "ms":47312,"playing":true}}}"""
        val page = Json.decodeFromString(TogetherPage.serializer(), response)
        assertEquals(47312L, page.active?.live?.ms)
        assertTrue(page.people.isEmpty())
    }
}
