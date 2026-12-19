package com.mochyy.mochymusic.ui.oceans

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.selection.selectable
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.Alignment
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.log10
import kotlin.math.roundToInt
import java.text.NumberFormat
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.navigation.NavController
import com.mochyy.mochymusic.LocalPlayerConnection
import com.mochyy.mochymusic.R
import com.mochyy.mochymusic.eq.mixer.MixerStore
import com.mochyy.mochymusic.constants.CrossmixMode
import com.mochyy.mochymusic.constants.CrossmixModeKey
import com.mochyy.mochymusic.constants.DefaultTransitionMode
import com.mochyy.mochymusic.eq.EqPresets
import com.mochyy.mochymusic.eq.ReverbPresets
import com.mochyy.mochymusic.eq.audio.ResponseCurve
import com.mochyy.mochymusic.constants.EnableElementBlurAnimatorKey
import com.mochyy.mochymusic.utils.rememberPreference
import com.mochyy.mochymusic.eq.audio.ReplayGainMode
import com.mochyy.mochymusic.playback.audio.AudioOutputs
import com.mochyy.mochymusic.utils.rememberEnumPreference
import com.mochyy.mochymusic.viewmodels.AudioLabViewModel
import com.mochyy.mochymusic.viewmodels.MixerViewModel
import kotlinx.coroutines.flow.flowOf

