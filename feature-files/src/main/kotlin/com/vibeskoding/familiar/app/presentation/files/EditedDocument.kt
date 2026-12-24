package com.vibeskoding.familiar.app.presentation.files

import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.ui.text.TextRange
import com.vibeskoding.familiar.core.document.TextCodec
import com.vibeskoding.familiar.core.document.unifiedDiff
import com.vibeskoding.familiar.core.result.Outcome
import com.vibeskoding.familiar.host.files.FileError

/** Where a file really is, after every link, and on which side of the project border. */
private data class RealFile(val path: String, val inProject: Boolean)

/** How a save ended. */
internal sealed interface SaveResult {
    /** The file has the new content; [otherVersion] names the backup of what somebody else wrote meanwhile. */
    data class Saved(val otherVersion: String?) : SaveResult

    data class NoCharacter(val charset: String) : SaveResult

    data class Conflict(val difference: String) : SaveResult

    data class Refused(val problem: SaveProblem) : SaveResult

    /** The connection was cut; the file has the old or the new content, never a part of it. */
    data object Unknown : SaveResult
}

/**
 * A text that is open for editing, and the version of the file it came from. A save only replaces the version that the
 * person has seen (US-085). [reopen] reads the file again, over a new connection when the old one is gone.
 */
internal class EditedDocument(
    private var file: EditedFile,
    private var version: TextVersion,
    private val codec: TextCodec,
    private val reopen: suspend () -> Outcome<OpenedText, FileError>,
) {
    val input = TextFieldState(version.text.text, TextRange.Zero)
    val changed: Boolean get() = input.text.toString() != version.text.text
    val path: String get() = file.entry.node.path
    val inProject: Boolean get() = file.entry.inProject

    /** The digest that the file must have for a save: the version that the text is based on. */
    var expected: String = version.sha256

    /** The digest of the version in conflict; overwriting replaces this one and no later one. */
    private var other: String? = null

    /** What the last save sent; only its digest proves whether a cut save arrived. */
    private var sent: TextVersion? = null

    /** The real file that the person allowed to change; the yes counts for no other one. */
    private var accepted: RealFile? = null

    val needsConsent: Boolean get() = file.linked && accepted != RealFile(path, inProject)

    fun acceptLink() {
        accepted = RealFile(path, inProject)
    }

    suspend fun save(): SaveResult {
        val bytes = codec.encode(version.text.toFile(input.text.toString()), file.encoding)
        val next = bytes?.let(file::versionOf) ?: return SaveResult.NoCharacter(file.encoding.charset)
        sent = next
        return when (val saved = file.files.saves.save(file.entry, bytes, expected)) {
            is Outcome.Success -> taken(next, saved.value.otherVersion)

            is Outcome.Failure -> when (saved.error) {
                FileError.Changed -> compare(unchangedMeans = null)
                FileError.NotFound -> SaveResult.Refused(SaveProblem.Gone)
                FileError.NotAllowed -> SaveResult.Refused(SaveProblem.NotAllowed)
                FileError.NoSpace -> SaveResult.Refused(SaveProblem.NoSpace)
                is FileError.Host -> SaveResult.Unknown
            }
        }
    }

    /** Replaces the version of the conflict that the person has just seen. */
    suspend fun overwrite(): SaveResult {
        other?.let { expected = it }
        return save()
    }

    /** Finds out whether a save that was cut has arrived. */
    suspend fun lookAgain(): SaveResult = compare(unchangedMeans = SaveResult.Refused(SaveProblem.Cut))

    /** Writes the text to a new file beside this one and returns its name. */
    suspend fun saveBeside(): Outcome<String, SaveResult> {
        val bytes = codec.encode(version.text.toFile(input.text.toString()), file.encoding)
            ?: return Outcome.Failure(SaveResult.NoCharacter(file.encoding.charset))
        return when (val saved = file.files.saves.saveBeside(file.entry, bytes)) {
            is Outcome.Success -> saved
            is Outcome.Failure -> Outcome.Failure(SaveResult.Refused(saved.error.toSaveProblem()))
        }
    }

    /** Compares the file with what was sent; [unchangedMeans] is the answer when it is still the expected one. */
    private suspend fun compare(unchangedMeans: SaveResult?): SaveResult = when (val opened = reopen()) {
        is Outcome.Failure -> if (opened.error is FileError.Host) {
            SaveResult.Unknown
        } else {
            SaveResult.Refused(opened.error.toSaveProblem())
        }

        is Outcome.Success -> when (val now = opened.value) {
            is OpenedText.Blocked -> SaveResult.Refused(now.block.toSaveProblem())

            is OpenedText.Ready -> {
                val moved = now.file.entry.node.path != path
                file = now.file
                val arrived = sent?.takeIf { !moved && it.sha256 == now.version.sha256 }
                val same = unchangedMeans.takeIf { !moved && now.version.sha256 == expected }
                arrived?.let { taken(it, otherVersion = null) } ?: same ?: conflictWith(now.version)
            }
        }
    }

    private fun conflictWith(theirs: TextVersion): SaveResult {
        other = theirs.sha256
        val name = file.entry.node.name
        return SaveResult.Conflict(unifiedDiff(theirs.text.text, input.text.toString(), name, name))
    }

    private fun taken(next: TextVersion, otherVersion: String?): SaveResult {
        version = next
        expected = next.sha256
        return SaveResult.Saved(otherVersion?.substringAfterLast('/'))
    }
}

private fun FileError.toSaveProblem(): SaveProblem = when (this) {
    FileError.NotFound -> SaveProblem.Gone
    FileError.NotAllowed -> SaveProblem.NotAllowed
    FileError.NoSpace -> SaveProblem.NoSpace
    is FileError.Host -> SaveProblem.Cut
    FileError.Changed -> SaveProblem.Failed
}

private fun EditBlock.toSaveProblem(): SaveProblem = when (this) {
    EditBlock.NotWritable, EditBlock.OtherOwner -> SaveProblem.NotAllowed
    EditBlock.Lossy, is EditBlock.TooLarge -> SaveProblem.Failed
}
