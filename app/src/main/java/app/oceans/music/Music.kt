package app.oceans.music

import android.net.Uri
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.IOException
import java.net.URL
import java.net.HttpURLConnection
import java.net.URLEncoder
import java.text.Normalizer

private const val API = "https://api.audius.co/v1"
private fun encode(s: String) = URLEncoder.encode(s, "UTF-8")
fun mediaUri(id: String) = if (id == "demo-pulso") "asset:///pulso.wav"
    else "$API/tracks/" + encode(id) + "/stream?app_name=Oceans"

data class Track(val id: String, val title: String, val artist: String, val art: String = "") {
    fun json() = JSONObject().put("id", id).put("title", title).put("artist", artist).put("art", art)
    fun media() = MediaItem.Builder().setMediaId(id).setUri(mediaUri(id))
        .setMediaMetadata(MediaMetadata.Builder().setTitle(title).setArtist(artist)
            .setArtworkUri(art.takeIf { it.isNotBlank() }?.let(Uri::parse)).build()).build()
    companion object {
        fun from(j: JSONObject) = Track(j.getString("id"), j.getString("title"), j.getString("artist"), j.optString("art"))
    }
}

val demo = Track("demo-pulso", "Pulso azul", "Oceans · Demo sin conexión")

enum class Category(val label: String, val field: String) {
    SONGS("Canciones", "tracks"), ARTISTS("Artistas", "users"), ALBUMS("Álbumes", "albums")
}

data class Result(val id: String, val title: String, val subtitle: String, val art: String, val track: Track? = null)
data class Match(val title: String, val artist: String, val track: Track?)
data class Imported(val name: String, val matches: List<Match>)

object Audius {
    private fun request(path: String): Any {
        val link = URL("$API$path" + (if ('?' in path) "&" else "?") + "app_name=Oceans")
        val connection = link.openConnection() as HttpURLConnection
        try {
            connection.connectTimeout = 10_000
            connection.readTimeout = 15_000
            if (connection.responseCode !in 200..299) throw IOException("Audius HTTP " + connection.responseCode)
            return connection.inputStream.bufferedReader().use { JSONObject(it.readText()).get("data") }
        } finally {
            connection.disconnect()
        }
    }

    private fun artwork(j: JSONObject, key: String = "artwork") =
        j.optJSONObject(key)?.optString("150x150").orEmpty()
    private fun track(j: JSONObject) = Track(j.getString("id"), j.getString("title"),
        j.optJSONObject("user")?.optString("name").orEmpty(), artwork(j))
    private fun allowed(j: JSONObject) = j.optBoolean("is_available", true) &&
        j.optBoolean("is_streamable", true) && (j.optJSONObject("access")?.optBoolean("stream", true) != false) &&
        !j.optBoolean("is_stream_gated") && !j.optBoolean("is_unlisted") &&
        !j.optBoolean("is_delete") && !j.optBoolean("is_scheduled_release")
    private fun JSONArray.objects() = (0 until length()).mapNotNull { optJSONObject(it) }

    private fun searchCatalog(query: String) = request("/search/full?query=" + encode(query)) as JSONObject

    private fun results(body: JSONObject, category: Category): List<Result> {
        val rows = body.optJSONArray(category.field)?.objects().orEmpty()
        return when (category) {
            Category.SONGS -> rows.filter(::allowed).map { track(it).result() }
            Category.ARTISTS -> rows.filter(::allowed).map {
                Result(it.getString("id"), it.getString("name"), "@" + it.optString("handle"), artwork(it, "profile_picture"))
            }
            Category.ALBUMS -> rows.filter(::allowed).map {
                Result(it.getString("id"), it.getString("playlist_name"),
                    it.optJSONObject("user")?.optString("name").orEmpty(), artwork(it))
            }
        }.distinctBy { it.id }.take(40)
    }

    suspend fun search(query: String) = withContext(Dispatchers.IO) {
        val body = searchCatalog(query)
        Category.entries.associateWith { results(body, it) }
    }

    suspend fun tracks(id: String, category: Category) = withContext(Dispatchers.IO) {
        val route = if (category == Category.ARTISTS) "users" else "playlists"
        (request("/$route/" + encode(id) + "/tracks") as JSONArray).objects().filter(::allowed).map { track(it).result() }
    }

    private fun normalized(value: String) = Normalizer.normalize(value, Normalizer.Form.NFD)
        .lowercase().replace(Regex("\\p{M}+"), "").replace(Regex("[^\\p{L}\\p{N}]+"), " ").trim()

    suspend fun importLink(value: String) = withContext(Dispatchers.IO) {
        val uri = Uri.parse(value.trim())
        require(uri.scheme == "https" && uri.host in setOf("audius.co", "www.audius.co") &&
            uri.pathSegments.getOrNull(1) in setOf("playlist", "album")) {
            "Usa un enlace público de una playlist o álbum de Audius."
        }
        val response = request("/resolve?url=" + encode(value.trim()))
        val info = when (response) {
            is JSONObject -> response
            is JSONArray -> response.getJSONObject(0)
            else -> throw IOException("Lista no disponible")
        }
        val source = (request("/playlists/" + info.getString("id") + "/tracks") as JSONArray).objects()
        val matches = source.map { item ->
            val original = track(item)
            val match = original.takeIf { allowed(item) }
                ?: results(searchCatalog(original.title + " " + original.artist), Category.SONGS).mapNotNull { it.track }
                    .firstOrNull { normalized(it.title) == normalized(original.title) && normalized(it.artist) == normalized(original.artist) }
            Match(original.title, original.artist, match)
        }
        Imported(info.getString("playlist_name"), matches)
    }
}

fun Track.result() = Result(id, title, artist, art, this)

data class LyricWord(val start: Long, val text: String)
data class LyricLine(val start: Long, val text: String, val words: List<LyricWord>)

fun parseLrc(source: String): List<LyricLine> {
    val lineTag = Regex("\\[(\\d+):(\\d{2})(?:[.:](\\d{1,3}))?\\]")
    val wordTag = Regex("<(\\d+):(\\d{2})(?:[.:](\\d{1,3}))?>")
    val offset = Regex("(?m)^\\[offset:([+-]?\\d+)\\]").find(source)
        ?.groupValues?.get(1)?.toLongOrNull() ?: 0L
    fun stamp(match: MatchResult) = (match.groupValues[1].toLong() * 60 + match.groupValues[2].toLong()) *
        1000 + match.groupValues[3].padEnd(3, '0').toLong() + offset
    return source.lineSequence().flatMap { line ->
        val timestamps = lineTag.findAll(line).toList()
        val content = lineTag.replace(line, "").trim()
        val tags = wordTag.findAll(content).toList()
        val words = tags.mapIndexedNotNull { i, tag ->
            val word = content.substring(tag.range.last + 1, tags.getOrNull(i + 1)?.range?.first ?: content.length)
            word.takeIf { it.isNotBlank() }?.let { LyricWord(stamp(tag), it) }
        }
        timestamps.asSequence().map { LyricLine(stamp(it), wordTag.replace(content, ""), words) }
    }.sortedBy { it.start }.toList()
}


