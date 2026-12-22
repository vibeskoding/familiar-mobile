package com.vibeskoding.familiar.adapter.cli

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class ShellRecordTest {
    private fun input(command: String) = ShellRecord.Input(command)

    private fun output(stdout: String, stderr: String) = ShellRecord.Output(stdout, stderr)

    @Test
    fun readsTheTwoRecordsOfTheRealShape() {
        assertEquals(input(" echo famspike"), shellRecord("<bash-input> echo famspike</bash-input>"))
        assertEquals(
            output("famspike", ""),
            shellRecord("<bash-stdout>famspike</bash-stdout><bash-stderr></bash-stderr>"),
        )
    }

    @Test
    fun theCommandIsTheExactTextBetweenTheTags() {
        assertEquals(input("echo nospace"), shellRecord("<bash-input>echo nospace</bash-input>"))
        assertEquals(input("  echo two"), shellRecord("<bash-input>  echo two</bash-input>"))
        assertEquals(input("\tls "), shellRecord("<bash-input>\tls </bash-input>"))
        assertEquals(input(""), shellRecord("<bash-input></bash-input>"))
        assertEquals(input(" "), shellRecord("<bash-input> </bash-input>"))
    }

    @Test
    fun keepsTheOutputStreamsVerbatim() {
        val spaced = shellRecord("<bash-stdout> a\n</bash-stdout><bash-stderr>\n e</bash-stderr>")
        assertEquals(output(" a\n", "\n e"), spaced)
        val markup = shellRecord("<bash-stdout>a < b &lt;</bash-stdout><bash-stderr><x></bash-stderr>")
        assertEquals(output("a < b &lt;", "<x>"), markup)
    }

    @Test
    fun anythingThatIsNotExactlyOneRecordIsPlainText() {
        val plain = listOf(
            "", "hello", "x <bash-input> a</bash-input>", "<bash-input> a</bash-input> x",
            "<bash-input> a</bash-input>\n",
            "<bash-input> a", " a</bash-input>", "<bash-input>", "<bash-input> <bash-input>a</bash-input></bash-input>",
            "<bash-input> a</bash-input><bash-input> b</bash-input>", "<BASH-INPUT> a</BASH-INPUT>",
            "<bash-stdout>a</bash-stdout>", "<bash-stderr>e</bash-stderr>",
            "<bash-stderr>e</bash-stderr><bash-stdout>o</bash-stdout>",
            "<bash-stdout>a</bash-stdout><bash-stdout>b</bash-stdout><bash-stderr></bash-stderr>",
            "<bash-stdout>a</bash-stdout><bash-stderr>x</bash-stderr><bash-stderr>y</bash-stderr>",
            "<bash-stdout>a</bash-stdout> <bash-stderr></bash-stderr>",
            "<bash-stdout>a</bash-stdout><bash-stderr></bash-stderr>\n",
            "<bash-stdout>a</bash-stdout><bash-stderr>",
            "<bash-stdout></bash-stderr></bash-stdout><bash-stderr></bash-stderr>",
        )
        for (text in plain) assertNull(shellRecord(text), text)
    }

    @Test
    fun theSizeCapIsExact() {
        val filler = "x".repeat(MAX_SHELL_RECORD_CHARS - "<bash-input></bash-input>".length)
        val atCap = "<bash-input>$filler</bash-input>"
        assertEquals(MAX_SHELL_RECORD_CHARS, atCap.length)
        assertEquals(input(filler), shellRecord(atCap))
        assertNull(shellRecord("<bash-input>${filler}y</bash-input>"))
    }

    @Test
    fun aLargeContentThatIsNotARecordIsPlainText() {
        val almost = "<bash-stdout>" + "<".repeat(MAX_SHELL_RECORD_CHARS / 2) + "</bash-stdout>"
        assertNull(shellRecord(almost))
    }
}
