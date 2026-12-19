package com.mochyy.mochymusic.ui.oceans

import android.media.AudioAttributes
import android.media.SoundPool
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.navigation.NavController
import com.mochyy.mochymusic.R
import com.mochyy.mochymusic.constants.EnableElementBlurAnimatorKey
import com.mochyy.mochymusic.utils.rememberEnumPreference
import com.mochyy.mochymusic.utils.rememberPreference
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.sin

private enum class CustomizationTab(val label: String) {
    Player("Reproductor"), MiniPlayer("Minirreproductor"), Colors("Colores"), Lyrics("Letras"), Motion("Movimiento"), Discovery("Descubrimiento"), Share("Compartir y widgets"),
}

private val carouselSoundKey = booleanPreferencesKey("oceans_personalization_carousel_sound")

internal data class OceansPaletteRipple(val origin: Offset, val color: Color)
internal val LocalOceansPaletteRipple = staticCompositionLocalOf<(OceansPaletteRipple) -> Unit> { {} }

@Composable
internal fun OceansPaletteRippleOverlay(ripple: OceansPaletteRipple?, onFinish: () -> Unit) {
    ripple ?: return
    val progress = remember(ripple) { Animatable(0f) }
    val finish by rememberUpdatedState(onFinish)
    LaunchedEffect(ripple) {
        progress.animateTo(1f, tween(580))
        finish()
    }
    Canvas(Modifier.fillMaxSize()) {
        val maxRadius = kotlin.math.hypot(size.width, size.height)
        val radius = maxRadius * progress.value
        val alpha = (1f - progress.value) * .32f
        drawCircle(ripple.color.copy(alpha = alpha * .20f), radius, ripple.origin)
        if (radius > 2.dp.toPx()) drawCircle(
            ripple.color.copy(alpha = alpha), radius, ripple.origin, style = Stroke(3.dp.toPx()),
        )
    }
}

