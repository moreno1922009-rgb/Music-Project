// TransferSection.kt

package com.mochyy.mochymusic.ui.screens.settings.storage

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.compose.ui.res.stringResource
import com.mochyy.mochymusic.R
import com.mochyy.mochymusic.ui.component.LocalMenuState
import com.mochyy.mochymusic.ui.screens.library.showConfirm
import com.mochyy.mochymusic.viewmodels.TransferStep
import com.mochyy.mochymusic.viewmodels.TransferViewModel
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

private val ZipTypes = arrayOf("application/zip", "application/x-zip-compressed", "application/octet-stream")

// export your user data to one zip for a new phone, or bring such a zip back in
@Composable
internal fun TransferSection(viewModel: TransferViewModel = hiltViewModel()) {
    val export by viewModel.export.collectAsState()
    val import by viewModel.import.collectAsState()
    val menuState = LocalMenuState.current
    val scope = rememberCoroutineScope()
    var checkError by remember { mutableStateOf<String?>(null) }
    var waitingForPermission by remember { mutableStateOf<Uri?>(null) }

    val exportPicker = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/zip")) { uri ->
        if (uri != null) viewModel.exportTo(uri)
    }
    // local songs come back through the phone's music library, a no still imports everything else
    val audioPermission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {
        waitingForPermission?.let(viewModel::importFrom)
        waitingForPermission = null
    }
    val importTitle = stringResource(R.string.storage_import_title)
    val importMessage = stringResource(R.string.storage_import_message)
    val importAction = stringResource(R.string.storage_import_action)
    val context = LocalContext.current
    val importPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        checkError = null
        scope.launch {
            viewModel.check(uri)
                .onSuccess { manifest ->
                    val summary = context.getString(
                        R.string.oceans_restore_archive_preview, manifest.songs, manifest.playlists,
                    )
                    menuState.showConfirm(
                        title = importTitle,
                        message = "$summary\n\n$importMessage",
                        action = importAction,
                    ) {
                        if (viewModel.wantsAudioPermission(manifest)) {
                            waitingForPermission = uri
                            audioPermission.launch(TransferViewModel.AudioPermission)
                        } else {
                            viewModel.importFrom(uri)
                        }
                    }
                }
                .onFailure { checkError = it.message }
        }
    }

    Text(
        stringResource(R.string.storage_transfer_title),
        style = storageText(17f, FontWeight.SemiBold),
        modifier = Modifier.padding(horizontal = 2.dp),
    )
    Text("El ZIP contiene tu biblioteca e historial. Guárdalo en un lugar privado. Las fotos, los gustos y el diseño de cada cuenta se quedan en el dispositivo.",
        style = storageText(14f, FontWeight.Normal), modifier = Modifier.padding(top = 6.dp))
    Column(verticalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.padding(top = 14.dp)) {
        StorageActionButton(
            label = stringResource(R.string.storage_export_user_data),
            // quiet until it's running, then it says how far along it is
            detail = when (val step = export) {
                is TransferStep.Working -> step.progress?.let { stringResource(R.string.storage_transfer_exporting_percent, (it * 100).roundToInt()) }
                    ?: stringResource(R.string.storage_transfer_exporting)
                TransferStep.Done -> stringResource(R.string.storage_transfer_exported)
                is TransferStep.Failed -> step.message
                TransferStep.Idle -> null
            },
            enabled = export !is TransferStep.Working && import !is TransferStep.Working,
            onClick = { exportPicker.launch(viewModel.exportFileName()) },
        )
        StorageActionButton(
            label = stringResource(R.string.storage_import_user_data),
            detail = when (val step = import) {
                is TransferStep.Working -> step.progress?.let { stringResource(R.string.storage_transfer_importing_percent, (it * 100).roundToInt()) }
                    ?: stringResource(R.string.storage_transfer_importing)
                TransferStep.Done -> stringResource(R.string.storage_transfer_restarting)
                is TransferStep.Failed -> step.message
                TransferStep.Idle -> checkError
            },
            danger = true,
            enabled = export !is TransferStep.Working && import !is TransferStep.Working && import !is TransferStep.Done,
            onClick = {
                viewModel.clearImport()
                importPicker.launch(ZipTypes)
            },
        )
    }
}
