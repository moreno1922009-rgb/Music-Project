package com.mochyy.mochymusic.ui.oceans

import android.content.ActivityNotFoundException
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts.PickVisualMedia
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.mochyy.mochymusic.R
import com.mochyy.mochymusic.account.OceansAccountViewModel

@Composable
internal fun OceansPhotoActions(account: OceansAccountViewModel) {
    val owner = account.userId ?: return
    var pickingFor by rememberSaveable { mutableStateOf<String?>(null) }
    var removingFor by rememberSaveable { mutableStateOf<String?>(null) }
    var unavailable by remember(owner) { mutableStateOf(false) }
    val hasPhoto = account.avatar != null
    val picker = rememberLauncherForActivityResult(PickVisualMedia()) { uri ->
        val requestedBy = pickingFor
        pickingFor = null
        if (uri != null && requestedBy == owner) account.updatePhoto(owner, uri)
    }

    Column(Modifier.fillMaxWidth().padding(bottom = 10.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        FlowRow(
            modifier = Modifier.widthIn(max = 480.dp).fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
        ) {
            OutlinedButton(
                enabled = !account.busy,
                onClick = {
                    unavailable = false
                    pickingFor = owner
                    try {
                        picker.launch(PickVisualMediaRequest(PickVisualMedia.ImageOnly))
                    } catch (_: ActivityNotFoundException) {
                        pickingFor = null
                        unavailable = true
                    }
                },
            ) {
                Icon(painterResource(R.drawable.insert_photo), null, Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text(if (hasPhoto) "Cambiar foto" else "Elegir foto")
            }
            if (hasPhoto) {
                TextButton(onClick = { removingFor = owner }, enabled = !account.busy) {
                    Text("Quitar foto", color = MaterialTheme.colorScheme.error)
                }
            }
        }
        val error = if (unavailable) "No hay un selector de fotos disponible." else account.photoError
        Text(
            error ?: if (hasPhoto) "Foto de perfil · Solo en este dispositivo."
                else "Opcional · Se guarda solo en este dispositivo.",
            style = MaterialTheme.typography.bodySmall, textAlign = TextAlign.Center,
            color = if (error == null) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.error,
        )
    }
    if (removingFor == owner && hasPhoto) {
        AlertDialog(
            onDismissRequest = { removingFor = null },
            title = { Text("¿Quitar la foto del Pase?") },
            text = { Text("Se quitará de este perfil en el dispositivo. La imagen original seguirá en tu galería.") },
            confirmButton = {
                TextButton(enabled = !account.busy, onClick = {
                    removingFor = null
                    account.updatePhoto(owner, null)
                }) { Text("Quitar foto") }
            },
            dismissButton = { TextButton(onClick = { removingFor = null }) { Text("Cancelar") } },
        )
    }
}
