package com.mochyy.mochymusic.ui.oceans

import android.content.Context
import android.os.Build
import android.os.SystemClock
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import com.mochyy.mochymusic.account.OceansAccountViewModel
import com.mochyy.mochymusic.constants.OfflineModeKey
import com.mochyy.mochymusic.utils.rememberPreference
import com.mochyy.mochymusic.account.OceansSupabase
import com.mochyy.mochymusic.extensions.toMediaItem
import com.mochyy.mochymusic.models.MediaMetadata
import com.mochyy.mochymusic.playback.PlayerConnection
import com.mochyy.mochymusic.playback.queues.ListQueue
import java.util.UUID
import kotlin.math.abs
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.encodeToJsonElement
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.put

internal val LocalOceansHandoff = compositionLocalOf<OceansHandoff?> { null }

@Composable
internal fun rememberOceansHandoff(account: OceansAccountViewModel, connection: PlayerConnection?): OceansHandoff? {
    val offline by rememberPreference(OfflineModeKey, false)
    if (account.localOnly || offline) return null
    val accountId = account.userId ?: return null
    connection ?: return null
    val context = LocalContext.current.applicationContext
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    val scope = rememberCoroutineScope()
    val deviceId = remember(context) { loadOceansDeviceId(context) }
    val handoff = remember(accountId, deviceId, connection) {
        OceansHandoff(account, accountId, deviceId, connection, scope)
    }
    LaunchedEffect(handoff, lifecycle) {
        lifecycle.repeatOnLifecycle(Lifecycle.State.RESUMED) { handoff.listen() }
    }
    return handoff
}

private fun loadOceansDeviceId(context: Context): String {
    val preferences = context.getSharedPreferences("oceans-playback-device", Context.MODE_PRIVATE)
    return preferences.getString("id", null) ?: UUID.randomUUID().toString().also {
        preferences.edit().putString("id", it).apply()
    }
}

