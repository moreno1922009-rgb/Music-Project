package com.mochyy.mochymusic.ui.oceans

import android.app.ActivityManager
import android.os.PowerManager
import androidx.compose.animation.core.*
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.datastore.preferences.core.*
import com.mochyy.mochymusic.LocalPlayerConnection
import com.mochyy.mochymusic.LocalDatabase
import com.mochyy.mochymusic.models.toMediaMetadata
import com.mochyy.mochymusic.ui.menu.AddToPlaylistDialog
import com.mochyy.mochymusic.R
import com.mochyy.mochymusic.constants.*
import com.mochyy.mochymusic.utils.*
import com.music.innertube.models.SongItem
import kotlinx.coroutines.launch

internal enum class DiscoveryMode(val label: String) {
    Classic("Clásico"), Flow("Oceans Flow"), Adaptive("Adaptativo")
}

internal val discoveryKey = stringPreferencesKey("oceans_discovery")
internal val exploreKey = booleanPreferencesKey("oceans_explore")
private val historyBackup = intPreferencesKey("oceans_private_backup")

@Composable
internal fun DiscoverySelector(settings: Boolean = false) {
    val (mode, select) = rememberEnumPreference(discoveryKey, DiscoveryMode.Classic)
    Column {
        LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            DiscoveryMode.entries.forEach { option ->
                item { FilterChip(mode == option, { select(option) }, { Text(option.label) }) }
            }
        }
        if (settings) {
            Text("Adaptativo usa Clásico con ahorro de batería o memoria limitada.", style = MaterialTheme.typography.bodySmall)
            val store = LocalContext.current.applicationContext.dataStore
            val prefs by store.data.collectAsState(initial = null)
            val scope = rememberCoroutineScope()
            val private = prefs?.get(historyBackup) != null
            OceanRow("Sesión privada", "Pausa el historial local de escucha y búsqueda hasta desactivarla.") {
                Switch(private, { enabled ->
                    scope.launch {
                        store.edit { p ->
                            val saved = p[historyBackup]
                            if (enabled && saved == null) {
                                p[historyBackup] = (if (p[PauseListenHistoryKey] == true) 1 else 0) +
                                    (if (p[PauseSearchHistoryKey] == true) 2 else 0)
                                p[PauseListenHistoryKey] = true
                                p[PauseSearchHistoryKey] = true
                            } else if (!enabled && saved != null) {
                                p[PauseListenHistoryKey] = saved and 1 != 0
                                p[PauseSearchHistoryKey] = saved and 2 != 0
                                p.remove(historyBackup)
                            }
                        }
                    }
                }, enabled = prefs != null)
            }
            val player = LocalPlayerConnection.current
            val (infinite) = rememberPreference(InfiniteQueueKey, true)
            OceanRow("Radio infinita", "Continúa con canciones relacionadas al terminar la cola.") {
                Switch(infinite, { player?.setInfiniteQueueEnabled(it) }, enabled = player != null)
            }
        }
    }
}

@Composable
internal fun useFlow(): Boolean {
    val (mode) = rememberEnumPreference(discoveryKey, DiscoveryMode.Classic)
    val context = LocalContext.current
    return when (mode) {
        DiscoveryMode.Classic -> false
        DiscoveryMode.Flow -> true
        DiscoveryMode.Adaptive -> context.getSystemService(ActivityManager::class.java)?.isLowRamDevice != true &&
            context.getSystemService(PowerManager::class.java)?.isPowerSaveMode != true && oceansNavigationMillis() > 0
    }
}

internal enum class OceanSkeleton { Rows, Home, Playlist, Profile, Friends }

