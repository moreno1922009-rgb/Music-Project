package com.mochyy.mochymusic.ui.oceans

import android.media.AudioAttributes
import android.media.AudioDeviceCallback
import android.media.AudioDeviceInfo
import android.media.AudioManager
import android.media.SoundPool
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import androidx.annotation.RawRes
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.mochyy.mochymusic.R
import com.mochyy.mochymusic.utils.rememberPreference
import kotlinx.coroutines.delay
import kotlin.math.hypot

@Composable
internal fun rememberOceansWaterSound(@RawRes resource: Int): () -> Unit {
    val context = LocalContext.current.applicationContext
    val player = remember(resource) {
        SoundPool.Builder().setMaxStreams(1).setAudioAttributes(
            AudioAttributes.Builder()
                .setUsage(AudioAttributes.USAGE_ASSISTANCE_SONIFICATION)
                .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                .build(),
        ).build()
    }
    var sampleId by remember(player) { mutableIntStateOf(0) }
    DisposableEffect(player) {
        player.setOnLoadCompleteListener { _, id, status -> if (status == 0) sampleId = id }
        player.load(context, resource, 1)
        onDispose { player.setOnLoadCompleteListener(null); player.release() }
    }
    return { if (sampleId != 0) player.play(sampleId, .52f, .52f, 1, 0, 1f) }
}

internal val OceansConnectionSoundKey = androidx.datastore.preferences.core.booleanPreferencesKey("oceans_connection_sound")

@Composable
internal fun OceansConnectionWave() {
    val context = LocalContext.current.applicationContext
    val owner = LocalLifecycleOwner.current
    val animate = oceansNavigationMillis() > 0
    val playSound by rememberUpdatedState(rememberOceansWaterSound(R.raw.oceans_audio_wave))
    val (connectionSound) = rememberPreference(OceansConnectionSoundKey, true)
    val soundEnabled by rememberUpdatedState(connectionSound)
    var event by remember { mutableStateOf<Pair<Long, String>?>(null) }
    val progress = remember { Animatable(1f) }
    val transfer = LocalOceansHandoff.current?.transfer
    val transferSound = rememberOceansWaterSound(R.raw.oceans_transfer)
    LaunchedEffect(transfer) {
        if (transfer != null && SystemClock.elapsedRealtime() - transfer.first < 1500) {
            event = transfer
            if (soundEnabled) transferSound()
        }
    }
    DisposableEffect(context, owner) {
        val manager = context.getSystemService(AudioManager::class.java)
        val known = mutableSetOf<Int>()
        var watching = false
        var last = -2_000L
        val callback = object : AudioDeviceCallback() {
            override fun onAudioDevicesAdded(addedDevices: Array<out AudioDeviceInfo>) {
                if (!watching) return
                val changed = addedDevices.filter { known.add(it.id) }.firstNotNullOfOrNull { device ->
                    if (device.isSink) device.oceansName() else null
                } ?: return
                val now = SystemClock.elapsedRealtime()
                if (now - last >= 850L) {
                    last = now
                    event = now to changed
                    if (soundEnabled) playSound()
                }
            }

            override fun onAudioDevicesRemoved(removedDevices: Array<out AudioDeviceInfo>) {
                removedDevices.forEach { known.remove(it.id) }
            }
        }
        fun stop() {
            if (!watching) return
            watching = false
            manager?.unregisterAudioDeviceCallback(callback)
            event = null
        }
        fun start() {
            if (watching || manager == null) return
            known.clear()
            manager.getDevices(AudioManager.GET_DEVICES_OUTPUTS).mapTo(known) { it.id }
            watching = true
            manager.registerAudioDeviceCallback(callback, Handler(Looper.getMainLooper()))
        }
        val observer = LifecycleEventObserver { _, change ->
            when (change) {
                Lifecycle.Event.ON_RESUME -> start()
                Lifecycle.Event.ON_PAUSE -> stop()
                else -> Unit
            }
        }
        owner.lifecycle.addObserver(observer)
        if (owner.lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED)) start()
        onDispose { owner.lifecycle.removeObserver(observer); stop() }
    }
    val connected = event ?: return
    LaunchedEffect(connected, animate) {
        if (animate) {
            progress.snapTo(0f)
            progress.animateTo(1f, tween(1180, easing = LinearEasing))
        } else {
            delay(1180)
        }
        event = null
    }
    Box(Modifier.fillMaxSize()) {
        if (animate) OceansWaterRings({ progress.value }, Offset(.5f, .50f), Modifier.matchParentSize())
        Surface(Modifier.align(Alignment.TopCenter).windowInsetsPadding(WindowInsets.safeDrawing)
            .padding(top = 18.dp), color = OceanPanel, shape = RoundedCornerShape(24.dp)) {
            Text(connected.second, Modifier.padding(horizontal = 19.dp, vertical = 12.dp))
        }
    }
}

