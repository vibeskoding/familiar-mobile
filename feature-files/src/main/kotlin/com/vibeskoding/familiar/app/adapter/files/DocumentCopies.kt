package com.vibeskoding.familiar.app.adapter.files

import android.content.ContentResolver
import android.net.Uri
import android.provider.DocumentsContract
import androidx.core.net.toUri
import com.vibeskoding.familiar.core.result.Outcome
import com.vibeskoding.familiar.host.files.CopyError
import com.vibeskoding.familiar.host.files.FileError
import com.vibeskoding.familiar.host.files.PhoneCopies
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.withContext
import java.io.IOException
import java.io.OutputStream

/** Truncates what the place holds. */
private const val WRITE_MODE = "wt"

/** Writes to documents that the picker of the system created. */
internal class DocumentCopies(private val resolver: ContentResolver, private val io: CoroutineDispatcher) :
    PhoneCopies {
    override suspend fun write(place: String, bytes: Flow<Outcome<ByteArray, FileError>>): Outcome<Unit, CopyError> =
        withContext(io) {
            val document = place.toUri()
            var whole = false
            try {
                fill(document, bytes).also { whole = it is Outcome.Success }
            } finally {
                if (!whole) withContext(NonCancellable) { remove(document) }
            }
        }

    private suspend fun fill(document: Uri, bytes: Flow<Outcome<ByteArray, FileError>>): Outcome<Unit, CopyError> =
        try {
            resolver.openOutputStream(document, WRITE_MODE)?.use { it.writeAll(bytes) }
                ?: Outcome.Failure(CopyError.Unwritten)
        } catch (_: IOException) {
            Outcome.Failure(CopyError.Unwritten)
        } catch (_: SecurityException) {
            // The person took the place away from the app.
            Outcome.Failure(CopyError.Unwritten)
        }

    private suspend fun OutputStream.writeAll(bytes: Flow<Outcome<ByteArray, FileError>>): Outcome<Unit, CopyError> {
        var problem: FileError? = null
        bytes.collect { window ->
            when (window) {
                is Outcome.Success -> write(window.value)
                is Outcome.Failure -> problem = window.error
            }
        }
        return problem?.let { Outcome.Failure(CopyError.Unread(it)) } ?: Outcome.Success(Unit)
    }

    /** A place that cannot delete keeps an empty or partial file; the screen says that the copy failed. */
    private fun remove(document: Uri) {
        try {
            DocumentsContract.deleteDocument(resolver, document)
        } catch (_: IOException) {
            // It is gone already.
        } catch (_: SecurityException) {
            // The place is no longer open to the app.
        } catch (_: UnsupportedOperationException) {
            // The provider of this place never deletes.
        }
    }
}
