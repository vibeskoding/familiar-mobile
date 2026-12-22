package com.vibeskoding.familiar.adapter.cli

private const val INPUT_OPEN = "<bash-input>"
private const val INPUT_CLOSE = "</bash-input>"
private const val STDOUT_OPEN = "<bash-stdout>"
private const val STDOUT_CLOSE = "</bash-stdout>"
private const val STDERR_OPEN = "<bash-stderr>"
private const val STDERR_CLOSE = "</bash-stderr>"
private const val STREAM_SEPARATOR = STDOUT_CLOSE + STDERR_OPEN

private val OUTPUT_TAGS = listOf(STDOUT_OPEN, STDOUT_CLOSE, STDERR_OPEN, STDERR_CLOSE)
private val INPUT_TAGS = listOf(INPUT_OPEN, INPUT_CLOSE)

/**
 * Longest content classified, in UTF-16 code units: the same policy as the agent list ([MAX_AGENTS_OUTPUT_CHARS]). A
 * longer string is answered as plain text and never scanned. The corpus does not state it (FORMAT.md, "Runner policy").
 */
public const val MAX_SHELL_RECORD_CHARS: Int = 1024 * 1024

/** A transcript user record written by the CLI's `!` shell mode. */
public sealed interface ShellRecord {
    /** The text between the tags, exactly: the CLI strips only the `!` the user typed, so a space after it is kept. */
    public data class Input(val command: String) : ShellRecord

    /** The result of the command; both streams are always in the record, and an empty one is `""`. */
    public data class Output(val stdout: String, val stderr: String) : ShellRecord
}

/**
 * Classifies the text content of a user record: [ShellRecord.Input] for `<bash-input> cmd</bash-input>`,
 * [ShellRecord.Output] for `<bash-stdout>out</bash-stdout><bash-stderr>err</bash-stderr>`, or `null` for plain user
 * text. Content that is not a string is plain text too (the caller decides), and so is anything above
 * [MAX_SHELL_RECORD_CHARS].
 *
 * Only a string that is exactly one record counts: text before or after the tags, a missing, repeated or nested tag,
 * another order and another case are `null`. Text is kept verbatim (escapes, bidi controls, entities, spaces);
 * nothing is trimmed or decoded. Contract and cases: `conformance/FORMAT.md`, "Shell records".
 *
 * Time O(n) for n = content length: a constant number of prefix, suffix, search and substring passes, each tag at most
 * 14 characters. Space O(n) for the two substrings returned.
 */
public fun shellRecord(content: String): ShellRecord? =
    if (content.length > MAX_SHELL_RECORD_CHARS) null else inputOf(content) ?: outputOf(content)

private fun inputOf(content: String): ShellRecord.Input? = between(content, INPUT_OPEN, INPUT_CLOSE)
    ?.takeUnless { holdsAny(it, INPUT_TAGS) }
    ?.let(ShellRecord::Input)

private fun outputOf(content: String): ShellRecord.Output? {
    val streams = between(content, STDOUT_OPEN, STDERR_CLOSE) ?: return null
    val split = streams.indexOf(STREAM_SEPARATOR)
    val output = streams.takeIf { split >= 0 }
        ?.let { ShellRecord.Output(it.substring(0, split), it.substring(split + STREAM_SEPARATOR.length)) }
    return output?.takeUnless { holdsAny(it.stdout, OUTPUT_TAGS) || holdsAny(it.stderr, OUTPUT_TAGS) }
}

/** The text between [open] at the start and [close] at the end of [content], or `null` when both are not there. */
private fun between(content: String, open: String, close: String): String? =
    if (content.length >= open.length + close.length && content.startsWith(open) && content.endsWith(close)) {
        content.substring(open.length, content.length - close.length)
    } else {
        null
    }

private fun holdsAny(text: String, tags: List<String>): Boolean = tags.any { it in text }
