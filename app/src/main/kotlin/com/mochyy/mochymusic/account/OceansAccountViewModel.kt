package com.mochyy.mochymusic.account

import android.app.Application
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.util.AtomicFile
import androidx.compose.runtime.*
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.mochyy.mochymusic.constants.OfflineModeKey
import com.mochyy.mochymusic.utils.dataStore
import com.mochyy.mochymusic.utils.SecretVault
import com.mochyy.mochymusic.utils.Pkce
import com.mochyy.mochymusic.ui.oceans.OceansTasteSync
import java.io.File
import java.io.FileNotFoundException
import kotlinx.coroutines.*
import com.mochyy.mochymusic.db.MusicDatabase
import kotlinx.coroutines.flow.conflate
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.merge
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

internal class OceansAccountViewModel(app: Application) : AndroidViewModel(app) {
    enum class Page { SignIn, Register, Confirm, Recover, AwaitRecovery, Reset }

    var page by mutableStateOf(Page.SignIn)
        private set
    var busy by mutableStateOf(false)
        private set
    var notice by mutableStateOf<String?>(null)
        private set
    var userId by mutableStateOf<String?>(null)
        private set
    var displayName by mutableStateOf<String?>(null)
        private set
    private val photos = ProfilePhotoStore(File(app.noBackupFilesDir, "oceans-portraits"))
    private var providerPhoto by mutableStateOf<String?>(null)
    private var localPhoto by mutableStateOf<Bitmap?>(null)
    val portrait: Any? get() = localPhoto ?: providerPhoto
    val editablePhoto: Bitmap? get() = localPhoto
    var photoError by mutableStateOf(false)
        private set
    var signedIn by mutableStateOf(false)
        private set
    var number by mutableStateOf<Long?>(null)
        private set
    var restoreFailed by mutableStateOf(false)
        private set

    var librarySyncStatus by mutableStateOf<String?>(null)
        private set

    private val libraryConsent = LibrarySyncConsent(app.noBackupFilesDir)
    var restoredLibraryPending by mutableStateOf(false)
        private set
    var linkedLibraryUser by mutableStateOf<String?>(null)
        private set
    private val libraryLock = Mutex()
    private val libraryOwner = AtomicFile(File(app.noBackupFilesDir, "oceans-library-owner"))

    // The first merge needs the account holder's choice on a shared tablet.
    // Once linked, resume with a fresh read and coalesce bursts of Room writes.
    @OptIn(FlowPreview::class)
    suspend fun watchLibrary(database: MusicDatabase, id: String, solo: () -> Boolean) {
        val schedule = LibrarySyncSchedule()
        val history = getApplication<Application>().getSharedPreferences("oceans-history", android.content.Context.MODE_PRIVATE)
        val retry = flow {
            while (currentCoroutineContext().isActive) {
                delay(LibrarySyncSchedule.TICK_MS)
                if (schedule.onTick(solo())) emit(Unit)
            }
        }
        val edits = database.oceansLibraryChanges()
            .filter { LibrarySyncSchedule.shouldSyncChange(it, history.getBoolean(id, false)) }
            .map { Unit }.debounce(2500L)
        merge(retry, edits).conflate().collect {
            while (busy && userId == id) delay(500)
            if (userId != id || linkedLibraryUser != id || restoredLibraryPending) return@collect
            // Conflate edits during the cooldown. A manual confirmation never waits for this timer.
            val saved = synchronizeLibrary(database, id)
            schedule.completed(saved)
            delay(if (saved) 10_000L else LibrarySyncSchedule.TICK_MS)
        }
    }

    fun syncLibrary(database: MusicDatabase, confirmedUser: String) = perform {
        val id = userId?.takeIf { it == confirmedUser } ?: return@perform
        librarySyncStatus = "Sincronizando biblioteca…"
        synchronizeLibrary(database, id, confirmed = true)
    }

