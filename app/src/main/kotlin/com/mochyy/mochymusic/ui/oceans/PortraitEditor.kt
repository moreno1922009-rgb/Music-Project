package com.mochyy.mochymusic.ui.oceans

import android.graphics.Bitmap
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import com.mochyy.mochymusic.R
import com.mochyy.mochymusic.account.OceansAccountViewModel
import com.mochyy.mochymusic.account.PortraitCrop
import com.mochyy.mochymusic.account.decodePortrait
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

@Composable
internal fun PhotoPicker(account: OceansAccountViewModel, design: PassDesign, modifier: Modifier) {
    val owner = account.userId ?: return
    var pendingOwner by rememberSaveable { mutableStateOf<String?>(null) }
    var menu by remember(owner) { mutableStateOf(false) }
    var remove by remember(owner) { mutableStateOf(false) }
    var editing by remember(owner) { mutableStateOf(false) }
    var photo by remember(owner) { mutableStateOf<Bitmap?>(null) }
    var uri by remember(owner) { mutableStateOf<Uri?>(null) }
    var failed by remember(owner) { mutableStateOf(false) }
    val context = LocalContext.current.applicationContext
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { selection ->
        if (selection != null && pendingOwner == owner && owner == account.userId) {
            failed = false
            uri = selection
        }
        pendingOwner = null
    }
    LaunchedEffect(owner, uri) {
        val selected = uri ?: return@LaunchedEffect
        try {
            photo = withContext(Dispatchers.IO) { context.decodePortrait(selected) }
            editing = true
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            failed = true
        } finally {
            uri = null
        }
    }
    fun choose() {
        menu = false
        pendingOwner = owner
        picker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
    }
    fun close() {
        editing = false
        photo = null
    }
    Box(modifier) {
        FilledTonalButton(onClick = { if (account.editablePhoto == null) choose() else menu = true },
            enabled = !account.busy && uri == null, modifier = Modifier.fillMaxWidth(),
            contentPadding = PaddingValues(10.dp)) {
            Icon(painterResource(R.drawable.insert_photo), null, Modifier.size(18.dp))
            Spacer(Modifier.width(7.dp))
            Text(when {
                uri != null -> "Abriendo…"
                account.portrait == null -> "Elegir foto"
                else -> "Editar foto"
            })
        }
        DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
            DropdownMenuItem(text = { Text("Ajustar encuadre") }, onClick = {
                menu = false
                photo = account.editablePhoto
                editing = photo != null
            })
            DropdownMenuItem(text = { Text("Elegir otra foto") }, onClick = ::choose)
            DropdownMenuItem(text = { Text("Quitar foto") }, onClick = { menu = false; remove = true })
        }
    }
    if (failed) AlertDialog(onDismissRequest = { failed = false },
        title = { Text("No se pudo abrir la foto") },
        text = { Text("Elige otra imagen. Tu foto actual se conserva.") },
        confirmButton = { TextButton({ failed = false; choose() }) { Text("Elegir otra") } },
        dismissButton = { TextButton({ failed = false }) { Text("Cerrar") } })
    if (remove) AlertDialog(onDismissRequest = { remove = false },
        title = { Text("¿Quitar la foto de Oceans?") },
        text = { Text("Se quitará la copia de este perfil. La imagen de tu galería se conserva.") },
        confirmButton = { TextButton({ remove = false; account.updatePhoto(owner, null) },
            enabled = !account.busy) { Text("Quitar foto") } },
        dismissButton = { TextButton({ remove = false }) { Text("Cancelar") } })
    if (editing) photo?.let { source ->
        PortraitEditor(source, design, account.busy, ::close) { crop ->
            account.updatePhoto(owner, source, crop)
            close()
        }
    }
}

@Composable
private fun PortraitEditor(source: Bitmap, design: PassDesign, busy: Boolean, close: () -> Unit,
                           save: (PortraitCrop) -> Unit) {
    val image = remember(source) { source.asImageBitmap() }
    val w = image.width
    val h = image.height
    var crop by remember(source) { mutableStateOf(PortraitCrop.centered(w, h)) }
    AlertDialog(onDismissRequest = close, title = { Text("Encuadra tu foto") },
        text = {
            Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState()),
                horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Arrastra para mover la foto. Usa dos dedos o la barra para acercarla.")
                Canvas(Modifier.widthIn(max = 276.dp).fillMaxWidth().aspectRatio(1f)
                    .clip(design.frame.shape).background(Color(0xFF082735))
                    .border(2.dp, design.theme.accent, design.frame.shape)
                    .semantics { contentDescription = "Encuadre de la foto de perfil" }
                    .pointerInput(source) {
                        detectTransformGestures { center, pan, zoom, _ ->
                            crop = crop.adjust(w, h, crop.zoom * zoom, pan.x / size.width, pan.y / size.height,
                                center.x / size.width - .5f, center.y / size.height - .5f)
                        }
                    }) {
                    val (x, y, side) = crop.window(w, h)
                    drawImage(image, srcOffset = IntOffset(x, y), srcSize = IntSize(side, side),
                        dstSize = IntSize(size.width.toInt(), size.height.toInt()))
                }
                Slider(crop.zoom, { crop = crop.adjust(w, h, it) }, valueRange = 1f..3f,
                    modifier = Modifier.semantics { contentDescription = "Zoom de la foto" })
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically) {
                    Text("${(crop.zoom * 100).toInt()} %")
                    TextButton({ crop = PortraitCrop.centered(w, h) }) { Text("Restablecer") }
                }
                Text("Solo se guarda el recorte en este dispositivo.", style = MaterialTheme.typography.bodySmall)
            }
        },
        confirmButton = { Button({ save(crop) }, enabled = !busy) { Text("Guardar foto") } },
        dismissButton = { TextButton(close) { Text("Cancelar") } })
}
