package com.mochyy.mochymusic.ui.oceans

import java.text.Normalizer
import java.util.Locale

internal class OceanSearchIndex<T>(entries: Sequence<T>, text: (T) -> String) {
    private val indexed = entries.map { it to oceanSearchWords(text(it)) }.toList()

    // Keep a bounded set of candidates. Equal scores retain the catalogue order (downloads first).
    fun matches(query: String, limit: Int = 5): List<T> {
        val terms = oceanSearchWords(query)
        if (terms.isEmpty()) return emptyList()
        val best = mutableListOf<Pair<T, Int>>()
        candidates@ for ((entry, words) in indexed) {
            var score = 0
            for (term in terms) {
                score += when {
                    words.any { it == term } -> 3
                    words.any { it.startsWith(term) } -> 2
                    term.length >= 3 && words.any { word ->
                        (-1..1).any { adjustment -> nearOceanWord(term, word.take(term.length + adjustment)) }
                    } -> 1
                    else -> continue@candidates
                }
            }
            val position = best.indexOfFirst { it.second < score }.let { if (it == -1) best.size else it }
            if (position < limit) {
                best.add(position, entry to score)
                if (best.size > limit) best.removeAt(5)
            }
        }
        return best.map { it.first }
    }
}

private val oceanAccents = Regex("\\p{M}+")
private val oceanWordBreak = Regex("[^\\p{L}\\p{N}]+")

private fun oceanSearchWords(value: String) = Normalizer.normalize(value, Normalizer.Form.NFD)
    .replace(oceanAccents, "").lowercase(Locale.ROOT).split(oceanWordBreak).filter { it.isNotEmpty() }

private fun nearOceanWord(a: String, b: String): Boolean {
    if (kotlin.math.abs(a.length - b.length) > 1) return false
    val i = (0 until minOf(a.length, b.length)).firstOrNull { a[it] != b[it] } ?: return true
    return when {
        a.length > b.length -> a.substring(i + 1) == b.substring(i)
        b.length > a.length -> a.substring(i) == b.substring(i + 1)
        a.substring(i + 1) == b.substring(i + 1) -> true
        i + 1 < a.length -> a[i] == b[i + 1] && a[i + 1] == b[i] &&
            a.substring(i + 2) == b.substring(i + 2)
        else -> false
    }
}
