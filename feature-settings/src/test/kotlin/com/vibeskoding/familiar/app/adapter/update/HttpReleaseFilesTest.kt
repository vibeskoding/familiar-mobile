package com.vibeskoding.familiar.app.adapter.update

import com.sun.net.httpserver.HttpExchange
import com.vibeskoding.familiar.core.result.Outcome
import com.vibeskoding.familiar.core.result.errorOrNull
import com.vibeskoding.familiar.core.update.ReleaseChannel
import com.vibeskoding.familiar.core.update.ReleaseFile
import com.vibeskoding.familiar.core.update.UpdateFailure
import com.vibeskoding.familiar.core.update.UpdateManifest
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir
import java.io.File
import java.security.MessageDigest
import kotlin.random.Random
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

private const val PACKAGE = "com.vibeskoding.familiar"
private const val VERSION = 11L
private const val TAG = "\"one\""

class HttpReleaseFilesTest {
    @TempDir
    lateinit var directory: File

    private val server = UpdateTestServer()
    private val bytes = Random(seed = 1).nextBytes(300_000)
    private val signer = "cd".repeat(32)
    private var facts: ApkFacts? = ApkFacts(PACKAGE, VERSION, setOf(signer))
    private val received = mutableListOf<Long>()
    private var free = Long.MAX_VALUE

    @AfterEach
    fun stop() = server.close()

    private val folder get() = ReleaseFolder(File(directory, "updates")) { free }

    private fun files() = HttpReleaseFiles(folder, HttpClient("Familiar/1", server.io), { facts }, server.io)

    private fun manifest(content: ByteArray = bytes): UpdateManifest {
        val hash = MessageDigest.getInstance("SHA-256").digest(content).toHexString()
        return UpdateManifest(
            channel = ReleaseChannel.Stable,
            versionCode = VERSION,
            versionName = "1.1.0",
            minSdk = 33,
            file = ReleaseFile(server.url, content.size.toLong(), hash, signer, PACKAGE),
            issuedAtMillis = 0,
            validUntilMillis = 1,
            halt = false,
            blocked = emptyList(),
            notesUrl = "https://example.com",
            notes = "",
        )
    }

    private suspend fun download(answer: (HttpExchange) -> Unit): Outcome<Unit, UpdateFailure> {
        server.answer = answer
        return files().download(manifest()) { received += it }
    }

    private suspend fun assertFinished(answer: (HttpExchange) -> Unit) {
        assertEquals(Outcome.Success(Unit), download(answer))
        assertContentEquals(bytes, folder.finished(manifest().file).readBytes())
    }

    @Test
    fun aWholeFileIsDownloadedAndCounted() = runTest {
        assertFinished { it.serve(bytes, TAG) }
        assertEquals(bytes.size.toLong(), received.last())
        assertEquals(received.sorted(), received)
        assertEquals("Familiar/1", server.requests.single()["user-agent"])
    }

    @Test
    fun aCutDownloadGoesOnWhereItStopped() = runTest {
        assertEquals(UpdateFailure.Interrupted, download { it.serve(bytes, TAG, bytes.size / 2) }.errorOrNull())
        assertFinished { it.serve(bytes, TAG) }
        assertEquals("bytes=${bytes.size / 2}-", server.requests.last()["range"])
        assertEquals(TAG, server.requests.last()["if-range"])
    }

    @Test
    fun aFileThatChangedOnTheServerStartsAgain() = runTest {
        val old = Random(seed = 2).nextBytes(bytes.size)
        download { it.serve(old, "\"old\"", old.size / 2) }
        assertFinished { it.serve(bytes, TAG) }
    }

    @Test
    fun aPartWithoutAStrongTagStartsAgain() = runTest {
        listOf(null, "W/\"one\"").forEach { tag ->
            download { it.serve(bytes, tag, bytes.size / 2) }
            files().download(manifest()) { }
            assertNull(server.requests.last()["range"], "$tag")
        }
    }

    @Test
    fun aFinishedFileIsNotDownloadedAgainButCheckedAgain() = runTest {
        assertFinished { it.serve(bytes, TAG) }
        assertFinished { error("no request expected") }
        assertEquals(1, server.requests.size)

        folder.finished(manifest().file).appendBytes(byteArrayOf(0))
        assertEquals(UpdateFailure.WrongFile, download { it.serve(bytes, TAG) }.errorOrNull())
        assertFalse(folder.finished(manifest().file).exists())
    }

    @Test
    fun anotherFileIsRefusedAndDeleted() = runTest {
        val sameSize = bytes.copyOf().also { it[0] = (it[0] + 1).toByte() }
        assertEquals(UpdateFailure.WrongFile, download { it.serve(sameSize, TAG) }.errorOrNull())
        assertEquals(UpdateFailure.WrongFile, download { it.serve(bytes + 0, TAG) }.errorOrNull())
        assertFalse(folder.part(manifest().file).exists())
    }

    @Test
    fun whatTheFileSaysAboutItselfMustFitTheManifest() = runTest {
        val good = ApkFacts(PACKAGE, VERSION, setOf(signer))
        val wrong = mapOf(
            null to UpdateFailure.WrongFile,
            good.copy(signerSha256 = setOf("ef".repeat(32))) to UpdateFailure.WrongSigner,
            good.copy(signerSha256 = setOf(signer, "ef".repeat(32))) to UpdateFailure.WrongSigner,
            good.copy(packageName = "$PACKAGE.beta") to UpdateFailure.WrongFile,
            good.copy(versionCode = VERSION - 1) to UpdateFailure.WrongFile,
        )
        wrong.forEach { (says, failure) ->
            facts = says
            assertEquals(failure, download { it.serve(bytes, TAG) }.errorOrNull(), "$says")
            assertFalse(folder.finished(manifest().file).exists(), "$says")
        }
    }

    @Test
    fun aServerErrorKeepsThePart() = runTest {
        download { it.serve(bytes, TAG, bytes.size / 2) }
        listOf(403, 404, 500, 503).forEach { status ->
            assertEquals(UpdateFailure.Interrupted, download { it.sendResponseHeaders(status, -1) }.errorOrNull())
        }
        assertEquals(bytes.size / 2L, folder.part(manifest().file).length())
    }

    @Test
    fun aRefusedPositionStartsAgainNextTime() = runTest {
        download { it.serve(bytes, TAG, bytes.size / 2) }
        download { it.sendResponseHeaders(HTTP_RANGE_REFUSED, -1) }
        assertFinished { it.serve(bytes, TAG) }
        assertNull(server.requests.last()["range"])
    }

    @Test
    fun anUpdateThatCannotFitIsNotStarted() = runTest {
        free = bytes.size - 1L
        assertEquals(UpdateFailure.NoSpace, download { it.serve(bytes, TAG) }.errorOrNull())
        assertEquals(emptyList(), server.requests)
        free = bytes.size.toLong()
        assertFinished { it.serve(bytes, TAG) }
    }

    @Test
    fun aResumedDownloadNeedsRoomOnlyForTheRest() = runTest {
        download { it.serve(bytes, TAG, bytes.size / 2) }
        free = bytes.size / 2L
        assertFinished { it.serve(bytes, TAG) }
    }

    @Test
    fun theFilesOfAnotherReleaseAreDeleted() = runTest {
        folder.prepareFor(manifest().file)
        val other = File(directory, "updates/${"0".repeat(64)}.apk").apply { writeText("old") }
        assertFinished { it.serve(bytes, TAG) }
        assertFalse(other.exists())
        files().clear()
        assertTrue(File(directory, "updates").listFiles().isNullOrEmpty())
    }
}
