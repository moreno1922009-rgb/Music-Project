package app.oceans.music

import android.content.ComponentName
import android.content.res.Configuration
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.AnimatedContent
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import androidx.media3.session.MediaController
import androidx.media3.session.SessionToken
import coil.compose.AsyncImage
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import org.json.JSONArray
import org.json.JSONObject

private val Navy = Color(0xff040e22)
private val Panel = Color(0xff0b2343)
private val Cyan = Color(0xff05e0f2)
private val Mist = Color(0xffa6b9d1)

class MainActivity : ComponentActivity() {
    private var controller by mutableStateOf<MediaController?>(null)
    private var connectionFailed by mutableStateOf(false)
    private var future: com.google.common.util.concurrent.ListenableFuture<MediaController>? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT)
        )
        val token = SessionToken(this, ComponentName(this, PlaybackService::class.java))
        val pending = MediaController.Builder(this, token).buildAsync()
        future = pending
        pending.addListener({
            if (!isDestroyed) {
                controller = runCatching { pending.get() }.getOrNull()
                connectionFailed = controller == null
            }
        }, ContextCompat.getMainExecutor(this))
        setContent {
            MaterialTheme(colorScheme = darkColorScheme(primary = Cyan, onPrimary = Navy, background = Navy,
                surface = Navy, surfaceVariant = Panel, onSurface = Color.White, onSurfaceVariant = Mist)) {
                Surface(Modifier.fillMaxSize()) { Oceans(controller, connectionFailed) }
            }
        }
    }

    override fun onDestroy() {
        future?.let(MediaController::releaseFuture)
        super.onDestroy()
    }
}

private enum class Page(val label: String, val icon: String) {
    HOME("Inicio", "⌂"), SEARCH("Buscar", "⌕"), LIBRARY("Biblioteca", "≡"), FAVORITES("Favoritos", "♡")
}

private class Library(context: android.content.Context) {
    private val prefs = context.getSharedPreferences("library", 0)
    private fun read(s: String?): List<Track> = runCatching {
        val items = JSONArray(s ?: "[]")
        (0 until items.length()).map { Track.from(items.getJSONObject(it)) }
    }.getOrDefault(emptyList())
    private fun encode(items: List<Track>) = JSONArray(items.map(Track::json))
    var favorites by mutableStateOf(read(prefs.getString("favorites", null)))
        private set
    var playlists by mutableStateOf(runCatching {
        val json = JSONObject(prefs.getString("playlists", "{}") ?: "{}")
        json.keys().asSequence().associateWith { read(json.getJSONArray(it).toString()) }
    }.getOrDefault(emptyMap()))
        private set
    fun toggle(t: Track) {
        favorites = if (favorites.any { it.id == t.id }) favorites.filter { it.id != t.id } else favorites + t
        prefs.edit().putString("favorites", encode(favorites).toString()).apply()
    }
    fun add(name: String, tracks: List<Track>) {
        playlists = playlists + (name to (playlists[name].orEmpty() + tracks).distinctBy { it.id })
        val json = JSONObject()
        playlists.forEach { (key, items) -> json.put(key, encode(items)) }
        prefs.edit().putString("playlists", json.toString()).apply()
    }
}

