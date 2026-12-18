package com.mochyy.mochymusic.ui.oceans

import android.Manifest
import android.appwidget.AppWidgetManager
import android.content.ComponentName
import android.content.Intent
import android.graphics.Bitmap
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.size
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.repeatOnLifecycle
import com.google.zxing.BarcodeFormat
import com.google.zxing.qrcode.QRCodeWriter
import com.mochyy.mochymusic.recognition.MusicRecognitionService
import com.mochyy.mochymusic.widget.NowPlaying4x1WidgetReceiver
import com.mochyy.mochymusic.widget.TurntableWidgetReceiver
import com.music.shazamkit.models.RecognitionStatus
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

@Composable
internal fun IdentifySong(found: (String) -> Unit) {
    val context = LocalContext.current
    val owner = LocalLifecycleOwner.current
    var active by remember { mutableStateOf(false) }
    var message by remember { mutableStateOf("") }
    val status by MusicRecognitionService.recognitionStatus.collectAsStateWithLifecycle()
    val request = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {
        if (it) active = true else message = "Activa el permiso de micrófono para identificar canciones."
    }
    LaunchedEffect(active, owner) {
        if (!active) return@LaunchedEffect
        try {
            owner.lifecycle.repeatOnLifecycle(Lifecycle.State.RESUMED) {
                try {
                    when (val result = MusicRecognitionService.recognize(context)) {
                        is RecognitionStatus.Success -> found("${result.result.title} ${result.result.artist}")
                        is RecognitionStatus.NoMatch -> message = "Sin coincidencias. Acerca el teléfono a la música."
                        else -> message = "No se pudo identificar la canción. Revisa el micrófono y la conexión."
                    }
                } finally {
                    active = false
                }
            }
        } finally {
            MusicRecognitionService.reset()
        }
    }
    Column {
        OutlinedButton(onClick = {
            message = ""
            if (active) active = false
            else if (MusicRecognitionService.hasRecordPermission(context)) active = true
            else request.launch(Manifest.permission.RECORD_AUDIO)
        }) {
            Text(when {
                !active -> "Identificar canción"
                status is RecognitionStatus.Processing -> "Buscando coincidencias · Cancelar"
                else -> "Escuchando · Cancelar"
            })
        }
        Text(message.ifEmpty { "Escucha 10 segundos y envía la huella de audio a Shazam." },
            style = MaterialTheme.typography.bodySmall)
    }
}

@Composable
internal fun ShareTheme(
    palette: OceansPalette, player: OceansPlayerStyle, mini: OceansMiniPlayerStyle, lyrics: OceansLyricStyle,
    apply: (OceansPalette, OceansPlayerStyle, OceansMiniPlayerStyle, OceansLyricStyle) -> Unit,
) {
    val context = LocalContext.current
    val code = "OCEANS1:${palette.name}:${player.name}:${mini.name}:${lyrics.name}"
    val qr by produceState<Bitmap?>(null, code) {
        value = withContext(Dispatchers.Default) {
            val matrix = QRCodeWriter().encode(code, BarcodeFormat.QR_CODE, 512, 512)
            val pixels = IntArray(512 * 512) { if (matrix[it % 512, it / 512]) -16777216 else -1 }
            Bitmap.createBitmap(pixels, 512, 512, Bitmap.Config.ARGB_8888)
        }
    }
    Text("Tu combinación", style = MaterialTheme.typography.titleLarge)
    Text("${palette.title} · ${player.label} · ${mini.label} · ${lyrics.label}")
    qr?.let { Image(it.asImageBitmap(), "QR del tema de Oceans", Modifier.size(208.dp)) }
    Button(onClick = {
        val share = Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, code)
        context.startActivity(Intent.createChooser(share, "Compartir tema"))
    }) { Text("Enviar código") }
    var input by remember { mutableStateOf("") }
    var feedback by remember { mutableStateOf("") }
    Text("Escanea el QR con la cámara de otro dispositivo y pega aquí el texto recibido.")
    OutlinedTextField(value = input, onValueChange = { input = it.take(160); feedback = "" },
        label = { Text("Código de tema") }, singleLine = true)
    val parts = input.trim().split(':')
    val p = OceansPalette.entries.find { it.name == parts.getOrNull(1) }
    val s = OceansPlayerStyle.entries.find { it.name == parts.getOrNull(2) }
    val m = OceansMiniPlayerStyle.entries.find { it.name == parts.getOrNull(3) }
    val l = OceansLyricStyle.entries.find { it.name == parts.getOrNull(4) }
    if (parts.size == 5 && parts.first() == "OCEANS1" && p != null && s != null && m != null && l != null) {
        Text("${p.title} · ${s.label} · ${m.label} · ${l.label}")
        OutlinedButton(onClick = { apply(p, s, m, l); input = ""; feedback = "Tema aplicado" }) {
            Text("Aplicar combinación")
        }
    } else if (input.isNotBlank()) Text("Código incompleto o incompatible")
    if (feedback.isNotBlank()) Text(feedback)
    Text("Widgets de inicio", style = MaterialTheme.typography.titleMedium)
    val manager = AppWidgetManager.getInstance(context)
    var manual by remember { mutableStateOf(false) }
    if (Build.VERSION.SDK_INT >= 26 && manager.isRequestPinAppWidgetSupported && !manual) {
        for ((label, receiver) in listOf("Reproductor" to NowPlaying4x1WidgetReceiver::class.java,
            "Tocadiscos" to TurntableWidgetReceiver::class.java)) {
            OutlinedButton(onClick = {
                manual = !runCatching { manager.requestPinAppWidget(ComponentName(context, receiver), null, null) }
                    .getOrDefault(false)
            }) { Text("Añadir · $label") }
        }
    } else Text("Mantén pulsado el fondo del escritorio y elige Widgets → Oceans.")
}
