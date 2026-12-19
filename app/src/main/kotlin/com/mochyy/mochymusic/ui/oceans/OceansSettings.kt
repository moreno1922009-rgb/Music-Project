package com.mochyy.mochymusic.ui.oceans

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.background
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.Alignment
import androidx.compose.ui.graphics.Brush
import androidx.compose.foundation.BorderStroke
import androidx.compose.ui.res.painterResource
import com.mochyy.mochymusic.R
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.unit.dp
import androidx.navigation.NavController
import kotlinx.coroutines.launch
import com.mochyy.mochymusic.core.updater.GithubRelease
import com.mochyy.mochymusic.core.updater.UpdateChannel
import com.mochyy.mochymusic.core.updater.getLatestRelease
import com.mochyy.mochymusic.core.updater.isNewerThanInstalled
import com.mochyy.mochymusic.ui.screens.update.UpdatePromptSheet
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

internal const val OceansAppearanceRoute = "oceans_appearance"
internal const val OceansAboutRoute = "oceans_about"
internal const val OceansPersonalizationRoute = "oceans_personalization"

@Composable
internal fun OceansSettings(nav: NavController, account: com.mochyy.mochymusic.account.OceansAccountViewModel) {
    val (connectionSound, setConnectionSound) = rememberPreference(OceansConnectionSoundKey, true)
    OceanPage("Ajustes", heading = {
        OceanHeading("Ajustes", "Oceans · ${BuildConfig.VERSION_NAME}") { OceansWaveMark(Modifier.size(38.dp)) }
    }) {
        if (account.signedIn) item(key = "account") {
            val design = PassDesign.read(passPreference(account.userId).value)
            Surface(onClick = { nav.navigate(OceansProfileRoute) }, shape = RoundedCornerShape(18.dp),
                color = OceanPanel) {
                Row(Modifier.fillMaxWidth().padding(12.dp), verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    PassPortrait(account, design, Modifier.size(52.dp))
                    Column(Modifier.weight(1f)) {
                        Text(account.displayName ?: "Mi perfil", style = MaterialTheme.typography.titleMedium)
                        Text("Ver mi Pase", style = MaterialTheme.typography.bodySmall)
                    }
                    Icon(painterResource(R.drawable.ic_chevron_right), null, tint = OceanCyan, modifier = Modifier.size(18.dp))
                }
            }
        }
        item(key = "profile") {
            OceansSettingsGroup("Perfil y diseño") {
                OceansSettingsLink(R.drawable.person, "Gustos musicales", "Edita tus artistas y géneros") { nav.navigate(OceansTasteRoute) }
                OceansSettingsLink(R.drawable.palette, "Personalización", "Paletas, fondo, letras y movimiento") {
                    nav.navigate(OceansPersonalizationRoute)
                }
            }
        }
        item(key = "sound") {
            OceansSettingsGroup("Sonido") {
                OceansSettingsLink(R.drawable.equalizer, "Audio Lab", "Ecualización, efectos y transiciones") { nav.navigate("audio_lab") }
                OceansSettingsLink(R.drawable.play, "Reproducción", "Calidad, continuidad y controles") { nav.navigate(PlaybackSettingsRoute) }
                OceansSettingsLink(R.drawable.speaker_apple, "Dispositivos y USB", "Salida de audio y Audio Pass") { nav.navigate("audio_pass") }
                OceanToggle("Sonido de conexión", connectionSound, setConnectionSound, "Ola al conectar audífonos o un DAC")
            }
        }
        item(key = "library") {
            OceansSettingsGroup("Biblioteca y aplicación") {
                OceansSettingsLink(R.drawable.sync, "Importar y sincronizar", "Trae y actualiza tus listas") { nav.navigate(ImportSyncRoute) }
                OceansSettingsLink(R.drawable.storage, "Copias y almacenamiento", "Exporta o restaura tu biblioteca y gestiona las descargas") {
                    nav.navigate(com.mochyy.mochymusic.ui.screens.settings.storage.StorageRoute)
                }
                OceansSettingsLink(R.drawable.refresh, "Actualizaciones", "Betas públicas y versiones estables") {
                    nav.navigate(OceansUpdatesRoute)
                }
                OceansSettingsLink(R.drawable.info, "Acerca de", "Versión, código, licencia y créditos") { nav.navigate(OceansAboutRoute) }
            }
        }
    }
}