@Composable
private fun Oceans(player: MediaController?, connectionFailed: Boolean) {
    val landscape = LocalConfiguration.current.orientation == Configuration.ORIENTATION_LANDSCAPE
    val context = LocalContext.current
    val pageState = rememberSaveableStateHolder()
    val library = remember { Library(context.applicationContext) }
    val localLyrics = remember { parseLrc(context.assets.open("pulso.lrc").bufferedReader().use { it.readText() }) }
    var guest by rememberSaveable { mutableStateOf(false) }
    var page by rememberSaveable { mutableStateOf(Page.SEARCH) }
    var expanded by rememberSaveable { mutableStateOf(false) }
    var queueVisible by rememberSaveable { mutableStateOf(false) }
    var current by remember(player) { mutableStateOf(player?.currentMediaItem) }
    var position by remember(player) { mutableLongStateOf(0) }
    var duration by remember(player) { mutableLongStateOf(0) }
    var active by remember(player) { mutableStateOf(false) }
    var buffering by remember(player) { mutableStateOf(false) }
    var playError by remember(player) { mutableStateOf(false) }
    var queueIndex by remember(player) { mutableIntStateOf(-1) }
    var shuffle by remember(player) { mutableStateOf(false) }
    var repeat by remember(player) { mutableIntStateOf(0) }
    var queue by remember(player) { mutableStateOf(emptyList<MediaItem>()) }
    var saveTrack by remember { mutableStateOf<Track?>(null) }
    var newPlaylist by remember { mutableStateOf(false) }
    var importVisible by remember { mutableStateOf(false) }
    val snackbar = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()

    fun play(tracks: List<Track>, selected: Int) {
        if (player == null) {
            scope.launch { snackbar.showSnackbar(if (connectionFailed) "No se pudo abrir el reproductor." else "El reproductor se está conectando.") }
            return
        }
        if (selected !in tracks.indices) return
        val sameQueue = player.mediaItemCount == tracks.size &&
            tracks.indices.all { player.getMediaItemAt(it).mediaId == tracks[it].id }
        if (!sameQueue) {
            player.setMediaItems(tracks.map(Track::media), selected, 0)
        } else if (player.currentMediaItemIndex != selected || player.playbackState == Player.STATE_ENDED) {
            player.seekToDefaultPosition(selected)
        }
        player.prepare()
        player.play()
    }

    fun addToQueue(track: Track) {
        if (player == null) {
            scope.launch { snackbar.showSnackbar("El reproductor aún no está disponible.") }
            return
        }
        player.addMediaItem(track.media())
        scope.launch { snackbar.showSnackbar("Se añadió «${track.title}» a la cola.") }
    }

    DisposableEffect(player) {
        fun refresh() {
            if (player != null) {
                current = player.currentMediaItem
                position = player.currentPosition
                duration = player.duration.coerceAtLeast(0)
                active = player.playWhenReady &&
                    player.playbackState in Player.STATE_BUFFERING..Player.STATE_READY
                buffering = player.playbackState == Player.STATE_BUFFERING
                playError = player.playerError != null
                queueIndex = player.currentMediaItemIndex
                shuffle = player.shuffleModeEnabled
                repeat = player.repeatMode
                queue = List(player.mediaItemCount) { player.getMediaItemAt(it) }
            }
        }
        val listener = object : Player.Listener {
            override fun onEvents(player: Player, events: Player.Events) = refresh()
        }
        player?.addListener(listener)
        refresh()
        onDispose { player?.removeListener(listener) }
    }
    fun togglePlayback() {
        if (current == null) {
            play(listOf(demo), 0)
        } else if (player != null) {
            if (active) {
                player.pause()
            } else {
                if (player.playbackState == Player.STATE_IDLE) {
                    player.prepare()
                }
                if (player.playbackState == Player.STATE_ENDED) {
                    player.seekToDefaultPosition(player.currentMediaItemIndex)
                }
                player.play()
            }
        }
    }

    LaunchedEffect(player) {
        while (player != null) {
            position = player.currentPosition
            delay(100)
        }
    }

    if (!guest) {
        Login { guest = true }
        return
    }

    BackHandler(expanded || queueVisible) {
        if (queueVisible) queueVisible = false else expanded = false
    }
    val item = current
    val lyricPrefs = remember { context.getSharedPreferences("lyrics", 0) }
    var lyricRevision by remember { mutableIntStateOf(0) }
    var lyricTarget by rememberSaveable { mutableStateOf<String?>(null) }
    val loadLrc = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        val id = lyricTarget
        lyricTarget = null
        if (uri != null && id != null) scope.launch {
            val text = withContext(Dispatchers.IO) {
                runCatching {
                    context.contentResolver.openInputStream(uri)?.bufferedReader()?.use { reader ->
                        val buffer = CharArray(131_073)
                        var size = 0
                        while (size < buffer.size) {
                            val count = reader.read(buffer, size, buffer.size - size)
                            if (count == -1) break
                            size += count
                        }
                        if (size in 1..131_072) String(buffer, 0, size) else null
                    }
                }.getOrNull()
            }
            if (text == null || parseLrc(text).isEmpty()) {
                snackbar.showSnackbar("El archivo debe ser LRC y contener marcas de tiempo.")
            } else {
                lyricPrefs.edit().putString(id, text).apply()
                lyricRevision++
            }
        }
    }
    val lyrics = remember(item?.mediaId, lyricRevision) {
        val saved = item?.mediaId?.let { lyricPrefs.getString(it, null) }
        saved?.let(::parseLrc) ?: if (item?.mediaId == demo.id) localLyrics else emptyList()
    }
    var seek by remember(item) { mutableStateOf<Float?>(null) }
    val visiblePosition = seek?.toLong() ?: position

    val typingSearch = page == Page.SEARCH && !expanded && WindowInsets.ime.getBottom(LocalDensity.current) > 0
    Scaffold(snackbarHost = { SnackbarHost(snackbar) }) { insets ->
        BoxWithConstraints(Modifier.fillMaxSize().padding(insets).consumeWindowInsets(insets).imePadding()) {
            val wide = landscape && maxWidth >= 850.dp
            Column(Modifier.fillMaxSize()) {
                if (!wide && !expanded) {
                    Row(Modifier.fillMaxWidth().background(Panel), horizontalArrangement = Arrangement.SpaceEvenly) {
                        Page.entries.forEach { candidate ->
                            TextButton(onClick = { page = candidate }) {
                                Text(candidate.label, color = if (page == candidate) Cyan else Mist)
                            }
                        }
                    }
                }
                AnimatedContent(expanded, Modifier.weight(1f).fillMaxWidth(), label = "Reproductor") { open ->
                    if (open) {
                        Box(Modifier.fillMaxSize()) {
                            Scene(item?.mediaMetadata?.artworkUri?.toString())
                            Column(Modifier.fillMaxSize().padding(24.dp)) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    TextButton(onClick = { expanded = false }) { Text("Cerrar reproductor") }
                                    Spacer(Modifier.weight(1f))
                                    TextButton(onClick = { queueVisible = true }) { Text("Cola") }
                                }
                                Text(item?.mediaMetadata?.title?.toString() ?: "Reproductor", style = MaterialTheme.typography.headlineLarge)
                                Text(item?.mediaMetadata?.artist?.toString().orEmpty(), color = Mist)
                                Lyrics(lyrics, visiblePosition, Modifier.weight(1f).fillMaxWidth())
                                if (item != null) TextButton(onClick = {
                                    lyricTarget = item.mediaId
                                    loadLrc.launch(arrayOf("*/*"))
                                }) { Text("Cargar archivo LRC") }
                            }
                        }
                    } else Row(Modifier.fillMaxSize()) {
                        if (wide) {
                            Column(Modifier.width(176.dp).fillMaxHeight().background(Panel).padding(12.dp)) {
                                Brand()
                                Spacer(Modifier.height(28.dp))
                                Page.entries.forEach { target ->
                                    TextButton(onClick = { page = target }, modifier = Modifier.fillMaxWidth()
                                        .background(if (page == target) Color(0xff124171) else Panel, RoundedCornerShape(10.dp))) {
                                        Text(target.icon + "   " + target.label, color = if (page == target) Cyan else Color.White)
                                    }
                                }
                                HorizontalDivider(Modifier.padding(vertical = 16.dp), color = Mist.copy(alpha = .25f))
                                TextButton(onClick = { queueVisible = true }) { Text("Cola de reproducción") }
                            }
                        }
                        Box(Modifier.weight(1f).fillMaxHeight().padding(20.dp)) {
                            val favorite: (Track) -> Unit = { library.toggle(it) }
                            val save: (Track) -> Unit = { saveTrack = it }
                            when (page) {
                                Page.SEARCH -> pageState.SaveableStateProvider("search") {
                                    Search(current?.mediaId, library.favorites, ::play, favorite, save, ::addToQueue, typingSearch)
                                }
                                Page.HOME -> Column {
                                    Text("Inicio", style = MaterialTheme.typography.headlineLarge)
                                    Spacer(Modifier.height(20.dp))
                                    Text("Escucha sin conexión", color = Mist)
                                    TrackRows(listOf(demo.result()), current?.mediaId, library.favorites,
                                        { play(listOf(demo), 0) }, favorite, save)
                                }
                                Page.FAVORITES -> Column {
                                    Text("Favoritos", style = MaterialTheme.typography.headlineLarge)
                                    if (library.favorites.isEmpty()) Text("Las pistas que marques con un corazón aparecerán aquí.", color = Mist)
                                    TrackRows(library.favorites.map(Track::result), current?.mediaId, library.favorites,
                                        { play(library.favorites, it) }, favorite, save)
                                }
                                Page.LIBRARY -> LibraryPage(library, current?.mediaId, ::play, favorite, save,
                                    { newPlaylist = true }, { importVisible = true })
                            }
                        }
                        if (wide) Box(Modifier.weight(.7f).fillMaxHeight()) {
                            Scene()
                            Lyrics(lyrics, visiblePosition, Modifier.fillMaxSize().padding(24.dp),
                                if (item == null) "Reproduce una pista para ver sus letras." else "Esta pista no tiene letras sincronizadas disponibles.")
                        }
                    }
                }
                if (playError || buffering) {
                    Row(Modifier.padding(horizontal = 16.dp), verticalAlignment = Alignment.CenterVertically) {
                        Text(if (playError) "No se pudo reproducir la pista." else "Cargando audio…",
                            Modifier.weight(1f), color = Mist)
                        if (playError) TextButton(onClick = ::togglePlayback) { Text("Reintentar") }
                    }
                }
                PlayerBar(item, wide, active, compact = typingSearch, position = visiblePosition, duration = duration,
                    shuffle = shuffle, repeat = repeat, onExpand = { expanded = !expanded },
                    onPrevious = { player?.seekToPrevious() }, onNext = { player?.seekToNext() },
                    onToggle = ::togglePlayback,
                    onShuffle = { player?.shuffleModeEnabled = !shuffle },
                    onRepeat = { player?.repeatMode = (repeat + 1) % 3 },
                    onSeek = { seek = it },
                    onSeekEnd = { seek?.let { player?.seekTo(it.toLong()); position = it.toLong() }; seek = null },
                    onQueue = { queueVisible = true })
            }
        }
    }
    if (queueVisible) AlertDialog(
        onDismissRequest = { queueVisible = false },
        title = { Text("Cola de reproducción") },
        text = {
            if (queue.isEmpty()) Text("Elige una pista para comenzar.")
            else LazyColumn(Modifier.heightIn(max = 360.dp)) {
                itemsIndexed(queue) { i, entry ->
                    TextButton(onClick = {
                        player?.seekToDefaultPosition(i)
                        player?.prepare()
                        player?.play()
                        queueVisible = false
                    }) { Text(entry.mediaMetadata.title?.toString().orEmpty(),
                        color = if (i == queueIndex) Cyan else Color.White) }
                }
            }
        },
        confirmButton = { TextButton(onClick = { queueVisible = false }) { Text("Cerrar") } }
    )
    if (newPlaylist || saveTrack != null) {
        var name by remember { mutableStateOf("") }
        val close = { newPlaylist = false; saveTrack = null }
        AlertDialog(onDismissRequest = close, title = { Text(if (saveTrack == null) "Nueva playlist" else "Añadir a playlist") },
            text = {
                Column(Modifier.heightIn(max = 330.dp).verticalScroll(rememberScrollState())) {
                    if (saveTrack != null) library.playlists.keys.forEach { key ->
                        TextButton(onClick = { library.add(key, listOfNotNull(saveTrack)); close() }) { Text(key) }
                    }
                    OutlinedTextField(name, { name = it.take(80) }, label = { Text("Nombre de la playlist") }, singleLine = true)
                }
            }, confirmButton = {
                TextButton(enabled = name.isNotBlank(), onClick = { library.add(name.trim(), listOfNotNull(saveTrack)); close() }) { Text("Guardar") }
            }, dismissButton = { TextButton(onClick = close) { Text("Cancelar") } })
    }
    if (importVisible) ImportDialog({ importVisible = false }) { imported ->
        library.add(imported.name, imported.matches.mapNotNull { it.track })
        importVisible = false
    }
}

