package com.mochyy.mochymusic.ui.oceans

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.selected
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Surface
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.text.style.TextOverflow
import com.mochyy.mochymusic.ui.component.LocalZoomOutOverlayState
import com.mochyy.mochymusic.ui.screens.devices.rememberDevicesLink
import com.mochyy.mochymusic.ui.screens.devices.showDeviceIntegration
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.mochyy.mochymusic.LocalPlayerConnection
import com.mochyy.mochymusic.R
import com.mochyy.mochymusic.ui.player.LyricsScreen
import com.mochyy.mochymusic.ui.screens.Screens
import com.mochyy.mochymusic.ui.utils.isLandscapeLayout
import com.mochyy.mochymusic.utils.rememberEnumPreference

@Composable
internal fun isOceansTablet(): Boolean =
    isLandscapeLayout() && LocalConfiguration.current.screenWidthDp >= 840

@Composable
internal fun OceansRail(
    screens: List<Screens>,
    selectedRoute: String,
    audioLabSelected: Boolean,
    onAudioLab: () -> Unit,
    onSelect: (Screens) -> Unit,
) {
    Box(Modifier.width(148.dp).fillMaxHeight()) {
        // The rail is recorded into glassRoot. Sampling that root here creates a RenderNode cycle.
        OceansNavigationGlass(Modifier.matchParentSize(), sampleBackdrop = false)
        Column(Modifier.fillMaxSize().padding(horizontal = 10.dp, vertical = 30.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(bottom = 12.dp)) {
            Image(painterResource(R.drawable.oceans_launcher), contentDescription = null, modifier = Modifier.size(40.dp))
            Text(stringResource(R.string.oceans_app_name), style = MaterialTheme.typography.titleMedium,
                maxLines = 1, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis)
        }
        screens.forEach { screen ->
            if (screen == Screens.Settings) {
                OceansRailLink("Audio Lab", R.drawable.equalizer, audioLabSelected, onAudioLab)
            }
            val icon = when (screen) {
                Screens.Home -> R.drawable.home_outlined
                Screens.Search -> R.drawable.search_outline
                Screens.Library -> R.drawable.queue_music
                Screens.Settings -> R.drawable.settings
            }
            OceansRailLink(stringResource(screen.titleId), icon, !audioLabSelected && selectedRoute == screen.route) {
                onSelect(screen)
            }
        }
            Spacer(Modifier.weight(1f))
            OceanWave(Modifier.fillMaxWidth().height(48.dp), amplitude = 0.20f)
        }
    }
}

@Composable
private fun OceansRailLink(label: String, icon: Int, selected: Boolean, onClick: () -> Unit) {
    val millis = oceansNavigationMillis()
    val scale by animateFloatAsState(if (selected) 1.14f else 1f, tween(millis), label = "oceans-rail-icon")
    val chipColor by animateColorAsState(
        if (selected) OceanCyan.copy(alpha = 0.18f) else androidx.compose.ui.graphics.Color.Transparent,
        tween(millis), label = "oceans_navigation",
    )
    TextButton(onClick = onClick,
        modifier = Modifier.fillMaxWidth().background(chipColor, MaterialTheme.shapes.medium).semantics { this.selected = selected },
        contentPadding = PaddingValues(horizontal = 8.dp),
    ) {
        val tint = if (selected) OceanCyan else MaterialTheme.colorScheme.onSurface
        Icon(painterResource(icon), null, tint = tint, modifier = Modifier.size(18.dp).graphicsLayer { scaleX = scale; scaleY = scale })
        Text(label, color = tint, maxLines = 1, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f).padding(start = 8.dp))
    }
}

