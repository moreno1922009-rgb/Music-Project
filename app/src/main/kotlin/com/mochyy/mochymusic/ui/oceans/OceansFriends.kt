package com.mochyy.mochymusic.ui.oceans

import android.content.ClipData
import android.content.ClipboardManager
import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.navigation.NavController
import com.mochyy.mochymusic.R

@Composable
internal fun OceansCommunityLinks(nav: NavController) {
    Row(Modifier.fillMaxWidth().padding(vertical = 6.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        for ((title, detail, route) in listOf(
            Triple("Together", "Amigos y salas", "oceans_together"),
            Triple("Cloud", "Cuenta y biblioteca", OceansAccountRoute),
        )) {
            Surface(onClick = { nav.navigate(route) }, modifier = Modifier.weight(1f),
                shape = RoundedCornerShape(22.dp), color = OceanPanel) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                    Icon(painterResource(if (route == OceansAccountRoute) R.drawable.cloud else R.drawable.group),
                        null, tint = OceanCyan)
                    Text(title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    Text(detail, style = MaterialTheme.typography.bodySmall)
                }
            }
        }
    }
}

internal fun LazyListScope.friendsSection(
    page: TogetherPage, theme: PassTheme, busy: Boolean, search: String, appliedSearch: String,
    editSearch: (String) -> Unit, browse: () -> Unit,
    save: (String, String) -> Unit, hide: () -> Unit, follow: (MusicProfile) -> Unit,
) {
    item(key = "my-alias") { AliasCard(page.mine, theme, busy, save, hide) }
    item(key = "find-friends") {
        val focus = LocalFocusManager.current
        val submit = { focus.clearFocus(); browse() }
        OceanSection("Encuentra amigos")
        OutlinedTextField(search, { editSearch(cleanAlias(it)) }, enabled = !busy,
            modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(20.dp),
            singleLine = true, placeholder = { Text("Buscar por alias") },
            leadingIcon = { Text("@", color = OceanCyan, style = MaterialTheme.typography.titleMedium) },
            trailingIcon = {
                Row {
                    if (search.isNotEmpty() || appliedSearch.isNotEmpty()) IconButton({
                        editSearch("")
                        if (appliedSearch.isNotEmpty()) submit()
                    }, enabled = !busy) {
                        Icon(painterResource(R.drawable.close), "Limpiar búsqueda")
                    }
                    IconButton(submit, enabled = !busy) {
                        Icon(painterResource(R.drawable.search_outline), "Buscar", tint = OceanCyan)
                    }
                }
            },
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
            keyboardActions = KeyboardActions(onSearch = { if (!busy) submit() }))
        Text("Busca desde la primera letra. Tu perfil no aparece aquí. Seguir a alguien no implica que te siga.",
            Modifier.padding(vertical = 8.dp), style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
    val people = page.people.filter { it.alias.startsWith(search) }
    if (people.isEmpty() && busy) item(key = "friends_loading") { OceanLoading(3, OceanSkeleton.Friends) }
    if (people.isEmpty() && !busy) item {
        Text(when {
            page.mine?.alias == search -> "Ese es tu alias. Compártelo para que te encuentren."
            appliedSearch != search -> "Pulsa Buscar para consultar todos los perfiles."
            search.isEmpty() -> "Todavía no hay otros perfiles públicos."
            else -> "No encontramos ese alias. Comprueba que tu amigo haya publicado su perfil."
        }, modifier = Modifier.padding(vertical = 12.dp))
    }
    for ((label, profiles) in listOf("Siguiendo" to people.filter { it.following },
        "Para descubrir" to people.filterNot { it.following })) {
        if (profiles.isEmpty()) continue
        item { Text(label, Modifier.padding(vertical = 6.dp), style = MaterialTheme.typography.titleSmall) }
        items(profiles, key = { "friend-" + it.alias }) { person ->
            FriendCard(person, compatibility(page.mine?.tastes.orEmpty(), person.tastes), busy) { follow(person) }
        }
    }
}

@Composable
private fun AliasCard(mine: MusicProfile?, theme: PassTheme, busy: Boolean, save: (String, String) -> Unit, hide: () -> Unit) {
    val context = LocalContext.current
    var editing by rememberSaveable(mine?.alias, mine?.tastes) { mutableStateOf(false) }
    var alias by rememberSaveable(mine?.alias) { mutableStateOf(mine?.alias.orEmpty()) }
    var tastes by rememberSaveable(mine?.tastes) { mutableStateOf(mine?.tastes.orEmpty()) }
    val mint = theme.accent
    Surface(shape = RoundedCornerShape(24.dp), color = OceanPanel) {
        Column {
            Column(Modifier.fillMaxWidth().passArt(theme)
                .background(Brush.horizontalGradient(listOf(theme.night.copy(.75f), theme.night.copy(.52f))))
                .padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("MI PERFIL MUSICAL", color = mint, style = MaterialTheme.typography.labelMedium)
                Text(mine?.let { "@${it.alias}" } ?: "Que te encuentren por tu música",
                    color = Color.White, style = MaterialTheme.typography.headlineSmall)
                Text(mine?.tastes ?: "Publica un alias y tus gustos para que otros puedan seguirte.",
                    color = Color(0xFFD2EAEF), style = MaterialTheme.typography.bodyMedium)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (mine != null) Button({
                        context.getSystemService(ClipboardManager::class.java)?.setPrimaryClip(
                            ClipData.newPlainText("Alias de Oceans", mine.alias))
                        if (android.os.Build.VERSION.SDK_INT < 33)
                            Toast.makeText(context, "Alias copiado", Toast.LENGTH_SHORT).show()
                    }, colors = ButtonDefaults.buttonColors(containerColor = mint, contentColor = Color(0xFF09243C))) {
                        Icon(painterResource(R.drawable.content_copy), null, Modifier.size(17.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Copiar alias")
                    }
                    TextButton(enabled = !busy, onClick = { editing = !editing }) {
                        Text(if (editing) "Cerrar" else if (mine == null) "Crear mi perfil" else "Editar", color = mint)
                    }
                }
            }
            if (editing) Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(alias, { alias = cleanAlias(it) }, Modifier.fillMaxWidth(),
                    singleLine = true, label = { Text("Alias") }, prefix = { Text("@") },
                    supportingText = { Text("De 3 a 24 letras de la a a la z, números o guion bajo.") })
                OutlinedTextField(tastes, { tastes = it.take(180) }, Modifier.fillMaxWidth(),
                    label = { Text("Artistas o géneros") }, placeholder = { Text("Reguetón, Feid, pop") },
                    supportingText = { Text("Separa con comas los gustos que quieras hacer públicos.") })
                Button({ save(alias, tastes.trim()) }, enabled = !busy && alias.length >= 3 &&
                    tastes.split(',').any { it.isNotBlank() }) {
                    Text(if (mine == null) "Publicar perfil" else "Guardar cambios")
                }
                if (mine != null) TextButton(hide, enabled = !busy) { Text("Retirar perfil público") }
            }
        }
    }
}

@Composable
private fun FriendCard(person: MusicProfile, score: Int?, busy: Boolean, follow: () -> Unit) {
    Surface(shape = RoundedCornerShape(20.dp), color = OceanPanel) {
        Row(Modifier.fillMaxWidth().oceanGlassCard(RoundedCornerShape(20.dp)).padding(14.dp), horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(48.dp).background(Brush.linearGradient(listOf(OceanCyan,
                androidx.compose.ui.graphics.lerp(OceanCyan, OceanPanel, .28f))), CircleShape), contentAlignment = Alignment.Center) {
                Text(person.alias.take(2).uppercase(), color = OceanNavy, fontWeight = FontWeight.Bold)
            }
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                Text("@${person.alias}", fontWeight = FontWeight.SemiBold)
                Text(person.tastes, style = MaterialTheme.typography.bodySmall, maxLines = 2, overflow = TextOverflow.Ellipsis)
                if (score != null) Text("$score % de afinidad", color = OceanCyan, style = MaterialTheme.typography.labelMedium)
                if (person.following) TextButton(follow, enabled = !busy) { Text("Dejar de seguir") }
            }
            if (!person.following) Button(follow, enabled = !busy, contentPadding = PaddingValues(horizontal = 16.dp)) {
                Text("Seguir")
            }
        }
    }
}
