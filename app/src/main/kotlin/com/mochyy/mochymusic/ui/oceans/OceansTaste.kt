package com.mochyy.mochymusic.ui.oceans

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.navigation.NavController
import coil3.compose.AsyncImage
import com.mochyy.mochymusic.account.OceansAccountViewModel
import com.mochyy.mochymusic.utils.dataStore
import com.music.innertube.YouTube
import com.music.innertube.YouTube.SearchFilter.Companion.FILTER_ARTIST
import com.music.innertube.models.ArtistItem
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.serialization.encodeToString
import kotlinx.serialization.decodeFromString
import kotlinx.serialization.json.Json

internal const val OceansTasteRoute = "oceans_taste"
internal val OceansWelcomeSeenKey = booleanPreferencesKey("oceans_welcome_seen")
internal fun tasteLaterKey(user: String?) = booleanPreferencesKey("oceans_taste_later_" + (user ?: "guest"))
internal fun artistKey(user: String?) = stringPreferencesKey("oceans_taste_artists_" + (user ?: "guest"))
internal fun genreKey(user: String?) = stringPreferencesKey("oceans_taste_genres_" + (user ?: "guest"))
internal val tasteJson = Json { ignoreUnknownKeys = true }
internal data class OceansTaste(val artists: List<ArtistItem> = emptyList(), val genres: List<String> = emptyList()) {
    val complete get() = artists.distinctBy { it.id }.size >= 3 && genres.distinct().size >= 3
    // The existing Cloud contract requires at least five distinct artists.
    val canSync get() = complete && artists.distinctBy { it.id }.size >= 5
}
internal fun readOceansTaste(prefs: Preferences, user: String?) = OceansTaste(
    runCatching { tasteJson.decodeFromString<List<ArtistItem>>(prefs[artistKey(user)] ?: "[]") }.getOrDefault(emptyList()),
    runCatching { tasteJson.decodeFromString<List<String>>(prefs[genreKey(user)] ?: "[]") }.getOrDefault(emptyList()),
)
private val genres = listOf("Reguetón", "Pop", "Rock", "Hip hop", "Trap", "Vallenato", "Salsa", "Bachata", "Merengue", "Champeta", "Música electrónica", "K-pop", "R&B", "Jazz", "Metal", "Indie", "Música clásica", "Regional mexicano", "Gospel", "Afrobeats", "Lo-fi", "Folk", "Cumbia", "Punk")