@Composable
internal fun OceansAudioLab(
    nav: NavController, vm: AudioLabViewModel = hiltViewModel(), mixer: MixerViewModel = hiltViewModel(),
) {
    val accent = OceanCyan
    val mixerState by mixer.store.state.collectAsState()
    val eq by vm.eq.collectAsState()
    val reverb by vm.reverb.collectAsState()
    val spatial by vm.spatial.collectAsState()
    val eightD by vm.eightD.collectAsState()
    val stage by vm.stage.collectAsState()
    val loudness by vm.loudness.collectAsState()
    val normalize by vm.normalize.collectAsState()
    val playback by vm.playback.collectAsState()
    val (transition, setTransition) = rememberEnumPreference(CrossmixModeKey, DefaultTransitionMode)
    val outputs = LocalPlayerConnection.current?.service?.audioOutputs
    val devices by remember(outputs) { outputs?.devices ?: flowOf(emptyList<AudioOutputs.Device>()) }.collectAsState(initial = emptyList())
    val route = devices.firstOrNull { it.isActive }
    val (motion) = rememberPreference(EnableElementBlurAnimatorKey, true)
    val usbMixer by remember(outputs) { outputs?.mixer ?: flowOf(null) }.collectAsState(initial = null)
    val usbConnected = devices.any { it.kind == AudioOutputs.Kind.USB }
    val saved by vm.presets.collectAsState()
    val featured = listOf("oceans", "flat", "pop", "rock", "electronic", "vocal")
    val presets = EqPresets.BuiltIn.sortedBy { featured.indexOf(it.id).takeIf { rank -> rank >= 0 } ?: featured.size }
        .map { it.id to when (it.id) {
            "flat" -> "Plano"
            "electronic" -> "Electrónica"
            "vocal" -> "Voz"
            else -> it.name
        } } + saved.map { it.id to it.name }
    val eightDCard: @Composable () -> Unit = {
        OceanEffectCard("Audio 8D", eightD.enabled, { on -> vm.updateEightD { it.copy(enabled = on) } }) {
            val angle by animateFloatAsState(eightD.rotationSpeedHz, tween(if (motion) 240 else 0), label = "8d-preview")
            Canvas(Modifier.fillMaxWidth().height(76.dp)) {
                val radius = size.minDimension * 0.37f
                drawCircle(accent.copy(alpha = 0.15f), radius)
                drawCircle(accent.copy(alpha = 0.6f), radius, style = Stroke(1.dp.toPx()))
                drawCircle(accent.copy(alpha = 0.35f), radius * 0.6f, style = Stroke(1.dp.toPx()))
                val radians = angle * 12f
                drawCircle(accent, 4.dp.toPx(), Offset(center.x + cos(radians) * radius, center.y - sin(radians) * radius))
            }
            Text("Vista ilustrativa del giro", style = MaterialTheme.typography.labelSmall)
            OceanEffectSlider("Giro · ${"%.2f".format(eightD.rotationSpeedHz)} Hz", eightD.rotationSpeedHz,
                eightD.enabled, 0.05f..0.5f) { speed -> vm.updateEightD { it.copy(rotationSpeedHz = speed) } }
            OceanEffectSlider("Profundidad · ${(eightD.depth * 100).toInt()} %", eightD.depth, eightD.enabled) { depth ->
                vm.updateEightD { it.copy(depth = depth) }
            }
        }
    }
    val spatialCard: @Composable () -> Unit = {
        OceanEffectCard("Audio espacial", spatial.enabled, { on -> vm.updateSpatial { it.copy(enabled = on) } }) {
            val spread by animateFloatAsState(spatial.amount.coerceIn(0f, 1f), tween(if (motion) 240 else 0), label = "spatial-preview")
            Canvas(Modifier.fillMaxWidth().height(76.dp)) {
                val radius = size.minDimension * 0.15f
                drawCircle(accent.copy(alpha = 0.22f), radius * 1.9f)
                repeat(3) { i ->
                    val distance = radius * (1f + spread * 2f + i * 0.75f)
                    drawCircle(accent.copy(alpha = 0.57f - i * 0.14f), distance, style = Stroke(1.dp.toPx()))
                }
                drawCircle(accent, radius)
            }
            Text("Procesamiento para auriculares", style = MaterialTheme.typography.labelSmall)
            OceanEffectSlider("Amplitud · ${(spatial.amount * 100).toInt()} %", spatial.amount, spatial.enabled) { amount ->
                vm.updateSpatial { it.copy(amount = amount) }
            }
            OceanToggle("Envolvente simulado", spatial.surround, { on -> vm.updateSpatial { it.copy(surround = on) } })
        }
    }
    val reverbCard: @Composable () -> Unit = {
        OceanEffectCard("Reverberación", reverb.enabled, { on -> vm.updateReverb { it.copy(enabled = on) } }) {
            val reverbWave by animateFloatAsState(reverb.mix, tween(if (motion) 240 else 0), label = "reverb-preview")
            OceanWave(Modifier.fillMaxWidth().height(60.dp), amplitude = reverbWave * 0.22f)
            OceanPresetMenu(ReverbPresets.All.firstOrNull { it.id == reverb.presetId }?.name ?: "Sala personalizada",
                ReverbPresets.All.map { it.id to it.name }) { id ->
                ReverbPresets.All.firstOrNull { it.id == id }?.let { preset -> vm.updateReverb { it.withPreset(preset) } }
            }
            OceanEffectSlider("Mezcla · ${(reverb.mix * 100).toInt()} %", reverb.mix, reverb.enabled) { amount ->
                vm.updateReverb { it.copy(mix = amount, presetId = null) }
            }
            OceanEffectSlider("Tamaño de sala · ${(reverb.roomSize * 100).toInt()} %", reverb.roomSize, reverb.enabled) { amount ->
                vm.updateReverb { it.copy(roomSize = amount, presetId = null) }
            }
        }
    }
    val mixerCard: @Composable () -> Unit = {
        OceanEffectCard("Mezclador", mixerState.enabled, mixer.store::setEnabled) {
            val buses = listOf(mixerState.master) + mixerState.buses.take(2)
            buses.forEachIndexed { index, bus ->
                val name = bus.name.ifBlank { if (bus.isMaster) "Salida principal" else "Canal $index" }
                OceanEffectSlider("$name · ${"%+.1f".format(bus.gainDb)} dB", bus.gainDb, mixerState.enabled,
                    MixerStore.MinGainDb..MixerStore.MaxGainDb) { db -> mixer.store.setGain(bus.id, db) }
            }
            TextButton(onClick = { nav.navigate("audio_mixer") }) { Text("Abrir mezclador") }
        }
    }

    BoxWithConstraints(Modifier.fillMaxSize()) {
        val panelWidth = maxWidth - 40.dp
        val columns = when {
            panelWidth >= 720.dp -> 4
            panelWidth >= 440.dp -> 2
            else -> 1
        }
        val separatePresets = panelWidth >= 590.dp
        OceanPage("Audio Lab", back = { nav.navigateUp() }, heading = {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Icon(painterResource(R.drawable.equalizer), null, tint = OceanCyan, modifier = Modifier.size(30.dp))
                Column {
                    Text("Audio Lab", style = MaterialTheme.typography.headlineLarge)
                    Text("Personaliza el sonido de Oceans", style = MaterialTheme.typography.bodyMedium)
                }
            }
        }) {
            item {
                val eqCard: @Composable () -> Unit = {
                    OceanEffectCard("Ecualizador", eq.enabled, vm::setEnabled) {
                        val curve = remember(eq.nodes) { ResponseCurve(ResponseCurve.logSpaced(96)).response(eq.nodes) }
                        val points = remember(eq.nodes) {
                            eq.nodes.filter { it.enabled && it.frequency in 20.0..20_000.0 }.map {
                                ((log10(it.frequency) - log10(20.0)) / 3.0).toFloat()
                            }
                        }
                        OceanEqGraph(curve, points, eq.enabled, if (separatePresets) 136 else 104)
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            val ticks = if (separatePresets) listOf("20 Hz", "80 Hz", "320 Hz", "1,3 kHz", "5 kHz", "20 kHz")
                                else listOf("20 Hz", "630 Hz", "20 kHz")
                            ticks.forEach { Text(it, style = MaterialTheme.typography.labelSmall) }
                        }
                        if (!separatePresets) OceanPresetMenu(
                            presets.firstOrNull { it.first == eq.presetId }?.second ?: "Curva personalizada", presets, vm::applyPreset,
                        )
                        var editing by androidx.compose.runtime.saveable.rememberSaveable { mutableStateOf(false) }
                        TextButton(onClick = { editing = !editing }) {
                            Text(if (editing) "Ocultar bandas" else "Ajustar bandas")
                        }
                        androidx.compose.animation.AnimatedVisibility(visible = editing,
                            enter = androidx.compose.animation.fadeIn(tween(oceansNavigationMillis())),
                            exit = androidx.compose.animation.fadeOut(tween(oceansNavigationMillis()))) {
                            Column(Modifier.fillMaxWidth()) {
                                eq.nodes.forEachIndexed { index, band ->
                                    val frequency = com.mochyy.mochymusic.viewmodels.frequencyLabel(band.frequency)
                                    val gain = com.mochyy.mochymusic.viewmodels.gainLabel(band.gain)
                                    OceanEffectSlider("$frequency  ·  $gain", band.gain.toFloat(), eq.enabled, -12f..12f) { value ->
                                        vm.updateNode(index) { it.copy(gain = (value * 2).roundToInt() / 2.0, enabled = true) }
                                    }
                                    OceanEffectSlider("Frecuencia · $frequency", kotlin.math.log10(band.frequency).toFloat(),
                                        eq.enabled, 1.30103f..4.30103f) { value ->
                                        vm.updateNode(index) { it.copy(frequency = Math.pow(10.0, value.toDouble()).coerceIn(20.0, 20000.0)) }
                                    }
                                    OceanEffectSlider("Factor Q · ${"%.2f".format(band.q)}", band.q.toFloat(),
                                        eq.enabled, 0.1f..10f) { value ->
                                        vm.updateNode(index) { it.copy(q = (value * 100).roundToInt() / 100.0) }
                                    }
                                }
                                if (eq.nodes.isEmpty()) Text("Elige un ajuste o restaura la curva para añadir bandas.")
                                OceanToggle("Preamplificación automática", eq.autoPreamp, vm::setAutoPreamp)
                                if (!eq.autoPreamp) OceanEffectSlider("Preamplificación · ${com.mochyy.mochymusic.viewmodels.gainLabel(eq.preamp)}",
                                    eq.preamp.toFloat(), eq.enabled, -12f..12f) { vm.setPreamp(it.toDouble()) }
                                TextButton(onClick = vm::reset) { Text("Restaurar curva plana") }
                            }
                        }
                        TextButton(onClick = { nav.navigate("equalizer") }) { Text("Filtros avanzados y AutoEQ") }
                    }
                }
                if (separatePresets) {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        Box(Modifier.weight(3f)) { eqCard() }
                        OceanPresetsPanel(presets, eq.presetId, vm::applyPreset, Modifier.weight(1f).widthIn(min = 144.dp))
                    }
                } else eqCard()
            }
            item {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    listOf(eightDCard, spatialCard, reverbCard, mixerCard).chunked(columns).forEach { cards ->
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            cards.forEach { card -> Box(Modifier.weight(1f)) { card() } }
                        }
                    }
                }
            }
            item {
                val outputLabel = route?.name?.takeIf { it.isNotBlank() } ?: when (route?.kind) {
                    AudioOutputs.Kind.PHONE -> "Altavoces del dispositivo"
                    AudioOutputs.Kind.WIRED -> "Audífonos con cable"
                    AudioOutputs.Kind.USB -> "DAC USB"
                    AudioOutputs.Kind.BLUETOOTH -> "Dispositivo Bluetooth"
                    AudioOutputs.Kind.HDMI -> "Salida HDMI"
                    null -> "Gestionada por Android"
                }
                val status = when {
                    route?.kind == AudioOutputs.Kind.USB -> "USB activo"
                    usbConnected -> "USB conectado · otra salida activa"
                    else -> "Sin USB detectado"
                }
                val format = usbMixer?.takeIf { route?.kind == AudioOutputs.Kind.USB }?.let { active ->
                    val rate = "${NumberFormat.getNumberInstance().format(active.sampleRate / 1000.0)} kHz"
                    val bits = AudioOutputs.bitDepthOf(active.encoding)?.let { "$it bits" }
                    listOfNotNull(rate, bits, "Bit perfecto".takeIf { active.bitPerfect }).joinToString(" · ")
                }
                OceanRow("Salida de audio y USB", listOfNotNull(status, outputLabel, format).joinToString(" · "),
                    icon = R.drawable.speaker_apple, onClick = { nav.navigate("audio_pass") }) {
                    Icon(painterResource(R.drawable.ic_chevron_right), "Configurar salida", tint = OceanCyan,
                        modifier = Modifier.size(20.dp))
                }
            }
            item { OceanSection("Más controles") }
            item { OceanToggle("Mono", spatial.mono, { on -> vm.updateSpatial { it.copy(mono = on) } }) }
            item { OceanToggle("3D Sims", stage.enabled, { on -> vm.updateStage { it.copy(enabled = on) } }, "Escena virtual") }
            item { OceanRow("Sala 3D", "Posición y espacio de escucha", onClick = { nav.navigate("audio_stage") }) }
            item { OceanToggle("Sonoridad", loudness.enabled, { on -> vm.updateLoudness { it.copy(enabled = on) } }) }
            item {
                val profiles by vm.fxPresets.collectAsState()
                var save by remember { mutableStateOf(false) }
                var name by remember { mutableStateOf("") }
                OceanRow("Perfiles de efectos", "Guardar o recuperar velocidad y efectos", onClick = { nav.navigate("audio_fx") })
                if (profiles.isNotEmpty()) OceanPresetMenu("Cargar perfil", profiles.map { it.id to it.name }, vm::applyFxPreset)
                OutlinedButton(onClick = { name = ""; save = true }) { Text("Guardar perfil") }
                if (save) AlertDialog(
                    onDismissRequest = { save = false },
                    title = { Text("Guardar perfil de efectos") },
                    text = { OutlinedTextField(name, { name = it }, label = { Text("Nombre") }, singleLine = true) },
                    confirmButton = { TextButton(enabled = name.isNotBlank(), onClick = {
                        vm.saveFxPreset(name.trim())
                        save = false
                    }) { Text("Guardar") } },
                    dismissButton = { TextButton(onClick = { save = false }) { Text("Cancelar") } },
                )
            }
            item { OceanSection("Dinámica y transiciones") }
            item {
                OceanToggle("Normalización por álbum", normalize.replayGainMode == ReplayGainMode.Album,
                    { album -> vm.updateNormalize { it.copy(replayGainMode = if (album) ReplayGainMode.Album else ReplayGainMode.Track) } },
                    "Usa ReplayGain cuando la pista contiene esos datos.")
            }
            item {
                Text("Velocidad · ${"%.2f".format(playback.speed)}×")
                Slider(value = playback.speed.coerceIn(0.5f, 2f), onValueChange = { v -> vm.updatePlayback { it.copy(speed = v) } },
                    valueRange = 0.5f..2f)
                OceanToggle("Conservar tono", playback.preservePitch, { on -> vm.updatePlayback { it.copy(preservePitch = on) } })
                if (playback.preservePitch) {
                    Text("Tono · ${"%.1f".format(playback.pitchSemitones)} semitonos")
                    Slider(value = playback.pitchSemitones.coerceIn(-12f, 12f),
                        onValueChange = { v -> vm.updatePlayback { it.copy(pitchSemitones = v) } }, valueRange = -12f..12f)
                }
            }
            items(CrossmixMode.entries) { mode ->
                val name = when (mode) {
                    CrossmixMode.OFF -> "Sin fundido"
                    CrossmixMode.AUTO_CROSSFADE -> "Fundido automático"
                    CrossmixMode.MANUAL_CROSSFADE -> "Fundido manual"
                    CrossmixMode.CROSSMIX -> "CrossMix"
                }
                OceanRow(name, onClick = { setTransition(mode) }) {
                    RadioButton(selected = transition == mode, onClick = { setTransition(mode) })
                }
            }
            item { OceanRow("Ajustar transiciones", "Duración, continuidad y curvas", onClick = { nav.navigate("crossmix_settings") }) }
            item { OceanRow("Calidad de audio", onClick = { nav.navigate("audio_quality") }) }
        }
    }
}

