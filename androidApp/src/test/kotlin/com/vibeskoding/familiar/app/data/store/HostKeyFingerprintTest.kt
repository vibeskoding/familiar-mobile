package com.vibeskoding.familiar.app.data.store

import com.vibeskoding.familiar.app.data.store.support.Fixtures
import com.vibeskoding.familiar.app.data.store.support.TestStore
import java.util.Base64
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotEquals

/** The fingerprint is computed, and equals what `ssh-keygen -lf` printed for two real public keys (US-004.2). */
class HostKeyFingerprintTest {
    private val ed25519 = "AAAAC3NzaC1lZDI1NTE5AAAAICYRb7Kk6ZZiG/HRQZ6Tt84KS53GsnyEj10ZNGXHrmrW"
    private val ecdsa =
        "AAAAE2VjZHNhLXNoYTItbmlzdHAyNTYAAAAIbmlzdHAyNTYAAABBBE0QdLzvNHmNcrgW3//BzewpMVXma0o+k5XmwB2XEg3a" +
            "CdXWLj5obBq6Xt/PMnkTwWhJA9qaXOq8UYYbuGqNvwk="

    private fun blob(base64: String): ByteArray = Base64.getDecoder().decode(base64)

    @Test
    fun matchesSshKeygenForAnEd25519Key() {
        assertEquals("SHA256:MT++6ZT94S953RlT0KEeMuP38d+xVDgFyFZtpXpOGhA", HostKeyFingerprint.of(blob(ed25519)))
    }

    @Test
    fun matchesSshKeygenForAnEcdsaKey() {
        assertEquals("SHA256:eqC6RdTi6GnWpOBGm0RUp0bEyyfmiM/38c/knz3cKEM", HostKeyFingerprint.of(blob(ecdsa)))
    }

    @Test
    fun aKeyWithOneChangedByteHasAnotherFingerprint() {
        val changed = blob(ed25519).also { it[it.size - 1] = (it[it.size - 1] + 1).toByte() }
        assertNotEquals(HostKeyFingerprint.of(blob(ed25519)), HostKeyFingerprint.of(changed))
    }

    @Test
    fun isFiftyCharactersWithoutPaddingEvenForAnEmptyBlob() {
        assertEquals(50, HostKeyFingerprint.of(ByteArray(0)).length)
        assertEquals(50, HostKeyFingerprint.of(blob(ecdsa)).length)
    }

    @Test
    fun aPinnedKeyReadsBackToTheFingerprintOfItsBlob() {
        TestStore.inMemory().use { store ->
            val computer = Fixtures.computer(store.database)
            store.database.computerQueries.pinHostKey(computer, "ssh-ed25519", blob(ed25519), pinnedAtMs = 1)
            val pinned = requireNotNull(store.database.computerQueries.pinnedHostKey(computer).executeAsOneOrNull())
            assertEquals("SHA256:MT++6ZT94S953RlT0KEeMuP38d+xVDgFyFZtpXpOGhA", HostKeyFingerprint.of(pinned.public_key))
        }
    }
}