@Composable
internal fun OceansTasteScreen(nav: NavController, account: OceansAccountViewModel) {
    val store = LocalContext.current.applicationContext.dataStore
    val prefs by store.data.collectAsState(initial = null)
    val user = account.userId
    val initial = remember(prefs, user) { prefs?.let { readOceansTaste(it, user) } }
    if (initial == null) {
        OceanPage("Tus gustos musicales") { item { OceanLoading() } }
        return
    }
    var chosenJson by rememberSaveable(user) { mutableStateOf(tasteJson.encodeToString(initial.artists)) }
    var chosenGenres by rememberSaveable(user) { mutableStateOf(initial.genres.joinToString("|")) }
    val selected = remember(chosenJson) { tasteJson.decodeFromString<List<ArtistItem>>(chosenJson) }
    val selectedGenres = chosenGenres.split("|").filter { it.isNotBlank() }
    var query by rememberSaveable { mutableStateOf("") }
    var results by remember { mutableStateOf<List<ArtistItem>>(emptyList()) }
    var loading by remember { mutableStateOf(false) }
    var failed by remember { mutableStateOf(false) }
    var retry by remember { mutableIntStateOf(0) }
    var saving by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf(false) }
    val choice = OceansTaste(selected, selectedGenres)
    val scope = rememberCoroutineScope()
    BackHandler(enabled = !initial.complete || saving) {}
    LaunchedEffect(query, retry) {
        loading = true
        failed = false
        results = emptyList()
        try {
            if (query.isBlank()) {
                results = YouTube.getChartsPage().getOrNull()?.sections.orEmpty().flatMap { it.items }.filterIsInstance<ArtistItem>().distinctBy { it.id }.take(20)
                if (results.isEmpty()) {
                    results = YouTube.search("artistas populares", FILTER_ARTIST).getOrNull()?.items.orEmpty().filterIsInstance<ArtistItem>().take(20)
                }
            } else if (query.trim().length >= 2) {
                delay(400)
                val response = YouTube.search(query.trim(), FILTER_ARTIST)
                failed = response.isFailure
                results = response.getOrNull()?.items.orEmpty().filterIsInstance<ArtistItem>().distinctBy { it.id }.take(20)
            }
            failed = failed || (query.isBlank() && results.isEmpty())
        } finally { loading = false }
    }
    OceanPage("Tu música empieza aquí", "Elige al menos 3 artistas y 3 géneros. Usaremos tus gustos para recomendarte música.",
        back = if (initial.complete && !saving) ({ nav.navigateUp() }) else null) {
        if (!initial.complete) item {
            TextButton(enabled = !saving, onClick = {
                saving = true
                scope.launch {
                    try {
                        store.edit { it[tasteLaterKey(user)] = true }
                        nav.navigateUp()
                    } catch (_: java.io.IOException) { error = true }
                    finally { saving = false }
                }
            }) { Text("Configurar después") }
            if (error) Text("No se pudo guardar el cambio. Inténtalo de nuevo.")
        }
        item {
            OceanSection("Artistas · ${selected.size}/3 mínimo")
            LinearProgressIndicator(progress = { (selected.size / 3f).coerceIn(0f, 1f) }, modifier = Modifier.fillMaxWidth())
            OutlinedTextField(query, { query = it.take(120) }, Modifier.fillMaxWidth(), singleLine = true, label = { Text("Buscar artistas") })
        }
        if (selected.isNotEmpty()) item {
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(selected, key = { it.id }) { a ->
                    FilterChip(true, { chosenJson = tasteJson.encodeToString(selected.filterNot { it.id == a.id }) }, label = { Text(a.title) })
                }
            }
        }
        if (loading) item { OceanLoading() }
        if (failed) item { TextButton(onClick = { retry++ }) { Text("Reintentar búsqueda") } }
        if (!loading && !failed && results.isEmpty()) item { Text("Busca un artista por su nombre.") }
        items(results, key = { "artist-" + it.id }) { a ->
            val checked = selected.any { it.id == a.id }
            OceanRow(a.title, artwork = a.thumbnail, showArtwork = true, onClick = {
                chosenJson = tasteJson.encodeToString(if (checked) selected.filterNot { it.id == a.id } else (selected + a).take(30))
            }) { Checkbox(checked, onCheckedChange = {
                chosenJson = tasteJson.encodeToString(if (checked) selected.filterNot { it.id == a.id } else (selected + a).take(30))
            }) }
        }
        item {
            OceanSection("Géneros · ${selectedGenres.size}/3 mínimo")
            genres.chunked(2).forEach { pair ->
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    pair.forEach { genre ->
                        FilterChip(genre in selectedGenres, {
                            chosenGenres = (if (genre in selectedGenres) selectedGenres - genre else selectedGenres + genre).joinToString("|")
                        }, label = { Text(genre) }, modifier = Modifier.weight(1f))
                    }
                    if (pair.size == 1) Spacer(Modifier.weight(1f))
                }
            }
            if (!account.localOnly && choice.complete && !choice.canSync) {
                Text("Tus gustos se guardarán en este dispositivo. Para sincronizarlos con Cloud elige 5 artistas.",
                    style = MaterialTheme.typography.bodySmall, modifier = Modifier.padding(vertical = 8.dp))
            }
            Button(onClick = {
                saving = true
                error = false
                scope.launch {
                    try {
                        store.edit {
                            it.remove(tasteLaterKey(user))
                            it[artistKey(user)] = chosenJson
                            it[genreKey(user)] = tasteJson.encodeToString(selectedGenres)
                            if (user != null) it[tastePendingKey(user)] = true
                        }
                        if (!account.localOnly && user != null) account.syncTaste()
                        nav.navigateUp()
                    } catch (e: kotlinx.coroutines.CancellationException) { throw e }
                    catch (_: Exception) { error = true }
                    finally { saving = false }
                }
            }, enabled = choice.complete && !saving, modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp)) {
                Text(if (saving) "Guardando..." else "Descubrir mi música")
            }
            if (error) Text("No se pudieron guardar tus gustos. Inténtalo otra vez.")
        }
    }
}

@Composable
internal fun OceansAvatar(account: OceansAccountViewModel, onClick: () -> Unit) {
    FilledTonalIconButton(onClick = onClick, modifier = Modifier.size(48.dp)) {
        if (account.portrait != null) AsyncImage(account.portrait, "Perfil", Modifier.fillMaxSize().clip(CircleShape), contentScale = ContentScale.Crop,
            error = androidx.compose.ui.res.painterResource(com.mochyy.mochymusic.R.drawable.person))
        else Icon(androidx.compose.ui.res.painterResource(com.mochyy.mochymusic.R.drawable.person), "Perfil", tint = OceanCyan)
    }
}
