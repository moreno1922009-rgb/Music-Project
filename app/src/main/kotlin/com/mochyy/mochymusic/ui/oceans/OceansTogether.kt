package com.mochyy.mochymusic.ui.oceans

import android.content.Intent
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import androidx.navigation.NavController
import com.mochyy.mochymusic.LocalPlayerConnection
import com.mochyy.mochymusic.account.OceansAccountViewModel
import com.mochyy.mochymusic.constants.OfflineModeKey
import com.mochyy.mochymusic.utils.rememberPreference
import com.mochyy.mochymusic.account.OceansSupabase
import com.mochyy.mochymusic.extensions.toMediaItem
import com.mochyy.mochymusic.models.MediaMetadata
import com.mochyy.mochymusic.playback.queues.ListQueue
import kotlinx.coroutines.*
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.serialization.json.*
import kotlin.math.abs

private fun TogetherTrack.media() = MediaMetadata(id, title, listOf(MediaMetadata.Artist(null, artist)),
    duration = -1, thumbnailUrl = "https://i.ytimg.com/vi/$id/hqdefault.jpg").toMediaItem()

@Composable
internal fun OceansTogether(nav: NavController, account: OceansAccountViewModel) {
    val offline by rememberPreference(OfflineModeKey, false)
    if (offline) {
        OceanPage("Oceans Together", "Desactiva el modo sin conexión para ver amigos y salas.",
            back = { nav.navigateUp() }) {}
        return
    }
    val user = account.userId
    if (user == null || account.localOnly) {
        OceanPage("Oceans Together", "Entra con tu cuenta de Oceans Cloud para compartir música.",
            back = { nav.navigateUp() }) {
            item { Button(onClick = { nav.navigate(OceansAccountRoute) }) { Text("Abrir mi cuenta") } }
        }
        return
    }
    key(user) { TogetherSession(nav, account, user) }
}