@Composable
internal fun OceansPersonalization(nav: NavController) {
    val (palette, applyPalette) = rememberEnumPreference(OceansPaletteKey, OceansPalette.Azul)
    val (style, applyStyle) = rememberEnumPreference(OceansPlayerStyleKey, OceansPlayerStyle.Default)
    val (miniStyle, applyMiniStyle) = rememberEnumPreference(OceansMiniPlayerStyleKey, OceansMiniPlayerStyle.Marea)
    var previewMiniStyle by rememberSaveable(miniStyle) { mutableStateOf(miniStyle) }
    val (lyrics, applyLyrics) = rememberEnumPreference(OceansLyricStyleKey, OceansLyricStyle.Classic)
    val (soundEnabled, setSoundEnabled) = rememberPreference(carouselSoundKey, true)
    val (motionEnabled, setMotionEnabled) = rememberPreference(EnableElementBlurAnimatorKey, true)
    var tab by rememberSaveable { mutableStateOf(CustomizationTab.Player) }
    var selectedStyle by rememberSaveable(style) { mutableStateOf(style) }
    var selectedPalette by rememberSaveable(palette) { mutableStateOf(palette) }
    var selectedLyrics by rememberSaveable(lyrics) { mutableStateOf(lyrics) }
    val millis = oceansNavigationMillis()
    val ripple = LocalOceansPaletteRipple.current
    val palettePositions = remember { mutableMapOf<OceansPalette, Offset>() }

    OceanPage("Personalización", back = { nav.navigateUp() }) {
        item(key = "customization-categories") {
            Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                Row(Modifier.widthIn(max = 1040.dp).fillMaxWidth()
                    .horizontalScroll(rememberScrollState()).selectableGroup(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    for (category in CustomizationTab.entries) {
                        FilterChip(
                            selected = tab == category,
                            onClick = { tab = category },
                            label = { Text(category.label) },
                        )
                    }
                }
            }
        }
        item(key = "customization-content") {
            Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.TopCenter) {
                AnimatedContent(
                    targetState = tab,
                    modifier = Modifier.widthIn(max = 1040.dp).fillMaxWidth().padding(top = 10.dp),
                    transitionSpec = { fadeIn(tween(millis)) togetherWith fadeOut(tween(millis / 2)) },
                    label = "oceans-customization-section",
                ) { page ->
                    when (page) {
                        CustomizationTab.Share -> SettingsPanel {
                            ShareTheme(palette, style, miniStyle, lyrics) { p, s, m, l ->
                                applyPalette(p)
                                applyStyle(s)
                                applyMiniStyle(m)
                                applyLyrics(l)
                            }
                        }
                        CustomizationTab.Discovery -> DiscoverySelector(settings = true)
                        CustomizationTab.Player -> PlayerStylePicker(
                            applied = style,
                            selected = selectedStyle,
                            onSelected = { selectedStyle = it },
                            onApply = applyStyle,
                            soundEnabled = soundEnabled,
                            millis = millis,
                        )
                        CustomizationTab.MiniPlayer -> PreviewAndOptions(
                            preview = {
                                SettingsPanel {
                                    Text(previewMiniStyle.label, style = MaterialTheme.typography.titleLarge)
                                    Text(previewMiniStyle.description, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    MiniPlayerStylePreview(previewMiniStyle)
                                    ApplyCustomization("Aplicar minirreproductor", previewMiniStyle != miniStyle) {
                                        applyMiniStyle(previewMiniStyle)
                                    }
                                }
                            },
                            options = {
                                SettingsPanel {
                                    Column(Modifier.selectableGroup()) {
                                        for (candidate in OceansMiniPlayerStyle.entries) {
                                            Row(
                                                Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp))
                                                    .selectable(previewMiniStyle == candidate, role = Role.RadioButton) {
                                                        previewMiniStyle = candidate
                                                    }.padding(horizontal = 14.dp, vertical = 10.dp),
                                                verticalAlignment = Alignment.CenterVertically,
                                            ) {
                                                Text(candidate.label, Modifier.weight(1f))
                                                RadioButton(selected = previewMiniStyle == candidate, onClick = null)
                                            }
                                        }
                                    }
                                }
                            },
                        )
                        CustomizationTab.Colors -> PreviewAndOptions(
                            preview = { PalettePreview(selectedPalette, millis) },
                            options = {
                                SettingsPanel {
                                    PaletteGrid(selectedPalette, locate = { item, position ->
                                        palettePositions[item] = position
                                    }) { selectedPalette = it }
                                    ApplyCustomization("Aplicar paleta", selectedPalette != palette) {
                                        if (millis > 0) palettePositions[selectedPalette]?.let {
                                            ripple(OceansPaletteRipple(it, selectedPalette.accent))
                                        }
                                        applyPalette(selectedPalette)
                                    }
                                }
                            },
                        )
                        CustomizationTab.Lyrics -> PreviewAndOptions(
                            preview = { LyricsPreview(selectedLyrics, millis) },
                            options = {
                                SettingsPanel {
                                    Column(Modifier.selectableGroup()) {
                                        for (candidate in OceansLyricStyle.entries) {
                                            Row(
                                                Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp))
                                                    .selectable(selectedLyrics == candidate, role = Role.RadioButton) {
                                                        selectedLyrics = candidate
                                                    }.padding(horizontal = 14.dp, vertical = 13.dp),
                                                verticalAlignment = Alignment.CenterVertically,
                                            ) {
                                                Text(candidate.label, Modifier.weight(1f))
                                                RadioButton(selected = selectedLyrics == candidate, onClick = null)
                                            }
                                        }
                                    }
                                    ApplyCustomization("Aplicar letras", selectedLyrics != lyrics) {
                                        applyLyrics(selectedLyrics)
                                    }
                                }
                            },
                        )
                        CustomizationTab.Motion -> SettingsPanel {
                            MotionPreview(millis)
                            OceanToggle("Movimiento reducido", !motionEnabled, { setMotionEnabled(!it) },
                                "Reduce los giros y las transiciones del sistema visual.")
                            OceanToggle("Clic 3D", soundEnabled, setSoundEnabled,
                                "Los clics se desplazan en estéreo al recorrer los estilos.")
                            OutlinedButton(onClick = { nav.navigate(OceansAppearanceRoute) }) {
                                Text("Ajustes de fondo y movimiento")
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SettingsPanel(content: @Composable ColumnScope.() -> Unit) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(24.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        border = androidx.compose.foundation.BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
    ) {
        Column(
            Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
            content = content,
        )
    }
}

@Composable
private fun PreviewAndOptions(
    preview: @Composable () -> Unit,
    options: @Composable () -> Unit,
) {
    BoxWithConstraints(Modifier.fillMaxWidth()) {
        if (maxWidth >= 650.dp) {
            Row(horizontalArrangement = Arrangement.spacedBy(18.dp), verticalAlignment = Alignment.Top) {
                Box(Modifier.weight(1.4f)) { preview() }
                Box(Modifier.weight(1f)) { options() }
            }
        } else {
            Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                preview()
                options()
            }
        }
    }
}

@Composable
private fun ApplyCustomization(label: String, edited: Boolean, apply: () -> Unit) {
    Button(onClick = apply, enabled = edited, modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)) {
        Text(if (edited) label else "Aplicado")
    }
}

private val stylePreviews = mapOf(
    OceansPlayerStyle.Default to R.drawable.oceans_preview_default,
    OceansPlayerStyle.Vintage to R.drawable.oceans_preview_surco,
    OceansPlayerStyle.Stage to R.drawable.oceans_preview_escenario,
    OceansPlayerStyle.Pulse to R.drawable.oceans_preview_pulso,
    OceansPlayerStyle.Coral to R.drawable.oceans_preview_coral,
    OceansPlayerStyle.Abisal to R.drawable.oceans_preview_abisal,
    OceansPlayerStyle.Frequency to R.drawable.oceans_preview_frecuencia,
    OceansPlayerStyle.Verse to R.drawable.oceans_preview_verso,
    OceansPlayerStyle.Prism to R.drawable.oceans_preview_prisma,
)

private fun OceansPlayerStyle.description(): String = when (this) {
    OceansPlayerStyle.Default -> "Portada y controles de Oceans"
    OceansPlayerStyle.Vintage -> "Vinilo giratorio con aguja"
    OceansPlayerStyle.Stage -> "Letras en el escenario"
    OceansPlayerStyle.Pulse -> "Portada con visualizador"
    OceansPlayerStyle.Coral -> "Portada inclinada y botones amplios"
    OceansPlayerStyle.Abisal -> "Portada inmersiva en modo oscuro"
    OceansPlayerStyle.Frequency -> "Visualizador y acceso a Audio Lab"
    OceansPlayerStyle.Verse -> "La letra en el centro"
    OceansPlayerStyle.Prism -> "La cola a la vista"
}

@Composable
private fun PlayerStylePicker(
    applied: OceansPlayerStyle,
    selected: OceansPlayerStyle,
    onSelected: (OceansPlayerStyle) -> Unit,
    onApply: (OceansPlayerStyle) -> Unit,
    soundEnabled: Boolean,
    millis: Int,
) {
    val choices = OceansPlayerStyle.entries
    val pager = rememberPagerState(initialPage = selected.ordinal) { choices.size }
    val scope = rememberCoroutineScope()
    val sound = rememberCarouselSound(soundEnabled)
    val currentSound by rememberUpdatedState(sound)
    val currentOnSelected by rememberUpdatedState(onSelected)
    val picked = choices[pager.settledPage]
    LaunchedEffect(pager) {
        var previous = pager.currentPage
        snapshotFlow { pager.currentPage }.collect { page ->
            if (page != previous) currentSound?.play(direction = (page - previous).coerceIn(-1, 1))
            previous = page
        }
    }
    LaunchedEffect(pager.settledPage) { currentOnSelected(picked) }

    fun goToPage(page: Int) {
        if (page !in choices.indices) return
        scope.launch {
            if (millis == 0) pager.scrollToPage(page)
            else pager.animateScrollToPage(page, animationSpec = tween(millis))
        }
    }

    PreviewAndOptions(
        preview = {
            SettingsPanel {
                BoxWithConstraints(Modifier.fillMaxWidth()) {
                    val width = maxWidth
                    val cardWidth = minOf(width * .60f, 178.dp)
                    HorizontalPager(
                        state = pager,
                        modifier = Modifier.fillMaxWidth(),
                        contentPadding = PaddingValues(horizontal = (width - cardWidth) / 2),
                        pageSpacing = 9.dp,
                    ) { index ->
                        val style = choices[index]
                        val active = pager.currentPage == index
                        val shape = RoundedCornerShape(18.dp)
                        Image(
                            painter = painterResource(stylePreviews.getValue(style)),
                            contentDescription = "Vista previa de ${style.label}",
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxWidth().aspectRatio(9f / 16f).graphicsLayer {
                                val offset = ((index - pager.currentPage) - pager.currentPageOffsetFraction).coerceIn(-1f, 1f)
                                val distance = abs(offset)
                                if (millis != 0) {
                                    rotationY = -offset * 24f
                                    scaleX = 1f - distance * .14f
                                    scaleY = scaleX
                                    cameraDistance = 22 * density
                                }
                                alpha = 1f - distance * .32f
                            }.clip(shape).border(
                                2.dp,
                                if (active) MaterialTheme.colorScheme.primary else Color.Transparent,
                                shape,
                            ).selectable(active, role = Role.Tab) { goToPage(index) },
                        )
                    }
                }
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween) {
                    TextButton(onClick = { goToPage(pager.currentPage - 1) }, enabled = pager.currentPage > 0) {
                        Text("Anterior")
                    }
                    Text("${pager.currentPage + 1} de ${choices.size}",
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        style = MaterialTheme.typography.labelMedium)
                    TextButton(onClick = { goToPage(pager.currentPage + 1) }, enabled = pager.currentPage < choices.lastIndex) {
                        Text("Siguiente")
                    }
                }
            }
        },
        options = {
            SettingsPanel {
                Text(picked.label, style = MaterialTheme.typography.headlineSmall)
                Text(picked.description(), color = MaterialTheme.colorScheme.onSurfaceVariant)
                ApplyCustomization("Aplicar estilo", picked != applied) {
                    onApply(picked)
                    sound?.play(direction = 0, confirm = true)
                }
            }
        },
    )
}

