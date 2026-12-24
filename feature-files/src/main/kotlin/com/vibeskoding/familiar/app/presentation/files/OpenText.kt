package com.vibeskoding.familiar.app.presentation.files

import com.vibeskoding.familiar.core.document.EditableText
import com.vibeskoding.familiar.core.document.MAX_EDIT_BYTES
import com.vibeskoding.familiar.core.files.TextEncoding
import com.vibeskoding.familiar.core.files.detectFile
import com.vibeskoding.familiar.core.result.Outcome
import com.vibeskoding.familiar.core.result.flatMap
import com.vibeskoding.familiar.core.result.map
import com.vibeskoding.familiar.host.files.FileError
import com.vibeskoding.familiar.host.files.Located
import com.vibeskoding.familiar.host.files.ProjectFiles
import com.vibeskoding.familiar.host.files.ReadableEntry
import com.vibeskoding.familiar.host.files.WriteFacts
import kotlinx.coroutines.flow.takeWhile

/** One version of a text on the computer: its content and the digest that proves it. */
internal class TextVersion(val text: EditableText, val sha256: String)

/** What opening a file for editing gave. */
internal sealed interface OpenedText {
    class Blocked(val block: EditBlock) : OpenedText

    class Ready(val file: EditedFile, val version: TextVersion) : OpenedText
}

/** A file that may be edited. [encoding] stays the same for as long as it is open. */
internal class EditedFile(
    val files: ProjectFiles,
    val entry: ReadableEntry,
    val encoding: TextEncoding,
    private val facts: WriteFacts,
    private val read: (ByteArray, TextEncoding) -> TextVersion?,
) {
    /** The version [bytes] are, or null when they cannot be edited without loss. */
    fun versionOf(bytes: ByteArray): TextVersion? = read(bytes, encoding)

    /** The save needs a yes of the person first (US-086.2). */
    val linked: Boolean get() = facts.hardLinked || !entry.inProject
}

/** Opens a file for editing, or says why it stays read-only (US-086). */
internal class TextOpener(private val tools: TextTools) {
    suspend fun open(
        files: ProjectFiles,
        path: String,
        consents: Consents,
        encoding: TextEncoding?,
    ): Outcome<OpenedText, FileError> = files.locate(path).flatMap { found ->
        when (found) {
            is Located.Readable -> openEntry(files, found.entry, encoding)

            is Located.Outside ->
                if (consents.covers(found.target)) openEntry(files, found.agreed(), encoding) else notAllowed

            Located.Refused -> notAllowed
        }
    }

    private suspend fun openEntry(
        files: ProjectFiles,
        entry: ReadableEntry,
        chosen: TextEncoding?,
    ): Outcome<OpenedText, FileError> {
        if (entry.node.size > MAX_EDIT_BYTES) return blocked(EditBlock.TooLarge(entry.node.size))
        return files.saves.facts(entry).flatMap { facts ->
            when {
                !facts.writable -> blocked(EditBlock.NotWritable)

                !facts.ownedByLogin -> blocked(EditBlock.OtherOwner)

                else -> bytesOf(files, entry).map { bytes ->
                    if (bytes.size > MAX_EDIT_BYTES) {
                        OpenedText.Blocked(EditBlock.TooLarge(bytes.size.toLong()))
                    } else {
                        val encoding = chosen ?: detectFile(entry.node.name, bytes).encoding ?: TextEncoding.Utf8
                        versionOf(bytes, encoding)
                            ?.let { OpenedText.Ready(EditedFile(files, entry, encoding, facts, ::versionOf), it) }
                            ?: OpenedText.Blocked(EditBlock.Lossy)
                    }
                }
            }
        }
    }

    private fun versionOf(bytes: ByteArray, encoding: TextEncoding): TextVersion? =
        EditableText.open(bytes, encoding, tools.codec)?.let { TextVersion(it, tools.digest(bytes)) }

    /** A file that has grown since is read a little past the limit and no further. */
    private suspend fun bytesOf(files: ProjectFiles, entry: ReadableEntry): Outcome<ByteArray, FileError> {
        var bytes = ByteArray(0)
        var problem: FileError? = null
        files.wholeOf(entry).takeWhile { bytes.size <= MAX_EDIT_BYTES }.collect { window ->
            when (window) {
                is Outcome.Success -> bytes += window.value
                is Outcome.Failure -> problem = window.error
            }
        }
        return problem?.let { Outcome.Failure(it) } ?: Outcome.Success(bytes)
    }

    private val notAllowed = Outcome.Failure(FileError.NotAllowed)

    private fun blocked(block: EditBlock): Outcome<OpenedText, FileError> = Outcome.Success(OpenedText.Blocked(block))
}
