package com.vibeskoding.familiar.adapter.cli.driver

import com.vibeskoding.familiar.core.terminal.ScreenEmulator
import com.vibeskoding.familiar.core.terminal.TerminalScreen
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull

private const val SHOWN_COLUMNS = 60
private const val SHOWN_ROWS = 30
private const val ESC = "\u001B"
private const val WHITE = "255;255;255"
private const val GREY = "168;168;168"
private const val CORAL = "215;119;87"
private const val YELLOW = "255;193;7"

/**
 * The reply read from a screen of the CLI: what is returned, and every case that must return nothing instead of what
 * the CLI draws around it. The screens are written as the layout seen on 2.1.348, the cases those of familiar-vscode.
 */
class ReplyScreenTest {
    private fun colored(rgb: String, text: String) = "$ESC[38;2;${rgb}m$text$ESC[39m"

    private fun said(text: String, rgb: String = WHITE) = "${colored(rgb, "●")} $text"

    private fun more(text: String) = if (text.isEmpty()) "" else "  $text"

    private fun prompt(text: String) = "$ESC[48;2;50;50;50m${colored(GREY, "❯")} $text$ESC[49m"

    private fun tool(text: String) = "  ${colored(GREY, "⎿  $text")}"

    private fun quiet(text: String) = "  ${colored(GREY, text)}"

    private fun box(columns: Int) = listOf("─".repeat(columns), "❯ ", "─".repeat(columns), "  model │ footer")

    /** A conversation: [rows] above the status row and the message box. */
    private fun conversation(
        vararg rows: String,
        working: String? = colored(CORAL, "✻ Thinking… (3s · ↓ 9 tokens)"),
        columns: Int = SHOWN_COLUMNS,
    ): List<String> = rows.toList() + "" + listOfNotNull(working) + "" + box(columns)

    private fun screen(lines: List<String>, columns: Int = SHOWN_COLUMNS): TerminalScreen {
        val emulator = ScreenEmulator(columns, SHOWN_ROWS)
        emulator.feed(("$ESC[?1049h" + lines.joinToString("\r\n")).encodeToByteArray())
        return emulator.screen()
    }

    private fun textOf(lines: List<String>, previous: List<String>? = null): String? =
        replyOn(screen(lines), previous)?.text?.joinToString("\n")

    @Test
    fun theLatestBlockIsReturnedWithoutItsMarkerAndIndent() {
        val lines = conversation(
            prompt("Ask"),
            "",
            said("First line."),
            "",
            more("Second paragraph."),
            more("- a"),
            more("    code()"),
        )
        val text = """
            First line.

            Second paragraph.
            - a
                code()
        """
        assertEquals(text.trimIndent(), textOf(lines))
    }

    @Test
    fun anOlderBlockTheStatusRowAndTheBoxAreNotPartOfIt() {
        val lines = conversation(said("Old reply."), "", quiet("Ran 1 shell command"), "", said("New reply."))
        assertEquals("New reply.", textOf(lines))
    }

    @Test
    fun unicodeWideCharactersAndColouredWordsStay() {
        val lines = conversation(said("Café 漢字 ${colored("80;120;255", "let")} x 👍"))
        assertEquals("Café 漢字 let x 👍", textOf(lines))
    }

    @Test
    fun aWrappedParagraphIsJoinedAndAListOrAShortLineIsNot() {
        val lines = conversation(
            said("alpha beta gamma delta epsilon zeta eta theta iota"),
            more("kappalambdamu nu"),
            more("- item one two three four five six seven eight"),
            more("- next"),
            more("short"),
            more("line"),
        )
        val text = """
            alpha beta gamma delta epsilon zeta eta theta iota kappalambdamu nu
            - item one two three four five six seven eight
            - next
            short
            line
        """
        assertEquals(text.trimIndent(), textOf(lines))
    }

    @Test
    fun aToolRowIsCutWithItsHeaderAndTheCollapsedToolLineIsNeverText() {
        val withRow = conversation(said("I will look."), "", more("Running 1 shell command…"), tool("$ seq 1 3"))
        assertEquals("I will look.", textOf(withRow))
        assertEquals("I will look.", textOf(conversation(said("I will look."), "", more("Running 1 shell command…"))))
        assertEquals("I will look.", textOf(conversation(said("I will look."), "", quiet("Ran 2 shell commands"))))
        assertNull(textOf(conversation(said("Running 1 shell command…", GREY), tool("$ ls"))))
    }

