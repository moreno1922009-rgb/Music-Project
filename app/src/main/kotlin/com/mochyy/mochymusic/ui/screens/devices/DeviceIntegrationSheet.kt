// DeviceIntegrationSheet.kt

package com.mochyy.mochymusic.ui.screens.devices

import android.text.format.DateUtils
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.ui.platform.LocalContext
import com.mochyy.mochymusic.link.LocalNetworkAccess
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.QueueMusic
import androidx.compose.material.icons.rounded.CastConnected
import androidx.compose.material.icons.rounded.MoreHoriz
import androidx.compose.material.icons.rounded.Notifications
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.mochyy.mochymusic.R
import com.mochyy.mochymusic.link.phone.LiveDevice
import com.mochyy.mochymusic.link.phone.PairedDevice
import com.mochyy.mochymusic.link.phone.PhoneLinkHost
import com.mochyy.mochymusic.ui.component.LocalZoomOutOverlayState
import com.mochyy.mochymusic.ui.component.PopupSheetHandle
import com.mochyy.mochymusic.ui.component.PopupSheetState
import com.mochyy.mochymusic.ui.oceans.LocalOceansHandoff
import com.mochyy.mochymusic.ui.oceans.OceanPanel
import com.mochyy.mochymusic.ui.oceans.OceanCyan
import com.mochyy.mochymusic.ui.oceans.OceanWave
import com.mochyy.mochymusic.ui.oceans.oceansNavigationMillis
import com.mochyy.mochymusic.LocalPlayerConnection
import com.mochyy.mochymusic.playback.audio.AudioOutputs
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.selection.selectable
import androidx.compose.ui.semantics.Role
import com.mochyy.mochymusic.ui.theme.InterFontFamily
import kotlinx.coroutines.delay
import com.mochyy.mochymusic.ui.component.sheetHandleRoom

// settings, the import page and the link's notification all open this; it isn't a page of its own any more
const val DeviceIntegrationRoute = "device_integration"

// the phone's paired devices with a way to steer each, a way to add more, and how the link behaves
fun PopupSheetState.showDeviceIntegration(link: DevicesLink) {
    var sheet: PopupSheetHandle? = null
    sheet = showWithHandle(
        buttonBar = { SheetButton(stringResource(R.string.tv_done), Modifier.fillMaxWidth()) { sheet?.dismiss() } },
    ) {
        DeviceIntegrationContent(link)
    }
}

// opens the sheet whenever requests goes up, for the link's notification
@Composable
fun DeviceIntegrationOpener(requests: Int) {
    val sheets = LocalZoomOutOverlayState.current
    val link = rememberDevicesLink()
    LaunchedEffect(requests) {
        if (requests > 0) sheets.showDeviceIntegration(link)
    }
}

