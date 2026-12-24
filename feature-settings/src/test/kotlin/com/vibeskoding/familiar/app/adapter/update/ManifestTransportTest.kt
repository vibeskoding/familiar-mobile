package com.vibeskoding.familiar.app.adapter.update

import com.vibeskoding.familiar.core.update.MAX_MANIFEST_CHARS
import com.vibeskoding.familiar.host.update.ManifestAnswer
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.Test
import java.security.KeyPairGenerator
import java.security.Signature
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

private const val TAG = "\"one\""
private const val RAW_KEY_BYTES = 32

class ManifestTransportTest {
    private val server = UpdateTestServer()
    private val source = HttpManifestSource(HttpClient("Familiar/1", server.io))

    @AfterEach
    fun stop() = server.close()

    @Test
    fun aNewTextComesWithItsTag() = runTest {
        server.answer = { it.serve("text".encodeToByteArray(), TAG) }
        assertEquals(ManifestAnswer.Body("text", TAG), source.fetch(server.url, null))
        assertFalse("if-none-match" in server.requests.single())
    }

    @Test
    fun aKnownTextIsNotSentAgain() = runTest {
        server.answer = { it.sendResponseHeaders(UpdateTestServer.NOT_MODIFIED, -1) }
        assertEquals(ManifestAnswer.NotModified, source.fetch(server.url, TAG))
        assertEquals(TAG, server.requests.single()["if-none-match"])
    }

    @Test
    fun everyErrorIsUnavailable() = runTest {
        listOf(403, 404, 429, 500, 503).forEach { status ->
            server.answer = { it.sendResponseHeaders(status, -1) }
            assertEquals(ManifestAnswer.Unavailable, source.fetch(server.url, null), "$status")
        }
        server.close()
        assertEquals(ManifestAnswer.Unavailable, source.fetch(server.url, null))
    }

    @Test
    fun theLongestTextIsReadAndOneByteMoreIsNot() = runTest {
        server.answer = { it.serve(ByteArray(MAX_MANIFEST_CHARS) { ' '.code.toByte() }, null) }
        assertEquals(ManifestAnswer.Body(" ".repeat(MAX_MANIFEST_CHARS), null), source.fetch(server.url, null))
        server.answer = { it.serve(ByteArray(MAX_MANIFEST_CHARS + 1), null) }
        assertEquals(ManifestAnswer.Unavailable, source.fetch(server.url, null))
    }

    @Test
    fun onlyTheRightKeyMessageAndSignatureFit() {
        val pair = KeyPairGenerator.getInstance("Ed25519").generateKeyPair()
        val key = pair.public.encoded.takeLast(RAW_KEY_BYTES).toByteArray()
        val message = "message".encodeToByteArray()
        val signature = with(Signature.getInstance("Ed25519")) {
            initSign(pair.private)
            update(message)
            sign()
        }
        val check = PlatformSignatures()
        assertTrue(check.isValid(key, message, signature))
        assertFalse(check.isValid(key, message + 0, signature))
        assertFalse(check.isValid(key, message, signature.copyOf().also { it[0] = (it[0] + 1).toByte() }))
        assertFalse(check.isValid(ByteArray(RAW_KEY_BYTES) { 1 }, message, signature))
        assertFalse(check.isValid(key.copyOf(RAW_KEY_BYTES - 1), message, signature))
        assertFalse(check.isValid(key, message, ByteArray(0)))
    }
}
