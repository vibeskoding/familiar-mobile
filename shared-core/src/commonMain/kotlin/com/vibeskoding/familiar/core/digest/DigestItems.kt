package com.vibeskoding.familiar.core.digest

/**
 * One choice of a question. [safe] is false when the label holds a hidden character: it is shown but never clicked, and
 * never [recommended].
 */
public data class DigestOption(val label: String, val recommended: Boolean, val safe: Boolean)

/** An item of a digest: a question the user can answer, or a decision the agent made that the user can undo. */
public sealed interface DigestItem {
    /** `q:<id>` or `d:<n>`: one item per key in a reply. */
    public val key: String

    public val text: String
}

/**
 * A question: `id` is an identifier (`[A-Za-z0-9][A-Za-z0-9._:-]*`), [options] may be empty (a reply-only question).
 */
public data class DigestQuestion(val id: String, override val text: String, val options: List<DigestOption>) :
    DigestItem {
    override val key: String get() = "q:$id"
}

/**
 * A decision the agent made, number [n] of at least 1. [fromList] is true for one read from a numbered "Decided for
 * you"
 * list in the reply's text (never a question), false for one from a `familiar-digest` block.
 */
public data class DigestDecision(
    val n: Long,
    override val text: String,
    val undoable: Boolean,
    val choice: String? = null,
    val evidence: String? = null,
    val undoNote: String? = null,
    val fromList: Boolean = false,
) : DigestItem {
    override val key: String get() = "d:$n"
}

/** Why an item of a block was dropped; [key] is the corpus word. */
public enum class InvalidReason(public val key: String) {
    Kind("kind"),
    Id("id"),
    Text("text"),
    Multi("multi"),
    Type("type"),
    Number("n"),
    Label("label"),
    Duplicate("duplicate"),
}

/**
 * An item that was dropped: its [index] in `items` (-1 for a key two blocks of one reply share), the [field] and the
 * [reason].
 */
public data class InvalidItem(val index: Int, val field: String, val reason: InvalidReason)

/** What the text of one `familiar-digest` block is. */
public sealed interface BlockResult {
    /**
     * An object with `v` 1 and an `items` array: the items read, the ones dropped, and the count of kinds not known
     * (skipped).
     */
    public data class Items(val items: List<DigestItem>, val invalid: List<InvalidItem>, val skipped: Int) : BlockResult

    /** `v` is an integer other than 1 (a number that may exceed what a Long holds): the block is not read. */
    public data class OtherVersion(val version: Double) : BlockResult

    /** Not accepted JSON, not an object, `v` missing or not an integer, or `items` not an array: nothing is drawn. */
    public data object Unreadable : BlockResult
}