    private suspend fun synchronizeLibrary(database: MusicDatabase, id: String, confirmed: Boolean = false) = libraryLock.withLock {
        if (restoredLibraryPending && !confirmed) return@withLock false
        var saved = false
        val result = try {
            val active = activeSession(id) ?: return@withLock false
            when (OceansLibrarySync.sync(getApplication<Application>(), database, active)) {
                OceansLibrarySync.Result.Saved -> {
                    if (confirmed && restoredLibraryPending && userId == id) {
                        withContext(Dispatchers.IO) { libraryConsent.recordSuccessfulMerge() }
                        restoredLibraryPending = false
                    }
                    if (userId == id) linkedLibraryUser = id
                    saved = true
                    "Biblioteca al día"
                }
                OceansLibrarySync.Result.DifferentAccount ->
                    "La biblioteca de este dispositivo está vinculada a otra Cuenta Oceans."
                OceansLibrarySync.Result.Conflict -> if (restoredLibraryPending || linkedLibraryUser != id)
                    "La biblioteca cambió. Confirma de nuevo la sincronización."
                else "Cambios pendientes. Oceans volverá a intentarlo."
            }
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            "Sincronización pendiente. Tu biblioteca local se conserva."
        }
        if (userId == id) librarySyncStatus = result
        saved
    }

    var tasteSyncStatus by mutableStateOf<String?>(null)
        private set

    fun syncTaste() = perform { synchronizeTaste() }

    private suspend fun synchronizeTaste(sessionToSync: OceansSupabase.Session? = null) {
        try {
            if (getApplication<Application>().dataStore.data.first()[OfflineModeKey] == true) {
                tasteSyncStatus = "Gustos guardados en este dispositivo. Sincroniza cuando vuelvas a estar en línea."
                return
            }
            val active = sessionToSync ?: activeSession() ?: return
            tasteSyncStatus = "Sincronizando gustos…"
            val synced = OceansTasteSync.sync(getApplication<Application>(), active)
            tasteSyncStatus = if (synced) "Gustos sincronizados"
                else "Gustos guardados en este dispositivo. Revisa tu selección antes de sincronizar."
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            tasteSyncStatus = "Sincronización pendiente. Tus gustos locales se conservan."
        }
    }

    private val file = AtomicFile(File(app.noBackupFilesDir, "oceans-auth-session"))
    private val domain = "oceans_account:${OceansSupabase.project}"
    private val verifierFile = AtomicFile(File(app.noBackupFilesDir, "oceans-auth-verifier"))
    private val googleVerifierFile = AtomicFile(File(app.noBackupFilesDir, "oceans-google-verifier"))
    private val sessionLock = Mutex()
    private var session: OceansSupabase.Session? = null
    private var recovery: OceansSupabase.Session? = null

    val localOnly = !OceansSupabase.configured
    private val identities: OceansIdentityProvider = DeviceIdentityProvider(app)

    private suspend fun loadPhoto(owner: String, provider: String? = null) {
        val image = withContext(Dispatchers.IO) {
            val file = photos.file(owner)
            if (file.isFile) BitmapFactory.decodeFile(file.path) else null
        }
        providerPhoto = provider
        localPhoto = image
        photoError = false
    }

