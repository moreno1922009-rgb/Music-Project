package com.mochyy.mochymusic.ui.oceans

import kotlinx.serialization.Serializable
import kotlin.math.roundToInt

@Serializable internal data class TogetherTrack(val id: String, val title: String, val artist: String)
@Serializable internal data class TogetherEntry(val entry: String, val track: TogetherTrack, val editable: Boolean)
@Serializable internal data class Broadcast(val track: TogetherTrack, val ms: Long, val playing: Boolean)
@Serializable internal data class TogetherRoom(
    val room: String, val title: String, val host: Boolean = false, val members: Int = 0,
    val tracks: List<TogetherEntry> = emptyList(), val live: Broadcast? = null,
)
@Serializable internal data class MusicProfile(val alias: String, val tastes: String, val following: Boolean = false)
@Serializable internal data class TogetherPage(
    val mine: MusicProfile? = null, val people: List<MusicProfile> = emptyList(),
    val rooms: List<TogetherRoom> = emptyList(), val active: TogetherRoom? = null,
)

internal fun compatibility(a: String, b: String): Int? {
    fun tags(raw: String) = raw.lowercase().split(',').map { it.trim() }.filter { it.isNotBlank() }.toSet()
    val mine = tags(a)
    val theirs = tags(b)
    if (mine.isEmpty() || theirs.isEmpty()) return null
    return (100.0 * mine.intersect(theirs).size / mine.union(theirs).size).roundToInt()
}

internal fun cleanAlias(value: String): String =
    value.trim().removePrefix("@").lowercase().filter { it in 'a'..'z' || it in '0'..'9' || it == '_' }.take(24)