@Composable
private fun Brand() {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Image(painterResource(R.drawable.oceans_icon), null, Modifier.size(66.dp).clip(RoundedCornerShape(16.dp)))
        Text("Oceans", fontWeight = FontWeight.Bold, fontSize = 30.sp)
    }
}

@Composable
private fun Scene(art: String? = null) {
    Image(painterResource(R.drawable.moonlit), null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
    if (!art.isNullOrBlank()) AsyncImage(art, null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop, alpha = .42f)
    Box(Modifier.fillMaxSize().background(Brush.verticalGradient(listOf(Navy.copy(alpha = .16f),
        Navy.copy(alpha = .38f), Navy.copy(alpha = .69f)))))
}

@Composable
private fun Login(enter: () -> Unit) {
    var email by rememberSaveable { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var showPassword by remember { mutableStateOf(false) }
    var authMessage by rememberSaveable { mutableStateOf(false) }
    val landscape = LocalConfiguration.current.orientation == Configuration.ORIENTATION_LANDSCAPE
    BoxWithConstraints(Modifier.fillMaxSize().systemBarsPadding().imePadding()) {
        val form: @Composable () -> Unit = {
            Column(Modifier.widthIn(max = 530.dp).fillMaxWidth().verticalScroll(rememberScrollState()).padding(28.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text("Iniciar sesión", style = MaterialTheme.typography.displaySmall, fontWeight = FontWeight.Bold)
                OutlinedTextField(email, { email = it }, Modifier.fillMaxWidth(), label = { Text("Correo electrónico") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email), singleLine = true)
                OutlinedTextField(password, { password = it }, Modifier.fillMaxWidth(), label = { Text("Contraseña") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                    visualTransformation = if (showPassword) VisualTransformation.None else PasswordVisualTransformation(),
                    trailingIcon = { TextButton(onClick = { showPassword = !showPassword }) {
                        Text(if (showPassword) "Ocultar" else "Mostrar")
                    } }, singleLine = true)
                Button(onClick = enter, modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp)) { Text("Entrar como invitado") }
                OutlinedButton(onClick = { authMessage = true }, modifier = Modifier.fillMaxWidth()) { Text("Iniciar sesión") }
                TextButton(onClick = { authMessage = true }) { Text("Olvidé mi contraseña") }
                TextButton(onClick = { authMessage = true }) { Text("Crear cuenta") }
            }
        }
        if (landscape && maxWidth >= 720.dp) {
            Row(Modifier.fillMaxSize(), verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.weight(1.1f).fillMaxHeight(), contentAlignment = Alignment.Center) { Scene(); Brand() }
                Box(Modifier.weight(1f), contentAlignment = Alignment.Center) { form() }
            }
        } else {
            Scene()
            Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(top = 24.dp),
                horizontalAlignment = Alignment.CenterHorizontally) {
                Brand()
                Box(Modifier.padding(16.dp).background(Navy.copy(alpha = .94f), RoundedCornerShape(24.dp))) { 
                    Box(Modifier.heightIn(max = 570.dp)) { form() }
                }
            }
        }
    }
    if (authMessage) AlertDialog(onDismissRequest = { authMessage = false }, title = { Text("Cuentas de Oceans") },
        text = { Text("Esta compilación requiere un proveedor de autenticación por correo. Puedes usar la app como invitado.") },
        confirmButton = { TextButton(onClick = { authMessage = false }) { Text("Entendido") } })
}


private sealed interface SearchResults<out T> {
    data object Loading : SearchResults<Nothing>
    data object Failed : SearchResults<Nothing>
    data class Ready<T>(val value: T) : SearchResults<T>
}

@Composable
private fun <T> rememberSearchResults(
    request: Any, attempt: Int, debounce: Boolean = false, load: suspend () -> T
): SearchResults<T> {
    var state by remember(request, attempt) { mutableStateOf<SearchResults<T>>(SearchResults.Loading) }
    LaunchedEffect(request, attempt) {
        try {
            if (debounce) delay(350)
            state = SearchResults.Ready(load())
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            state = SearchResults.Failed
        }
    }
    return state
}

@Composable
private fun Search(
    current: String?, favorites: List<Track>, play: (List<Track>, Int) -> Unit,
    favorite: (Track) -> Unit, save: (Track) -> Unit, addToQueue: (Track) -> Unit, compact: Boolean
) {
    var input by rememberSaveable { mutableStateOf("") }
    var category by rememberSaveable { mutableStateOf(Category.SONGS) }
    var selectedId by rememberSaveable { mutableStateOf<String?>(null) }
    var selectedTitle by rememberSaveable { mutableStateOf("") }
    var searchAttempt by remember { mutableIntStateOf(0) }
    var detailAttempt by remember { mutableIntStateOf(0) }
    val query = input.trim()
    val keyboard = LocalSoftwareKeyboardController.current
    val submit: () -> Unit = {
        selectedId = null
        if (query.isNotEmpty()) searchAttempt++
        keyboard?.hide()
    }
    BackHandler(selectedId != null) { selectedId = null }
    val catalog = if (query.isNotEmpty()) {
        rememberSearchResults(query, searchAttempt, debounce = searchAttempt == 0) { Audius.search(query) }
    } else null
    val detail = selectedId?.let { id ->
        rememberSearchResults(category to id, detailAttempt) { Audius.tracks(id, category) }
    }
    val state = detail ?: when (catalog) {
        is SearchResults.Ready -> SearchResults.Ready(catalog.value[category].orEmpty())
        SearchResults.Loading -> SearchResults.Loading
        SearchResults.Failed -> SearchResults.Failed
        null -> null
    }

    Column(Modifier.fillMaxSize()) {
        if (!compact) {
            Text("Buscar música", style = MaterialTheme.typography.headlineLarge, fontWeight = FontWeight.Bold)
            Text("Catálogo en línea · Audius", color = Cyan, modifier = Modifier.padding(top = 4.dp, bottom = 14.dp))
        }
        OutlinedTextField(input, {
            input = it.take(150)
            selectedId = null
            searchAttempt = 0
        }, Modifier.fillMaxWidth(), singleLine = true,
            label = { Text("Canción, artista o álbum") },
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
            keyboardActions = KeyboardActions(onSearch = { submit() }),
            trailingIcon = {
                if (input.isNotEmpty()) Control("×", "Borrar búsqueda") {
                    input = ""
                    selectedId = null
                    searchAttempt = 0
                }
            })
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Category.entries.forEach { option ->
                FilterChip(selected = category == option, onClick = { selectedId = null; category = option },
                    label = { Text(option.label) })
            }
        }
        if (selectedId != null) {
            TextButton(onClick = { selectedId = null }) { Text("Volver a resultados") }
            Text(selectedTitle, style = MaterialTheme.typography.titleLarge)
        }
        when (state) {
            SearchResults.Loading -> Row(Modifier.padding(top = 18.dp), verticalAlignment = Alignment.CenterVertically) {
                CircularProgressIndicator(Modifier.size(22.dp))
                Spacer(Modifier.width(12.dp))
                Text(if (selectedId == null) "Buscando…" else "Cargando canciones…")
            }
            SearchResults.Failed -> Column {
                Text("No se pudo consultar Audius. Comprueba tu conexión e inténtalo de nuevo.", color = Mist)
                TextButton(onClick = {
                    if (selectedId == null) searchAttempt++ else detailAttempt++
                }) { Text("Reintentar") }
            }
            null -> Column {
                Text("Demo sin conexión", style = MaterialTheme.typography.titleLarge)
                TrackRows(listOf(demo.result()), current, favorites, { play(listOf(demo), 0) }, favorite, save)
            }
            is SearchResults.Ready -> {
                val results = state.value
                if (results.isEmpty()) {
                    Text(if (selectedId == null) "Sin resultados para «$query»." else "No hay canciones disponibles.",
                        color = Mist)
                } else key(query, category, selectedId) {
                    TrackRows(results, current, favorites, { index ->
                        val result = results[index]
                        val track = result.track
                        keyboard?.hide()
                        if (track == null) {
                            selectedId = result.id
                            selectedTitle = result.title
                        } else {
                            val tracks = results.mapNotNull { it.track }
                            play(tracks, tracks.indexOf(track))
                        }
                    }, favorite, save, addToQueue)
                }
            }
        }
    }
}

