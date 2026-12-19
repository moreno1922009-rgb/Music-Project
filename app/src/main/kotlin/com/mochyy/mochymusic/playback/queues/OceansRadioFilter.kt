package com.mochyy.mochymusic.playback.queues

import androidx.media3.common.MediaItem
import java.text.Normalizer
import java.util.Locale

private val modifiedSpeed = Regex(
    """\b(?:slowed|sped[ -]*up|speed[ -]*up|speeded[ -]*up)\b""",
    RegexOption.IGNORE_CASE,
)
private val versionSuffix = Regex(
    """\s*(?:\([^()]*\)|\[[^\[\]]*\]|\s[-–—]\s[^-–—]+)$""",
)
private val versionWords = Regex("""\b(?:remix|version|edit|remaster(?:ed)?|live|acoustic|nightcore|official)\b""")
private val marks = Regex("""\p{M}+""")
private val nonWords = Regex("""[^\p{L}\p{N}]+""")

internal fun MediaItem.radioStyle(): RadioStyle? = with(mediaMetadata) {
    RadioCatalog.current.style(mediaId, title?.toString().orEmpty(), albumTitle?.toString(),
        artist?.toString().orEmpty())
}

internal fun MediaItem.allowedInOceansRadio(reference: MediaItem?): Boolean {
    val title = mediaMetadata.title?.toString().orEmpty()
    if (modifiedSpeed.containsMatchIn(title)) return false
    if (reference == null) return true
    if (mediaId == reference.mediaId || !reference.radioStyle().accepts(radioStyle())) return false
    val referenceTitle = reference.mediaMetadata.title?.toString().orEmpty()
    val key = title.radioTitle()
    if (key.isBlank() || key != referenceTitle.radioTitle()) return true
    val artist = mediaMetadata.artist?.toString().orEmpty().radioKey()
    val referenceArtist = reference.mediaMetadata.artist?.toString().orEmpty().radioKey()
    return artist.isEmpty() || referenceArtist.isEmpty() || artist != referenceArtist
}

private fun String.radioTitle(): String {
    val lowered = lowercase(Locale.ROOT)
    val suffix = versionSuffix.find(lowered)
    val title = if (suffix != null && versionWords.containsMatchIn(suffix.value)) {
        lowered.substring(0, suffix.range.first)
    } else lowered
    return title.radioKey()
}

private fun String.radioKey(): String = Normalizer.normalize(this, Normalizer.Form.NFD)
    .replace(marks, "").lowercase(Locale.ROOT).replace(nonWords, " ").trim()