@Composable
private fun ColumnScope.DeviceIntegrationContent(link: DevicesLink) {
    val sheets = LocalZoomOutOverlayState.current
    val devices by link.host.devices.collectAsState()
    val live by link.host.live.collectAsState()
    val target by link.remote.target.collectAsState()
    val notify by link.host.notifyShown.collectAsState()
    val menuShown by link.host.menuShown.collectAsState()
    var stays by remember { mutableStateOf(link.host.staysReachable) }
    val context = LocalContext.current
    var denied by remember { mutableStateOf(false) }
    val pairingPermission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        denied = !granted
        if (granted) {
            link.host.advertiseAgain()
            sheets.showAddDevice(link)
        }
    }
    // a device drops to "not around" on its own, so the list looks at the clock now and then
    var now by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(Unit) {
        link.host.checkPeersNow()
        while (true) {
            delay(15_000)
            now = System.currentTimeMillis()
        }
    }
    val around = remember(live, now) { link.host.liveDevices(now).associateBy { it.id } }

    Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(top = sheetHandleRoom())) {
        SheetTitle("Dispositivos")
        LocalAudioRoutes()
        Spacer(Modifier.height(18.dp))
        GroupLabel("Continuar en otro equipo")
        val handoff = LocalOceansHandoff.current
        Text(
            when {
                handoff == null -> "Inicia sesión y abre Oceans en los dos equipos con la misma cuenta."
                handoff.status != null -> handoff.status.orEmpty()
                handoff.devices.isEmpty() -> "Abre Oceans con tu cuenta en el otro equipo para verlo aquí."
                else -> "Toca un equipo para continuar desde este punto."
            },
            color = Muted, fontSize = 14.sp,
        )
        if (handoff != null) {
            handoff.devices.forEach { device ->
                Spacer(Modifier.height(8.dp))
                Row(Modifier.fillMaxWidth().clip(CardShape).background(OceanPanel)
                    .clickable(enabled = !handoff.sending) { handoff.send(device) }
                    .padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Rounded.CastConnected, null, tint = OceanCyan)
                    Spacer(Modifier.width(14.dp))
                    Text(device.name, color = Color.White, fontSize = 16.sp)
                }
                if (handoff.controls) {
                    androidx.compose.foundation.lazy.LazyRow(Modifier.fillMaxWidth()) {
                        listOf("previous" to "Anterior", "play" to "Reproducir",
                            "pause" to "Pausa", "next" to "Siguiente").forEach { (cmd, label) ->
                            item {
                                androidx.compose.material3.TextButton(onClick = { handoff.control(device, cmd) }) {
                                    Text(label, color = OceanCyan)
                                }
                            }
                        }
                    }
                }
            }
        }
        Spacer(Modifier.height(22.dp))
        GroupLabel("Control remoto por Wi-Fi")
        if (devices.isNotEmpty()) {

            devices.forEach { device ->
                DeviceRow(
                    device = device,
                    live = around[device.id],
                    steering = target?.id == device.id,
                    now = now,
                    onControl = {
                        if (link.remote.isSteering(device.id)) link.remote.stop() else link.remote.start(device, handOver = true)
                    },
                    onOpen = { sheets.showDeviceSheet(link, device.id) },
                )
                Spacer(Modifier.height(10.dp))
            }
        }
        AddDevicesBox(full = devices.size >= PhoneLinkHost.MaxDevices) {
            if (LocalNetworkAccess.granted(context)) {
                denied = false
                sheets.showAddDevice(link)
            } else pairingPermission.launch(LocalNetworkAccess.Permission)
        }
        if (denied) Text("Para vincular por Wi-Fi, permite el acceso a la red local en Ajustes de Android.", color = Muted)

        Spacer(Modifier.height(22.dp))
        GroupLabel(stringResource(R.string.devices_options).uppercase())
        Card {
            ToggleRow(
                icon = Icons.Rounded.CastConnected,
                title = stringResource(R.string.devices_stay_reachable),
                detail = deviceText(R.string.devices_stay_reachable_detail),
                checked = stays,
            ) {
                link.host.staysReachable = it
                stays = it
            }
            ToggleRow(
                icon = Icons.Rounded.Notifications,
                title = stringResource(R.string.tv_link_notify),
                detail = stringResource(R.string.tv_link_notify_detail),
                checked = notify,
            ) { link.host.notifySync = it }
            ToggleRow(
                icon = Icons.AutoMirrored.Rounded.QueueMusic,
                title = stringResource(R.string.devices_in_player_menu),
                detail = stringResource(R.string.devices_in_player_menu_detail),
                checked = menuShown,
            ) { link.host.showInPlayerMenu = it }
        }
        Spacer(Modifier.height(12.dp))
    }
}

