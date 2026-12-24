package com.vibeskoding.familiar.app.adapter.files

import com.vibeskoding.familiar.core.files.isSecretName
import com.vibeskoding.familiar.host.files.Draft
import com.vibeskoding.familiar.host.files.DraftKey
import com.vibeskoding.familiar.host.files.DraftStore
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.withContext
import java.io.File
import java.io.IOException

/** The first lines of a draft are its base digest and its time; the text is the rest. */
private const val HEADER_LINES = 2

/** One file for each draft in [folder], a private folder of the app that no backup takes. */
internal class FileDrafts(private val folder: File, private val io: CoroutineDispatcher) : DraftStore {
    override suspend fun find(key: DraftKey): Draft? = withContext(io) {
        try {
            fileOf(key).takeIf { it.isFile }?.readText()?.let(::draftOf)
        } catch (_: IOException) {
            // What cannot be read cannot be offered; the file on the computer is untouched.
            null
        }
    }

    override suspend fun keep(key: DraftKey, draft: Draft) = withContext(io) {
        if (key.path.split('/').any(::isSecretName)) return@withContext
        folder.mkdirs()
        val file = fileOf(key)
        val aside = File(folder, file.name + ".tmp")
        try {
            aside.writeText("${draft.baseSha256}\n${draft.savedAtMillis}\n${draft.text}")
            aside.renameTo(file)
        } catch (_: IOException) {
            // A full phone keeps the older draft; the edit itself is still on the screen.
            aside.delete()
        }
        Unit
    }

    override suspend fun drop(key: DraftKey) = withContext(io) {
        fileOf(key).delete()
        Unit
    }

    /** The name tells nothing about the computer or the path. */
    private fun fileOf(key: DraftKey) = File(folder, sha256Of("${key.computerId}:${key.path}".encodeToByteArray()))

    private fun draftOf(stored: String): Draft? {
        val parts = stored.split('\n', limit = HEADER_LINES + 1)
        val savedAt = parts.getOrNull(1)?.toLongOrNull()
        return if (savedAt != null && parts.size > HEADER_LINES) Draft(parts.last(), parts.first(), savedAt) else null
    }
}
