package com.mochyy.mochymusic.ui.oceans

import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.Alignment
import androidx.compose.ui.res.painterResource
import com.mochyy.mochymusic.R
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.unit.dp
import androidx.navigation.NavController
import com.mochyy.mochymusic.BuildConfig
import com.mochyy.mochymusic.constants.AnimationSpeedKey
import com.mochyy.mochymusic.constants.DisableBlurKey
import com.mochyy.mochymusic.constants.DynamicThemeKey
import com.mochyy.mochymusic.constants.FlagshipBackgroundStyleKey
import com.mochyy.mochymusic.constants.PlayerBackgroundStyle
import com.mochyy.mochymusic.constants.EnableElementBlurAnimatorKey
import com.mochyy.mochymusic.constants.LyricsMotionStyle
import com.mochyy.mochymusic.constants.LyricsMotionStyleKey
import com.mochyy.mochymusic.floating.rememberFloatingLyricsSwitch
import com.mochyy.mochymusic.ui.screens.settings.PlaybackSettingsRoute
import com.mochyy.mochymusic.ui.screens.settings.importsync.ImportSyncRoute
import com.mochyy.mochymusic.utils.rememberEnumPreference
import com.mochyy.mochymusic.utils.rememberPreference
import androidx.compose.ui.res.stringResource

internal const val OceansAppearanceRoute = "oceans_appearance"
internal const val OceansAboutRoute = "oceans_about"

