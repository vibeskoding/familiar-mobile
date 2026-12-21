package com.vibeskoding.familiar.adapter.cli.conformance

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/**
 * Proof that the manifest check fails on a corpus that was changed: each test reads the real corpus through a host that
 * alters one thing, with the real SHA-256. Nothing is written to disk.
 */
class CorpusTamperTest {
    private val real = DirectoryHost.fromProject()

    /** The real corpus, with [change] applied to the bytes of one file and [hide] hidden and [extra] added. */
    private inner class TamperedHost(
        private val change: Map<String, (ByteArray) -> ByteArray> = emptyMap(),
        private val hide: Set<String> = emptySet(),
        private val extra: Map<String, ByteArray> = emptyMap(),
    ) : CorpusHost {
        override fun listFiles(directory: String): List<String> =
            (real.listFiles(directory) + extra.keys.filter { it.startsWith("$directory/") })
                .filter { it !in hide }
                .sorted()

        override fun readBytes(path: String): ByteArray? {
            val original = if (path in hide) null else extra[path] ?: real.readBytes(path)
            return original?.let { change[path]?.invoke(it) ?: it }
        }

        override fun sha256Hex(bytes: ByteArray): String = real.sha256Hex(bytes)
    }

    private fun realBytes(path: String): ByteArray = requireNotNull(real.readBytes(path)) { "$path is missing" }

    private fun flipFirstByte(bytes: ByteArray): ByteArray = bytes.copyOf().also {
        it[0] =
            (it[0].toInt() xor 1).toByte()
    }

    private fun appendSpace(bytes: ByteArray): ByteArray = bytes + ' '.code.toByte()

    @Test
    fun theRealCorpusPassesThroughTheWrapper() {
        assertTrue(TamperedHost().verifyManifest().ok)
    }

    @Test
    fun aTamperedFixtureFails() {
        val report = TamperedHost(change = mapOf("fixtures/agents/rows-8.json" to ::appendSpace)).verifyManifest()
        assertEquals(listOf("fixtures/agents/rows-8.json"), report.changed)
        assertFalse(report.ok)
    }

    @Test
    fun aTamperedCaseFileFails() {
        val report = TamperedHost(change = mapOf("cases/stateOf.json" to ::flipFirstByte)).verifyManifest()
        assertEquals(listOf("cases/stateOf.json"), report.changed)
        assertFalse(report.ok)
    }

    @Test
    fun aRemovedFixtureFails() {
        val report = TamperedHost(hide = setOf("fixtures/agents/rows-8.json")).verifyManifest()
        assertEquals(listOf("fixtures/agents/rows-8.json"), report.missing)
        assertFalse(report.ok)
    }

    @Test
    fun anAddedFileFails() {
        val report = TamperedHost(extra = mapOf("cases/added.json" to "{}".encodeToByteArray())).verifyManifest()
        assertEquals(listOf("cases/added.json"), report.unlisted)
        assertFalse(report.ok)
    }

    @Test
    fun aManifestEditedToMatchATamperedFileStillFailsTheCorpusDigest() {
        val manifest = realBytes("MANIFEST.json").decodeToString()
        val file = "cases/renameArgs.json"
        val tamperedHash = real.sha256Hex(appendSpace(realBytes(file)))
        val realHash = real.sha256Hex(realBytes(file))
        val forged = manifest.replace(realHash, tamperedHash).encodeToByteArray()
        val report = TamperedHost(change = mapOf(file to ::appendSpace, "MANIFEST.json" to { forged })).verifyManifest()
        assertTrue(report.changed.isEmpty())
        assertFalse(report.digestOk)
        assertFalse(report.ok)
    }
}
