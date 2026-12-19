package com.mochyy.mochymusic.playback.queues

import java.text.Normalizer

// The provider does not always include a genre. Keep ambiguous tracks eligible.
internal enum class RadioStyle(val family: String, val labels: String) {
    REGGAETON("urban", "reggaeton|regueton|perreo|dembow"),
    RAP("urban", "trap|hip hop|hiphop|rap"),
    SALSA("tropical", "salsa|salsaton"),
    CUMBIA("tropical", "cumbia|champeta"),
    MERENGUE("tropical", "merengue|bachata"),
    VALLENATO("vallenato", "vallenato"),
    REGIONAL("regional", "regional mexicano|corridos?|ranchera|banda sinaloense"),
    ROCK("rock", "rock|metal|punk|grunge"),
    ELECTRONIC("electronic", "musica electronica|electronic|edm|techno|house mix"),
    POP("pop", "pop|k pop|indie"),
    SOUL("soul", "r b|soul|jazz|lo fi"),
    CLASSICAL("classical", "musica clasica|classical"),
    AFRO("afro", "afrobeats|afrobeat"),
    FOLK("folk", "folk"),
    GOSPEL("gospel", "gospel");

    val pattern = Regex("""\b(?:$labels)\b""")
}

private val marks = Regex("""\p{M}+""")
private val separators = Regex("[^a-z0-9]+")
private fun String.normalized(): String = Normalizer.normalize(lowercase(), Normalizer.Form.NFD)
    .replace(marks, "").replace(separators, " ").trim()

private fun labelStyle(text: String): RadioStyle? {
    val normalized = text.normalized()
    return RadioStyle.entries.filter { it.pattern.containsMatchIn(normalized) }.singleOrNull()
}

// A last resort for stations opened outside Home. Track-specific evidence takes priority.
private val artistHints = buildMap {
    fun remember(style: RadioStyle, names: String) = names.split('|').forEach { put(it, style) }
    remember(RadioStyle.REGGAETON, "feid|karol g|j balvin|daddy yankee|wisin|yandel|wisin y yandel|don omar|maluma|rauw alejandro|plan b|bad bunny|ozuna|nicky jam|chencho corleone")
    remember(RadioStyle.SALSA, "grupo niche|hector lavoe|frankie ruiz|marc anthony|joe arroyo|celia cruz|willie colon|el gran combo de puerto rico|gilberto santa rosa|victor manuelle|guayacan orquesta")
    remember(RadioStyle.VALLENATO, "diomedes diaz|silvestre dangond|binomio de oro de america|los diablitos")
    remember(RadioStyle.MERENGUE, "aventura|romeo santos|prince royce|elvis crespo")
}

internal class RadioCatalog(
    buckets: Map<String, List<String>> = emptyMap(),
    primaryArtists: Map<String, String> = emptyMap(),
) {
    // Never infer a style from a result that appeared in conflicting searches.
    private val byId = buckets.flatMap { (genre, ids) ->
        val style = labelStyle(genre) ?: return@flatMap emptyList()
        ids.map { it to style }
    }.groupBy({ it.first }, { it.second }).mapValues { it.value.distinct().singleOrNull() }

    // Two distinct tracks from the same search are stronger evidence than one appearance.
    private val byArtist = primaryArtists.entries.groupBy({ it.value.normalized() }, { byId[it.key] })
        .filter { (artist, styles) -> artist.isNotEmpty() && styles.size >= 2 }
        .mapValues { (_, styles) -> styles.distinct().singleOrNull() }

    private data class Track(val id: String, val title: String, val album: String?, val artist: String)
    // Both queue filtering and ranking inspect the same songs, especially the radio seed.
    private val recent = object : LinkedHashMap<Track, RadioStyle?>(128, .75f, true) {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<Track, RadioStyle?>?) = size > 128
    }

    fun style(id: String, title: String, album: String?, artist: String): RadioStyle? {
        val key = Track(id, title, album, artist)
        synchronized(recent) { if (recent.containsKey(key)) return recent[key] }
        val name = artist.substringBefore(',').normalized()
        val result = labelStyle(title) ?: album?.let(::labelStyle) ?: byId[id] ?: byArtist[name] ?: artistHints[name]
        synchronized(recent) { recent[key] = result }
        return result
    }

    companion object {
        @Volatile var current = RadioCatalog()
    }
}

internal fun RadioStyle?.accepts(other: RadioStyle?): Boolean =
    this == null || other == null || family == other.family

internal fun <T> List<T>.stationMix(limit: Int, style: (T) -> RadioStyle?): List<T> {
    val anchor = firstNotNullOfOrNull(style) ?: return take(limit)
    return filter { anchor.accepts(style(it)) }.sortedBy { style(it) != anchor }.take(limit)
}