@Composable
private fun TrackRows(results: List<Result>, current: String?, favorites: List<Track>, select: (Int) -> Unit,
                      favorite: (Track) -> Unit, save: (Track) -> Unit, addToQueue: ((Track) -> Unit)? = null) {
    LazyColumn(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        itemsIndexed(results) { index, result ->
            Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp))
                .background(if (current == result.id) Color(0xff123557) else Panel)
                .clickable { select(index) }.padding(horizontal = 10.dp, vertical = 7.dp),
                verticalAlignment = Alignment.CenterVertically) {
                Cover(result.art, Modifier.size(48.dp))
                Column(Modifier.weight(1f).padding(horizontal = 10.dp)) {
                    Text(result.title, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text(result.subtitle, color = Mist, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
                result.track?.let { track ->
                    var menu by remember { mutableStateOf(false) }
                    Control(if (favorites.any { it.id == track.id }) "♥" else "♡", "Favorito: " + track.title,
                        favorites.any { it.id == track.id }) { favorite(track) }
                    Box {
                        Control("⋮", "Opciones de " + track.title) { menu = true }
                        DropdownMenu(menu, { menu = false }) {
                            if (addToQueue != null) {
                                DropdownMenuItem(text = { Text("Añadir a la cola") }, onClick = {
                                    menu = false
                                    addToQueue(track)
                                })
                            }
                            DropdownMenuItem(text = { Text("Añadir a playlist") }, onClick = { menu = false; save(track) })
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun LibraryPage(library: Library, current: String?, play: (List<Track>, Int) -> Unit,
                        favorite: (Track) -> Unit, save: (Track) -> Unit, create: () -> Unit, import: () -> Unit) {
    var selected by rememberSaveable { mutableStateOf<String?>(null) }
    Column {
        Text(selected ?: "Biblioteca", style = MaterialTheme.typography.headlineLarge, maxLines = 2)
        if (selected == null) {
            Row(horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                TextButton(onClick = create) { Text("Nueva playlist") }
                TextButton(onClick = import) { Text("Importar enlace") }
            }
            if (library.playlists.isEmpty()) Text("Aquí aparecerán tus playlists.", color = Mist)
            LazyColumn {
                itemsIndexed(library.playlists.keys.toList()) { _, name ->
                    ListItem(headlineContent = { Text(name) },
                        supportingContent = { Text(library.playlists[name].orEmpty().size.toString() + " pistas") },
                        modifier = Modifier.clickable { selected = name })
                }
            }
        } else {
            TextButton(onClick = { selected = null }) { Text("Ver playlists") }
            val tracks = library.playlists[selected].orEmpty()
            if (tracks.isEmpty()) Text("Playlist vacía.", color = Mist)
            TrackRows(tracks.map(Track::result), current, library.favorites, { play(tracks, it) }, favorite, save)
        }
    }
}

@Composable
private fun ImportDialog(close: () -> Unit, save: (Imported) -> Unit) {
    var link by rememberSaveable { mutableStateOf("") }
    var pending by remember { mutableStateOf(false) }
    var result by remember { mutableStateOf<Imported?>(null) }
    var error by remember { mutableStateOf<String?>(null) }
    val scope = rememberCoroutineScope()
    AlertDialog(onDismissRequest = close, title = { Text("Importar desde Audius") }, text = {
        Column(Modifier.heightIn(max = 350.dp).verticalScroll(rememberScrollState())) {
            OutlinedTextField(link, { link = it; result = null; error = null }, enabled = !pending,
                label = { Text("Enlace público de playlist o álbum") }, singleLine = true)
            if (pending) LinearProgressIndicator(Modifier.fillMaxWidth().padding(top = 12.dp))
            error?.let { Text(it, color = Mist) }
            result?.let { imported ->
                val found = imported.matches.count { it.track != null }
                Text(imported.name, fontWeight = FontWeight.Bold, modifier = Modifier.padding(top = 12.dp))
                Text(found.toString() + " encontradas · " + (imported.matches.size - found) + " faltantes", color = Cyan)
                imported.matches.forEach { m ->
                    Text((if (m.track == null) "Faltante · " else "Encontrada · ") + m.title + " — " + m.artist,
                        Modifier.padding(top = 8.dp))
                }
            }
        }
    }, confirmButton = {
        val imported = result
        if (imported != null) {
            TextButton(enabled = imported.matches.any { it.track != null }, onClick = { save(imported) }) { Text("Guardar playlist") }
        } else TextButton(enabled = !pending && link.isNotBlank(), onClick = {
            pending = true
            error = null
            scope.launch {
                try {
                    result = Audius.importLink(link)
                } catch (e: CancellationException) {
                    throw e
                } catch (e: IllegalArgumentException) {
                    error = e.message
                } catch (e: Exception) {
                    error = "Audius no devolvió la lista. Comprueba el enlace y la conexión."
                } finally {
                    pending = false
                }
            }
        }) { Text("Buscar coincidencias") }
    }, dismissButton = { TextButton(onClick = close) { Text("Cerrar") } })
}

@Composable
private fun Cover(art: String, modifier: Modifier) {
    Box(modifier.clip(RoundedCornerShape(8.dp))) {
        Image(painterResource(R.drawable.moonlit), null, Modifier.matchParentSize(), contentScale = ContentScale.Crop)
        if (art.isNotBlank()) AsyncImage(art, null, Modifier.matchParentSize(), contentScale = ContentScale.Crop)
    }
}

@Composable
private fun Lyrics(lines: List<LyricLine>, position: Long, modifier: Modifier, empty: String = "Sin letras sincronizadas.") {
    Box(modifier, contentAlignment = Alignment.CenterStart) {
        if (lines.isEmpty()) {
            Text(empty, color = Mist)
        } else {
            val index = lines.indexOfLast { it.start <= position }
            Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                (maxOf(0, index - 1)..minOf(lines.lastIndex, maxOf(2, index + 1))).forEach { i ->
                    val line = lines[i]
                    val text = buildAnnotatedString {
                        if (i == index && line.words.isNotEmpty()) {
                            val word = line.words.indexOfLast { it.start <= position }
                            line.words.forEachIndexed { k, content ->
                                withStyle(SpanStyle(color = if (k == word) Cyan else Color.White)) { append(content.text) }
                            }
                        } else append(line.text)
                    }
                    Text(text, fontSize = if (i == index) 29.sp else 21.sp,
                        lineHeight = if (i == index) 34.sp else 26.sp,
                        fontWeight = if (i == index) FontWeight.Bold else FontWeight.Medium,
                        color = if (i == index) Cyan else Mist.copy(alpha = .75f))
                }
            }
        }
    }
}

@Composable
private fun Control(symbol: String, label: String, selected: Boolean = false, click: () -> Unit) {
    IconButton(onClick = click, modifier = Modifier.size(48.dp)) {
        Text(symbol, color = if (selected) Cyan else Color.White, fontSize = 22.sp,
            modifier = Modifier.controlDescription(label))
    }
}

private fun Modifier.controlDescription(label: String) = semantics { contentDescription = label }

private fun clock(ms: Long): String {
    val seconds = ms.coerceAtLeast(0) / 1000
    return (seconds / 60).toString() + ":" + (seconds % 60).toString().padStart(2, '0')
}

@Composable
private fun PlayerBar(item: MediaItem?, wide: Boolean, active: Boolean, compact: Boolean, position: Long, duration: Long,
                      shuffle: Boolean, repeat: Int, onExpand: () -> Unit, onPrevious: () -> Unit,
                      onNext: () -> Unit, onToggle: () -> Unit, onShuffle: () -> Unit, onRepeat: () -> Unit,
                      onSeek: (Float) -> Unit, onSeekEnd: () -> Unit, onQueue: () -> Unit) {
    val meta = item?.mediaMetadata
    val info: @Composable (Modifier) -> Unit = { modifier ->
        Row(modifier.clickable(onClickLabel = "Expandir o cerrar reproductor", onClick = onExpand),
            verticalAlignment = Alignment.CenterVertically) {
            Cover(meta?.artworkUri?.toString().orEmpty(), Modifier.size(44.dp))
            Column(Modifier.padding(start = 9.dp)) {
                Text(meta?.title?.toString() ?: "Pulso azul", fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(meta?.artist?.toString() ?: "Demo sin conexión", color = Mist, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }
    }
    val controls: @Composable () -> Unit = {
        Control("│◀", "Anterior", click = onPrevious)
        Control(if (active) "Ⅱ" else "▶", if (active) "Pausa" else "Reproducir", true, onToggle)
        Control("▶│", "Siguiente", click = onNext)
    }
    val extras: @Composable () -> Unit = {
        Control("⤨", "Aleatorio", shuffle, onShuffle)
        Control(if (repeat == Player.REPEAT_MODE_ONE) "↻¹" else "↻",
            when (repeat) { 1 -> "Repetición de pista"; 2 -> "Repetición de cola"; else -> "Repetición desactivada" }, repeat != 0, onRepeat)
        Control("≡", "Cola", click = onQueue)
    }
    val progress: @Composable (Modifier) -> Unit = { modifier ->
        Row(modifier, verticalAlignment = Alignment.CenterVertically) {
            Text(clock(position), color = Mist, fontSize = 13.sp)
            Slider(position.coerceIn(0, duration.coerceAtLeast(1)).toFloat(), onSeek,
                Modifier.weight(1f).padding(horizontal = 7.dp).controlDescription("Progreso"), enabled = duration > 0,
                valueRange = 0f..duration.coerceAtLeast(1).toFloat(), onValueChangeFinished = onSeekEnd)
            Text(clock(duration), color = Mist, fontSize = 13.sp)
        }
    }
    Column(Modifier.fillMaxWidth().background(Panel).padding(horizontal = 12.dp, vertical = 3.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            info(Modifier.weight(if (wide) .9f else 1f))
            controls()
            if (wide) {
                progress(Modifier.weight(1.4f).padding(horizontal = 12.dp))
                extras()
            }
        }
        if (!wide && !compact) Row(verticalAlignment = Alignment.CenterVertically) {
            progress(Modifier.weight(1f))
            extras()
        }
    }
}









