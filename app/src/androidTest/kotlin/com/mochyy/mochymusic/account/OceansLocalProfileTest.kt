package com.mochyy.mochymusic.account

import android.content.Context
import androidx.test.platform.app.InstrumentationRegistry
import java.util.UUID
import kotlinx.coroutines.runBlocking
import org.junit.Assume.assumeTrue
import org.junit.Test

class OceansLocalProfileTest {
    @Test fun localSessionAndPass() {
        // Creates two test profiles. This test only runs on a disposable emulator.
        assumeTrue(InstrumentationRegistry.getArguments().getString("disposable") == "yes")
        verifyDeviceProfiles(InstrumentationRegistry.getInstrumentation().targetContext)
    }
}

internal fun verifyDeviceProfiles(context: Context) = runBlocking {
    val provider = DeviceIdentityProvider(context)
    check(provider.restore() == null)
    val email = "test-${UUID.randomUUID()}@example.org"
    val password = UUID.randomUUID().toString()
    try {
        val google = provider.google()
        check(DeviceIdentityProvider(context).restore() == google)
        provider.signOut()
        check(provider.restore() == null)
        val profile = provider.email(email, password, register = true)
        check(profile.pass != google.pass && profile.id != google.id)
        provider.signOut()
        check(runCatching { provider.email(email, password, register = true) }.exceptionOrNull() is AccountProblem)
        check(runCatching { provider.email(email, "wrong-key", register = false) }.exceptionOrNull() is AccountProblem)
        check(provider.restore() == null)
        check(provider.email(email.uppercase(), password, register = false) == profile)
        check(DeviceIdentityProvider(context).restore() == profile)
        provider.signOut()
        check(provider.google() == google)
    } finally {
        provider.signOut()
    }
    check(DeviceIdentityProvider(context).restore() == null)
}
