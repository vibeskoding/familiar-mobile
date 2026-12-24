package com.vibeskoding.familiar.app

import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import kotlinx.coroutines.cancel
import org.bouncycastle.jce.provider.BouncyCastleProvider
import org.junit.After
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import java.security.Provider
import java.security.Security
import kotlin.test.assertIs

private const val STAND_IN_VERSION = 1.0

/** The cut-down provider that Android ships under the name of the full one. */
private class PlatformProvider : Provider(BouncyCastleProvider.PROVIDER_NAME, STAND_IN_VERSION, "cut down")

/** What has to be true before the first connection or request of the process. */
@RunWith(AndroidJUnit4::class)
@Config(sdk = [36], application = FamiliarApplication::class)
class ProcessStartTest {
    private val app: FamiliarApplication get() = ApplicationProvider.getApplicationContext()

    @After
    fun stop() = app.graph.platform.scope.cancel()

    /**
     * For a moment the swap leaves no provider "BC", and TLS that is set up then fails: the app ended when the first
     * computer was saved, because the first connection and the first look for an update start together (2026-12-25).
     * Robolectric brings a full provider of its own, so the test puts the one of a phone back first.
     */
    @Test
    fun theFullCryptoProviderIsThereBeforeAnythingElseStarts() {
        Security.removeProvider(BouncyCastleProvider.PROVIDER_NAME)
        Security.addProvider(PlatformProvider())
        app.onCreate()
        assertIs<BouncyCastleProvider>(Security.getProvider(BouncyCastleProvider.PROVIDER_NAME))
    }
}
