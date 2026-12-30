package com.mochyy.mochymusic.ui.oceans

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import coil3.request.ImageRequest
import coil3.request.crossfade
import androidx.compose.ui.platform.LocalContext
import com.mochyy.mochymusic.LocalDatabase
import com.mochyy.mochymusic.LocalSyncUtils
import com.mochyy.mochymusic.LocalPlayerAwareWindowInsets
import com.mochyy.mochymusic.ui.component.TopToaster
import com.mochyy.mochymusic.R
import kotlin.math.sin

@Composable
internal fun OceanPage(
    title: String,
    subtitle: String? = null,
    back: (() -> Unit)? = null,
    heading: (@Composable () -> Unit)? = null,
    state: LazyListState = rememberLazyListState(),
    modifier: Modifier = Modifier,
    content: LazyListScope.() -> Unit,
) {
    val insets = LocalPlayerAwareWindowInsets.current.asPaddingValues()
    LazyColumn(
        state = state,
        modifier = modifier.fillMaxSize().background(androidx.compose.ui.graphics.Brush.verticalGradient(
            listOf(OceanPanel, OceanNavy, OceanNavy), endY = with(androidx.compose.ui.platform.LocalDensity.current) { 340.dp.toPx() },
        )).imePadding(),
        contentPadding = PaddingValues(
            start = 20.dp, end = 20.dp,
            top = maxOf(WindowInsets.statusBars.asPaddingValues().calculateTopPadding() + 20.dp, 24.dp),
            bottom = insets.calculateBottomPadding() + 24.dp,
        ),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        item(key = "oceans_heading") {
            Column {
                if (back != null) TextButton(onClick = back) { Text("Volver") }
                if (heading != null) heading()
                else OceanHeading(title)
                if (subtitle != null) {
                    Text(subtitle, color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(top = 4.dp, bottom = 8.dp))
                }
            }
        }
        content()
    }
}

@Composable
internal fun OceanRow(
    title: String,
    subtitle: String? = null,
    artwork: Any? = null,
    showArtwork: Boolean = false,
    onClick: (() -> Unit)? = null,
    icon: Int? = null,
    trailing: @Composable RowScope.() -> Unit = {},
) {
    val shape = RoundedCornerShape(12.dp)
    Row(
        modifier = Modifier.fillMaxWidth().clip(shape)
            .then(if (onClick == null) Modifier else Modifier.oceanPress(onClick))
            .heightIn(min = 52.dp).padding(horizontal = 4.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        if (icon != null) Box(Modifier.size(44.dp).background(OceanNavy, RoundedCornerShape(12.dp)),
            contentAlignment = Alignment.Center) {
            Icon(painterResource(icon), null, tint = OceanCyan, modifier = Modifier.size(23.dp))
        }
        if (showArtwork) OceanCover(artwork, Modifier.size(52.dp))
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.SemiBold, maxLines = 2, overflow = TextOverflow.Ellipsis)
            if (!subtitle.isNullOrBlank()) {
                Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2, overflow = TextOverflow.Ellipsis)
            }
        }
        trailing()
    }
}

@Composable
internal fun OceanCover(art: Any?, modifier: Modifier) {
    var missing by remember(art) { mutableStateOf(art == null || (art is String && art.isBlank())) }
    var loaded by remember(art) { mutableStateOf(false) }
    var showPlaceholder by remember(art) { mutableStateOf(true) }
    val context = LocalContext.current
    val millis = oceansNavigationMillis()
    LaunchedEffect(art, loaded, millis) {
        if (loaded) {
            kotlinx.coroutines.delay(millis.toLong())
            showPlaceholder = false
        }
    }
    val request = remember(context, art, millis) {
        ImageRequest.Builder(context).data(art).crossfade(millis).build()
    }
    Box(modifier.clip(RoundedCornerShape(10.dp)).background(OceanPanel)) {
        // Keep the placeholder through the fade; stop drawing it once the image is ready.
        if (missing || showPlaceholder) OceanArtwork(Modifier.matchParentSize(), art?.hashCode() ?: 0, quiet = !missing)
        if (!missing) AsyncImage(model = request, contentDescription = null, contentScale = ContentScale.Crop,
            modifier = Modifier.matchParentSize(), onSuccess = { loaded = true }, onError = { missing = true })
    }
}

@Composable
internal fun OceanWave(modifier: Modifier, amplitude: Float = 0.16f, phase: () -> Float = { 0f }) {
    val accent = OceanCyan
    Canvas(modifier) {
        val offset = phase()
        repeat(3) { index ->
            val path = Path()
            for (step in 0..80) {
                val fraction = step / 80f
                val x = fraction * size.width
                val y = size.height * (0.35f + index * 0.14f +
                    amplitude * sin(fraction * 10f + index * 0.7f + offset))
                if (step == 0) path.moveTo(x, y) else path.lineTo(x, y)
            }
            drawPath(path, accent.copy(alpha = 0.6f - index * 0.15f), style = Stroke(2.dp.toPx()))
        }
    }
}

@Composable
internal fun OceanToggle(label: String, enabled: Boolean, onChange: (Boolean) -> Unit, detail: String? = null) {
    OceanRow(label, detail, onClick = { onChange(!enabled) }) {
        Switch(checked = enabled, onCheckedChange = onChange)
    }
}

@Composable
internal fun OceanSection(title: String) {
    Text(title, color = MaterialTheme.colorScheme.onSurface, style = MaterialTheme.typography.titleLarge,
        fontWeight = FontWeight.Bold, letterSpacing = (-.6).sp,
        modifier = Modifier.padding(top = 22.dp, bottom = 8.dp).semantics { heading() })
}

@Composable
internal fun oceanLikeAction(songId: String, liked: Boolean): () -> Unit {
    val database = LocalDatabase.current
    val sync = LocalSyncUtils.current
    return {
        database.transaction {
            val song = getSongByIdBlocking(songId)?.song
            if (song != null && song.liked == liked) {
                val changed = song.toggleLike()
                update(changed)
                sync.likeSong(changed)
                if (liked) TopToaster.show(
                    text = "«${song.title}» se quitó de favoritos",
                    thumbnail = song.thumbnailUrl,
                    iconRes = R.drawable.favorite_border,
                    actionLabel = "Deshacer",
                    onAction = {
                        database.transaction {
                            val current = getSongByIdBlocking(songId)?.song
                            if (current != null && !current.liked) {
                                val restored = current.copy(liked = true, likedDate = song.likedDate)
                                update(restored)
                                sync.likeSong(restored)
                            }
                        }
                    },
                )
            }
        }
    }
}
