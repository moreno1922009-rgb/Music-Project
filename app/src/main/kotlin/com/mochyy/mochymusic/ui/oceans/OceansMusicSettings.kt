package com.mochyy.mochymusic.ui.oceans

import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import com.mochyy.mochymusic.importer.LinkSource
import com.mochyy.mochymusic.ui.screens.settings.importsync.LinkInputDialog
import com.mochyy.mochymusic.ui.screens.settings.importsync.PendingImportHost
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.navigation.NavController
import com.mochyy.mochymusic.constants.PersistentQueueKey
import com.mochyy.mochymusic.constants.ResumeOnBluetoothConnectKey
import com.mochyy.mochymusic.constants.SkipSilenceKey
import com.mochyy.mochymusic.constants.StopPlaybackOnTaskRemovedKey
import com.mochyy.mochymusic.ui.screens.settings.importsync.ImportProgressRoute
import com.mochyy.mochymusic.ui.screens.settings.importsync.ImportProvidersRoute
import com.mochyy.mochymusic.ui.screens.settings.importsync.ImportTuneMyMusicRoute
import com.mochyy.mochymusic.utils.rememberPreference
import com.mochyy.mochymusic.viewmodels.ImportSyncViewModel

internal const val OceansAdvancedPlaybackRoute = "oceans_playback_advanced"
internal const val OceansAdvancedImportRoute = "oceans_import_advanced"

@Composable
internal fun OceansPlaybackSettings(nav: NavController) {
    val (stop, setStop) = rememberPreference(StopPlaybackOnTaskRemovedKey, false)
    val (queue, setQueue) = rememberPreference(PersistentQueueKey, true)
    val (silence, setSilence) = rememberPreference(SkipSilenceKey, false)
    val (bluetooth, setBluetooth) = rememberPreference(ResumeOnBluetoothConnectKey, false)
    val (wifiVideo, setWifiVideo) = rememberPreference(OceansVideoWifiKey, true)
    val (autoVideo, setAutoVideo) = rememberPreference(OceansVideoAutoplayKey, false)
    OceanPage("Reproducción", back = { nav.navigateUp() }) {
        item { OceanToggle("Videos solo con Wi-Fi", wifiVideo, setWifiVideo) }
        item { OceanToggle("Reproducción automática de videos", autoVideo, setAutoVideo, "Sin sonido al comenzar") }
        item { OceanToggle("Mantener el audio al cerrar la app", !stop, { setStop(!it) }) }
        item { OceanToggle("Recordar la cola", queue, setQueue) }
        item { OceanToggle("Saltar silencios", silence, setSilence) }
        item { OceanToggle("Reanudar al conectar Bluetooth", bluetooth, setBluetooth) }
        item { OceanRow("Calidad de audio", onClick = { nav.navigate("audio_quality") }) }
        item { OceanRow("Transiciones", onClick = { nav.navigate("crossmix_settings") }) }
        item { OceanRow("Audio Pass y USB", onClick = { nav.navigate("audio_pass") }) }
        item { OceanRow("Ajustes avanzados", "Mezcla con otras apps, interrupciones y errores de pista",
            onClick = { nav.navigate(OceansAdvancedPlaybackRoute) }) }
    }
}

@Composable
internal fun OceansImport(nav: NavController, vm: ImportSyncViewModel = hiltViewModel()) {
    val progress by vm.importProgress.collectAsState()
    var spotifyLink by remember { mutableStateOf(false) }
    OceanPage("Importar y sincronizar", back = { nav.navigateUp() }) {
        item {
            if (progress.isRunning || progress.isDone) {
                OceanRow(if (progress.isRunning) "Importación en curso" else "Resumen de importación",
                    "${progress.matchedTracks} coincidencias de ${progress.totalTracks} pistas",
                    onClick = { nav.navigate(ImportProgressRoute) })
                if (progress.unmatched.isNotEmpty()) {
                    TextButton(onClick = { nav.navigate(ImportProgressRoute) }) {
                        Text("Ver ${progress.unmatched.size} pistas sin coincidencia")
                    }
                }
            }
        }
        item { OceanRow("Importar playlist de Spotify", "Pega un enlace público sin iniciar sesión", onClick = { spotifyLink = true }) }
        item { OceanRow("Importar historial de Spotify", "Carga tu archivo de historial de escucha", onClick = { nav.navigate(OceansWeeklyStatsRoute) }) }
        item { OceanRow("Importar desde un servicio", "Elige el proveedor de tu lista", onClick = { nav.navigate(ImportProvidersRoute) }) }
        item { OceanRow("Importar un archivo CSV", "Usa un archivo exportado con TuneMyMusic", onClick = { nav.navigate(ImportTuneMyMusicRoute) }) }
        item { OceanRow("Sincronización y copias", "Gestiona cuentas musicales, sincronización y exportación",
            onClick = { nav.navigate(OceansAdvancedImportRoute) }) }
    }
    if (spotifyLink) LinkInputDialog(LinkSource.SPOTIFY, { spotifyLink = false }, { link ->
        spotifyLink = false
        vm.loadLink(link)
    })
    PendingImportHost(viewModel = vm, navController = nav)
}
