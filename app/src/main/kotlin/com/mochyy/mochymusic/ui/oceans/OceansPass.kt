package com.mochyy.mochymusic.ui.oceans

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil3.compose.AsyncImage
import com.mochyy.mochymusic.R
import com.mochyy.mochymusic.account.OceansAccountViewModel

@Composable
internal fun OceansPass(account: OceansAccountViewModel) {
    val owner = account.userId ?: return
    var saved by passPreference(owner)
    var draft by rememberSaveable(owner) { mutableStateOf<String?>(null) }
    val design = PassDesign.read(draft ?: saved)
    Column(Modifier.fillMaxWidth().padding(vertical = 12.dp), horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(10.dp)) {
        PassCard(account, design)
        if (draft == null) {
            Row(Modifier.widthIn(max = 440.dp).fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                PhotoPicker(account, design, Modifier.weight(1f))
                FilledTonalButton(onClick = { draft = design.value }, modifier = Modifier.weight(1f),
                    contentPadding = PaddingValues(10.dp)) {
                    Icon(painterResource(R.drawable.palette), null, Modifier.size(18.dp))
                    Spacer(Modifier.width(7.dp))
                    Text("Diseño")
                }
            }
            if (account.photoError) Text("No se pudo actualizar la foto. Inténtalo de nuevo.",
                color = MaterialTheme.colorScheme.error)
        } else {
            DesignPicker(design, { draft = it.value }, { draft = null }, {
                if (owner == account.userId) saved = design.value
                draft = null
            })
        }
    }
}

@Composable
private fun PassCard(account: OceansAccountViewModel, design: PassDesign) {
    val duration = oceansNavigationMillis()
    val reveal = remember(duration) { Animatable(if (duration == 0) 1f else 0f) }
    LaunchedEffect(reveal) {
        if (duration > 0) reveal.animateTo(1f, tween(duration * 2))
    }
    val shape = RoundedCornerShape(24.dp)
    val accent = design.theme.accent
    val serif = remember { FontFamily(Font(R.font.oceans_instrument_serif)) }
    val border = Brush.linearGradient(listOf(Color.White.copy(.85f), accent, design.theme.glow,
        accent.copy(.35f), accent.copy(.95f)))
    BoxWithConstraints(Modifier.widthIn(max = 440.dp).fillMaxWidth().graphicsLayer {
        alpha = reveal.value
        translationY = (1f - reveal.value) * 22.dp.toPx()
        rotationX = 24f * (1f - reveal.value)
        rotationZ = -5f * (1f - reveal.value)
    }.clip(shape).passArt(design.theme).drawWithContent {
        // One reflection when the card enters, drawn under the text and portrait.
        val center = size.width * (reveal.value * 1.6f - .3f)
        drawRect(Brush.linearGradient(listOf(Color.Transparent, accent.copy(alpha = .21f), Color.Transparent),
            Offset(center - size.width * .25f, size.height), Offset(center + size.width * .25f, 0f)))
        drawContent()
    }.border(1.5.dp, border, shape)) {
        val compact = maxWidth < 300.dp || LocalDensity.current.fontScale > 1.25f
        val identity: @Composable () -> Unit = {
            Text("Oceans", fontFamily = serif, fontSize = if (compact) 31.sp else 38.sp,
                fontStyle = FontStyle.Italic, maxLines = 1, overflow = TextOverflow.Ellipsis, color = Color(0xFFFFF9EF))
            Spacer(Modifier.height(if (compact) 8.dp else 22.dp))
            Text(account.displayName.orEmpty().ifBlank { "Mi perfil" }, color = Color.White, fontFamily = serif,
                fontSize = 29.sp, lineHeight = 31.sp, maxLines = 2, overflow = TextOverflow.Ellipsis)
            Text(account.number?.let { "#" + it.toString().padStart(6, '0') } ?: "Número pendiente",
                color = accent, fontFamily = FontFamily.Monospace, fontSize = 14.sp, letterSpacing = 1.4.sp)
        }
        val portrait: @Composable () -> Unit = {
            Text("PASE", style = MaterialTheme.typography.labelSmall, letterSpacing = 3.sp, color = accent)
            Spacer(Modifier.height(5.dp))
            PassPortrait(account, design, Modifier.widthIn(max = 132.dp).fillMaxWidth().aspectRatio(1f), large = true)
        }
        if (compact) {
            Column(Modifier.fillMaxWidth().padding(16.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                portrait()
                Spacer(Modifier.height(8.dp))
                identity()
            }
        } else {
            Row(Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 16.dp),
                verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Column(Modifier.weight(1f).padding(bottom = 14.dp)) { identity() }
                Column(Modifier.fillMaxWidth(.36f).padding(bottom = 18.dp), horizontalAlignment = Alignment.End) { portrait() }
            }
        }
    }
}

