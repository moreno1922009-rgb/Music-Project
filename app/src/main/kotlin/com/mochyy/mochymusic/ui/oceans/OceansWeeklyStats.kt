package com.mochyy.mochymusic.ui.oceans

import android.content.Context
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.navigation.NavController
import com.mochyy.mochymusic.LocalDatabase
import com.mochyy.mochymusic.db.entities.EventWithSong
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.decodeFromString
import kotlinx.serialization.json.*
import java.io.File
import java.time.*
import java.time.format.DateTimeFormatter
import java.time.temporal.TemporalAdjusters
import java.util.Locale

@Serializable
private data class ImportedListen(val time: String, val ms: Long, val title: String, val artist: String, val uri: String = "")
private data class Listen(val day: LocalDate, val ms: Long, val title: String, val artist: String, val art: String?, val id: String?)
private data class Ranked(val name: String, val artist: String, val ms: Long, val plays: Int, val art: String?, val id: String?)
private data class Week(val start: LocalDate, val ms: Long, val topSong: Ranked?, val topArtist: Ranked?)
private val historyJson = Json { ignoreUnknownKeys = true }
private fun weekStart(date: LocalDate) = date.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))
private fun label(date: LocalDate): String {
    val fmt = DateTimeFormatter.ofPattern("d MMM", Locale("es", "CO"))
    return "${date.format(fmt)} – ${date.plusDays(6).format(fmt)}"
}
private fun Context.spotifyHistoryFile() = File(noBackupFilesDir, "oceans-spotify-listens.json")
private fun parseTime(value: String): Instant? = runCatching { Instant.parse(value) }.getOrNull()
    ?: runCatching { LocalDateTime.parse(value, DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm")).toInstant(ZoneOffset.UTC) }.getOrNull()
private fun readHistory(context: Context): List<ImportedListen> =
    if (context.spotifyHistoryFile().exists()) historyJson.decodeFromString(context.spotifyHistoryFile().readText()) else emptyList()

private fun parseHistory(raw: String): List<ImportedListen> {
    val array = historyJson.parseToJsonElement(raw).jsonArray
    return array.mapNotNull { element ->
        val row = element as? JsonObject ?: return@mapNotNull null
        fun field(key: String) = (row[key] as? JsonPrimitive)?.contentOrNull
        val title = field("master_metadata_track_name") ?: field("trackName") ?: return@mapNotNull null
        val artist = field("master_metadata_album_artist_name") ?: field("artistName") ?: return@mapNotNull null
        val time = parseTime(field("ts") ?: field("endTime") ?: return@mapNotNull null) ?: return@mapNotNull null
        val ms = (field("ms_played") ?: field("msPlayed"))?.toLongOrNull() ?: return@mapNotNull null
        if (ms <= 0 || ms > 86400000L || title.isBlank() || artist.isBlank()) return@mapNotNull null
        ImportedListen(time.toString(), ms, title, artist, field("spotify_track_uri").orEmpty())
    }
}
private fun weekStats(start: LocalDate, entries: List<Listen>): Week {
    fun rank(groups: Collection<List<Listen>>, artistMode: Boolean): Ranked? = groups.map { group ->
        val first = group.first()
        val representative = group.firstOrNull { it.art != null } ?: first
        Ranked(if (artistMode) first.artist else first.title, first.artist, group.sumOf { it.ms }, group.size, representative.art, representative.id)
    }.maxWithOrNull(if (artistMode) compareBy<Ranked> { it.ms }.thenBy { it.plays } else compareBy<Ranked> { it.plays }.thenBy { it.ms })
    return Week(start, entries.sumOf { it.ms },
        rank(entries.groupBy { it.title.trim().lowercase() to it.artist.trim().lowercase() }.values, false),
        rank(entries.filter { it.artist.isNotBlank() }.groupBy { it.artist.trim().lowercase() }.values, true))
}

@Composable
internal fun OceansWeeklyStats(nav: NavController) {
    val context = LocalContext.current
    val db = LocalDatabase.current
    val scope = rememberCoroutineScope()
    var today by remember { mutableStateOf(LocalDate.now()) }
    LaunchedEffect(Unit) { while (true) { today = LocalDate.now(); delay(60_000) } }
    val monday = weekStart(today)
    val earliest = LocalDate.of(1970, 1, 1)
    val events by remember(db, monday) {
        db.oceansWeekEvents(earliest.atStartOfDay().toInstant(ZoneOffset.UTC).toEpochMilli(), monday.plusWeeks(1).atStartOfDay().toInstant(ZoneOffset.UTC).toEpochMilli())
    }.collectAsState(initial = emptyList<EventWithSong>())
    var imported by remember { mutableStateOf<List<ImportedListen>>(emptyList()) }
    var status by remember { mutableStateOf<String?>(null) }
    var busy by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) {
        try { imported = withContext(Dispatchers.IO) { readHistory(context) } }
        catch (e: kotlinx.coroutines.CancellationException) { throw e }
        catch (_: Exception) { status = "No se pudo leer el historial importado." }
    }
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.OpenMultipleDocuments()) { uris ->
        if (uris.isNotEmpty() && !busy) {
            busy = true
            scope.launch {
                try {
                    val merged = withContext(Dispatchers.IO) {
                        val old = readHistory(context)
                        val incoming = uris.flatMap { uri ->
                            val raw = context.contentResolver.openInputStream(uri)?.use { stream ->
                                val bytes = java.io.ByteArrayOutputStream().let { out ->
                                    val buffer = ByteArray(8192)
                                    while (true) { val count = stream.read(buffer); if (count < 0) break; require(out.size() + count <= 25_000_000); out.write(buffer, 0, count) }; out.toByteArray()
                                }
                                require(bytes.size <= 25_000_000) { "Archivo demasiado grande" }
                                bytes.toString(Charsets.UTF_8)
                            } ?: error("Archivo no disponible")
                            parseHistory(raw).also { require(it.isNotEmpty()) { "No contiene historial musical válido" } }
                        }
                        val combined = (old + incoming).distinctBy { listOf(it.time, it.ms, it.title, it.artist) }
                        val file = android.util.AtomicFile(context.spotifyHistoryFile())
                        val output = file.startWrite()
                        try { output.write(historyJson.encodeToString(combined).toByteArray()); file.finishWrite(output) }
                        catch (e: Exception) { file.failWrite(output); throw e }
                        combined
                    }
                    imported = merged
                    status = "Historial importado · ${merged.size} registros únicos"
                } catch (e: kotlinx.coroutines.CancellationException) { throw e }
                catch (_: Exception) { status = "No se pudo importar. Selecciona los archivos JSON de historial musical de Spotify." }
                finally { busy = false }
            }
        }
    }
    var monthly by remember { mutableStateOf(false) }
    val start = if (monthly) today.withDayOfMonth(1) else monday
    fun periodLabel(date: LocalDate) = if (monthly) date.format(
        java.time.format.DateTimeFormatter.ofPattern("MMMM yyyy", java.util.Locale("es"))
    ) else label(date)
    val weeks = remember(events, imported, start, monthly) {
        val local = events.map { e -> Listen(e.event.timestamp.toLocalDate(), e.event.playTime.coerceAtLeast(0), e.song.title,
            e.song.artists.firstOrNull()?.name.orEmpty(), e.song.thumbnailUrl, e.song.id) }
        val external = imported.mapNotNull { e ->
            val date = parseTime(e.time)?.atZone(ZoneId.systemDefault())?.toLocalDate() ?: return@mapNotNull null
            Listen(date, e.ms, e.title, e.artist, null, null)
        }
        val groups = (local + external).filter { it.ms > 0 }.groupBy { if (monthly) it.day.withDayOfMonth(1) else weekStart(it.day) }
        listOf(weekStats(start, groups[start].orEmpty())) + groups.keys.filter { it.isBefore(start) }.sortedDescending().take(5).map { weekStats(it, groups.getValue(it)) }
    }
    var selected by remember(monthly) { mutableStateOf<LocalDate?>(null) }
    val active = weeks.firstOrNull { it.start == selected } ?: weeks.first()
    OceanPage("Estadísticas de reproducción", back = { nav.navigateUp() }) {
        item {
            TextButton(onClick = { monthly = !monthly }) {
                Text(if (monthly) "Ver semanas" else "Ver resumen mensual")
            }
            OceanSection(if (monthly) "Resumen mensual" else if (active.start == monday) "Esta semana" else "Resumen semanal")
            Text(periodLabel(active.start), color = MaterialTheme.colorScheme.onSurfaceVariant)
            Surface(shape = RoundedCornerShape(20.dp), color = OceanPanel, modifier = Modifier.fillMaxWidth()) {
                Column(Modifier.padding(20.dp)) {
                    Text("Minutos escuchados")
                    val minutes = remember { androidx.compose.animation.core.Animatable(0f) }
                    val duration = oceansNavigationMillis()
                    LaunchedEffect(active.ms, duration) {
                        minutes.animateTo((active.ms / 60000L).toFloat(), androidx.compose.animation.core.tween(duration * 2))
                    }
                    Text(minutes.value.toInt().toString(), style = MaterialTheme.typography.displayLarge, color = OceanCyan)
                    Text("Oceans + historial importado", style = MaterialTheme.typography.labelMedium)
                }
            }
        }
        item {
            OceanSection("Artista principal")
            val artist = active.topArtist
            if (artist == null) OceanRow("Sin escuchas registradas")
            else OceanRow(artist.name, "${artist.ms / 60000L} minutos", artist.art, true)
        }
        item {
            OceanSection("Canción más escuchada")
            val song = active.topSong
            if (song == null) OceanRow("Aún no hay canciones")
            else OceanRow(song.name, "${song.artist} · ${song.plays} reproducciones", song.art, true)
        }
        if (active.start != start) item { TextButton(onClick = { selected = null }) { Text(if (monthly) "Volver a este mes" else "Volver a esta semana") } }
        if (weeks.size > 1) item { OceanSection(if (monthly) "Meses anteriores" else "Semanas anteriores") }
        weeks.drop(1).forEach { week ->
            item(key = week.start.toString()) {
                OceanRow(periodLabel(week.start), week.topSong?.let { "${it.name} · ${it.plays} reproducciones" } ?: "Sin escuchas", week.topSong?.art, true,
                    onClick = { selected = week.start })
            }
        }
        item {
            TextButton(onClick = { nav.navigate("stats") }) { Text("Ver estadísticas mensuales y anuales") }
            OceanSection("Importar historial de Spotify")
            Text("Selecciona los JSON del historial exportado de Spotify.", style = MaterialTheme.typography.bodyMedium)
            Button(onClick = { picker.launch(arrayOf("application/json", "text/plain", "application/octet-stream")) }, enabled = !busy) { Text(if (busy) "Importando..." else "Importar archivos JSON") }
            status?.let { Text(it) }
            Text(if (monthly) "Historial local · Mes natural" else "Historial local · Semana de lunes a domingo", style = MaterialTheme.typography.bodySmall)
        }
    }
}