@Composable
private fun TogetherSession(nav: NavController, account: OceansAccountViewModel, user: String) {
    val context = LocalContext.current
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    val theme = PassDesign.read(passPreference(user).value).theme
    val player = LocalPlayerConnection.current
    val current = player?.mediaMetadata?.collectAsState()?.value
    val song = current?.takeIf { it.localUri == null && it.id.matches(Regex("[a-zA-Z0-9_-]{11}")) }
        ?.let { TogetherTrack(it.id, it.title.take(256), it.artists.joinToString { artist -> artist.name }.take(256)) }
    val scope = rememberCoroutineScope()
    val mutex = remember { Mutex() }
    val json = remember { Json { ignoreUnknownKeys = true } }
    var page by remember { mutableStateOf(TogetherPage()) }
    var tab by rememberSaveable { mutableIntStateOf(0) }
    var search by rememberSaveable { mutableStateOf("") }
    var appliedSearch by remember { mutableStateOf("") }
    var busy by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    var pollError by remember { mutableStateOf(false) }
    var listening by remember { mutableStateOf(false) }
    var confirm by remember { mutableStateOf(false) }
    val active = page.active
    val latestSong by rememberUpdatedState(song)

    suspend fun request(op: String, args: JsonObject): TogetherPage? = mutex.withLock {
        try {
            val token = account.playbackAccess(user) ?: error("Session expired")
            val reply = OceansSupabase.together(token, op, args)
            if (account.userId != user) return@withLock null
            val result = json.decodeFromJsonElement(TogetherPage.serializer(), reply)
            if (op == "view" || op == "live") {
                if (page.active?.room != args["room"]?.jsonPrimitive?.content) return@withLock null
                page = page.copy(active = result.active)
                pollError = false
            } else {
                page = result
                pollError = false
                appliedSearch = args["search"]?.jsonPrimitive?.content.orEmpty()
                error = null
            }
            result
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (op == "view" || op == "live") {
                pollError = true
                return@withLock null
            }
            error = when ((e as? OceansSupabase.Failure)?.code) {
                "23505" -> "Ese alias ya está en uso."
                "23503", "42501", "22P02" -> "Revisa el código o tu acceso a la sala."
                "PGRST202" -> "Together todavía no está disponible en el servidor."
                else -> "No se pudo completar la solicitud. Revisa tu conexión e inténtalo de nuevo."
            }
            null
        }
    }
    fun runAction(op: String, fields: JsonObjectBuilder.() -> Unit = {}) {
        if (busy) return
        busy = true
        scope.launch {
            try {
                val reply = request(op, buildJsonObject {
                    put("search", search)
                    if (op in listOf("add","remove","stop","leave")) put("room", active?.room)
                    fields()
                })
                if (reply != null && op in listOf("join","create","leave","stop")) listening = false
            } finally { busy = false }
        }
    }
    LaunchedEffect(user) { runAction("browse") }
    LaunchedEffect(active?.room, listening, lifecycle, player) {
        val room = active ?: return@LaunchedEffect
        lifecycle.repeatOnLifecycle(Lifecycle.State.RESUMED) {
            val polling = OceansPolling()
            var requested: String? = null
            while (isActive && page.active?.room == room.room) {
                val track = latestSong
                val host = room.host && listening && player != null && track != null
                val result = request(if (host) "live" else "view", buildJsonObject {
                    put("room", room.room)
                    if (host && player != null && track != null) {
                        put("track", json.encodeToJsonElement(track))
                        put("ms", player.player.currentPosition.coerceAtLeast(0))
                        put("playing", player.player.isPlaying)
                    }
                })
                val live = result?.active?.live
                if (listening && !room.host && player != null && live != null && account.userId == user) {
                    val engine = player.player
                    if (engine.currentMediaItem?.mediaId == live.track.id) {
                        requested = null
                        if (abs(engine.currentPosition - live.ms) > 1800) engine.seekTo(live.ms)
                        if (live.playing != engine.playWhenReady) engine.playWhenReady = live.playing
                    } else if (live.playing && requested != live.track.id) {
                        requested = live.track.id
                        player.playQueue(ListQueue(items = listOf(live.track.media()), position = live.ms))
                    }
                }
                delay(polling.nextDelay(success = result != null, active = listening))
            }
        }
    }

    OceanPage("Oceans Together", back = {
        if (active != null) {
            listening = false
            page = page.copy(active = null)
        } else nav.navigateUp()
    }) {
        item {
            if (active != null || tab == 1) Surface(shape = RoundedCornerShape(26.dp), color = OceanCyan, contentColor = OceanNavy) {
                Column(Modifier.fillMaxWidth().padding(20.dp)) {
                    Text(active?.title ?: song?.title ?: "Tu círculo musical", style = MaterialTheme.typography.titleLarge)
                    Text(if (active != null) "${active.members} en la sala" else song?.artist ?: "Comparte una canción o escucha en grupo")
                    OceanWave(Modifier.fillMaxWidth().height(32.dp))
                    if (song != null) TextButton(enabled = !busy, onClick = {
                        busy = true
                        scope.launch {
                            try { shareTogetherCard(context, song, theme) }
                            catch (e: CancellationException) { throw e }
                            catch (_: Exception) { error = "No se pudo compartir la tarjeta." }
                            finally { busy = false }
                        }
                    }) { Text("Compartir canción en GIF", color = OceanNavy) }
                }
            }
            if (pollError && active != null) Text("No se pudo actualizar la sala. Reintentando…",
                style = MaterialTheme.typography.bodySmall)
            if (busy) LinearProgressIndicator(Modifier.fillMaxWidth())
            error?.let { message ->
                Text(message, color = MaterialTheme.colorScheme.error)
                TextButton(onClick = { runAction("browse") }) { Text("Recargar Together") }
            }
        }
        if (active == null) {
            item {
                Row(Modifier.fillMaxWidth().padding(vertical = 6.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf("Amigos", "Salas").forEachIndexed { i, title ->
                        val colors = if (tab == i) ButtonDefaults.buttonColors() else ButtonDefaults.filledTonalButtonColors()
                        Button({ tab = i }, Modifier.weight(1f), colors = colors) { Text(title) }
                    }
                }
            }
            if (tab == 0) {
                friendsSection(
                    page = page, theme = theme, busy = busy, search = search, appliedSearch = appliedSearch,
                    editSearch = { search = it },
                    browse = { runAction("browse") },
                    save = { alias, tastes ->
                        runAction("profile") { put("alias", alias); put("tastes", tastes) }
                    },
                    hide = { confirm = true },
                    follow = { person ->
                        runAction(if (person.following) "unfollow" else "follow") { put("alias", person.alias) }
                    },
                )
            } else {
                item {
                    var title by rememberSaveable { mutableStateOf("") }
                    var invite by rememberSaveable { mutableStateOf("") }
                    OceanSection("Playlist colaborativa")
                    TogetherField("Nombre de la sala", title) { title = it.take(60) }
                    Button(enabled = !busy && title.isNotBlank(), onClick = {
                        runAction("create") { put("title", title) }
                    }) { Text("Crear sala") }
                    TogetherField("Código de invitación", invite) { invite = it.trim().take(36) }
                    TextButton(enabled = !busy && invite.length == 36, onClick = {
                        runAction("join") { put("room", invite) }
                    }) { Text("Unirme") }
                    OceanSection("Mis salas")
                }
                items(page.rooms, key = { it.room }) { room ->
                    OceanRow(room.title, "Abrir playlist y sala", onClick = {
                        runAction("join") { put("room", room.room) }
                    })
                }
            }
        } else {
            item {
                Text("Cualquiera con el código y una cuenta puede entrar y añadir canciones.")
                TextButton(onClick = {
                    val intent = Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, active.room)
                    context.startActivity(Intent.createChooser(intent, "Invitar a ${active.title}"))
                }) { Text("Compartir código de invitación") }
                OceanSection("Escucha en grupo")
                Text(active.live?.track?.title ?: "Sin emisión activa")
                Text("Mantén esta pantalla abierta para sincronizar. El anfitrión elige la música.")
                Button(enabled = !busy && player != null && (!active.host || song != null || listening),
                    onClick = {
                        if (active.host && listening) runAction("stop")
                        listening = !listening
                    }) {
                    Text(if (active.host) (if (listening) "Detener emisión" else "Emitir mi reproducción")
                        else if (listening) "Dejar de sincronizar" else "Escuchar con el grupo")
                }
                OceanSection("Playlist · ${active.tracks.size}/150")
                TextButton(enabled = !busy && song != null && active.tracks.size < 150, onClick = {
                    if (song != null) runAction("add") { put("track", json.encodeToJsonElement(song)) }
                }) { Text(if (song == null) "Elige una canción en línea" else "Añadir · ${song.title}") }
            }
            items(active.tracks, key = { it.entry }) { entry ->
                OceanRow(entry.track.title, entry.track.artist, onClick = {
                    listening = listening && active.host
                    player?.playQueue(ListQueue(title = active.title, items = active.tracks.map { it.track.media() },
                        startIndex = active.tracks.indexOf(entry)))
                }) {
                    if (entry.editable) TextButton(enabled = !busy, onClick = {
                        runAction("remove") { put("entry", entry.entry) }
                    }) { Text("Quitar") }
                }
            }
            item { TextButton(onClick = { confirm = true }) { Text(if (active.host) "Eliminar sala" else "Salir de la sala") } }
        }
    }
    if (confirm) AlertDialog(onDismissRequest = { confirm = false },
        title = { Text(when {
            active == null -> "¿Retirar tu perfil y eliminar tus seguidores?"
            active.host -> "¿Eliminar la sala y su playlist para todos?"
            else -> "¿Salir de esta sala?"
        }) },
        confirmButton = { TextButton(onClick = {
            confirm = false
            runAction(if (active == null) "hide" else "leave")
        }) { Text("Confirmar") } },
        dismissButton = { TextButton(onClick = { confirm = false }) { Text("Cancelar") } })
}

@Composable
private fun TogetherField(label: String, value: String, change: (String) -> Unit) {
    OutlinedTextField(value, change, label = { Text(label) }, singleLine = true,
        modifier = Modifier.fillMaxWidth().padding(vertical = 6.dp), shape = RoundedCornerShape(18.dp))
}