@Composable
internal fun OceanLoading(rows: Int = 3, layout: OceanSkeleton = OceanSkeleton.Rows) {
    val context = LocalContext.current
    val animate = oceansNavigationMillis() > 0 &&
        context.getSystemService(PowerManager::class.java)?.isPowerSaveMode != true &&
        context.getSystemService(ActivityManager::class.java)?.isLowRamDevice != true
    val sweep = if (animate) {
        rememberInfiniteTransition(label = "Reflejo").animateFloat(
            -.4f, 1.4f, infiniteRepeatable(tween(1450, easing = LinearEasing)), label = "Luz",
        )
    } else null
    val accent = MaterialTheme.colorScheme.primary
    val shape = Modifier.clip(RoundedCornerShape(10.dp)).background(accent.copy(alpha = .13f))
    Column(Modifier.fillMaxWidth().semantics { progressBarRangeInfo = ProgressBarRangeInfo.Indeterminate }.drawWithCache {
        val paint = Paint()
        val bounds = androidx.compose.ui.geometry.Rect(Offset.Zero, size)
        onDrawWithContent {
            if (sweep == null) drawContent() else {
                val x = size.width * sweep.value
                drawContext.canvas.saveLayer(bounds, paint)
                drawContent()
                drawRect(Brush.linearGradient(listOf(Color.Transparent, Color.White.copy(alpha = .38f), Color.Transparent),
                    Offset(x - 180f, 0f), Offset(x + 180f, size.height * .45f)), blendMode = BlendMode.SrcAtop)
                drawContext.canvas.restore()
            }
        }
    }) {
        when (layout) {
            OceanSkeleton.Home -> {
                Row(Modifier.fillMaxWidth().padding(vertical = 8.dp), horizontalArrangement = Arrangement.spacedBy(16.dp),
                    verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        Box(shape.fillMaxWidth(.48f).height(12.dp))
                        Box(shape.fillMaxWidth().height(24.dp))
                        Box(shape.fillMaxWidth(.65f).height(12.dp))
                        Box(shape.size(48.dp))
                    }
                    Box(shape.fillMaxWidth(.40f).aspectRatio(1f))
                }
                Spacer(Modifier.height(18.dp))
                Box(shape.fillMaxWidth(.50f).height(20.dp))
                Row(Modifier.fillMaxWidth().padding(top = 12.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    repeat(3) {
                        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Box(shape.fillMaxWidth().aspectRatio(1f))
                            Box(shape.fillMaxWidth(.80f).height(12.dp))
                            Box(shape.fillMaxWidth(.55f).height(9.dp))
                        }
                    }
                }
            }
            OceanSkeleton.Playlist -> {
                Box(Modifier.fillMaxWidth().padding(12.dp), contentAlignment = Alignment.Center) {
                    Box(shape.widthIn(max = 260.dp).fillMaxWidth(.65f).aspectRatio(1f))
                }
                Box(shape.fillMaxWidth(.42f).height(14.dp))
                Spacer(Modifier.height(12.dp))
            }
            OceanSkeleton.Profile -> {
                Row(Modifier.fillMaxWidth().padding(vertical = 12.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    repeat(3) {
                        Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Box(shape.width(40.dp).height(24.dp))
                            Box(shape.fillMaxWidth(.70f).height(12.dp))
                        }
                    }
                }
            }
            else -> Unit
        }
        if (layout != OceanSkeleton.Home && layout != OceanSkeleton.Profile) repeat(rows) { i ->
            Row(Modifier.fillMaxWidth().padding(vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                Box(if (layout == OceanSkeleton.Friends) Modifier.size(52.dp).clip(androidx.compose.foundation.shape.CircleShape)
                    .background(accent.copy(alpha = .13f)) else shape.size(52.dp))
                Column(Modifier.padding(start = 14.dp)) {
                    Box(shape.fillMaxWidth(if (i % 2 == 0) .58f else .43f).height(13.dp))
                    Spacer(Modifier.height(8.dp))
                    Box(shape.fillMaxWidth(.28f).height(9.dp))
                }
            }
        }
    }
}