@Composable
internal fun OceansLyrics(bottomInset: Dp, onExpand: () -> Unit) {
    val player = LocalPlayerConnection.current
    val obscured = com.mochyy.mochymusic.ui.component.LocalPlayerBottomSheetState.current?.isExpanded == true
    val (lyricsStyle) = rememberEnumPreference(OceansLyricStyleKey, OceansLyricStyle.Classic)
    var showLyrics by rememberSaveable { mutableStateOf(false) }
    val sheets = LocalZoomOutOverlayState.current
    val devices = rememberDevicesLink()
    BoxWithConstraints(
        modifier = Modifier.width(272.dp).fillMaxHeight()
            .background(Brush.verticalGradient(listOf(OceanPanel, OceanNavy)))
            .padding(top = 32.dp, bottom = bottomInset, start = 12.dp, end = 12.dp),
    ) {
        if (obscured) { Spacer(Modifier.fillMaxSize()); return@BoxWithConstraints }
        val height = maxHeight
        if (player == null) {
            LyricsPlaceholder()
        } else {
            val metadata by player.mediaMetadata.collectAsStateWithLifecycle()
            val track by player.uiState.trackInfo.collectAsStateWithLifecycle()
            val transport by player.uiState.transportState.collectAsStateWithLifecycle()
            if (metadata == null) {
                Column(Modifier.fillMaxSize()) {
                    OceanSection("Ahora suena")
                    LyricsPlaceholder()
                }
            } else {
                Column(Modifier.fillMaxSize()) {
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        Text(if (showLyrics) "Letras" else "Ahora suena", Modifier.weight(1f),
                            style = MaterialTheme.typography.titleMedium)
                        TextButton(onClick = { showLyrics = !showLyrics }) {
                            Text(if (showLyrics) "Portada" else "Letras")
                        }
                    }
                    if (showLyrics) {
                        LyricsScreen(onClose = { showLyrics = false }, screenHeight = height,
                            contentBottomInset = 0.dp, showHeader = false, oceanStyle = lyricsStyle,
                            modifier = Modifier.weight(1f).fillMaxWidth())
                    } else {
                        Column(Modifier.weight(1f).verticalScroll(rememberScrollState()),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            androidx.compose.animation.Crossfade(track.thumbnailUrl,
                                animationSpec = tween(oceansNavigationMillis()), label = "tablet-artwork") { art ->
                                OceanCover(art, Modifier.fillMaxWidth().aspectRatio(1f))
                            }
                            Text(track.title, style = MaterialTheme.typography.titleLarge,
                                maxLines = 2, overflow = TextOverflow.Ellipsis)
                            Text(track.artist, color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 2, overflow = TextOverflow.Ellipsis)
                            OceansWaveProgress(player, track.mediaId)
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                OceanTimestamp(player, total = false)
                                OceanTimestamp(player, total = true)
                            }
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                DockButton(R.drawable.skip_previous, "Anterior", player::seekToPrevious, transport.canSkipPrevious)
                                DockPlayPause(transport, player::togglePlayPause)
                                DockButton(R.drawable.skip_next, "Siguiente", player::seekToNext, transport.canSkipNext)
                                DockButton(if (track.liked) R.drawable.favorite else R.drawable.favorite_border,
                                    if (track.liked) "Quitar de favoritos" else "Agregar a favoritos", player::toggleLike)
                            }
                            val handoff = LocalOceansHandoff.current
                            Surface(shape = RoundedCornerShape(18.dp), color = OceanPanel) {
                                Column(Modifier.fillMaxWidth().padding(8.dp)) {
                                    OceanRow("Dispositivos", "Conectar o controlar reproducción",
                                        icon = R.drawable.speaker_apple, onClick = { sheets.showDeviceIntegration(devices) })
                                    if (handoff != null) {
                                        handoff.devices.take(3).forEach { device ->
                                            TextButton(onClick = { handoff.send(device) },
                                                enabled = !handoff.sending,
                                                modifier = Modifier.fillMaxWidth()) {
                                                Text(device.name, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                            }
                                        }
                                        handoff.status?.let { Text(it, style = MaterialTheme.typography.bodySmall) }
                                    }
                                }
                            }
                            TextButton(onClick = onExpand) { Text("Abrir reproductor") }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun LyricsPlaceholder() {
    Box(Modifier.fillMaxSize().padding(20.dp), contentAlignment = Alignment.Center) {
        Text(stringResource(R.string.oceans_lyrics_empty), color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
internal fun OceansBottomNavigation(
    screens: List<Screens>,
    selectedRoute: String,
    obscured: Boolean,
    onSelect: (Screens) -> Unit,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier.fillMaxWidth().background(OceanPanel).navigationBarsPadding(),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        screens.forEach { screen ->
            val label = when (screen) {
                Screens.Home -> "Inicio"
                Screens.Search -> "Buscar"
                Screens.Library -> "Biblioteca"
                Screens.Settings -> "Ajustes"
            }
            val color by animateColorAsState(
                if (screen.route == selectedRoute) OceanCyan else MaterialTheme.colorScheme.onSurfaceVariant,
                tween(150), label = "ocean-tab",
            )
            TextButton(
                onClick = { onSelect(screen) },
                enabled = !obscured,
                modifier = Modifier.weight(1f),
                contentPadding = PaddingValues(horizontal = 2.dp),
            ) {
                Text(label, color = color, maxLines = 1)
            }
        }
    }
}
