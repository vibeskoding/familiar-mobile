package com.vibeskoding.familiar.core.digest

/** Where a row is listed: a question that waits, a decision that stands, or everything settled. */
public enum class DigestSection(public val key: String) {
    Waiting("waiting"),
    Decided("decided"),
    Earlier("earlier"),
}

/** What became of one revision of an item, derived from the transcript alone. */
public enum class DigestState(public val key: String) {
    /** A question waits, or a decision stands. */
    Open("open"),

    /** A prompt this client sent answered the question. */
    Answered("answered"),

    /** A prompt this client did not send (terminal, another client) answered the question. */
    Elsewhere("elsewhere"),

    /** An undo prompt answered the decision. */
    Undone("undone"),

    /** A decision the user marked Seen on this client. */
    Seen("seen"),

    /** A later reply carries the same key while this one was still open. */
    Superseded("superseded"),
}

/**
 * One option of a question row. [send] is what a click puts in the prompt (`{id}: {label}`), `null` when the option is
 * not clickable. [needsComposer] says that the text must go to the composer for the user to read first
 * ([com.vibeskoding.familiar.core.digest.needsComposer]); it follows the label even when [send] is `null`.
 */
public data class RowOption(
    val label: String,
    val safe: Boolean,
    val recommended: Boolean,
    val send: String?,
    val needsComposer: Boolean,
)

/** What only one kind of item has. */
public sealed interface RowBody {
    public data class Question(val options: List<RowOption>) : RowBody

    /** [undoText] is `null` for a decision that cannot be undone. */
    public data class Decision(val undoText: String?) : RowBody
}

/**
 * The row of one revision. [msg] is the id of the reply that carried it; [answer] is the text after the id, or the undo
 * prompt, of the prompt that settled it; [stale] says a click made for an older revision landed after this one replaced
 * it, so the row asks for a new look; [tag] is `text` for a decision read from a numbered list. A revision's own id is
 * client-local and not part of a row.
 */
public data class DigestRow(
    val key: String,
    val section: DigestSection,
    val state: DigestState,
    val msg: String,
    val text: String,
    val answer: String?,
    val stale: Boolean,
    val tag: String?,
    val body: RowBody,
)

/** Questions that wait, and decisions that stand and are not Seen. */
public data class DigestCounts(val waiting: Int, val decided: Int)