@Composable
private fun LocalAudioRoutes() {
    val service = LocalPlayerConnection.current?.service
    val duration = oceansNavigationMillis()
    val wave = remember(duration) { Animatable(if (duration == 0) 1f else 0f) }
    LaunchedEffect(wave) {
        if (duration > 0) wave.animateTo(1f, tween(2 * duration))
    }
    OceanWave(Modifier.fillMaxWidth().height(38.dp), phase = { wave.value * 4f })
    GroupLabel("Salida de audio de este equipo")
    if (service == null) {
        Text("Abre el reproductor para elegir una salida.", color = Muted)
        return
    }
    val routes by service.audioOutputs.devices.collectAsState()
    Card {
        Column {
            if (routes.isEmpty()) Text("Salida gestionada por Android", Modifier.padding(16.dp), color = Muted)
            routes.forEach { route ->
                val label = route.name.ifBlank {
                    when (route.kind) {
                        AudioOutputs.Kind.PHONE -> "Altavoces"
                        AudioOutputs.Kind.WIRED -> "Audífonos con cable"
                        AudioOutputs.Kind.BLUETOOTH -> "Bluetooth"
                        AudioOutputs.Kind.USB -> "DAC USB"
                        AudioOutputs.Kind.HDMI -> "HDMI"
                    }
                }
                Row(Modifier.fillMaxWidth().selectable(selected = route.isActive, role = Role.RadioButton,
                    onClick = { service.setPreferredAudioDevice(route.id) }).padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically) {
                    Text(label, Modifier.weight(1f), color = Color.White, maxLines = 2, overflow = TextOverflow.Ellipsis)
                    if (route.isActive) Text("En uso", color = OceanCyan, fontSize = 13.sp)
                }
            }
            if (routes.any { it.isChosen }) {
                Text("Volver a selección automática", color = OceanCyan,
                    modifier = Modifier.fillMaxWidth().clickable { service.setPreferredAudioDevice(null) }.padding(16.dp))
            }
        }
    }
}

// one paired device: what it is, whether it's around, a button to steer it and one for its own settings
@Composable
private fun DeviceRow(
    device: PairedDevice,
    live: LiveDevice?,
    steering: Boolean,
    now: Long,
    onControl: () -> Unit,
    onOpen: () -> Unit,
) {
    Row(
        Modifier
            .fillMaxWidth()
            .clip(CardShape)
            .background(OceanPanel)
            .clickable(onClick = onOpen)
            .padding(start = 16.dp, end = 12.dp, top = 14.dp, bottom = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(device.kind.icon, contentDescription = device.kind.label(), tint = Color.White, modifier = Modifier.size(24.dp))
        Spacer(Modifier.width(14.dp))
        Column(Modifier.weight(1f)) {
            Text(
                device.name,
                fontFamily = InterFontFamily,
                fontWeight = FontWeight.SemiBold,
                fontSize = 15.sp,
                color = Color.White,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.size(7.dp).clip(CircleShape).background(if (live != null) LiveGreen else Color.White.copy(alpha = 0.3f)))
                Spacer(Modifier.width(6.dp))
                Text(
                    statusOf(device, live, steering, now),
                    fontFamily = InterFontFamily,
                    fontSize = 12.sp,
                    color = Muted,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
        if (device.remoteControl) {
            Spacer(Modifier.width(8.dp))
            PillButton(
                stringResource(if (steering) R.string.devices_controlling_button else R.string.devices_control),
                bright = steering,
                enabled = steering || live != null,
                onClick = onControl,
            )
        }
        Spacer(Modifier.width(8.dp))
        Box(
            Modifier
                .size(32.dp)
                .clip(CircleShape)
                .background(Color.White.copy(alpha = 0.12f))
                .clickable(onClick = onOpen),
            contentAlignment = Alignment.Center,
        ) {
            Icon(Icons.Rounded.MoreHoriz, contentDescription = stringResource(R.string.devices_device_settings), tint = Color.White, modifier = Modifier.size(18.dp))
        }
    }
}

@Composable
internal fun statusOf(device: PairedDevice, live: LiveDevice?, steering: Boolean, now: Long): String {
    val synced = device.lastSyncAt.takeIf { it > 0 && device.kind.isTv && device.mirrorLibrary }
        ?.let { DateUtils.getRelativeTimeSpanString(it, now, DateUtils.MINUTE_IN_MILLIS).toString() }
    return when {
        steering && live != null -> stringResource(R.string.devices_status_controlling)
        live != null && synced != null -> stringResource(R.string.tv_link_status_open_synced, synced)
        live != null -> stringResource(R.string.tv_link_status_open)
        device.lastSeenAt > 0 -> stringResource(R.string.tv_link_status_seen, DateUtils.getRelativeTimeSpanString(device.lastSeenAt, now, DateUtils.MINUTE_IN_MILLIS).toString())
        else -> "Esperando conexión con Oceans"
    }
}

@Composable
private fun AddDevicesBox(full: Boolean, onClick: () -> Unit) {
    if (full) Text(stringResource(R.string.devices_full), color = Muted)
    else SheetButton("Vincular con código", Modifier.fillMaxWidth(), bright = true, onClick = onClick)
}
