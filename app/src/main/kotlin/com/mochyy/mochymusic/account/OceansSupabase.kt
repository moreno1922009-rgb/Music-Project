package com.mochyy.mochymusic.account

import com.mochyy.mochymusic.BuildConfig
import io.ktor.client.HttpClient
import io.ktor.client.engine.okhttp.OkHttp
import io.ktor.client.plugins.HttpTimeout
import io.ktor.client.request.header
import io.ktor.client.request.request
import io.ktor.client.request.setBody
import io.ktor.client.statement.bodyAsText
import io.ktor.http.ContentType
import io.ktor.http.HttpMethod
import io.ktor.http.content.TextContent
import kotlinx.serialization.json.*

internal object OceansSupabase {
    val configured = BuildConfig.OCEANS_SUPABASE_URL.isNotEmpty()
    val project = BuildConfig.OCEANS_SUPABASE_URL
    private val client by lazy {
        HttpClient(OkHttp) {
            followRedirects = false
            install(HttpTimeout) {
                connectTimeoutMillis = 10_000
                requestTimeoutMillis = 20_000
                socketTimeoutMillis = 20_000
            }
        }
    }

    class Failure(val status: Int, val code: String?) : Exception()
    class Session(val access: String, val refresh: String, val email: String, val expiresAt: Long,
        val userId: String, val displayName: String?, val avatarUrl: String?)

    suspend fun register(email: String, password: String) {
        send("/auth/v1/signup", "email" to email, "password" to password)
    }

    suspend fun signIn(email: String, password: String): Session =
        send("/auth/v1/token?grant_type=password", "email" to email, "password" to password).session()

    suspend fun confirm(email: String, code: String): Session = verify(email, code, "signup")

    suspend fun resend(email: String) {
        send("/auth/v1/resend", "type" to "signup", "email" to email)
    }

    suspend fun startRecovery(email: String, challenge: String) {
        val redirect = android.net.Uri.encode("${BuildConfig.APPLICATION_ID}://auth/recovery")
        send("/auth/v1/recover?redirect_to=$redirect", "email" to email,
            "code_challenge" to challenge, "code_challenge_method" to "s256")
    }

    fun googleAuthorizationUrl(challenge: String): android.net.Uri =
        android.net.Uri.parse("$project/auth/v1/authorize").buildUpon()
            .appendQueryParameter("provider", "google")
            .appendQueryParameter("redirect_to", "${BuildConfig.APPLICATION_ID}://auth/callback")
            .appendQueryParameter("code_challenge", challenge)
            .appendQueryParameter("code_challenge_method", "s256")
            .build()

    suspend fun exchangePkce(code: String, verifier: String): Session =
        send("/auth/v1/token?grant_type=pkce", "auth_code" to code, "code_verifier" to verifier).session()

    suspend fun updatePassword(access: String, password: String) {
        send("/auth/v1/user", "password" to password, access = access, method = HttpMethod.Put)
    }

    suspend fun refresh(refresh: String): Session =
        send("/auth/v1/token?grant_type=refresh_token", "refresh_token" to refresh).session()

    suspend fun signOut(access: String) {
        send("/auth/v1/logout?scope=local", access = access)
    }

    suspend fun pass(access: String): Long =
        send("/rest/v1/rpc/oceans_my_pass", access = access).jsonPrimitive.long

    suspend fun readTaste(access: String): JsonElement =
        send("/rest/v1/rpc/oceans_read_taste", access = access)

    suspend fun saveTaste(access: String, artists: String, genres: String) {
        send("/rest/v1/rpc/oceans_save_taste", "artist_json" to artists, "genre_json" to genres, access = access)
    }

    suspend fun readLibrary(access: String): JsonObject =
        send("/rest/v1/rpc/oceans_read_library", access = access).jsonObject

    suspend fun saveLibrary(access: String, revision: Long, library: JsonObject): Boolean {
        val body = buildJsonObject {
            put("expected_revision", revision)
            put("library_json", library)
        }
        val response = sendJson("/rest/v1/rpc/oceans_save_library", body, access).jsonObject
        return when (response.getValue("status").jsonPrimitive.content) {
            "saved" -> true
            "conflict" -> false
            else -> error("Unexpected library response")
        }
    }

    suspend fun together(access: String, op: String, args: JsonObject) =
        sendJson("/rest/v1/rpc/oceans_together", buildJsonObject {
            put("op", op)
            put("args", args)
        }, access).jsonObject

    suspend fun connect(access: String, payload: JsonObject) =
        sendJson("/rest/v1/rpc/oceans_connect", payload, access)

    suspend fun playbackRpc(operation: String, access: String, payload: JsonObject): JsonElement =
        sendJson("/rest/v1/rpc/oceans_playback_$operation", payload, access)

    private suspend fun verify(email: String, code: String, type: String): Session =
        send("/auth/v1/verify", "email" to email, "token" to code, "type" to type).session()

    private fun JsonElement.session(): Session {
        val data = jsonObject
        val user = data.getValue("user").jsonObject
        val metadata = user["user_metadata"] as? JsonObject
        fun field(key: String) = (metadata?.get(key) as? JsonPrimitive)?.contentOrNull
        return Session(
            data.getValue("access_token").jsonPrimitive.content,
            data.getValue("refresh_token").jsonPrimitive.content,
            user.getValue("email").jsonPrimitive.content,
            System.currentTimeMillis() + data.getValue("expires_in").jsonPrimitive.long * 1000,
            user.getValue("id").jsonPrimitive.content,
            field("full_name") ?: field("name"),
            (field("avatar_url") ?: field("picture"))?.takeIf { it.startsWith("https://") },
        )
    }

    private suspend fun send(
        path: String,
        vararg fields: Pair<String, String>,
        access: String? = null,
        method: HttpMethod = HttpMethod.Post,
    ): JsonElement = sendJson(
        path,
        buildJsonObject { fields.forEach { (key, value) -> put(key, value) } },
        access,
        method,
    )

    private suspend fun sendJson(
        path: String,
        body: JsonObject,
        access: String?,
        method: HttpMethod = HttpMethod.Post,
    ): JsonElement {
        check(configured)
        val response = client.request(project + path) {
            this.method = method
            header("apikey", BuildConfig.OCEANS_SUPABASE_PUBLISHABLE_KEY)
            if (access != null) header("Authorization", "Bearer $access")
            setBody(TextContent(body.toString(), ContentType.Application.Json))
        }
        val raw = response.bodyAsText()
        if (response.status.value !in 200..299) {
            val code = runCatching {
                val error = Json.parseToJsonElement(raw).jsonObject
                (error["error_code"] ?: error["code"])?.jsonPrimitive?.contentOrNull
            }.getOrNull()
            throw Failure(response.status.value, code)
        }
        return if (raw.isBlank()) JsonNull else Json.parseToJsonElement(raw)
    }
}
