package com.vibeskoding.familiar.app.adapter.update

import com.vibeskoding.familiar.core.result.Outcome
import com.vibeskoding.familiar.core.update.ReleaseFile
import com.vibeskoding.familiar.core.update.UpdateFailure
import com.vibeskoding.familiar.core.update.UpdateManifest
import com.vibeskoding.familiar.host.update.ReleaseFiles
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.runInterruptible
import java.io.File
import java.io.FileOutputStream
import java.io.IOException
import java.io.InputStream
import java.net.HttpURLConnection

private const val BUFFER_BYTES = 64 * 1024

/** What an APK file says about itself. */
data class ApkFacts(val packageName: String, val versionCode: Long, val signerSha256: Set<String>)

/** Reads an APK file without installing it; null when Android cannot read it or its signature does not hold. */
fun interface ApkInspector {
    fun inspect(apk: File): ApkFacts?
}

/** Downloads the file of a release, goes on after a cut, and checks everything before it is called finished. */
class HttpReleaseFiles(
    private val folder: ReleaseFolder,
    private val http: HttpClient,
    private val inspector: ApkInspector,
    private val io: CoroutineDispatcher,
) : ReleaseFiles {
    /** Ends a download with a known reason from inside the copy loop. */
    private class Stop(val failure: UpdateFailure) : Exception()

    override suspend fun download(manifest: UpdateManifest, onReceived: (Long) -> Unit): Outcome<Unit, UpdateFailure> =
        try {
            val file = manifest.file
            runInterruptible(io) { folder.prepareFor(file) }
            if (!runInterruptible(io) { folder.finished(file).exists() }) receive(file, onReceived)
            runInterruptible(io) { finish(manifest) }
            Outcome.Success(Unit)
        } catch (stop: Stop) {
            Outcome.Failure(stop.failure)
        } catch (_: IOException) {
            Outcome.Failure(UpdateFailure.Interrupted)
        }

    override suspend fun clear() = runInterruptible(io) { folder.clear() }

    private suspend fun receive(file: ReleaseFile, onReceived: (Long) -> Unit) {
        val here = runInterruptible(io) { resumePoint(file) }
        if (here == file.sizeBytes) return
        val headers = if (here > 0) {
            mapOf("Range" to "bytes=$here-", "If-Range" to folder.tag(file).readText())
        } else {
            emptyMap()
        }
        http.get(file.url, headers) { connection -> store(connection, file, here, onReceived) }
    }

    /** Only a part whose server tag is known can go on; anything else starts again. */
    private fun resumePoint(file: ReleaseFile): Long {
        val part = folder.part(file)
        val usable = folder.tag(file).exists() && part.length() <= file.sizeBytes
        if (!usable) part.delete()
        val here = part.length()
        if (folder.freeBytes() < file.sizeBytes - here) {
            folder.clear()
            throw Stop(UpdateFailure.NoSpace)
        }
        return here
    }

    private fun store(connection: HttpURLConnection, file: ReleaseFile, here: Long, onReceived: (Long) -> Unit) {
        val goesOn = connection.responseCode == HttpURLConnection.HTTP_PARTIAL &&
            connection.getHeaderField("Content-Range").orEmpty().startsWith("bytes $here-")
        if (!goesOn && connection.responseCode != HttpURLConnection.HTTP_OK) {
            // A server that refuses the position will refuse it again, so the next try starts from zero.
            if (connection.responseCode == HTTP_RANGE_REFUSED) folder.part(file).delete()
            throw Stop(UpdateFailure.Interrupted)
        }
        rememberTag(connection.getHeaderField("ETag"), file)
        val start = if (goesOn) here else 0
        connection.inputStream.use { input ->
            FileOutputStream(folder.part(file), goesOn).use { copy(input, it, start, file, onReceived) }
        }
        if (folder.part(file).length() < file.sizeBytes) throw Stop(UpdateFailure.Interrupted)
    }

    /** A weak tag does not promise equal bytes, so it cannot be used to go on (RFC 9110 section 13.1.5). */
    private fun rememberTag(tag: String?, file: ReleaseFile) {
        if (tag == null || tag.startsWith("W/")) folder.tag(file).delete() else folder.tag(file).writeText(tag)
    }

    private fun copy(
        input: InputStream,
        output: FileOutputStream,
        start: Long,
        file: ReleaseFile,
        onReceived: (Long) -> Unit,
    ) {
        val buffer = ByteArray(BUFFER_BYTES)
        var received = start
        var count = input.read(buffer)
        while (count >= 0) {
            received += count
            if (received > file.sizeBytes) refuse(file, UpdateFailure.WrongFile)
            write(output, buffer, count)
            onReceived(received)
            count = input.read(buffer)
        }
    }

    /** A write fails only when the phone cannot store the bytes; the part is deleted to give the room back. */
    // reason: the failure is kept as its typed reason
    @Suppress("SwallowedException")
    private fun write(output: FileOutputStream, buffer: ByteArray, count: Int) {
        try {
            output.write(buffer, 0, count)
        } catch (_: IOException) {
            folder.clear()
            throw Stop(UpdateFailure.NoSpace)
        }
    }

    /** Checks the whole file, also one that was finished before this process started. */
    private fun finish(manifest: UpdateManifest) {
        val file = manifest.file
        val finished = folder.finished(file)
        val candidate = if (finished.exists()) finished else folder.part(file)
        if (candidate.length() != file.sizeBytes || candidate.sha256() != file.sha256) {
            refuse(file, UpdateFailure.WrongFile)
        }
        val facts = inspector.inspect(candidate) ?: refuse(file, UpdateFailure.WrongFile)
        when {
            facts.signerSha256 != setOf(file.signerSha256) -> refuse(file, UpdateFailure.WrongSigner)
            facts.packageName != file.packageName -> refuse(file, UpdateFailure.WrongFile)
            facts.versionCode != manifest.versionCode -> refuse(file, UpdateFailure.WrongFile)
        }
        if (candidate != finished && !candidate.renameTo(finished)) throw Stop(UpdateFailure.NoSpace)
    }

    /** Nothing of a file that is not the right one stays on the phone. */
    private fun refuse(file: ReleaseFile, failure: UpdateFailure): Nothing {
        folder.part(file).delete()
        folder.finished(file).delete()
        throw Stop(failure)
    }
}