@Composable
internal fun FlowScene(songs: List<SongItem>, play: (SongItem) -> Unit, details: @Composable (SongItem) -> Unit) {
    var selected by rememberSaveable { mutableStateOf("") }
    val index = songs.indexOfFirst { it.id == selected }.coerceAtLeast(0)
    val track = songs[index]
    val motion = oceansNavigationMillis() > 0
    val drift = if (motion) rememberInfiniteTransition(label = "Mar").animateFloat(
        0f, 1f, infiniteRepeatable(tween(2800), RepeatMode.Reverse), label = "Marea",
    ) else null
    val (explore, toggle) = rememberPreference(exploreKey, false)
    Column {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            FilterChip(!explore, { toggle(false); selected = "" }, { Text("Conocidos") })
            FilterChip(explore, { toggle(true); selected = "" }, { Text("Explorar") })
        }
        BoxWithConstraints(Modifier.fillMaxWidth()) {
            val wide = maxWidth >= 650.dp
            Column {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    BoxWithConstraints(Modifier.weight(1f).height(if (wide) 390.dp else 355.dp)
                        .clip(RoundedCornerShape(26.dp)).background(Color(0xFF062131))) {
                        Image(painterResource(R.drawable.oceans_flow), null,
                            Modifier.matchParentSize().graphicsLayer {
                                scaleX = 1.04f
                                translationX = ((drift?.value ?: .5f) - .5f) * size.width * .03f
                            }, contentScale = ContentScale.FillBounds)
                        val width = maxWidth
                        val height = maxHeight
                        Text("Oceans Flow", Modifier.padding(18.dp), color = Color.White, style = MaterialTheme.typography.titleLarge)
                        val positions = listOf(.5f to .62f, .17f to .43f, .82f to .45f, .37f to .30f, .66f to .28f)
                        for (i in minOf(songs.lastIndex, 4) downTo 0) {
                            val item = songs[(index + i) % songs.size]
                            val (x, y) = positions[i]
                            val side = if (i == 0) 110.dp else if (i < 3) 64.dp else 48.dp
                            Box(Modifier.offset(width * x - side / 2, height * y - side / 2).size(side)
                                .graphicsLayer {
                                    translationY = (drift?.value ?: 0f) * (if (i % 2 == 0) 5 else -5).dp.toPx()
                                    rotationY = (x - .5f) * -42f
                                    cameraDistance = 18.dp.toPx()
                                }.clickable(onClickLabel = item.title) {
                                    if (i == 0) play(item) else selected = item.id
                                }) {
                                Canvas(Modifier.matchParentSize()) {
                                    val base = Offset(-size.width * .16f, size.height * .91f)
                                    val ring = androidx.compose.ui.geometry.Size(size.width * 1.32f, size.height * .2f)
                                    drawOval(Color(0xFF083639), base, ring)
                                    for (rock in 0..8) {
                                        val radius = size.width * (.06f + .018f * (rock * 7 % 4))
                                        drawCircle(if (rock % 2 == 0) Color(0xFF194541) else Color(0xFF275553),
                                            radius, Offset(size.width * (.01f + rock * .12f), size.height * .98f))
                                    }
                                    drawOval(Color(0xFF79FFE4), base, ring, style = Stroke(1.dp.toPx()))
                                    drawOval(Color(0x5586FFEA), base - Offset(6f, 3f),
                                        ring.copy(width = ring.width + 12f, height = ring.height + 6f), style = Stroke(1.dp.toPx()))
                                }
                                OceanCover(item.thumbnail, Modifier.fillMaxSize())
                                if (i == 0) Box(Modifier.align(Alignment.BottomCenter).offset(y = 16.dp)
                                    .size(38.dp).background(MaterialTheme.colorScheme.primary, RoundedCornerShape(50)),
                                    contentAlignment = Alignment.Center) {
                                    Icon(painterResource(R.drawable.play), "Reproducir", tint = MaterialTheme.colorScheme.onPrimary)
                                }
                            }
                        }
                        Row(Modifier.align(Alignment.BottomCenter).fillMaxWidth().background(
                            Brush.verticalGradient(listOf(Color.Transparent, Color(0xF0051825)))).padding(10.dp),
                            verticalAlignment = Alignment.CenterVertically) {
                            IconButton({ selected = songs[(index + songs.lastIndex) % songs.size].id }) {
                                Icon(painterResource(R.drawable.skip_previous), "Anterior", tint = Color.White)
                            }
                            Column(Modifier.weight(1f).clickable { play(track) }, horizontalAlignment = Alignment.CenterHorizontally) {
                                Text(track.title, color = Color.White, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                Text(track.artists.joinToString { it.name }, color = Color.White, maxLines = 1,
                                    style = MaterialTheme.typography.bodySmall, overflow = TextOverflow.Ellipsis)
                            }
                            IconButton({ selected = songs[(index + 1) % songs.size].id }) {
                                Icon(painterResource(R.drawable.skip_next), "Siguiente", tint = Color.White)
                            }
                        }
                    }
                    if (wide) Column(Modifier.width(265.dp).padding(start = 18.dp)) {
                        OceanCover(track.thumbnail, Modifier.size(145.dp))
                        details(track)
                    }
                }
                if (!wide) details(track)
            }
        }
    }
}

