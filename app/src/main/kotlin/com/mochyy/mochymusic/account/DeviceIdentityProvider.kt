package com.mochyy.mochymusic.account

import android.content.Context
import android.util.Base64
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext
import java.util.UUID

/** A separate, non-exported store. Demo identities never mint backend access tokens. */
private val Context.demoStore by androidx.datastore.preferences.preferencesDataStore(
    name = "oceans-demo-identity",
)
internal class DeviceIdentityProvider(context: Context) : OceansIdentityProvider {
    private val store = context.applicationContext.demoStore
    private val current = stringPreferencesKey("active")
    private val lastPass = longPreferencesKey("last-pass")

    private fun read(prefs: Preferences, key: String): OceansIdentity = OceansIdentity(
        checkNotNull(prefs[stringPreferencesKey("id-$key")]),
        checkNotNull(prefs[stringPreferencesKey("name-$key")]),
        checkNotNull(prefs[longPreferencesKey("pass-$key")]),
    )

    override suspend fun restore(): OceansIdentity? =
        store.data.first().let { prefs -> prefs[current]?.let { read(prefs, it) } }

    override suspend fun google() = open("google-demo", "Marina", null, false)

    override suspend fun email(address: String, password: String, register: Boolean): OceansIdentity {
        if (address.isBlank() || password.isBlank()) throw AccountProblem("Completa el correo y la contraseña.")
        if (register && password.length < 8) throw AccountProblem("Usa al menos ocho caracteres.")
        return open(DemoCredentials.identifier(address), address.trim().substringBefore('@'), password, register)
    }

    private suspend fun open(key: String, name: String, password: String?, register: Boolean): OceansIdentity =
        withContext(Dispatchers.Default) {
            val idKey = stringPreferencesKey("id-$key")
            val hashKey = stringPreferencesKey("hash-$key")
            val prefs = store.edit { state ->
                val id = state[idKey]
                if (id != null && register) throw AccountProblem("Este perfil ya existe. Inicia sesión.")
                if (id == null) {
                    if (!register && password != null) throw AccountProblem("Crea primero un perfil de prueba en este dispositivo.")
                    val uuid = UUID.randomUUID().toString()
                    val number = (state[lastPass] ?: 100000L) + 1
                    state[idKey] = uuid
                    state[stringPreferencesKey("name-$key")] = name.take(40)
                    state[lastPass] = number
                    state[longPreferencesKey("pass-$key")] = number
                    if (password != null) {
                        state[hashKey] = Base64.encodeToString(DemoCredentials.hash(password, uuid), Base64.NO_WRAP)
                    }
                } else if (password != null) {
                    val expected = Base64.decode(checkNotNull(state[hashKey]), Base64.NO_WRAP)
                    if (!DemoCredentials.verify(password, id, expected)) throw AccountProblem("Contraseña incorrecta. Vuelve a intentarlo.")
                }
                state[current] = key
            }
            read(prefs, key)
        }

    override suspend fun signOut() {
        store.edit { it.remove(current) }
    }
}
