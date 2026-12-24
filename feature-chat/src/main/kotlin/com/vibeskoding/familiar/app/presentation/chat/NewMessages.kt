package com.vibeskoding.familiar.app.presentation.chat

/** The offset of the line a row [key] belongs to: every key starts with it. `null` for a key that names no line. */
internal fun lineOf(key: String): Long? = key.substringBefore('/').toLongOrNull()

/** The newest line of these rows, which is how far a person at the end of the list has read. */
internal fun List<ChatRow>.newestLine(): Long? = lastOrNull()?.let { lineOf(it.key) }

/** The messages of the lines after [line], newest first; a long message counts once. O(rows after [line]). */
internal fun List<ChatRow>.messagesAfter(line: Long?): List<ChatRow.Message> {
    if (line == null) return emptyList()
    return asReversed().asSequence()
        .takeWhile { row -> lineOf(row.key)?.let { it > line } == true }
        .filterIsInstance<ChatRow.Message>()
        .filter { '/' !in it.key }
        .toList()
}

/** A session that runs but has written nothing is an empty conversation, not a missing one. */
internal fun ChatState.ofSession(isRunning: Boolean): ChatState =
    if (isRunning && this == ChatState.Failed(ChatProblem.NotFound)) ChatState.Empty else this