@Composable
private fun PalettePreview(palette: OceansPalette, millis: Int) {
    var previous by remember { mutableStateOf(palette) }
    val reveal = remember { Animatable(1f) }
    LaunchedEffect(palette, millis) {
        reveal.snapTo(0f)
        reveal.animateTo(1f, tween(millis))
        previous = palette
    }
    val ink = palette.colors.onSurface
    SettingsPanel {
        Box(Modifier.fillMaxWidth().height(146.dp).clip(RoundedCornerShape(18.dp))) {
            Canvas(Modifier.matchParentSize()) {
                val progress = reveal.value
                drawRect(previous.background)
                val edge = size.width * (progress * 1.18f - .09f)
                val wave = Path().apply {
                    moveTo(0f, 0f)
                    for (index in 0..24) {
                        val fraction = index / 24f
                        lineTo(edge + size.width * .08f * sin(fraction * 6.28f), size.height * fraction)
                    }
                    lineTo(0f, size.height)
                    close()
                }
                if (progress >= 1f) drawRect(palette.background)
                else clipPath(wave) { drawRect(palette.background) }
            }
            Column(
                Modifier.align(Alignment.CenterStart).padding(18.dp)
                    .background(palette.panel.copy(alpha = .94f), RoundedCornerShape(14.dp)).padding(12.dp)
            ) {
                Text("Vista previa", color = ink, style = MaterialTheme.typography.labelMedium)
                Text(palette.title, color = ink, style = MaterialTheme.typography.titleLarge)
            }
        }
    }
}

