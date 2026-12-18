package com.mochyy.mochymusic.ui.oceans

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.Animatable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.TextButton
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.text.font.Font
import com.mochyy.mochymusic.R
import com.mochyy.mochymusic.account.OceansAccountViewModel
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

@Composable
internal fun OceansPass(name: String, number: Long?, avatar: Any?) {
    val duration = oceansNavigationMillis()
    val reveal = remember(duration) { Animatable(if (duration == 0) 1f else 0f) }
    LaunchedEffect(reveal) {
        if (duration > 0) reveal.animateTo(1f, tween(duration * 2))
    }
    val accent = Color(0xFF80FFEB)
    val shape = RoundedCornerShape(24.dp)
    Box(Modifier.fillMaxWidth().padding(vertical = 12.dp), contentAlignment = Alignment.Center) {
        Box(
            Modifier.widthIn(max = 440.dp).fillMaxWidth().graphicsLayer {
                alpha = reveal.value
                translationY = (1f - reveal.value) * 22.dp.toPx()
                rotationX = 24f * (1f - reveal.value)
                rotationZ = -5f * (1f - reveal.value)
            }.clip(shape).background(Brush.linearGradient(listOf(Color(0xFF061823), Color(0xFF115964), Color(0xFF062439))))
                .border(1.dp, accent.copy(alpha = .32f), shape),
        ) {
            Canvas(Modifier.matchParentSize()) {
                val w = size.width
                val h = size.height
                drawCircle(Brush.radialGradient(listOf(accent.copy(alpha = .22f), Color.Transparent),
                    center = Offset(.8f * w, h), radius = w * .58f), radius = w * .58f, center = Offset(.8f * w, h))
                val path = Path()
                repeat(22) { i ->
                    val t = i / 21f
                    path.reset()
                    path.moveTo(0f, h * (.76f + .24f * t))
                    path.cubicTo(w * .34f, h * (.92f - .13f * t), w * (.48f + .22f * reveal.value),
                        h * (.34f + .28f * t), w, h * (.45f + .27f * t))
                    drawPath(path, accent.copy(alpha = .20f + .32f * t), style = Stroke(.8.dp.toPx()))
                }
                drawRect(Brush.horizontalGradient(listOf(OceanDeepInk.copy(alpha = .52f), Color.Transparent)))
            }
            Column(Modifier.fillMaxWidth().padding(20.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("Oceans", Modifier.weight(1f),
                        fontFamily = remember { FontFamily(Font(R.font.oceans_instrument_serif)) },
                        fontSize = 34.sp, color = Color.White)
                    Text("PASE", style = MaterialTheme.typography.labelMedium, letterSpacing = 3.sp, color = accent)
                }
                Spacer(Modifier.height(24.dp))
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    Column(Modifier.weight(1f)) {
                        Text(name, color = Color.White, fontSize = 22.sp, maxLines = 2, overflow = TextOverflow.Ellipsis)
                        Spacer(Modifier.height(6.dp))
                        Text(number?.let { "#" + it.toString().padStart(6, '0') } ?: "Número pendiente",
                            color = accent, fontFamily = FontFamily.Monospace, fontSize = 15.sp)
                    }
                    Box(Modifier.size(88.dp).border(1.dp, accent, CircleShape).padding(4.dp)
                        .clip(CircleShape).background(Color(0xFF0B293C)), contentAlignment = Alignment.Center) {
                        if (avatar != null) OceanCover(avatar, Modifier.fillMaxSize())
                        else Text(name.trim().take(1).uppercase(), fontSize = 32.sp, color = accent)
                    }
                }
            }
        }
    }
}

@Composable
internal fun PhotoPicker(account: OceansAccountViewModel) {
    val owner = account.userId ?: return
    var pendingOwner by rememberSaveable { mutableStateOf<String?>(null) }
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        val requested = pendingOwner
        pendingOwner = null
        if (requested != null && uri != null) account.updatePhoto(requested, uri)
    }
    Column(Modifier.fillMaxWidth().padding(bottom = 12.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            TextButton(onClick = {
                pendingOwner = owner
                picker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
            }, enabled = !account.busy) {
                Text(if (account.portrait == null) "Elegir foto de perfil" else "Cambiar foto")
            }
            if (account.hasLocalPhoto) TextButton(onClick = { account.updatePhoto(owner, null) },
                enabled = !account.busy) { Text("Quitar foto") }
        }
        Text("Opcional · Solo en este dispositivo", style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant)
        if (account.photoError) Text("No se pudo actualizar la foto. Inténtalo de nuevo.",
            color = MaterialTheme.colorScheme.error)
    }
}