    fun updatePhoto(owner: String, source: Bitmap?, crop: PortraitCrop? = null) {
        if (!signedIn || owner != userId) return
        perform {
            photoError = false
            try {
                val saved = withContext(Dispatchers.IO) {
                    if (source == null) {
                        photos.remove(owner)
                        null
                    } else {
                        val portrait = source.cropPortrait(requireNotNull(crop))
                        photos.replace(owner) { check(portrait.compress(Bitmap.CompressFormat.JPEG, 90, it)) }
                        portrait
                    }
                }
                if (userId == owner) localPhoto = saved
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (_: Exception) {
                if (userId == owner) photoError = true
            }
        }
    }

    private suspend fun openProfile(profile: OceansIdentity) {
        loadPhoto(profile.id)
        userId = profile.id
        number = profile.pass
        displayName = profile.name
        page = Page.SignIn
        restoreFailed = false
        signedIn = true
    }

    init {
        restore()
    }

    fun show(next: Page) {
        if (busy || restoreFailed) return
        page = next
        notice = null
        recovery = null
    }

    fun submit(email: String, password: String, code: String) = perform {
        val address = email.trim()
        if (localOnly) {
            openProfile(identities.email(address, password, page == Page.Register))
            return@perform
        }
        when (page) {
            Page.SignIn -> openSession(OceansSupabase.signIn(address, password))
            Page.Register -> {
                OceansSupabase.register(address, password)
                page = Page.Confirm
                notice = "Abre el enlace de confirmación de tu correo y luego vuelve a iniciar sesión."
            }
            Page.Confirm -> openSession(OceansSupabase.confirm(address, code))
            Page.Recover -> {
                val verifier = Pkce.randomCode(48)
                storeEncrypted(verifierFile, verifier, "$domain:recovery", required = true)
                OceansSupabase.startRecovery(address, Pkce.challengeOf(verifier))
                page = Page.AwaitRecovery
                notice = "Si la cuenta existe, recibirás un enlace. Ábrelo en este dispositivo."
            }
            Page.AwaitRecovery -> Unit
            Page.Reset -> {
                val verified = requireNotNull(recovery)
                OceansSupabase.updatePassword(verified.access, password)
                recovery = null
                openSession(verified)
            }
        }
    }

    fun startGoogle() = perform {
        if (signedIn || restoreFailed) return@perform
        if (localOnly) {
            openProfile(identities.google())
            return@perform
        }
        val verifier = Pkce.randomCode(48)
        storeEncrypted(googleVerifierFile, verifier, "$domain:google", required = true)
        val uri = OceansSupabase.googleAuthorizationUrl(Pkce.challengeOf(verifier))
        try {
            getApplication<Application>().startActivity(
                android.content.Intent(android.content.Intent.ACTION_VIEW, uri)
                    .addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK)
            )
        } catch (error: Exception) {
            withContext(Dispatchers.IO) { googleVerifierFile.delete() }
            throw error
        }
    }

    fun receiveGoogle(code: String) = perform {
        if (signedIn || restoreFailed) return@perform
        val verifier = readEncrypted(googleVerifierFile, "$domain:google")
        if (code.isBlank() || verifier == null) {
            withContext(Dispatchers.IO) { googleVerifierFile.delete() }
            notice = "No se completó el acceso con Google. Si cancelaste, puedes volver a intentarlo desde Oceans."
            return@perform
        }
        val active = try {
            OceansSupabase.exchangePkce(code, verifier)
        } finally {
            withContext(NonCancellable + Dispatchers.IO) { googleVerifierFile.delete() }
        }
        openSession(active)
    }

    fun receiveRecovery(code: String) = perform {
        if (signedIn) {
            notice = "Cierra sesión y vuelve a abrir el enlace de recuperación."
            return@perform
        }
        val verifier = readEncrypted(verifierFile, "$domain:recovery")
        if (code.isBlank() || verifier == null) {
            page = Page.Recover
            notice = "Pide un enlace nuevo desde Oceans y ábrelo en este dispositivo."
            return@perform
        }
        recovery = OceansSupabase.exchangePkce(code, verifier)
        withContext(Dispatchers.IO) { verifierFile.delete() }
        page = Page.Reset
    }

    fun resend(email: String) = perform {
        OceansSupabase.resend(email.trim())
        notice = "Revisa tu correo para encontrar el enlace nuevo."
    }

    fun restore() = perform {
        if (localOnly) {
            restoreFailed = true
            identities.restore()?.let { openProfile(it) }
            restoreFailed = false
            return@perform
        }
        val token = readEncrypted(file, domain) ?: return@perform
        restoreFailed = true
        val restored = try {
            OceansSupabase.refresh(token)
        } catch (failure: OceansSupabase.Failure) {
            if (failure.code !in setOf("refresh_token_not_found", "refresh_token_already_used", "session_not_found")) {
                throw failure
            }
            withContext(Dispatchers.IO) { file.delete() }
            restoreFailed = false
            notice = "La sesión venció. Vuelve a iniciar sesión."
            return@perform
        }
        openSession(restored)
    }

    fun reloadPass() = perform {
        val current = activeSession() ?: return@perform
        number = OceansSupabase.pass(current.access)
    }

    internal suspend fun playbackAccess(accountId: String): String? =
        activeSession(accountId)?.access

