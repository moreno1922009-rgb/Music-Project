package com.mochyy.mochymusic.ui.oceans

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import com.mochyy.mochymusic.LocalPlayerAwareWindowInsets
import com.mochyy.mochymusic.R
import kotlin.math.sin

internal val OceanNavy = Color(0xFF040E22)
internal val OceanPanel = Color(0xFF0B2343)
internal val OceanCyan = Color(0xFF05E0F2)

@Composable
internal fun OceanPage(
    title: String,
    subtitle: String? = null,
    back: (() -> Unit)? = null,
    heading: (@Composable () -> Unit)? = null,
    content: LazyListScope.() -> Unit,
) {
    val insets = LocalPlayerAwareWindowInsets.current.asPaddingValues()
    LazyColumn(
        modifier = Modifier.fillMaxSize().background(
            Brush.verticalGradient(listOf(Color(0xFF102E50), OceanNavy, OceanNavy)),
        ).imePadding(),
        contentPadding = PaddingValues(
            start = 20.dp, end = 20.dp,
            top = maxOf(WindowInsets.statusBars.asPaddingValues().calculateTopPadding() + 20.dp, 24.dp),
            bottom = insets.calculateBottomPadding() + 24.dp,
        ),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        item(key = "oceans_heading") {
            Column {
                if (back != null) TextButton(onClick = back) { Text("Volver") }
                if (heading != null) heading()
                else Text(title, style = MaterialTheme.typography.headlineLarge)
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
    val shape = RoundedCornerShape(16.dp)
    Row(
        modifier = Modifier.fillMaxWidth().clip(shape).background(OceanPanel).border(1.dp, Color(0xFF1B3957), shape)
            .then(if (onClick == null) Modifier else Modifier.clickable(onClick = onClick))
            .heightIn(min = 60.dp).padding(horizontal = 12.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        if (icon != null) Box(Modifier.size(44.dp).background(OceanNavy, RoundedCornerShape(12.dp)),
            contentAlignment = Alignment.Center) {
            Icon(painterResource(icon), null, tint = OceanCyan, modifier = Modifier.size(23.dp))
        }
        if (showArtwork) OceanCover(artwork, Modifier.size(48.dp))
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.titleMedium, maxLines = 2, overflow = TextOverflow.Ellipsis)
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
    val frame = modifier.clip(RoundedCornerShape(10.dp)).background(OceanPanel)
    if (art == null) {
        Image(painterResource(R.drawable.oceans_launcher), contentDescription = null, modifier = frame)
    } else {
        AsyncImage(model = art, contentDescription = null, contentScale = ContentScale.Crop, modifier = frame,
            placeholder = painterResource(R.drawable.oceans_launcher),
            error = painterResource(R.drawable.oceans_launcher))
    }
}

@Composable
internal fun OceanWave(modifier: Modifier, amplitude: Float = 0.16f) {
    Canvas(modifier) {
        repeat(3) { index ->
            val path = Path()
            for (step in 0..80) {
                val fraction = step / 80f
                val x = fraction * size.width
                val y = size.height * (0.35f + index * 0.14f +
                    amplitude * sin(fraction * 10f + index * 0.7f))
                if (step == 0) path.moveTo(x, y) else path.lineTo(x, y)
            }
            drawPath(path, OceanCyan.copy(alpha = 0.6f - index * 0.15f), style = Stroke(2.dp.toPx()))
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
    Text(title, color = OceanCyan, style = MaterialTheme.typography.titleLarge,
        modifier = Modifier.padding(top = 10.dp, bottom = 2.dp))
}