@Composable
internal fun DiscoveryActions(track: SongItem, reason: String, play: () -> Unit, hide: () -> Unit) {
    val db = LocalDatabase.current
    var saving by remember(track.id) { mutableStateOf(false) }
    if (saving) AddToPlaylistDialog(isVisible = true, onGetSong = {
        db.withTransaction { db.insert(track.toMediaMetadata()) }
        listOf(track.id)
    }, onDismiss = { saving = false }, topSongId = track.id, topSongArtworkUrl = track.thumbnail)
    var explain by remember(track.id) { mutableStateOf(false) }
    Column {
        Row(verticalAlignment = Alignment.CenterVertically) {
            FilledTonalButton(play) { Text("Escuchar") }
            IconButton({ saving = true }) { Icon(painterResource(R.drawable.add), "Guardar en playlist") }
            TextButton({ explain = !explain }) { Text("¿Por qué?") }
        }
        if (explain) {
            Text(reason, style = MaterialTheme.typography.bodyMedium)
            TextButton(hide) { Text("No me interesa") }
        }
    }
}

@Composable
internal fun MusicalDNA(counts: Map<String, Int>) {
    var expanded by rememberSaveable { mutableStateOf(false) }
    OceanRow("ADN musical", counts.keys.take(3).joinToString(" · "), onClick = { expanded = !expanded })
    if (expanded) {
        val total = counts.values.sum().coerceAtLeast(1)
        counts.entries.take(5).forEach { (artist, plays) ->
            Text("$artist · $plays", style = MaterialTheme.typography.labelMedium)
            Box(Modifier.padding(vertical = 6.dp).fillMaxWidth(plays.toFloat() / total)
                .height(7.dp).background(MaterialTheme.colorScheme.primary, RoundedCornerShape(4.dp)))
        }
    }
}

@Composable
internal fun WaterDownload(progress: Float) {
    val level by animateFloatAsState(progress.coerceIn(0f, 1f), tween(oceansNavigationMillis()), label = "Descarga")
    val water = MaterialTheme.colorScheme.primary
    Canvas(Modifier.size(48.dp).clip(androidx.compose.foundation.shape.CircleShape)) {
        drawCircle(water.copy(alpha = .12f))
        drawRect(water, topLeft = Offset(0f, size.height * (1f - level)))
        drawCircle(water, style = Stroke(2.dp.toPx()))
    }
}

@Composable
internal fun Modifier.coverEntry(index: Int): Modifier {
    if (oceansNavigationMillis() == 0) return this
    val enter = remember { Animatable(0f) }
    LaunchedEffect(Unit) { enter.animateTo(1f, tween(280, delayMillis = (index % 4) * 42)) }
    return graphicsLayer {
        val remaining = 1f - enter.value
        alpha = enter.value
        translationY = 16.dp.toPx() * remaining
        rotationX = -14f * remaining
        scaleX = 1f - .05f * remaining
        scaleY = scaleX
    }
}
