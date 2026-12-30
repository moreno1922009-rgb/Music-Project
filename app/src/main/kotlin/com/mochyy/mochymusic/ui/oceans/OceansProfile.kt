package com.mochyy.mochymusic.ui.oceans

import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.navigation.NavController
import com.mochyy.mochymusic.LocalDatabase
import com.mochyy.mochymusic.account.OceansAccountViewModel
import com.mochyy.mochymusic.constants.ArtistSortType
import com.mochyy.mochymusic.constants.OfflineModeKey
import com.mochyy.mochymusic.utils.rememberPreference
import com.mochyy.mochymusic.ui.screens.settings.importsync.rememberYouTubeSignedIn
import com.mochyy.mochymusic.ui.screens.settings.importsync.YouTubeLoginRoute

internal const val OceansProfileRoute = "oceans_profile"
internal const val OceansWeeklyStatsRoute = "oceans_weekly_stats"

@Composable
internal fun OceansProfile(nav: NavController, account: OceansAccountViewModel) {
    val db = LocalDatabase.current
    val offline by rememberPreference(OfflineModeKey, false)
    val youtubeSignedIn = rememberYouTubeSignedIn()
    val artists by remember(db) { db.artistsBookmarked(ArtistSortType.CREATE_DATE, true) }.collectAsState(initial = null)
    val playlists by remember(db) { db.playlistsByCreateDateAsc() }.collectAsState(initial = null)
    val liked by remember(db) { db.likedSongsByCreateDateAsc() }.collectAsState(initial = null)
    OceanPage("Mi perfil", back = { nav.navigateUp() }, heading = {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(16.dp)) {
            PassPortrait(account, PassDesign.read(passPreference(account.userId).value), Modifier.size(80.dp), large = true)
            Column(Modifier.weight(1f)) {
                Text(account.displayName ?: "Invitado", style = MaterialTheme.typography.headlineMedium)
                Text(account.number?.let { "Pase Oceans #${it.toString().padStart(6, '0')}" } ?: "Cuenta Oceans", color = OceanCyan)
            }
        }
    }) {
        item { OceansCommunityLinks(nav) }
        if (account.signedIn) item {
            OceansPass(account)
        }
        item {
            val counts = listOf(artists?.size to "Artistas", playlists?.size to "Listas", liked?.size to "Favoritos")
            if (counts.any { it.first == null }) OceanLoading(layout = OceanSkeleton.Profile)
            else Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                counts.forEach { (count, label) ->
                    Column(Modifier.weight(1f).oceanGlassCard().padding(vertical = 14.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(count.toString(), style = MaterialTheme.typography.headlineSmall, color = OceanCyan)
                        Text(label, style = MaterialTheme.typography.labelMedium)
                    }
                }
            }
        }
        item { OceanRow("Estadísticas de reproducción", "Minutos, artistas y canciones por semana", onClick = { nav.navigate(OceansWeeklyStatsRoute) }) }
        item { OceanRow("Recientes", "Historial de reproducción", onClick = { nav.navigate("oceans_recent") }) }
        item { OceanRow("Mis gustos musicales", onClick = { nav.navigate(OceansTasteRoute) }) }
        item { OceanRow("Artistas que sigo", onClick = { nav.navigate("library/artists") }) }
        if (!youtubeSignedIn) item { OceanRow("Conectar YouTube", "Para seguir canales y sincronizar suscripciones", onClick = { nav.navigate(YouTubeLoginRoute) }) }
        item { OceanRow("Configuración y privacidad", onClick = { nav.navigate(com.mochyy.mochymusic.ui.screens.settings.SettingsListRoute) }) }
        item { OceanRow("Importar y sincronizar", onClick = { nav.navigate(com.mochyy.mochymusic.ui.screens.settings.importsync.ImportSyncRoute) }) }
        if (account.signedIn) item {
            if (!account.localOnly) OceanRow(
                "Sincronización musical",
                if (offline) "Tus gustos se guardan en este dispositivo."
                else account.tasteSyncStatus ?: "Gustos musicales en la nube",
                onClick = if (offline || account.busy) null else account::syncTaste,
            )
            TextButton(onClick = { account.signOut(); nav.navigateUp() }, enabled = !account.busy) { Text("Cerrar sesión") }
        }
    }
}