    private suspend fun activeSession(accountId: String? = null): OceansSupabase.Session? =
        sessionLock.withLock {
            val current = session ?: return@withLock null
            if (accountId != null && current.userId != accountId) return@withLock null
            if (current.expiresAt > System.currentTimeMillis() + 30_000) return@withLock current
            OceansSupabase.refresh(current.refresh).also {
                storeEncrypted(file, it.refresh, domain)
                session = it
            }
        }

    fun signOut() = perform {
        if (localOnly) identities.signOut()
        val previous = sessionLock.withLock {
            val current = session
            if (!localOnly) withContext(Dispatchers.IO) { file.delete() }
            session = null
            current
        }
        signedIn = false
        userId = null
        displayName = null
        localPhoto = null
        providerPhoto = null
        photoError = false
        restoreFailed = false
        number = null
        tasteSyncStatus = null
        librarySyncStatus = null
        linkedLibraryUser = null
        restoredLibraryPending = false
        page = Page.SignIn
        if (previous != null) {
            try {
                OceansSupabase.signOut(previous.access)
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (_: Exception) {
                notice = "Sesión cerrada en este dispositivo. No se pudo confirmar el cierre con Supabase."
            }
        }
    }

    private suspend fun openSession(active: OceansSupabase.Session) {
        storeEncrypted(file, active.refresh, domain)
        restoredLibraryPending = withContext(Dispatchers.IO) { libraryConsent.needsConfirmation() }
        linkedLibraryUser = withContext(Dispatchers.IO) {
            runCatching { libraryOwner.readFully().decodeToString() }.getOrNull()?.takeIf { it == active.userId }
        }
        session = active
        userId = active.userId
        displayName = active.displayName ?: active.email.substringBefore("@")
        loadPhoto(active.userId, active.avatarUrl)
        signedIn = true
        restoreFailed = false
        page = Page.SignIn
        number = OceansSupabase.pass(active.access)
        synchronizeTaste(active)
    }

    private suspend fun readEncrypted(file: AtomicFile, domain: String): String? = withContext(Dispatchers.IO) {
        try {
            val sealed = file.readFully().toString(Charsets.UTF_8)
            if (sealed.startsWith("enc2:")) SecretVault.open(sealed, domain) else null
        } catch (_: FileNotFoundException) {
            null
        }
    }

    private suspend fun storeEncrypted(file: AtomicFile, value: String, domain: String, required: Boolean = false) {
        withContext(Dispatchers.IO) {
            val sealed = SecretVault.seal(value, domain)
            if (!sealed.startsWith("enc2:")) {
                check(!required)
                return@withContext
            }
            val output = file.startWrite()
            try {
                output.write(sealed.toByteArray(Charsets.UTF_8))
                file.finishWrite(output)
            } catch (error: Exception) {
                file.failWrite(output)
                throw error
            }
        }
    }

    private fun perform(action: suspend () -> Unit) {
        if (busy) return
        busy = true
        notice = null
        viewModelScope.launch {
            try {
                action()
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (problem: AccountProblem) {
                notice = problem.reason
            } catch (failure: OceansSupabase.Failure) {
                notice = when {
                    failure.code == "email_not_confirmed" -> "Primero confirma tu correo."
                    failure.code == "invalid_credentials" -> "Revisa el correo y la contraseña."
                    failure.code == "bad_code_verifier" || failure.code == "flow_state_not_found" ||
                        failure.code == "flow_state_expired" -> "La solicitud de autenticación venció o no es válida. Inténtalo de nuevo desde Oceans."
                    failure.code == "otp_expired" -> "El código venció o no es válido. Pide uno nuevo."
                    failure.code == "weak_password" -> "Elige una contraseña más segura."
                    failure.status == 429 -> "Espera un momento antes de volver a intentar."
                    signedIn -> "No se pudo cargar el Pase Oceans. Puedes reintentar."
                    else -> "Supabase no pudo completar la solicitud. Inténtalo otra vez."
                }
            } catch (_: Exception) {
                notice = if (localOnly) "No se pudo acceder al perfil local. Inténtalo otra vez."
                    else "No se pudo completar la conexión. Inténtalo otra vez."
            } finally {
                busy = false
            }
        }
    }
}