@Composable
internal fun PassPortrait(account: OceansAccountViewModel, design: PassDesign, modifier: Modifier, large: Boolean = false) {
    val frame = design.frame.shape
    val theme = design.theme
    val initials = account.displayName.orEmpty().trim().split(' ').filter { it.isNotEmpty() }
        .take(2).joinToString("") { it.take(1).uppercase() }
    Box(modifier.clip(frame).background(theme.night).border(if (large) 2.dp else 1.dp,
        Brush.linearGradient(listOf(Color.White, theme.accent, theme.glow, theme.accent)), frame)
        .padding(if (large) 5.dp else 3.dp).clip(frame)
        .background(Brush.linearGradient(listOf(theme.glow, theme.night))), contentAlignment = Alignment.Center) {
        if (account.portrait != null) AsyncImage(account.portrait, "Foto de perfil", Modifier.fillMaxSize(),
            contentScale = ContentScale.Crop, error = painterResource(R.drawable.person))
        else if (initials.isNotEmpty()) Text(initials, color = theme.accent, fontSize = if (large) 29.sp else 15.sp)
        else Icon(painterResource(R.drawable.person), "Perfil", tint = theme.accent)
    }
}

@Composable
private fun DesignPicker(design: PassDesign, change: (PassDesign) -> Unit, cancel: () -> Unit, save: () -> Unit) {
    Column(Modifier.widthIn(max = 440.dp).fillMaxWidth().clip(RoundedCornerShape(20.dp))
        .background(OceanPanel).padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text("Estilo de tarjeta", style = MaterialTheme.typography.titleMedium)
        Row(Modifier.selectableGroup(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            for (theme in PassTheme.entries) {
                val selected = design.theme == theme
                val shape = RoundedCornerShape(14.dp)
                Column(Modifier.weight(1f).clip(shape).selectable(selected, role = Role.RadioButton,
                    onClick = { change(design.copy(theme = theme)) }),
                    horizontalAlignment = Alignment.CenterHorizontally) {
                    Box(Modifier.fillMaxWidth().aspectRatio(1.55f).clip(shape).passArt(theme)
                        .border(if (selected) 2.dp else 0.dp, if (selected) theme.accent else Color.Transparent, shape)) {
                        if (selected) Icon(painterResource(R.drawable.check), null,
                            Modifier.padding(7.dp).size(18.dp), tint = Color.White)
                    }
                    Text(theme.label, Modifier.padding(top = 5.dp), style = MaterialTheme.typography.labelLarge)
                }
            }
        }
        Text("Marco de foto", style = MaterialTheme.typography.titleMedium)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            for (frame in PassFrame.entries) {
                FilterChip(selected = design.frame == frame, onClick = { change(design.copy(frame = frame)) },
                    label = { Text(frame.label) }, leadingIcon = {
                        Box(Modifier.size(16.dp).border(1.5.dp, LocalContentColor.current, frame.shape))
                    })
            }
        }
        Text("El estilo también se usa en tus tarjetas de Together. La foto se queda en este dispositivo.",
            style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        FlowRow(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
            TextButton(cancel) { Text("Cancelar") }
            Button(save) { Text("Guardar diseño") }
        }
    }
}