@Composable
private fun OceanEqGraph(curve: DoubleArray, points: List<Float>, enabled: Boolean, height: Int) {
    val accent = OceanCyan
    Row(Modifier.fillMaxWidth().height(height.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        Column(Modifier.fillMaxHeight(), verticalArrangement = Arrangement.SpaceBetween,
            horizontalAlignment = Alignment.End) {
            listOf("+12", "+6", "0", "−6", "−12").forEach { Text(it, style = MaterialTheme.typography.labelSmall) }
        }
        Canvas(Modifier.weight(1f).fillMaxHeight().padding(vertical = 7.dp)) {
            fun gainY(db: Double) = size.height * (0.5f - db.coerceIn(-12.0, 12.0).toFloat() / 24f)
            repeat(5) { i ->
                val y = size.height * i / 4f
                drawLine(accent.copy(alpha = if (i == 2) 0.4f else 0.14f), Offset(0f, y), Offset(size.width, y))
            }
            points.forEach { fraction ->
                val x = size.width * fraction
                drawLine(accent.copy(alpha = 0.14f), Offset(x, 0f), Offset(x, size.height))
            }
            val line = Path()
            val fill = Path()
            curve.forEachIndexed { index, db ->
                val x = size.width * index / (curve.size - 1)
                val y = gainY(db)
                if (index == 0) {
                    line.moveTo(x, y)
                    fill.moveTo(x, y)
                } else {
                    line.lineTo(x, y)
                    fill.lineTo(x, y)
                }
            }
            fill.lineTo(size.width, size.height)
            fill.lineTo(0f, size.height)
            fill.close()
            val color = accent.copy(alpha = if (enabled) 1f else 0.42f)
            drawPath(fill, Brush.verticalGradient(listOf(color.copy(alpha = 0.23f), Color.Transparent)))
            drawPath(line, color.copy(alpha = 0.24f), style = Stroke(6.dp.toPx()))
            drawPath(line, color, style = Stroke(2.dp.toPx()))
            points.forEach { fraction ->
                val index = (fraction * (curve.size - 1)).roundToInt().coerceIn(curve.indices)
                drawCircle(color, 3.dp.toPx(), Offset(size.width * fraction, gainY(curve[index])))
            }
        }
    }
}

@Composable
private fun OceanPresetsPanel(
    presets: List<Pair<String, String>>, active: String?, choose: (String) -> Unit, modifier: Modifier,
) {
    val shape = RoundedCornerShape(16.dp)
    Column(modifier.background(OceanPanel, shape).border(1.dp, OceanCyan.copy(alpha = 0.22f), shape).padding(10.dp)) {
        Text("Preajustes", style = MaterialTheme.typography.titleMedium, modifier = Modifier.padding(bottom = 6.dp))
        LazyColumn(Modifier.height(192.dp), verticalArrangement = Arrangement.spacedBy(3.dp)) {
            items(items = presets, key = { it.first }) { (id, name) ->
                val selected = active == id
                Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(8.dp))
                    .background(if (selected) OceanCyan.copy(alpha = 0.16f) else OceanNavy.copy(alpha = 0.42f))
                    .selectable(selected, role = Role.RadioButton, onClick = { choose(id) })
                    .heightIn(min = 40.dp).padding(horizontal = 9.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text(name, Modifier.weight(1f), color = if (selected) OceanCyan else OceanInk,
                        maxLines = 1, overflow = TextOverflow.Ellipsis)
                    if (selected) Text("✓", color = OceanCyan)
                }
            }
        }
    }
}