@Composable
private fun OceansSettingsGroup(title: String? = null, content: @Composable ColumnScope.() -> Unit) {
    var visible by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { visible = true }
    val progress by animateFloatAsState(if (visible) 1f else 0f, tween(oceansNavigationMillis()), label = "settings-group")
    Column(Modifier.fillMaxWidth().padding(bottom = 8.dp).offset(y = (8 * (1f - progress)).dp)) {
        if (title != null) OceanSection(title)
        Surface(shape = RoundedCornerShape(24.dp), color = MaterialTheme.colorScheme.surfaceContainerLowest) {
            Column(Modifier.fillMaxWidth().padding(8.dp), content = content)
        }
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
                PlayerBackgroundStyle.DARK_GRADIENT to "Bruma",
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
    OceanPage("Acerca de Oceans", "Versión ${BuildConfig.VERSION_NAME}", back = { nav.navigateUp() }) {
        item {
            OceanRow("Oceans", "Reproductor de música para Android", showArtwork = true)
            OceanWave(Modifier.fillMaxWidth().height(80.dp))
        }
        item { OceanRow("Proyecto original", "Mochy Music de realidkroo · GPL-3.0", onClick = {
            links.openUri("https://github.com/realidkroo/mochy-music")
        }) }
        item {
            OceansDeveloperTeam(
                onOpenCode = { links.openUri("https://github.com/moreno1922009-rgb/Music-Project") },
            )
        }
        item { OceanRow("Licencia GPL-3.0", "Avisos originales y licencia del código", onClick = {
            links.openUri("https://github.com/moreno1922009-rgb/Music-Project/blob/oceans/v0.2.0-tablet/LICENSE")
        }) }
        item { OceanRow("Licencias y avisos", "Autores del código y de los recursos", onClick = {
            links.openUri("https://github.com/moreno1922009-rgb/Music-Project/blob/oceans/v0.2.0-tablet/NOTICE")
        }) }
    }
}

@Composable
private fun OceansDeveloperTeam(onOpenCode: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    val links = LocalUriHandler.current
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text("Creadores de Oceans", style = MaterialTheme.typography.titleLarge)
        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(28.dp),
            color = colors.surfaceContainerLowest,
            border = BorderStroke(1.dp, colors.outlineVariant),
        ) {
            Column {
                Box(
                    modifier = Modifier.fillMaxWidth().height(84.dp)
                        .background(Brush.horizontalGradient(listOf(colors.primaryContainer, colors.surface))),
                ) {
                    OceanWave(Modifier.matchParentSize())
                    OceansWaveMark(Modifier.align(Alignment.CenterEnd).padding(end = 20.dp).size(34.dp))
                }
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    DeveloperCard(
                        name = "Daner Moreno",
                        onWhatsApp = { links.openUri("https://wa.me/573147041697") },
                        onInstagram = { links.openUri("https://www.instagram.com/danerbrx/") },
                    )
                    DeveloperCard(
                        name = "Lucas Morelo",
                        onWhatsApp = { links.openUri("https://wa.me/573246078431") },
                        onInstagram = { links.openUri("https://www.instagram.com/lucasdavidmv/") },
                    )
                    OutlinedButton(onClick = onOpenCode, modifier = Modifier.fillMaxWidth()) {
                        Text("Código de Oceans en GitHub")
                    }
                }
            }
        }
    }
}

@Composable
private fun DeveloperCard(name: String, onWhatsApp: () -> Unit, onInstagram: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    Surface(shape = RoundedCornerShape(18.dp), color = colors.surfaceContainerLow) {
        Column(Modifier.fillMaxWidth().padding(14.dp)) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(14.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Surface(shape = CircleShape, color = colors.primaryContainer) {
                    Box(Modifier.size(44.dp), contentAlignment = Alignment.Center) {
                        Text(
                            name.take(1),
                            style = MaterialTheme.typography.titleMedium,
                            color = colors.onPrimaryContainer,
                        )
                    }
                }
                Text(name, style = MaterialTheme.typography.titleMedium, color = colors.onSurface)
            }
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                TextButton(onClick = onWhatsApp) { Text("WhatsApp") }
                TextButton(onClick = onInstagram) { Text("Instagram") }
            }
        }
    }
}


internal const val OceansUpdatesRoute = "oceans_updates"

@Composable
internal fun OceansUpdates(nav: NavController) {
    val scope = rememberCoroutineScope()
    var checking by remember { mutableStateOf(false) }
    var result by remember { mutableStateOf<String?>(null) }
    var available by remember { mutableStateOf<GithubRelease?>(null) }
    OceanPage("Actualizaciones", back = { nav.navigateUp() }) {
        item {
            OceanRow("Versión instalada", BuildConfig.VERSION_NAME)
            Text("Oceans consulta betas públicas y versiones estables.")
            OceanRow("Hacer una copia antes de actualizar", "Guarda tu biblioteca en un ZIP",
                icon = R.drawable.backup, onClick = {
                    nav.navigate(com.mochyy.mochymusic.ui.screens.settings.storage.StorageRoute)
                })
            Button(enabled = !checking, onClick = {
                checking = true
                scope.launch {
                    try {
                        getLatestRelease(UpdateChannel.Release, force = true).fold(
                            onSuccess = { release ->
                                available = release?.takeIf { isNewerThanInstalled(it.version) }
                                result = when {
                                    release == null -> "No se encontró una APK compatible. Vuelve a intentarlo."
                                    available == null -> "Oceans está al día."
                                    else -> "Actualización disponible"
                                }
                            },
                            onFailure = { result = "No se pudo buscar actualizaciones. Vuelve a intentarlo." },
                        )
                    } finally {
                        checking = false
                    }
                }
            }) { Text(if (checking) "Buscando…" else "Buscar actualizaciones") }
            result?.let { Text(it, color = MaterialTheme.colorScheme.onSurfaceVariant) }
        }
    }
    available?.let { release ->
        UpdatePromptSheet(release, userName = "", onSnooze = { available = null }, onDismiss = { available = null })
    }
}
