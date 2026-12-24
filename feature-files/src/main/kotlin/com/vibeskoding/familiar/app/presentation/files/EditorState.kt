package com.vibeskoding.familiar.app.presentation.files

import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.runtime.Immutable
import com.vibeskoding.familiar.core.files.FolderProblem

/** Why a file stays read-only (US-086.1). */
sealed interface EditBlock {
    data class TooLarge(val size: Long) : EditBlock

    /** Saving would change bytes that the person did not touch. */
    data object Lossy : EditBlock

    data object NotWritable : EditBlock

    data object OtherOwner : EditBlock
}

/** Where the editor stands with its file. */
sealed interface EditorPhase {
    data object Loading : EditorPhase

    data class Problem(val problem: FolderProblem) : EditorPhase

    data class Blocked(val block: EditBlock) : EditorPhase

    /** The text is open; [field] holds it with its undo history. */
    data class Ready(val field: TextFieldState) : EditorPhase
}

/** What only the person can decide. */
sealed interface EditorQuestion {
    /** The app was closed with changes that were not saved. */
    data class Restore(val savedAtMillis: Long) : EditorQuestion

    /** Leaving would lose the changes. */
    data object Leave : EditorQuestion

    /** The file is outside the project, or its content has another name too (US-086.2). */
    data class SaveLinked(val target: String, val outside: Boolean) : EditorQuestion

    /** Somebody else changed the file; [difference] leads from their version to the person's. */
    data class Conflict(val difference: String) : EditorQuestion
}

/** What happened to the last save. */
sealed interface EditorNotice {
    data object Saved : EditorNotice

    data class SavedBeside(val name: String) : EditorNotice

    /** Somebody wrote the file while it was saved; their version is in the file [name] beside it. */
    data class OtherVersionKept(val name: String) : EditorNotice

    /** The encoding of the file has no place for a character of the text. */
    data class NoCharacter(val charset: String) : EditorNotice

    data class NotSaved(val problem: SaveProblem) : EditorNotice

    /** The connection was cut during the save; the app looks at the file as soon as it is back. */
    data object Unknown : EditorNotice
}

/** Why nothing was written; the file on the computer is as it was. */
enum class SaveProblem { Gone, NotAllowed, NoSpace, Cut, Failed }

/** Everything the editor shows. */
@Immutable
data class EditorState(
    val phase: EditorPhase = EditorPhase.Loading,
    val changed: Boolean = false,
    val saving: Boolean = false,
    val question: EditorQuestion? = null,
    val notice: EditorNotice? = null,
    /** A session works in this project and may change the file (US-085.6). */
    val agentWorks: Boolean = false,
    /** The editor is done and the screen closes. */
    val closed: Boolean = false,
)

/** What the person did in the editor, apart from typing. */
sealed interface EditorEvent {
    data object Retry : EditorEvent

    data object Save : EditorEvent

    /** Back, or a choice that leads away. */
    data object Leave : EditorEvent

    data object SaveAndLeave : EditorEvent

    data object Discard : EditorEvent

    /** Close the question or the notice and go on editing. */
    data object Dismiss : EditorEvent

    data object RestoreDraft : EditorEvent

    data object DropDraft : EditorEvent

    /** Save although the file is linked. */
    data object SaveLinked : EditorEvent

    data object Overwrite : EditorEvent

    /** Take the version of the computer and lose the changes. */
    data object Reload : EditorEvent

    data object SaveBeside : EditorEvent
}