@Composable
private fun PaletteGrid(
    selectedPalette: OceansPalette,
    locate: (OceansPalette, Offset) -> Unit,
    choose: (OceansPalette) -> Unit,
) {
    BoxWithConstraints(Modifier.fillMaxWidth()) {
        val columns = if (maxWidth >= 360.dp) 3 else 2
        Column(Modifier.selectableGroup(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            for (row in OceansPalette.entries.chunked(columns)) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    row.forEach { palette ->
                        val shape = RoundedCornerShape(14.dp)
                        val selected = palette == selectedPalette
                        Column(
                            Modifier.weight(1f).heightIn(min = 86.dp)
                                .onGloballyPositioned { locate(palette, it.boundsInRoot().center) }.clip(shape)
                                .background(palette.background).border(
                                    if (selected) 2.dp else 1.dp,
                                    if (selected) palette.accent else palette.colors.outlineVariant,
                                    shape,
                                ).selectable(selected, role = Role.RadioButton) { choose(palette) }
                                .padding(10.dp),
                            verticalArrangement = Arrangement.spacedBy(5.dp),
                        ) {
                            Row(horizontalArrangement = Arrangement.spacedBy(4.dp), verticalAlignment = Alignment.CenterVertically) {
                                Box(Modifier.size(14.dp).background(palette.accent, CircleShape))
                                Box(Modifier.size(14.dp).background(palette.panel, CircleShape)
                                    .border(1.dp, palette.colors.outlineVariant, CircleShape))
                                if (selected) Text("✓", color = palette.colors.onSurface, fontSize = 12.sp)
                            }
                            Text(palette.title, color = palette.colors.onSurface,
                                style = MaterialTheme.typography.labelLarge, lineHeight = 16.sp)
                        }
                    }
                    repeat(columns - row.size) { Spacer(Modifier.weight(1f)) }
                }
            }
        }
    }
}

