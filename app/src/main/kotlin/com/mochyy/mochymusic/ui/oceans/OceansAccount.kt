package com.mochyy.mochymusic.ui.oceans

import android.util.Patterns
import androidx.compose.foundation.layout.*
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
import com.mochyy.mochymusic.account.OceansSupabase

internal const val OceansAccountRoute = "oceans_account"
internal const val OceansWelcomeRoute = "oceans_welcome"

@Composable
internal fun OceansAccount(
    nav: NavController,
    recoveryCode: String? = null,
    firstLaunch: Boolean = false,
    onRecoveryHandled: () -> Unit = {},
) {
    if (!OceansSupabase.configured) return
    val vm: OceansAccountViewModel = viewModel()
    LaunchedEffect(recoveryCode, vm.busy) {
        if (recoveryCode != null && !vm.busy) {
            onRecoveryHandled()
            vm.receiveRecovery(recoveryCode)
        }
    }
    var email by rememberSaveable { mutableStateOf("") }
    var password by remember(vm.page) { mutableStateOf("") }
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
            Column {
                OceanCover(null, Modifier.size(64.dp))
                OceanWave(Modifier.fillMaxWidth().height(44.dp))
                Text(if (firstLaunch) "Bienvenido a Oceans" else "Cuenta Oceans", style = MaterialTheme.typography.headlineLarge)
                if (firstLaunch) Text("Inicia sesión para acceder a tu Pase Oceans o entra como invitado.")
            }
        },
    ) {
        if (vm.signedIn) {
            item {
                val number = vm.number
                if (number != null) {
                    OceanRow("Pase Oceans #${number.toString().padStart(6, '0')}", showArtwork = true)
                } else {
                    OceanRow("Pase Oceans", "Esperando el número asignado por el servidor.")
                    TextButton(onClick = vm::reloadPass, enabled = !vm.busy) { Text("Reintentar") }
                }
                if (firstLaunch) Button(onClick = { nav.navigateUp() }) { Text("Entrar a Oceans") }
                else TextButton(onClick = vm::signOut, enabled = !vm.busy) { Text("Cerrar sesión") }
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
                Column(Modifier.widthIn(max = 520.dp).fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    OceanSection(title)
                    if (withEmail) OutlinedTextField(email, { email = it }, Modifier.fillMaxWidth(), enabled = !vm.busy,
                        label = { Text("Correo electrónico") }, singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email))
                    if (withCode) OutlinedTextField(code, { code = it.filter { digit -> digit in '0'..'9' }.take(10) },
                        Modifier.fillMaxWidth(), enabled = !vm.busy, label = { Text("Código del correo (si aparece)") }, singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number))
                    if (withPassword) OutlinedTextField(password, { password = it }, Modifier.fillMaxWidth(),
                        enabled = !vm.busy, label = { Text(if (vm.page == Page.Reset) "Contraseña nueva" else "Contraseña") },
                        singleLine = true, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                        visualTransformation = PasswordVisualTransformation())
                    if (vm.page != Page.AwaitRecovery) Button(onClick = { vm.submit(email, password, code) },
                        enabled = !vm.busy && (!withEmail || validEmail) && (!withCode || code.length >= 6) &&
                            (!withPassword || password.length >= minPassword)) {
                        Text(title)
                    }
                    if (vm.page == Page.SignIn) {
                        TextButton(onClick = { vm.show(Page.Register) }, enabled = !vm.busy) { Text("Crear cuenta") }
                        TextButton(onClick = { vm.show(Page.Recover) }, enabled = !vm.busy) { Text("Olvidé la contraseña") }
                        TextButton(onClick = { vm.show(Page.Confirm) }, enabled = !vm.busy) { Text("Ya tengo un código") }
                    } else {
                        if (vm.page == Page.Confirm) {
                            TextButton(onClick = { vm.show(Page.SignIn) }, enabled = !vm.busy) { Text("Ya confirmé mi correo") }
                            TextButton(onClick = { vm.resend(email) }, enabled = !vm.busy && validEmail) { Text("Reenviar confirmación") }
                        }
                        if (vm.page == Page.AwaitRecovery) TextButton(onClick = { vm.show(Page.Recover) },
                            enabled = !vm.busy) { Text("Pedir un enlace nuevo") }
                        if (vm.page != Page.Confirm) TextButton(onClick = { vm.show(Page.SignIn) }, enabled = !vm.busy) { Text("Volver a iniciar sesión") }
                    }
                    TextButton(onClick = { nav.navigateUp() }) { Text("Seguir como invitado") }
                }
            }
        }
        if (vm.busy) item { LinearProgressIndicator(Modifier.fillMaxWidth()) }
        vm.notice?.let { message -> item { Text(message, style = MaterialTheme.typography.bodyMedium) } }
    }
}