private fun AudioDeviceInfo.oceansName(): String? = when (type) {
    AudioDeviceInfo.TYPE_USB_DEVICE, AudioDeviceInfo.TYPE_USB_HEADSET, AudioDeviceInfo.TYPE_USB_ACCESSORY -> "Audio USB conectado"
    AudioDeviceInfo.TYPE_WIRED_HEADPHONES, AudioDeviceInfo.TYPE_WIRED_HEADSET, AudioDeviceInfo.TYPE_LINE_ANALOG -> "Audífonos de 3,5 mm conectados"
    AudioDeviceInfo.TYPE_BLUETOOTH_A2DP, AudioDeviceInfo.TYPE_BLUETOOTH_SCO,
    AudioDeviceInfo.TYPE_BLE_HEADSET, AudioDeviceInfo.TYPE_BLE_SPEAKER -> "Audio Bluetooth conectado"
    else -> null
}

@Composable
internal fun OceansWaterRings(progress: () -> Float, origin: Offset, modifier: Modifier = Modifier) {
    val accent = OceanCyan
    Canvas(modifier) {
        val fraction = progress().coerceIn(0f, 1f)
        val center = Offset(size.width * origin.x, size.height * origin.y)
        val reach = hypot(size.width, size.height)
        repeat(4) { index ->
            val at = (fraction * 1.18f - index * .074f).coerceIn(0f, 1f)
            if (at <= 0f || at >= 1f) return@repeat
            val radius = reach * at
            val alpha = (1 - at) * (1 - at) * (.73f - .11f * index)
            val top = center - Offset(radius, radius * .82f)
            val bounds = Size(radius * 2, radius * 1.64f)
            drawOval(accent.copy(alpha = alpha * .23f), top, bounds, style = Stroke(12.dp.toPx()))
            drawOval(accent.copy(alpha = alpha), top, bounds, style = Stroke(2.dp.toPx()))
        }
    }
}

@Composable
internal fun OceansWaveMark(modifier: Modifier = Modifier) {
    val accent = OceanCyan
    Canvas(modifier) {
        val w = size.minDimension
        drawArc(accent, 188f, 297f, false, style = Stroke(1.6.dp.toPx()))
        drawPath(Path().apply {
            moveTo(w * .10f, w * .70f)
            cubicTo(w * .31f, w * .68f, w * .27f, w * .27f, w * .55f, w * .29f)
            cubicTo(w * .72f, w * .26f, w * .81f, w * .40f, w * .85f, w * .49f)
            cubicTo(w * .68f, w * .37f, w * .57f, w * .47f, w * .59f, w * .56f)
            cubicTo(w * .62f, w * .69f, w * .77f, w * .70f, w * .88f, w * .62f)
            cubicTo(w * .72f, w * .89f, w * .49f, w * .81f, w * .36f, w * .73f)
            cubicTo(w * .26f, w * .67f, w * .20f, w * .74f, w * .10f, w * .70f)
            close()
        }, accent)
    }
}