@Composable
private fun OceanEffectCard(
    title: String,
    checked: Boolean,
    onChange: (Boolean) -> Unit,
    content: @Composable ColumnScope.() -> Unit,
) {
    val shape = RoundedCornerShape(18.dp)
    Column(
        Modifier.fillMaxWidth().background(Brush.verticalGradient(listOf(OceanPanel, OceanNavy)), shape)
            .border(1.dp, OceanCyan.copy(alpha = if (checked) 0.4f else 0.18f), shape).padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(title, Modifier.weight(1f), style = MaterialTheme.typography.titleMedium)
            Switch(checked, onChange, colors = SwitchDefaults.colors(checkedTrackColor = OceanCyan,
                checkedThumbColor = OceanNavy))
        }
        content()
    }
}

@Composable
private fun OceanPresetMenu(label: String, options: List<Pair<String, String>>, choose: (String) -> Unit) {
    var open by remember { mutableStateOf(false) }
    Box {
        OutlinedButton(onClick = { open = true }) { Text(label) }
        DropdownMenu(open, { open = false }, containerColor = OceanPanel) {
            options.forEach { (id, name) ->
                DropdownMenuItem(text = { Text(name) }, onClick = {
                    open = false
                    choose(id)
                })
            }
        }
    }
}

@Composable
private fun OceanEffectSlider(
    label: String, value: Float, enabled: Boolean, range: ClosedFloatingPointRange<Float> = 0f..1f,
    onChange: (Float) -> Unit,
) {
    Text(label, style = MaterialTheme.typography.labelMedium)
    Slider(value.coerceIn(range), onChange, enabled = enabled, valueRange = range,
        colors = SliderDefaults.colors(thumbColor = OceanCyan, activeTrackColor = OceanCyan))
}
