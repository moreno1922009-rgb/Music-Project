package com.mochyy.mochymusic.ui.oceans

internal data class MixCandidate<T>(val track: T, val group: Int, val artist: String, val score: Int, val reason: String)

// Each 20 places aim for 45/30/15/10. Borrow empty slots from the strongest remaining group.
internal fun <T> oceanMix(candidates: List<MixCandidate<T>>, explore: Boolean): List<MixCandidate<T>> {
    val cycle = if (explore) listOf(2,1,2,3,0,2,1,2,3,1)
        else listOf(0,1,0,2,1,0,3,0,1,0,2,0,1,0,3,1,0,2,1,0)
    val pools = List(4) { group -> candidates.filter { it.group == group }.sortedByDescending { it.score }.toMutableList() }
    val result = mutableListOf<MixCandidate<T>>()
    repeat(minOf(80, candidates.size)) { slot ->
        val preferred = pools[cycle[slot % cycle.size]]
        val pool = if (preferred.isNotEmpty()) preferred else pools.filter { it.isNotEmpty() }.maxBy { it.first().score }
        val previous = result.lastOrNull()?.artist
        val next = pool.indexOfFirst { it.artist != previous }.coerceAtLeast(0)
        result += pool.removeAt(next)
    }
    return result
}

// Interleave sources so one prolific artist or genre cannot fill the first screen.
internal fun <T : Any> weaveTracks(sources: List<List<T>>): List<T> = buildList {
    repeat(sources.maxOfOrNull { it.size } ?: 0) { index ->
        sources.forEach { source -> source.getOrNull(index)?.let { add(it) } }
    }
}