internal class OceansHandoff(
    private val account: OceansAccountViewModel,
    private val accountId: String,
    private val deviceId: String,
    private val connection: PlayerConnection,
    private val scope: CoroutineScope,
) {
    @Serializable data class Device(val id: String, val name: String)
    @Serializable private data class Track(val id: String, val title: String, val artist: String, val duration: Int)
    @Serializable private data class Incoming(val id: String, val track: Track, val positionMs: Long)
    @Serializable private data class Poll(val devices: List<Device>, val accepted: Boolean, val incoming: Incoming?, val command: String? = null)
    private data class Outgoing(val id: String, val mediaId: String, val deadline: Long)

    private val json = Json { ignoreUnknownKeys = true }
    private val deviceName = Build.MODEL.trim().take(80).ifEmpty { "Android" }
    private var outgoing: Outgoing? = null
    private var playedRequest: String? = null
    private var readyToAcknowledge: String? = null

    // Only a successful presence check can lower the background library check rate.
    var confirmedSolo = false
        private set
    var devices by mutableStateOf(emptyList<Device>())
        private set
    var status by mutableStateOf<String?>(null)
        private set
    var sending by mutableStateOf(false)
        private set

    var transfer by mutableStateOf<Pair<Long, String>?>(null)
        private set
    var controls by mutableStateOf(false)
        private set
    private var retryConnectAt = 0L

    fun control(target: Device, command: String) {
        if (!controls || target !in devices) return
        scope.launch {
            try {
                val access = account.playbackAccess(accountId) ?: return@launch
                OceansSupabase.connect(access, buildJsonObject {
                    put("device", deviceId)
                    put("device_name", deviceName)
                    put("destination_id", target.id)
                    put("action_name", command)
                })
                status = "Orden enviada a ${target.name}"
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                status = "No se pudo controlar el equipo. Abre Oceans en ambos dispositivos."
            }
        }
    }

    fun send(target: Device) {
        if (sending || target !in devices) return
        val current = connection.mediaMetadata.value
        if (current == null || current.localUri != null || current.id.startsWith("LOCAL_") ||
            current.id.contains("demo", ignoreCase = true)
        ) {
            status = "Elige una canción disponible en ambos equipos."
            return
        }
        val position = connection.player.currentPosition.coerceAtLeast(0)
        val track = Track(current.id, current.title.take(512),
            current.artists.joinToString { it.name }.take(512), current.duration)
        sending = true
        status = "Enviando a ${target.name}…"
        scope.launch {
            try {
                val access = checkNotNull(account.playbackAccess(accountId))
                val response = OceansSupabase.playbackRpc("send", access, buildJsonObject {
                    put("source_device", deviceId)
                    put("target_device", target.id)
                    put("track_data", json.encodeToJsonElement(Track.serializer(), track))
                    put("position_ms", position)
                })
                if (account.userId == accountId) {
                    outgoing = Outgoing(response.jsonPrimitive.content, track.id, SystemClock.elapsedRealtime() + 48_000)
                } else sending = false
            } catch (cancelled: CancellationException) {
                sending = false
                throw cancelled
            } catch (_: Exception) {
                sending = false
                status = "No se pudo enviar la reproducción. Inténtalo de nuevo."
            }
        }
    }

    suspend fun listen() {
        confirmedSolo = false
        val polling = OceansPolling()
        while (true) {
            val success = try {
                val access = account.playbackAccess(accountId) ?: return
                val pending = outgoing
                val payload = buildJsonObject {
                    put("device", deviceId)
                    put("device_name", deviceName)
                    if (pending != null) put("sent_request", pending.id)
                }
                val response = if (SystemClock.elapsedRealtime() < retryConnectAt) {
                    OceansSupabase.playbackRpc("poll", access, payload)
                } else try {
                    OceansSupabase.connect(access, payload).also { controls = true }
                } catch (e: OceansSupabase.Failure) {
                    if (e.status != 404) throw e
                    retryConnectAt = SystemClock.elapsedRealtime() + 300_000
                    controls = false
                    OceansSupabase.playbackRpc("poll", access, payload)
                }
                val poll = json.decodeFromJsonElement(Poll.serializer(), response)
                if (account.userId != accountId) return
                devices = poll.devices
                when (poll.command) {
                    "play" -> connection.play()
                    "pause" -> connection.pause()
                    "next" -> connection.player.seekToNextMediaItem()
                    "previous" -> connection.player.seekToPreviousMediaItem()
                }
                if (pending != null && poll.accepted) {
                    if (connection.player.currentMediaItem?.mediaId == pending.mediaId) connection.player.pause()
                    outgoing = null
                    sending = false
                    status = "Reproducción transferida."
                    transfer = SystemClock.elapsedRealtime() to "Reproducción transferida"
                }
                if (poll.incoming != null) receive(access, poll.incoming)
                true
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (_: Exception) {
                devices = emptyList()
                false
            }
            confirmedSolo = success && devices.isEmpty() && !sending
            if (outgoing?.let { SystemClock.elapsedRealtime() >= it.deadline } == true) {
                outgoing = null
                sending = false
                status = "El otro equipo no confirmó la reproducción."
            }
            val wait = polling.nextDelay(success, devices.isNotEmpty() || sending)
            val remaining = outgoing?.let { it.deadline - SystemClock.elapsedRealtime() }
            delay(if (remaining == null) wait else minOf(wait, remaining.coerceAtLeast(1L)))
        }
    }

    private suspend fun receive(access: String, incoming: Incoming) {
        if (account.userId != accountId) return
        val track = incoming.track
        if (playedRequest != incoming.id) {
            val metadata = MediaMetadata(
                id = track.id, title = track.title, duration = track.duration,
                artists = listOf(MediaMetadata.Artist(id = null, name = track.artist)),
            )
            connection.service.playQueue(ListQueue(items = listOf(metadata.toMediaItem()), position = incoming.positionMs))
            playedRequest = incoming.id
        }
        if (readyToAcknowledge != incoming.id) {
            val playbackReady = withTimeoutOrNull(15_000) {
                while (account.userId == accountId && (
                    connection.player.currentMediaItem?.mediaId != track.id ||
                    !connection.player.isPlaying ||
                    abs(connection.player.currentPosition - incoming.positionMs) > 5_000
                )) delay(150)
                account.userId == accountId
            } ?: false
            if (!playbackReady) return
            readyToAcknowledge = incoming.id
            transfer = SystemClock.elapsedRealtime() to "Reproduciendo aquí"
        }
        if (account.userId != accountId) return
        OceansSupabase.playbackRpc("ack", access, buildJsonObject {
            put("device", deviceId)
            put("request_id", incoming.id)
        })
    }
}
