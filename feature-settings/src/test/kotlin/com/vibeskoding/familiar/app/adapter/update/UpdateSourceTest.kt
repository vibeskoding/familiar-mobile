package com.vibeskoding.familiar.app.adapter.update

import android.content.Context
import android.provider.Settings
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

@RunWith(AndroidJUnit4::class)
@Config(sdk = [36])
class UpdateSourceTest {
    private val context = ApplicationProvider.getApplicationContext<Context>()
    private val published = publishedReleases("com.vibeskoding.familiar")

    /** `publicKeyHex` of `fakehost/update/server.js`: everybody can sign with it. */
    private val fakeServerKey = buildSource(context).trust.manifestKeys.single().toHexString()

    @Test
    fun publishedReleasesComeOnlyFromOurRepositoryOverHttps() {
        val addresses = published.manifests.values.flatten() + published.trust.filePrefixes
        assertTrue(addresses.all { it.startsWith("https://github.com/vibeskoding/familiar-mobile/releases/") })
        assertTrue(published.trust.filePrefixes.all { it.endsWith("/") })
    }

    @Test
    fun aPublishedAppNeverTrustsTheKeyOfTheFakeServer() {
        assertFalse(fakeServerKey in published.trust.manifestKeys.map { it.toHexString() })
    }

    @Test
    fun withoutAKeyOrASignerThereAreNoUpdates() {
        val hasTrust = published.trust.manifestKeys.isNotEmpty() && published.trust.signerPins.isNotEmpty()
        assertEquals(hasTrust, published.isOn)
    }

    @Test
    fun thePermissionPageIsTheOneOfThisApp() {
        val page = PhoneForUpdates(context).permissionPage()
        assertEquals(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES, page.action)
        assertEquals("package:${context.packageName}", page.data.toString())
    }
}
