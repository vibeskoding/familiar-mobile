package com.vibeskoding.familiar.app.data.chat

import com.vibeskoding.familiar.core.transcript.ConversationEntry
import com.vibeskoding.familiar.core.transcript.TranscriptItem
import com.vibeskoding.familiar.host.transcript.LiveConversation

/** Every text of this conversation that a person can see and copy from the chat. Lazy, so nothing is held twice. */
internal fun LiveConversation.Open.texts(): Sequence<String> =
    entries.asSequence().flatMap { it.texts() } + results.values.asSequence().map { it.text }

private fun ConversationEntry.texts(): Sequence<String> = when (this) {
    is ConversationEntry.Large -> emptySequence()

    is ConversationEntry.Summary -> sequenceOf(text)

    is ConversationEntry.Said ->
        sequenceOf(textOf(item), body).filterNotNull() + steps.asSequence().flatMap { it.input }.map { it.value }
}

/** The text an item carries itself; that of the others is the body of their line. */
private fun textOf(item: TranscriptItem): String? = when (item) {
    is TranscriptItem.Prompt -> item.text

    is TranscriptItem.Reply -> item.text

    is TranscriptItem.Failure -> item.text

    is TranscriptItem.Thinking, is TranscriptItem.ToolCall, is TranscriptItem.Notice, is TranscriptItem.Shell,
    is TranscriptItem.Compaction, is TranscriptItem.Interrupted, is TranscriptItem.Unsupported,
    -> null
}
