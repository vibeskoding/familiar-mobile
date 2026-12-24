package com.vibeskoding.familiar.app.adapter.ssh

import java.io.ByteArrayOutputStream

private const val LINE_END = '\n'.code.toByte()

/**
 * Cuts a byte stream into lines and decodes each as UTF-8, so a character split between two reads stays whole. It fails
 * a line over [maxLineBytes], a technical safeguard: a computer that never ends its line would fill the phone's memory.
 * O(n) time for n bytes, O(longest line) space.
 */
internal class LineSplitter(private val maxLineBytes: Int = MAX_LINE_BYTES) {
    private val open = ByteArrayOutputStream()

    /** Whether a line passed the limit; nothing after it can be trusted to start a line. */
    var overflowed: Boolean = false
        private set

    /** The lines that [bytes] completes, without their line ends. */
    fun add(bytes: ByteArray): List<String> {
        val lines = mutableListOf<String>()
        var start = 0
        for (at in bytes.indices) {
            if (bytes[at] == LINE_END) {
                open.write(bytes, start, at - start)
                lines += take()
                start = at + 1
            }
        }
        open.write(bytes, start, bytes.size - start)
        overflowed = open.size() > maxLineBytes
        return lines
    }

    /** What came after the last line end, or `null` when nothing did. */
    fun rest(): String? = if (open.size() == 0) null else take()

    private fun take(): String = open.toString(Charsets.UTF_8).also { open.reset() }

    private companion object {
        /** Room for a transcript line with several pasted pictures in it. */
        const val MAX_LINE_BYTES = 32 * 1024 * 1024
    }
}