@Composable
internal fun OceansSettings(nav: NavController) {
    OceanPage("Ajustes", heading = {
        Column(Modifier.fillMaxWidth().padding(bottom = 16.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            OceanCover(null, Modifier.size(70.dp))
            OceanWave(Modifier.fillMaxWidth().height(44.dp), amplitude = 0.22f)
            Text("Ajustes", style = MaterialTheme.typography.headlineLarge)
        }
    }) {
        item { OceanRow("Modo invitado", "Tu biblioteca local está disponible sin una cuenta de Oceans.", icon = R.drawable.person) }
        item { OceansSettingsLink(R.drawable.palette, "Apariencia", "Fondo, desenfoque, letras y movimiento") { nav.navigate(OceansAppearanceRoute) } }
        item { OceansSettingsLink(R.drawable.equalizer, "Audio Lab", "Ecualización, efectos y transiciones") { nav.navigate("audio_lab") } }
        item { OceansSettingsLink(R.drawable.play, "Reproducción", "Calidad, continuidad y controles") { nav.navigate(PlaybackSettingsRoute) } }
        item { OceansSettingsLink(R.drawable.speaker_apple, "Dispositivos y USB", "Salida de audio y Audio Pass") { nav.navigate("audio_pass") } }
        item { OceansSettingsLink(R.drawable.sync, "Importar y sincronizar", "Trae y actualiza tus listas") { nav.navigate(ImportSyncRoute) } }
        item { OceansSettingsLink(R.drawable.storage, "Almacenamiento", "Caché, descargas y archivos") {
            nav.navigate(com.mochyy.mochymusic.ui.screens.settings.storage.StorageRoute)
        } }
        item { OceansSettingsLink(R.drawable.info, "Acerca de", "Versión, código, licencia y créditos") { nav.navigate(OceansAboutRoute) } }
    }
}

@Composable
private fun OceansSettingsLink(icon: Int, title: String, description: String, open: () -> Unit) {
    OceanRow(title, description, onClick = open, icon = icon) {
        Icon(painterResource(R.drawable.ic_chevron_right), null, tint = OceanCyan, modifier = Modifier.size(18.dp))
    }
}

@Composable
internal fun OceansAppearance(nav: NavController) {
    val (artworkTheme, setArtworkTheme) = rememberPreference(DynamicThemeKey, true)
    val (background, setBackground) = rememberEnumPreference(FlagshipBackgroundStyleKey, PlayerBackgroundStyle.AMBIENT)
    var backgroundMenu by remember { mutableStateOf(false) }
    val (noBlur, setNoBlur) = rememberPreference(DisableBlurKey, false)
    val (motion, setMotion) = rememberPreference(EnableElementBlurAnimatorKey, true)
    val (speed, setSpeed) = rememberPreference(AnimationSpeedKey, 1f)
    val (lyricStyle, setLyricStyle) = rememberEnumPreference(LyricsMotionStyleKey, LyricsMotionStyle.MOTION)
    val (floating, setFloating) = rememberFloatingLyricsSwitch()
    val (showPrevious, setShowPrevious) = rememberPreference(OceansDockPreviousKey, false)
    OceanPage("Apariencia", back = { nav.navigateUp() }) {
        item { OceanToggle("Color de la portada", artworkTheme, setArtworkTheme, "Usar el color de la pista en el reproductor.") }
        item {
            val styles = listOf(
                PlayerBackgroundStyle.AMBIENT to "Ambiente",
                PlayerBackgroundStyle.DARK_GRADIENT to "Gradiente nocturno",
                PlayerBackgroundStyle.COVER_GRADIENT to "Gradiente de portada",
                PlayerBackgroundStyle.SOLID to "Sólido",
            )
            Box {
                OceanRow("Fondo del reproductor", styles.firstOrNull { it.first == background }?.second ?: "Personalizado",
                    onClick = { backgroundMenu = true })
                DropdownMenu(backgroundMenu, { backgroundMenu = false }, containerColor = OceanPanel) {
                    styles.forEach { (style, label) ->
                        DropdownMenuItem(text = { Text(label) }, onClick = { backgroundMenu = false; setBackground(style) })
                    }
                }
            }
        }
        item { OceanToggle("Desenfoque", !noBlur, { setNoBlur(!it) }) }
        item { OceanToggle("Movimiento reducido", !motion, { setMotion(!it) }) }
        item {
            Column(Modifier.fillMaxWidth()) {
                OceanSection("Velocidad de animación")
                Text("${"%.2f".format(speed)}×")
                Slider(value = speed.coerceIn(0.5f, 2f), onValueChange = setSpeed,
                    enabled = motion, valueRange = 0.5f..2f, steps = 5)
            }
        }
        item {
            OceanToggle("Letras con movimiento", lyricStyle == LyricsMotionStyle.MOTION,
                { setLyricStyle(if (it) LyricsMotionStyle.MOTION else LyricsMotionStyle.PLAIN) })
        }
        item { OceanToggle("Reproductor flotante", floating, setFloating, "Requiere permiso para mostrarse sobre otras aplicaciones.") }
        item { OceanToggle("Botón anterior en teléfonos", showPrevious, setShowPrevious,
            "Muestra el botón de pista anterior en el minirreproductor compacto.") }
    }
}

@Composable
internal fun OceansAbout(nav: NavController) {
    val links = LocalUriHandler.current
    val credit = stringResource(com.mochyy.mochymusic.R.string.oceans_credit)
    OceanPage("Acerca de Oceans", "Versión ${BuildConfig.VERSION_NAME}", back = { nav.navigateUp() }) {
        item {
            OceanRow("Oceans", "Reproductor de música para Android", showArtwork = true)
            OceanWave(Modifier.fillMaxWidth().height(80.dp))
        }
        item { OceanRow("Código de Oceans", "GitHub", onClick = { links.openUri("https://github.com/moreno1922009-rgb/Music-Project") }) }
        item { OceanRow("Mochy Music y sus autores", credit, onClick = { links.openUri("https://github.com/realidkroo/Mochy-Music") }) }
        item { OceanRow("Licencia GPL-3.0", "Avisos originales y licencia del código", onClick = {
            links.openUri("https://github.com/moreno1922009-rgb/Music-Project/blob/oceans/v0.2.0-tablet/LICENSE")
        }) }
        item { OceanRow("Avisos y recursos de Oceans", "Atribución del código y de Pulso azul", onClick = {
            links.openUri("https://github.com/moreno1922009-rgb/Music-Project/blob/oceans/v0.2.0-tablet/NOTICE")
        }) }
    }
}
