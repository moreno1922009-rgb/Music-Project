package com.mochyy.mochymusic.account

import java.security.MessageDigest
import java.util.UUID
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.PBEKeySpec

internal data class OceansIdentity(val id: String, val name: String, val pass: Long) {
    init {
        require(id.isNotBlank() && name.isNotBlank() && pass > 0)
    }
}

internal interface OceansIdentityProvider {
    suspend fun restore(): OceansIdentity?
    suspend fun email(address: String, password: String, register: Boolean): OceansIdentity
    suspend fun google(): OceansIdentity
    suspend fun signOut()
}

internal class AccountProblem(val reason: String) : Exception(reason)

internal object DemoCredentials {
    fun hash(password: String, salt: String): ByteArray {
        val spec = PBEKeySpec(password.toCharArray(), salt.toByteArray(), 120_000, 256)
        return try {
            SecretKeyFactory.getInstance("PBKDF2WithHmacSHA1").generateSecret(spec).encoded
        } finally {
            spec.clearPassword()
        }
    }

    fun verify(password: String, salt: String, expected: ByteArray) =
        MessageDigest.isEqual(hash(password, salt), expected)

    fun identifier(address: String): String =
        UUID.nameUUIDFromBytes(address.trim().lowercase().toByteArray()).toString()
}
