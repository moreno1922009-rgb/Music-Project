package com.mochyy.mochymusic.ui.oceans

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.navigation.NavController
import com.mochyy.mochymusic.LocalPlayerConnection
import com.mochyy.mochymusic.constants.CrossmixMode
import com.mochyy.mochymusic.constants.CrossmixModeKey
import com.mochyy.mochymusic.constants.DefaultTransitionMode
import com.mochyy.mochymusic.eq.EqPresets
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
    val waves by animateFloatAsState(
        if (eightD.enabled) 0.19f + eightD.rotationSpeedHz / 5 else 0.07f,
        animationSpec = tween(240), label = "ocean-8d-preview",
    )

    OceanPage("Audio Lab", "Procesamiento de audio y salida", back = { nav.navigateUp() }) {
        item {
            OceanRow("Salida de audio", route?.name?.takeIf { it.isNotBlank() } ?: "Gestionada por Android",
                onClick = { nav.navigate("audio_pass") })
            Text("Los modos directos USB pueden omitir efectos.", style = MaterialTheme.typography.bodySmall,
                modifier = Modifier.padding(vertical = 8.dp))
        }
        item { OceanSection("Ecualizador") }
        item { OceanToggle("Ecualizador", eq.enabled, vm::setEnabled) }
        item {
            val gains = eq.nodes.filter { it.enabled }.sortedBy { it.frequency }.map { it.gain.toFloat() }
            Canvas(Modifier.fillMaxWidth().height(60.dp)) {
                if (gains.size > 1) {
                    val curve = Path()
                    gains.forEachIndexed { i, gain ->
                        val x = size.width * i / (gains.size - 1)
                        val y = size.height * (0.5f - gain.coerceIn(-12f, 12f) / 30f)
                        if (i == 0) curve.moveTo(x, y) else curve.lineTo(x, y)
                    }
                    drawPath(curve, OceanCyan, style = Stroke(2.dp.toPx()))
                }
            }
            Text("Ganancia por banda", style = MaterialTheme.typography.bodySmall)
        }
        item {
            val saved by vm.presets.collectAsState()
            var choosing by remember { mutableStateOf(false) }
            Box {
                OutlinedButton(onClick = { choosing = true }) { Text("Elegir preset") }
                DropdownMenu(choosing, { choosing = false }) {
                    val presets = EqPresets.BuiltIn.map { it.id to it.name } + saved.map { it.id to it.name }
                    presets.forEach { (id, name) ->
                        DropdownMenuItem(text = { Text(name) }, onClick = {
                            choosing = false
                            vm.applyPreset(id)
                        })
                    }
                }
            }
        }
        item { OceanRow("Editar bandas y presets", "Curvas, preamplificación y AutoEQ", onClick = { nav.navigate("equalizer") }) }
        item { OceanSection("Espacio y mezcla") }
        item { OceanToggle("Audio espacial", spatial.enabled, { on -> vm.updateSpatial { it.copy(enabled = on) } }) }
        item { OceanToggle("3D Sims", stage.enabled, { on -> vm.updateStage { it.copy(enabled = on) } }, "Escena virtual") }
        item { OceanToggle("8D", eightD.enabled, { on -> vm.updateEightD { it.copy(enabled = on) } }, "Giro entre canales") }
        if (eightD.enabled) item {
            OceanWave(Modifier.fillMaxWidth().height(64.dp), amplitude = waves)
            Text("Vista ilustrativa del giro", style = MaterialTheme.typography.bodySmall)
            Text("Frecuencia de giro · ${"%.2f".format(eightD.rotationSpeedHz)} Hz")
            Slider(eightD.rotationSpeedHz, { speed -> vm.updateEightD { it.copy(rotationSpeedHz = speed) } },
                valueRange = 0.05f..0.5f)
        }
        item { OceanToggle("Reverberación", reverb.enabled, { on -> vm.updateReverb { it.copy(enabled = on) } }) }
        if (reverb.enabled) item {
            Text("Mezcla de reverberación · ${(reverb.mix * 100).toInt()} %")
            Slider(reverb.mix, { amount -> vm.updateReverb { it.copy(mix = amount, presetId = null) } })
        }
        item { OceanToggle("Mono", spatial.mono, { on -> vm.updateSpatial { it.copy(mono = on) } }) }
        item { OceanToggle("Sonoridad", loudness.enabled, { on -> vm.updateLoudness { it.copy(enabled = on) } }) }
        item { OceanRow("Sala 3D", "Posición y espacio de escucha", onClick = { nav.navigate("audio_stage") }) }
        item { OceanToggle("Activar mezclador", mixerState.enabled, mixer.store::setEnabled) }
        item { OceanRow("Mezclador", "Canales, envíos y efectos", onClick = { nav.navigate("audio_mixer") }) }
        item { OceanRow("Parámetros y perfiles de efectos", onClick = { nav.navigate("audio_fx") }) }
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
        item { OceanRow("Audio Pass y USB", "Dispositivos y modos de salida", onClick = { nav.navigate("audio_pass") }) }
    }
}