@Composable
private fun LyricsPreview(style: OceansLyricStyle, millis: Int) {
    val lines = listOf("La marea vuelve", "sobre la ciudad", "y el mar vuelve a sonar")
    var active by remember(style) { mutableIntStateOf(1) }
    var wordCount by remember(style) { mutableIntStateOf(1) }
    LaunchedEffect(style, millis) {
        if (millis == 0) return@LaunchedEffect
        while (true) {
            delay(530)
            val words = lines[active].split(' ').size
            if (style == OceansLyricStyle.Karaoke && wordCount < words) wordCount++
            else {
                active = (active + 1) % lines.size
                wordCount = 1
                delay(850)
            }
        }
    }
    SettingsPanel {
        Text("Vista previa · ${style.label}", style = MaterialTheme.typography.titleMedium)
        val center = style == OceansLyricStyle.Cinema || style == OceansLyricStyle.Wave
        Crossfade(active, animationSpec = tween(millis), label = "oceans-lyric-preview") { current ->
            Column(Modifier.fillMaxWidth().padding(vertical = 9.dp),
                verticalArrangement = Arrangement.spacedBy(9.dp)) {
                for ((index, line) in lines.withIndex()) {
                    val activeLine = index == current
                    val color = if (activeLine) OceanCyan else MaterialTheme.colorScheme.onSurfaceVariant
                        .copy(alpha = if (style == OceansLyricStyle.Cinema) .55f else .84f)
                    if (activeLine && style == OceansLyricStyle.Karaoke) {
                        val words = line.split(' ')
                        Text(
                            androidx.compose.ui.text.buildAnnotatedString {
                                words.forEachIndexed { i, word ->
                                    pushStyle(androidx.compose.ui.text.SpanStyle(
                                        color = if (i < wordCount) OceanCyan else MaterialTheme.colorScheme.onSurfaceVariant))
                                    append(if (i == words.lastIndex) word else "$word ")
                                    pop()
                                }
                            },
                            style = MaterialTheme.typography.titleLarge,
                        )
                    } else {
                        Text(line, Modifier.fillMaxWidth(), color = color, textAlign = if (center) TextAlign.Center else TextAlign.Start,
                            style = if (activeLine) MaterialTheme.typography.titleLarge else MaterialTheme.typography.bodyLarge)
                    }
                }
            }
        }
    }
}

@Composable
private fun MotionPreview(millis: Int) {
    val phase = remember { Animatable(0f) }
    LaunchedEffect(millis) {
        if (millis == 0) { phase.snapTo(0f); return@LaunchedEffect }
        while (true) {
            phase.animateTo(6.28f, tween(2400, easing = androidx.compose.animation.core.LinearEasing))
            phase.snapTo(0f)
        }
    }
    OceanWave(Modifier.fillMaxWidth().height(70.dp), amplitude = if (millis == 0) .06f else .17f) { phase.value }
}

private class CarouselSound(context: android.content.Context) {
    private val pool = SoundPool.Builder().setMaxStreams(2).setAudioAttributes(
        AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_ASSISTANCE_SONIFICATION)
            .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION).build(),
    ).build()
    private val tick = pool.load(context, R.raw.oceans_giro, 1)
    private val apply = pool.load(context, R.raw.oceans_aplicar, 1)

    fun play(direction: Int, confirm: Boolean = false) {
        val left = if (direction < 0) .46f else .17f
        val right = if (direction > 0) .46f else .17f
        pool.play(if (confirm) apply else tick, left, right, 1, 0, 1f)
    }

    fun release() = pool.release()
}

@Composable
private fun rememberCarouselSound(enabled: Boolean): CarouselSound? {
    val context = LocalContext.current.applicationContext
    var sound by remember { mutableStateOf<CarouselSound?>(null) }
    DisposableEffect(context, enabled) {
        val effects = if (enabled) CarouselSound(context) else null
        sound = effects
        onDispose {
            sound = null
            effects?.release()
        }
    }
    return sound
}
