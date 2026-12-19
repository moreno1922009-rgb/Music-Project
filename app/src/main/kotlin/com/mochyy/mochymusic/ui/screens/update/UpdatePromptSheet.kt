package com.mochyy.mochymusic.ui.screens.update

import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.mochyy.mochymusic.BuildConfig
import com.mochyy.mochymusic.R
import com.mochyy.mochymusic.core.updater.GithubRelease
import com.mochyy.mochymusic.core.updater.canInstallPackages
import com.mochyy.mochymusic.core.updater.OceansUpdateDownload
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.mochyy.mochymusic.core.updater.formatBytes
import com.mochyy.mochymusic.core.updater.installApk
import com.mochyy.mochymusic.ui.player.menu.MenuSheetSurface
import com.mochyy.mochymusic.ui.oceans.OceansWaterRings
import com.mochyy.mochymusic.ui.oceans.oceansNavigationMillis
import com.mochyy.mochymusic.ui.component.RemoteFocus
import com.mochyy.mochymusic.ui.component.sheetHandleRoom

@Composable
fun UpdatePromptSheet(
    release: GithubRelease,
    userName: String,
    onSnooze: () -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
    onReveal: ((Float) -> Unit)? = null,
) {
    val context = LocalContext.current
    val colors = MaterialTheme.colorScheme

    val transfer by OceansUpdateDownload.transfer.collectAsStateWithLifecycle()
    val current = transfer.takeIf { it.tag == release.tag }
    val downloading = current?.downloading == true
    var cached by remember(release.tag) { mutableStateOf<java.io.File?>(null) }
    val verified = current?.file ?: cached
    var error by remember { mutableStateOf<String?>(null) }
    val progress = if (verified != null) 1f else current?.progress ?: 0f
    LaunchedEffect(release.tag) {
        val existing = withContext(Dispatchers.IO) {
            if (com.mochyy.mochymusic.core.updater.isDownloaded(context, release))
                com.mochyy.mochymusic.core.updater.apkFileFor(context, release) else null
        }
        cached = existing
    }

    val installPermissionMessage = stringResource(R.string.supplemental_install_permission)
    val downloadFailedMessage = stringResource(R.string.download_failed)
    val installerFailedMessage = stringResource(R.string.oceans_update_installer_failed)
    val showWave = oceansNavigationMillis() > 0
    val wave = remember(release.tag) { Animatable(0f) }
    LaunchedEffect(release.tag, showWave) {
        if (showWave) wave.animateTo(1f, tween(850))
    }

    val startInstall: (java.io.File) -> Unit = { file ->
        if (!installApk(context, file)) {
            error = if (!canInstallPackages(context)) installPermissionMessage else installerFailedMessage
        }
    }

    MenuSheetSurface(
        onDismiss = onDismiss,
        modifier = modifier,
        wrapHeight = true,
        fullDetent = 0.92f,

        dismissEnabled = true,
        revealProvider = onReveal,
        containerColor = colors.surfaceContainerLow,
    ) { _ ->
        Column(
            modifier = Modifier
                // keep the scroll viewport above the navigation bar so bottom actions never sit behind it
                .navigationBarsPadding()
                .verticalScroll(rememberScrollState())
                .padding(top = sheetHandleRoom())
                .padding(horizontal = 24.dp)
                .padding(top = 12.dp, bottom = 24.dp)
                .animateContentSize()
        ) {

            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .size(96.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.surfaceContainerHigh)
            ) {
                if (showWave) OceansWaterRings({ wave.value }, Offset(.5f, .5f), Modifier.matchParentSize())
                Icon(
                    painter = painterResource(R.drawable.oceans_launcher),
                    contentDescription = null,
                    tint = Color.Unspecified,
                    modifier = Modifier.size(52.dp),
                )
            }

            Spacer(modifier = Modifier.height(18.dp))

            Text(
                text = when {
                    downloading -> "Descargando actualización"
                    verified != null -> "Lista para instalar"
                    else -> "Nueva versión de Oceans"
                },
                color = colors.onSurface,
                fontSize = 17.sp,
                fontWeight = FontWeight.Bold,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )

            Spacer(modifier = Modifier.height(16.dp))

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(18.dp))
                    .background(MaterialTheme.colorScheme.surfaceContainerHigh)
                    .padding(16.dp)
            ) {
                Text(
                    text = "${release.version} · ${if (release.isNightly) "Beta" else "Estable"}",
                    color = colors.onSurface,
                    fontSize = 20.sp,
                    fontWeight = FontWeight.Bold,
                )
                Spacer(modifier = Modifier.height(4.dp))
                ChangelogMarkdown(
                    markdown = release.body,
                    color = colors.onSurfaceVariant,
                    strongColor = colors.onSurface,
                    emptyText = "Esta versión no incluye un resumen de cambios.",
                )
            }

            Spacer(modifier = Modifier.height(18.dp))

            Text(
                text = stringResource(R.string.supplemental_update_install_target),
                color = colors.onSurfaceVariant,
                fontSize = 11.sp,
                fontWeight = FontWeight.SemiBold,
            )
            Spacer(modifier = Modifier.height(8.dp))

            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(18.dp))
                    .background(MaterialTheme.colorScheme.surfaceContainerHigh)
                    .padding(14.dp)
            ) {

                if (downloading) com.mochyy.mochymusic.ui.oceans.WaterDownload(progress) else AppIconImage(
                    modifier = Modifier
                        .size(48.dp)
                        .clip(RoundedCornerShape(12.dp)),
                )
                Spacer(modifier = Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = release.apkName ?: "Oceans.apk",
                        color = colors.onSurface,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = if (release.apkSizeBytes > 0) "${BuildConfig.APPLICATION_ID} · ${formatBytes(release.apkSizeBytes)}" else BuildConfig.APPLICATION_ID,
                        color = colors.onSurfaceVariant,
                        fontSize = 11.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }

            if (downloading) {
                val received = (release.apkSizeBytes * progress).toLong()
                Text(when {
                    release.apkSizeBytes > 0 -> "${formatBytes(received)} de ${formatBytes(release.apkSizeBytes)}"
                    progress > 0f -> "${(100 * progress).toInt()} %"
                    else -> "Descargando APK…"
                }, color = colors.onSurface)
            } else if (verified != null) {
                Text("APK verificada", color = colors.onSurface)
            }
            (error ?: downloadFailedMessage.takeIf { current?.failed == true })?.let {
                Spacer(modifier = Modifier.height(10.dp))
                Text(text = it, color = colors.error, fontSize = 12.sp)
            }

            Spacer(modifier = Modifier.height(22.dp))

            val animatedProgress by animateFloatAsState(
                targetValue = progress,
                animationSpec = tween(durationMillis = 120),
                label = "promptDownloadProgress",
            )
            PromptButton(
                enabled = !downloading && release.apkUrl != null,
                progress = animatedProgress,
                label = when {
                    downloading -> stringResource(R.string.supplemental_update_downloading, (animatedProgress * 100).toInt())
                    release.apkUrl == null -> stringResource(R.string.supplemental_update_no_apk)
                    verified != null -> "Abrir instalador"
                    error != null || current?.failed == true -> "Reintentar"
                    else -> "Descargar actualización"
                },
                dimmed = release.apkUrl == null,
                onClick = {
                    error = null
                    val file = verified
                    if (file != null) startInstall(file)
                    else OceansUpdateDownload.start(context, release)
                },
            )

            Spacer(modifier = Modifier.height(10.dp))

            PromptButton(
                enabled = true,
                primary = false,
                label = if (downloading) "Seguir escuchando" else "Más tarde",
                dimmed = false,
                onClick = onSnooze,
            )
            if (downloading) {
                androidx.compose.material3.TextButton(onClick = OceansUpdateDownload::cancel,
                    modifier = Modifier.align(Alignment.CenterHorizontally)) { Text("Cancelar descarga") }
            }
        }
    }
}

@Composable
private fun PromptButton(
    label: String,
    onClick: () -> Unit,
    enabled: Boolean = true,
    dimmed: Boolean = false,
    progress: Float = 0f,
    primary: Boolean = true,
) {
    val colors = MaterialTheme.colorScheme
    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .fillMaxWidth()
            .height(56.dp)

            .clip(RoundedCornerShape(50))
            .background(if (primary) colors.primary else colors.surfaceContainerHigh)
            .clickable(
                enabled = enabled,
                interactionSource = remember { MutableInteractionSource() },
                indication = RemoteFocus,
                onClick = onClick,
            )
    ) {
        if (progress > 0f) {
            Box(
                modifier = Modifier

                    .align(Alignment.CenterStart)
                    .fillMaxHeight()
                    .fillMaxWidth(fraction = progress)
                    .background(colors.onPrimary.copy(alpha = .25f))
            )
        }
        Text(
            text = label,
            color = (if (primary) colors.onPrimary else colors.onSurface).copy(alpha = if (dimmed) .5f else 1f),
            fontSize = 14.sp,
            fontWeight = FontWeight.Bold,
        )
    }
}