    @Test
    fun aMarkerInAnotherColourOrAToolCallReturnsNothing() {
        assertNull(textOf(conversation(said("API Error: 529", "255;80;80"))))
        assertNull(textOf(conversation(said("Old reply."), "", said("Bash(ls -la)", "78;186;101"))))
        assertNull(textOf(conversation(said("Bash(ls -la)"))), "a tool call header in the text colour")
        assertEquals("Light theme.", textOf(conversation(said("Light theme.", "0;0;0"))))
    }

    @Test
    fun aDialogReturnsNothing() {
        val inPlaceOfTheBox =
            listOf("", said("Reply."), "", " Do you want to proceed?", " ❯ 1. Yes", "   2. No", "", " Esc to cancel")
        assertNull(textOf(inPlaceOfTheBox))
        assertNull(textOf(conversation(said("Do you want to proceed?"), more("❯ 1. Yes"))))
    }

    @Test
    fun onlyWhatFollowsTheLatestMessageCounts() {
        assertNull(textOf(conversation(said("Previous answer."), "", prompt("Next question"))))
    }

    @Test
    fun aStatusRowANoticeAndAWarningEndTheBlock() {
        val warning = "  ${colored(YELLOW, "⚠ connectors are disabled because…")}"
        val cases = listOf(
            conversation(said("Reply."), more("Metamorphosing… (21s · ↓ 5.2k tokens)"), working = null),
            conversation(said("Reply."), " ".repeat(30) + colored(YELLOW, "login notice"), working = null),
            conversation(said("Reply."), "", warning, working = null),
            conversation(said("Reply."), "", "", "", "  ${colored(YELLOW, "Some notice")}", working = null),
        )
        cases.forEach { assertEquals("Reply.", textOf(it)) }
    }

    @Test
    fun anEmptyScreenABareMarkerAndAnotherWidthReturnNothing() {
        assertNull(textOf(emptyList()))
        assertNull(textOf(conversation(said(""))))
        assertNull(textOf(conversation(said("Narrow."), columns = 40)))
    }

    @Test
    fun aReplyWhoseHeadLeftTheScreenIsContinuedFromWhatWasReadBefore() {
        val head = conversation(said("Intro."), "", more("Para one."), "", more("Para two."))
        val first = assertNotNull(replyOn(screen(head)))
        val scrolled = conversation(more("Para one."), "", more("Para two."), "", more("Para three."))
        val whole = listOf("Intro.", "", "Para one.", "", "Para two.", "", "Para three.")
        assertEquals(whole, replyOn(screen(scrolled), first.lines)?.text)
        assertNull(textOf(scrolled), "no earlier block")
        assertNull(textOf(scrolled, listOf("Something", "else")), "another block")
    }

    @Test
    fun aScreenThatStartsWithSomethingElseIsNotTheRestOfAReply() {
        val first = assertNotNull(replyOn(screen(conversation(said("Intro."), more("Para one.")))))
        val other = conversation(quiet("Ran 1 shell command"), "", more("Para one."))
        assertNull(textOf(other, first.lines))
    }

    @Test
    fun thePaneOfChangedFilesIsNoPartOfTheReply() {
        val columns = 120
        val border = 70
        val rows = List(SHOWN_ROWS - 4) { "" }.toMutableList().apply { this[SHOWN_ROWS - 6] = said("Beside the pane.") }
        val drawn = rows.mapIndexed { row, text ->
            val pane = if (row == 0) " ".repeat(columns - border - 3) + "✕" else " +rm -rf work"
            "$ESC[${row + 1};1H$text$ESC[${row + 1};${border + 1}H│$pane"
        }
        val below = box(columns).mapIndexed { row, text -> "$ESC[${rows.size + row + 1};1H$text" }
        val emulator = ScreenEmulator(columns, SHOWN_ROWS)
        emulator.feed((drawn + below).joinToString("").encodeToByteArray())
        assertEquals(listOf("Beside the pane."), replyOn(emulator.screen())?.text)

        // A row that lost its border leaves the pane's place unknown, so nothing is read.
        emulator.feed("$ESC[3;${border + 1}Hx".encodeToByteArray())
        assertNull(replyOn(emulator.screen()))
    }
}
