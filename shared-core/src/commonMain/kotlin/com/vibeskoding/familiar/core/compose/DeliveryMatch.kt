package com.vibeskoding.familiar.core.compose

import com.vibeskoding.familiar.core.transcript.NoticeVariant
import com.vibeskoding.familiar.core.transcript.ShellStream
import com.vibeskoding.familiar.core.transcript.TranscriptItem

private val imageToken = Regex("""\[Image #\d+]""")
private val blanks = Regex("""\s+""")
private const val COMMAND_LEAD = "/"

/**
 * Which messages of [waiting] the new transcript [item] shows (US-194.4). One record may join several messages, in
 * sending order. Only a message that may have been typed is matched, and only by its own words: a prompt somebody else
 * typed marks nothing, because a wrong match would hide a lost message. O(length of the record + waiting messages).
 *
 * A message that was typed once and waits again counts too, because sending it twice is worse than trusting the refusal
 * less; but only its words can say so. A record without words is left to the messages whose fate is open.
 */
internal fun deliveredBy(item: TranscriptItem, waiting: List<OutgoingPrompt>): List<OutgoingPrompt> {
    val typed = waiting.filter(OutgoingPrompt::isFateOpen)
    return when (item) {
        is TranscriptItem.Prompt -> if (wordsOf(item.text).isEmpty()) {
            filesOnlyBy(item, typed)
        } else {
            shownBy(item, waiting.filter { it.kind == PromptKind.Message && it.wasTyped })
        }

        is TranscriptItem.Notice -> when (item.variant) {
            NoticeVariant.Command -> firstOf(typed) {
                it.kind == PromptKind.Message && it.text.startsWith(COMMAND_LEAD)
            }

            NoticeVariant.Task, NoticeVariant.Output -> emptyList()
        }

        is TranscriptItem.Shell -> when (item.stream) {
            ShellStream.Input -> firstOf(typed) { it.kind == PromptKind.Shell }
            ShellStream.Output -> emptyList()
        }

        is TranscriptItem.Reply, is TranscriptItem.Thinking, is TranscriptItem.ToolCall, is TranscriptItem.Compaction,
        is TranscriptItem.Unsupported, is TranscriptItem.Interrupted, is TranscriptItem.Failure,
        -> emptyList()
    }
}

/** True while nobody knows whether the message arrived. */
private val OutgoingPrompt.isFateOpen: Boolean get() = inFlight || notSent == NotSentReason.Unconfirmed

private val OutgoingPrompt.wasTyped: Boolean get() = isFateOpen || typedAtMillis != null

private inline fun firstOf(all: List<OutgoingPrompt>, test: (OutgoingPrompt) -> Boolean): List<OutgoingPrompt> =
    listOfNotNull(all.firstOrNull(test))

private fun filesOnlyBy(prompt: TranscriptItem.Prompt, typed: List<OutgoingPrompt>): List<OutgoingPrompt> {
    val hasFiles = prompt.images > 0 || prompt.files.isNotEmpty()
    return firstOf(typed) { hasFiles && it.kind == PromptKind.Message && wordsOf(it.text).isEmpty() }
}

private fun shownBy(prompt: TranscriptItem.Prompt, typed: List<OutgoingPrompt>): List<OutgoingPrompt> {
    val shown = wordsOf(prompt.text)
    val same = firstOf(typed) { wordsOf(it.text) == shown || wordsOf(it.typedText) == shown }
    return same.ifEmpty { joinedIn(prompt.text, typed) }
}

/** The messages whose lines stand in [text] one after the other. The cursor only moves on, so each line counts once. */
private fun joinedIn(text: String, typed: List<OutgoingPrompt>): List<OutgoingPrompt> {
    val lines = "\n" + linesOf(text) + "\n"
    var from = 0
    return typed.filter { message ->
        val part = linesOf(message.text)
        val at = if (part.isEmpty()) -1 else lines.indexOf("\n$part\n", from)
        if (at >= 0) from = at + part.length + 1
        at >= 0
    }
}

private fun wordsOf(text: String): String = text.replace(imageToken, "").replace(blanks, " ").trim()

private fun linesOf(text: String): String =
    text.lineSequence().map(::wordsOf).filter(String::isNotEmpty).joinToString("\n")
