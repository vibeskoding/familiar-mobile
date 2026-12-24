package com.vibeskoding.familiar.app.adapter.update

import com.vibeskoding.familiar.core.result.errorOrNull
import com.vibeskoding.familiar.core.result.getOrNull
import com.vibeskoding.familiar.core.update.BlockedVersion
import com.vibeskoding.familiar.core.update.ManifestError
import com.vibeskoding.familiar.core.update.ManifestReader
import com.vibeskoding.familiar.core.update.UpdateTrust
import org.junit.jupiter.api.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull

/** `update.json` in the test resources was written by `tools/release/manifest.js` with the key of the fake server. */
class SignedManifestTest {
    private val text = assertNotNull(javaClass.getResource("/update/update.json")).readText()

    private fun reader(key: String) = ManifestReader(
        UpdateTrust("", listOf(key.hexToByteArray()), emptySet(), emptyList()),
        PlatformSignatures(),
        listOf("arm64-v8a"),
    )

    @Test
    fun theAppReadsWhatTheSigningScriptWrites() {
        val manifest = assertNotNull(reader(FAKE_SERVER_KEY).read(text).getOrNull())
        assertEquals(1_800_000_000_000, manifest.issuedAtMillis)
        assertEquals("com.vibeskoding.familiar", manifest.file.packageName)
        assertEquals(listOf(BlockedVersion(1, security = true)), manifest.blocked)
        assertEquals("Baris satu\nBaris dua", manifest.notes)
    }

    @Test
    fun anotherKeyDoesNotOpenIt() {
        assertEquals(ManifestError.BadSignature, reader("11".repeat(32)).read(text).errorOrNull())
    }

    private companion object {
        /** `publicKeyHex` of `fakehost/update/server.js`. */
        const val FAKE_SERVER_KEY = "fde3817fbba0e40bf7e7e00949240a66cf68456e077d5d708ec84b1d9566dd4c"
    }
}
