package com.vibeskoding.familiar.app.adapter.files

import com.vibeskoding.familiar.core.files.isSecretName
import com.vibeskoding.familiar.host.files.Draft
import com.vibeskoding.familiar.host.files.DraftKey
import com.vibeskoding.familiar.host.files.DraftStore
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.io.File
import java.io.IOException

/** The first lines of a draft are its base digest and its time; the text is the rest. */
private const val HEADER_LINES = 2

private const val UNFINISHED = ".tmp"

/**
 * One file for each draft in [folder]`/<computer>/`, a private folder of the app that no backup takes. One instance
 * serves the whole app, so that a clean-up and a write never meet.
 */
internal class FileDrafts(private val folder: File, private val io: CoroutineDispatcher) : DraftStore {
    private val oneAtATime = Mutex()

    /** The computers of the phone; null until they are known. An editor may outlive the computer of its file. */
    private var computers: Set<Long>? = null

    override suspend fun find(key: DraftKey): Draft? = alone {
        try {
            fileOf(key).takeIf { it.isFile }?.readText()?.let(::draftOf)
        } catch (_: IOException) {
            // What cannot be read cannot be offered; the file on the computer is untouched.
            null
        }
    }

    override suspend fun keep(key: DraftKey, draft: Draft) = alone {
        val secret = key.path.split('/').any(::isSecretName)
        val removed = computers?.contains(key.computerId) == false
        if (!secret && !removed) write(fileOf(key), draft)
    }

    override suspend fun drop(key: DraftKey) = alone {
        fileOf(key).delete()
        Unit
    }

    override suspend fun dropAll(computerId: Long) = alone {
        computers = computers?.minus(computerId)
        folderOf(computerId).deleteRecursively()
        Unit
    }

    override suspend fun keepOnly(computerIds: Set<Long>) = alone {
        computers = computerIds
        val names = computerIds.map(Long::toString)
        val (known, unknown) = folder.listFiles().orEmpty().partition { it.name in names }
        unknown.forEach { it.deleteRecursively() }
        known.flatMap { it.listFiles().orEmpty().toList() }
            .filter { it.name.endsWith(UNFINISHED) }
            .forEach(File::delete)
    }

    private suspend fun <T> alone(work: () -> T): T = withContext(io) { oneAtATime.withLock { work() } }

    private fun write(file: File, draft: Draft) {
        file.parentFile?.mkdirs()
        val aside = File(file.path + UNFINISHED)
        try {
            aside.writeText("${draft.baseSha256}\n${draft.savedAtMillis}\n${draft.text}")
            aside.renameTo(file)
        } catch (_: IOException) {
            // A full phone keeps the older draft; the edit itself is still on the screen.
            aside.delete()
        }
    }

    private fun folderOf(computerId: Long) = File(folder, computerId.toString())

    /** The name tells nothing about the path. */
    private fun fileOf(key: DraftKey) = File(folderOf(key.computerId), sha256Of(key.path.encodeToByteArray()))

    private fun draftOf(stored: String): Draft? {
        val parts = stored.split('\n', limit = HEADER_LINES + 1)
        val savedAt = parts.getOrNull(1)?.toLongOrNull()
        return if (savedAt != null && parts.size > HEADER_LINES) Draft(parts.last(), parts.first(), savedAt) else null
    }
}
