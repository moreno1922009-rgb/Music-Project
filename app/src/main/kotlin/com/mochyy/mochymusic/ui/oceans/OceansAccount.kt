package com.mochyy.mochymusic.ui.oceans

import android.util.Patterns
import com.mochyy.mochymusic.LocalDatabase
import androidx.datastore.preferences.core.edit
import com.mochyy.mochymusic.utils.dataStore
import com.mochyy.mochymusic.constants.OfflineModeKey
import com.mochyy.mochymusic.utils.rememberPreference
import kotlinx.coroutines.launch
import androidx.compose.foundation.layout.*
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.ui.geometry.Offset
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.Alignment
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavController
import com.mochyy.mochymusic.account.OceansAccountViewModel
import com.mochyy.mochymusic.account.OceansAccountViewModel.Page


internal const val OceansAccountRoute = "oceans_account"
internal const val OceansWelcomeRoute = "oceans_welcome"

@Composable
internal fun OceansAccount(
    nav: NavController,
    recoveryCode: String? = null,
    firstLaunch: Boolean = false,
    googleCode: String? = null,
    onGoogleHandled: () -> Unit = {},
    onRecoveryHandled: () -> Unit = {},
    vm: OceansAccountViewModel = viewModel(),
) {

    val prefs = androidx.compose.ui.platform.LocalContext.current.applicationContext.dataStore
    val scope = rememberCoroutineScope()
    val database = LocalDatabase.current
    val offline by rememberPreference(OfflineModeKey, false)
    val syncUser = vm.userId
    var confirmLibrarySync by remember(syncUser, offline) { mutableStateOf(false) }
    if (confirmLibrarySync && syncUser != null && !offline) {
        AlertDialog(
            onDismissRequest = { confirmLibrarySync = false },
            title = { Text("Sincronizar mi biblioteca") },
            text = {
                val profile = vm.displayName ?: "tu cuenta"
                val source = if (vm.restoredLibraryPending) "la biblioteca del ZIP restaurado" else "tu biblioteca local"
                Text("Se combinará $source con la cuenta de $profile. Oceans sincronizará los cambios mientras uses la app. Los archivos locales se quedan en este dispositivo.")
            },
            confirmButton = {
                TextButton(onClick = {
                    confirmLibrarySync = false
                    vm.syncLibrary(database, syncUser)
                }) { Text("Sincronizar") }
            },
            dismissButton = {
                TextButton(onClick = { confirmLibrarySync = false }) { Text("Cancelar") }
            },
        )
    }
    val entryWave = remember { Animatable(1f) }
    val entryMotion = oceansNavigationMillis() > 0
    var entering by remember { mutableStateOf(false) }
    fun enter() {
        if (!firstLaunch) {
            nav.navigateUp()
            return
        }
        if (entering) return
        entering = true
        scope.launch {
            try {
                if (entryMotion) {
                    entryWave.snapTo(0f)
                    entryWave.animateTo(1f, tween(720))
                }
                prefs.edit { it[OceansWelcomeSeenKey] = true }
                nav.navigateUp()
            } finally {
                entering = false
            }
        }
    }
    androidx.activity.compose.BackHandler(enabled = firstLaunch) {}
    LaunchedEffect(recoveryCode, vm.busy) {
        if (recoveryCode != null && !vm.busy) {
            onRecoveryHandled()
            vm.receiveRecovery(recoveryCode)
        }
    }
    LaunchedEffect(googleCode, vm.busy) {
        if (googleCode != null && !vm.busy) {
            onGoogleHandled()
            vm.receiveGoogle(googleCode)
        }
    }
    var email by rememberSaveable { mutableStateOf("") }
    var password by remember(vm.page, vm.signedIn) { mutableStateOf("") }
    var repeatPassword by remember(vm.page, vm.signedIn) { mutableStateOf("") }
    var passwordVisible by remember(vm.page, vm.signedIn) { mutableStateOf(false) }
    var code by remember(vm.page) { mutableStateOf("") }
    val title = when (vm.page) {
        Page.SignIn -> "Iniciar sesión"
        Page.Register -> "Crear cuenta"
        Page.Confirm -> "Confirmar correo"
        Page.Recover -> "Recuperar cuenta"
        Page.AwaitRecovery -> "Revisa tu correo"
        Page.Reset -> "Cambiar contraseña"
    }
    OceanPage(
        "Cuenta Oceans",
        back = if (firstLaunch) null else ({ nav.navigateUp() }),
        heading = {
            Column(
                Modifier.fillMaxWidth().padding(vertical = 8.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                if (!vm.signedIn) OceansWaveMark(Modifier.size(48.dp))
                OceanWave(Modifier.widthIn(max = 320.dp).fillMaxWidth().height(28.dp))
                val firstName = vm.displayName?.trim()?.substringBefore(' ')?.takeIf { it.isNotBlank() }
                Text(when {
                    vm.signedIn && firstName != null -> "Hola, $firstName"
                    firstLaunch -> "Bienvenido a Oceans"
                    else -> "Cuenta Oceans"
                },
                    style = MaterialTheme.typography.headlineMedium, textAlign = TextAlign.Center)
                Text(if (vm.localOnly) "Perfil local de prueba" else "Tu música, a tu manera.", style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = TextAlign.Center)
            }
        },
    ) {
        if (vm.signedIn) {
            item {
                OceansPass(vm)
                if (vm.number == null && !vm.busy) {
                    TextButton(onClick = vm::reloadPass) { Text("Reintentar carga del pase") }
                }
                if (firstLaunch || vm.localOnly) {
                    Button(onClick = { enter() }, enabled = !entering,
                        modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp)) { Text("Entrar a Oceans") }
                }
                if (vm.localOnly) {
                    OceanRow("Pase de este dispositivo", "Los perfiles de prueba comparten la biblioteca local. La sincronización está desactivada.")
                } else {
                    OceanRow("Sincronización musical", if (offline) "Tus gustos se guardan en este dispositivo."
                        else vm.tasteSyncStatus ?: "Sincroniza tus artistas y géneros con la nube.")
                    TextButton(onClick = vm::syncTaste, enabled = !vm.busy && !offline) { Text("Sincronizar ahora") }
                    val user = vm.userId
                    if (user != null) {
                        val store = androidx.compose.ui.platform.LocalContext.current
                            .getSharedPreferences("oceans-history", android.content.Context.MODE_PRIVATE)
                        var include by remember(user) { mutableStateOf(store.getBoolean(user, false)) }
                        OceanToggle("Sincronizar historial", include, {
                            store.edit().putBoolean(user, it).apply()
                            include = it
                        }, "Últimas 500 escuchas en línea al sincronizar la biblioteca. Desactivar conserva la copia en la nube.")
                    }
                    OceanRow("Biblioteca de cuenta", when {
                        offline -> "Sincronización pausada por el modo sin conexión."
                        vm.restoredLibraryPending -> "La biblioteca restaurada requiere tu confirmación para volver a sincronizarse."
                        else -> vm.librarySyncStatus ?: "Combina tu biblioteca local con la de tu cuenta."
                    })
                    if (vm.restoredLibraryPending && !offline) vm.librarySyncStatus?.let { Text(it) }
                    TextButton(onClick = { confirmLibrarySync = true }, enabled = !vm.busy && !offline) {
                        Text("Sincronizar biblioteca")
                    }
                }
                if (!firstLaunch) TextButton(onClick = vm::signOut, enabled = !vm.busy) { Text("Cerrar sesión") }
            }
        } else if (vm.restoreFailed) {
            item {
                TextButton(onClick = vm::restore, enabled = !vm.busy) { Text("Recuperar sesión") }
                TextButton(onClick = vm::signOut, enabled = !vm.busy) { Text("Cerrar sesión local") }
            }
        } else {
            item {
                val withPassword = vm.page in setOf(Page.SignIn, Page.Register, Page.Reset)
                val withCode = vm.page == Page.Confirm
                val withEmail = vm.page != Page.Reset && vm.page != Page.AwaitRecovery
                val minPassword = if (vm.page == Page.SignIn) 1 else 8
                val validEmail = Patterns.EMAIL_ADDRESS.matcher(email.trim()).matches()
                val fieldShape = RoundedCornerShape(16.dp)
                val buttonShape = RoundedCornerShape(50)
                Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                    Surface(
                        modifier = Modifier.widthIn(max = 440.dp).fillMaxWidth(),
                        shape = RoundedCornerShape(24.dp),
                        color = MaterialTheme.colorScheme.surfaceContainerLowest,
                        border = BorderStroke(1.dp, OceanCyan.copy(alpha = 0.18f)),
                    ) {
                        Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Text(title, style = MaterialTheme.typography.titleLarge, color = OceanCyan)
                            if (vm.localOnly) Text("Google simula el perfil Marina. Crea tu perfil con un correo de prueba y una clave de 8 caracteres o más.", style = MaterialTheme.typography.bodyMedium)
                            else if (vm.page == Page.SignIn) Text(
                                "Accede a tu cuenta y a tu Pase Oceans.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            if (vm.page == Page.SignIn) {
                                OutlinedButton(
                                    onClick = vm::startGoogle, enabled = !vm.busy,
                                    modifier = Modifier.fillMaxWidth().heightIn(min = 50.dp), shape = buttonShape,
                                    border = BorderStroke(1.dp, OceanCyan.copy(alpha = 0.45f)),
                                ) {
                                    Text("G", style = MaterialTheme.typography.titleLarge, color = OceanCyan)
                                    Spacer(Modifier.width(10.dp))
                                    Text("Continuar con Google", color = MaterialTheme.colorScheme.onSurface)
                                }
                                Text("o usa el correo", modifier = Modifier.align(Alignment.CenterHorizontally),
                                    style = MaterialTheme.typography.labelMedium)
                            }
                            if (withEmail) OutlinedTextField(email, { email = it }, Modifier.fillMaxWidth(),
                                enabled = !vm.busy, label = { Text("Correo electrónico") }, singleLine = true,
                                shape = fieldShape, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email))
                            if (withCode) OutlinedTextField(code, { code = it.filter { digit -> digit in '0'..'9' }.take(10) },
                                Modifier.fillMaxWidth(), enabled = !vm.busy, label = { Text("Código del correo (si aparece)") },
                                singleLine = true, shape = fieldShape,
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number))
                            if (withPassword) OutlinedTextField(password, { password = it }, Modifier.fillMaxWidth(),
                                enabled = !vm.busy, label = { Text(if (vm.page == Page.Reset) "Contraseña nueva" else "Contraseña") },
                                singleLine = true, shape = fieldShape,
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                                visualTransformation = if (passwordVisible) VisualTransformation.None else PasswordVisualTransformation(),
                                trailingIcon = {
                                    TextButton(onClick = { passwordVisible = !passwordVisible }, enabled = !vm.busy) {
                                        Text(if (passwordVisible) "Ocultar" else "Ver", style = MaterialTheme.typography.labelMedium)
                                    }
                                })
                            if (vm.page == Page.Reset) {
                                val mismatch = repeatPassword.isNotEmpty() && password != repeatPassword
                                OutlinedTextField(repeatPassword, { repeatPassword = it }, Modifier.fillMaxWidth(),
                                    enabled = !vm.busy, label = { Text("Repite la contraseña nueva") },
                                    singleLine = true, shape = fieldShape, isError = mismatch,
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                                    visualTransformation = if (passwordVisible) VisualTransformation.None else PasswordVisualTransformation())
                                if (mismatch) Text("Las contraseñas no coinciden.", color = MaterialTheme.colorScheme.error)
                            }
                            if (!vm.localOnly && vm.page == Page.SignIn) {
                                TextButton(onClick = { vm.show(Page.Recover) }, enabled = !vm.busy,
                                    modifier = Modifier.align(Alignment.End)) { Text("Olvidé mi contraseña") }
                            }
                            if (vm.busy) OceanLoading(1)
                            vm.notice?.let { Text(it, color = MaterialTheme.colorScheme.error) }
                            if (vm.page != Page.AwaitRecovery) Button(
                                onClick = { passwordVisible = false; vm.submit(email, password, code) },
                                modifier = Modifier.fillMaxWidth().heightIn(min = 50.dp),
                                shape = buttonShape,
                                colors = ButtonDefaults.buttonColors(containerColor = OceanCyan, contentColor = OceanNavy),
                                enabled = !vm.busy && (!withEmail || validEmail) && (!withCode || code.length >= 6) &&
                                    (!withPassword || password.length >= minPassword) &&
                                    (vm.page != Page.Reset || repeatPassword == password),
                            ) { Text(title, style = MaterialTheme.typography.titleSmall) }
                            if (vm.page == Page.SignIn) {
                                HorizontalDivider(color = OceanCyan.copy(alpha = 0.15f))
                                Text("¿No tienes una cuenta?", modifier = Modifier.align(Alignment.CenterHorizontally),
                                    style = MaterialTheme.typography.bodyMedium)
                                OutlinedButton(onClick = { vm.show(Page.Register) }, enabled = !vm.busy,
                                    modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp), shape = buttonShape,
                                    border = BorderStroke(1.dp, OceanCyan.copy(alpha = 0.45f))) { Text("Crear cuenta") }
                                if (!vm.localOnly) TextButton(onClick = { vm.show(Page.Confirm) }, enabled = !vm.busy,
                                    modifier = Modifier.align(Alignment.CenterHorizontally)) { Text("Ya tengo un código") }
                            } else {
                                if (vm.page == Page.Confirm) {
                                    TextButton(onClick = { vm.show(Page.SignIn) }, enabled = !vm.busy) { Text("Ya confirmé mi correo") }
                                    TextButton(onClick = { vm.resend(email) }, enabled = !vm.busy && validEmail) { Text("Reenviar confirmación") }
                                }
                                if (vm.page == Page.AwaitRecovery) Text(
                                    "Abre el enlace más reciente en este teléfono. Si no llega, revisa la carpeta de correo no deseado.")
                                if (vm.page == Page.AwaitRecovery || vm.page == Page.Reset) TextButton(onClick = { vm.show(Page.Recover) },
                                    enabled = !vm.busy) { Text("Pedir un enlace nuevo") }
                                if (vm.page != Page.Confirm) TextButton(onClick = { vm.show(Page.SignIn) },
                                    enabled = !vm.busy) { Text("Volver a iniciar sesión") }
                            }
                        }
                    }
                }
                Box(Modifier.fillMaxWidth().padding(top = 8.dp), contentAlignment = Alignment.Center) {
                    TextButton(onClick = { enter() }, enabled = !vm.busy) { Text("Seguir como invitado") }
                }
            }
        }
        if (vm.busy && (vm.signedIn || vm.restoreFailed)) item { OceanLoading(1) }
        if (vm.signedIn || vm.restoreFailed) vm.notice?.let { message -> item { Text(message, style = MaterialTheme.typography.bodyMedium) } }
    }
    if (entering && entryMotion) {
        OceansWaterRings({ entryWave.value }, Offset(.52f, .79f), Modifier.fillMaxSize())
    }

}
