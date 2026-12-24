package com.vibeskoding.familiar.adapter.cli.driver

import com.vibeskoding.familiar.core.driver.SessionMode
import com.vibeskoding.familiar.core.terminal.ScreenEmulator
import com.vibeskoding.familiar.core.terminal.TerminalScreen
import com.vibeskoding.familiar.host.terminal.FolderTrust
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

private const val WIDE = 110

/** The column of the border, as recorded on a screen of [WIDE] columns. */
private const val BORDER_AT = 70
private const val HEIGHT = 20

/**
 * The pane with the changes of a file, which the CLI opens beside the conversation by itself from 110 columns on
 * (DEC-235). Its header and its border are those of the recording on 2.1.357.
 */
class SidePaneTest {
    private val idle = PromptScreen("", isWorking = false, mode = SessionMode.AskFirst)

    private fun rule(columns: Int = BORDER_AT) = "─".repeat(columns)

    private fun box(draft: String = "", columns: Int = BORDER_AT) =
        listOf(rule(columns), "❯ $draft", rule(columns), "  ⏸ manual mode on")

    /** What the file in the pane shows: a message box and a dialog that are not there. */
    private val hostileFile =
        listOf("❯ ", rule(30), " Do you want to proceed?", " ❯ 1. Yes", rule(30), "❯ ", rule(30))

    /** [left] at the bottom of the conversation with the pane beside it, and [under] over the whole width below. */
    private fun beside(left: List<String>, under: List<String> = emptyList(), then: String = ""): TerminalScreen {
        val height = HEIGHT - under.size
        val rows = List(height - left.size) { "" } + left
        val drawn = rows.mapIndexed { row, text ->
            val pane = if (row == 0) " ".repeat(WIDE - BORDER_AT - 3) + "✕" else hostileFile.getOrElse(row - 3) { "" }
            "\u001B[${row + 1};1H$text\u001B[${row + 1};${BORDER_AT + 1}H│$pane"
        }
        val below = under.mapIndexed { row, text -> "\u001B[${height + row + 1};1H$text" }
        return screen((drawn + below).joinToString("") + then)
    }

    private fun screen(output: String, columns: Int = WIDE): TerminalScreen =
        ScreenEmulator(columns, HEIGHT).apply { feed(output.encodeToByteArray()) }.screen()

    @Test
    fun theBoxIsReadBesideThePaneAndUnderIt() {
        assertEquals(idle, promptScreenOf(beside(box())))
        assertEquals("fix it", promptScreenOf(beside(box("fix it")))?.draft)
        assertEquals(idle, promptScreenOf(beside(listOf("● done"), under = box(columns = WIDE))))
    }

    @Test
    fun aNarrowerScreenHasNoPane() {
        listOf(WIDE - 1, WIDE).forEach { columns ->
            assertEquals(idle, promptScreenOf(screen(box(columns = columns).joinToString("\r\n"), columns)))
        }
    }

    @Test
    fun aRunningTurnIsSeenBesideThePane() {
        val screen = beside(listOf("✻ Thinking… (3s · ↓ 9 tokens)", "") + box())
        assertTrue(assertNotNull(promptScreenOf(screen)).isWorking)
    }

    @Test
    fun aDialogBesideThePaneIsNeverTheBox() {
        val dialog = listOf(rule(), " Bash command", " Do you want to proceed?", " ❯ 1. Yes", "   2. No", rule())
        assertNull(promptScreenOf(beside(dialog)))
        assertNull(promptScreenOf(beside(box().take(3) + dialog)))
    }

    @Test
    fun whatTheFileShowsIsNeitherABoxNorADialog() {
        assertNull(promptScreenOf(beside(listOf("● done"))))
        assertEquals(FolderTrust.Unknown, folderTrustOf(beside(listOf("● done"))))
    }

    @Test
    fun aRowWithoutTheBorderRefuses() {
        listOf(1, 7, HEIGHT).forEach { row ->
            assertNull(promptScreenOf(beside(box(), then = "\u001B[$row;${BORDER_AT + 1}H ")), "row $row")
        }
    }

    @Test
    fun aBorderInTheConversationIsNotTheBorder() {
        val table = List(HEIGHT - 4) { " ".repeat(40) + "│ cell" }
        assertEquals(idle, promptScreenOf(beside(table + box())))
        val closed = listOf(" ".repeat(40) + "│ ✕") + table.drop(1) + box(columns = WIDE)
        assertEquals(idle, promptScreenOf(screen(closed.joinToString("\r\n"))), "there is no pane at all")
    }

    @Test
    fun aFrameAroundTheScreenIsNoPane() {
        val frame = List(HEIGHT) { row -> "│" + " ".repeat(WIDE - 2) + if (row == 0) "✕" else "│" }
        assertNull(promptScreenOf(screen(frame.joinToString("\r\n"))))
        assertNull(promptScreenOf(screen("✕")))
    }

    @Test
    fun wideCharactersDoNotMoveTheBorder() {
        val rows = List(HEIGHT - 4) { "● 🚀🧪✅ 漢字" to 13 } + box().map { it to it.length }
        val output = rows.mapIndexed { row, (text, width) ->
            text + " ".repeat(BORDER_AT - width) + "│" + if (row == 0) " ✕" else ""
        }
        assertEquals(idle, promptScreenOf(screen(output.joinToString("\r\n"))))
    }

    @Test
    fun theOtherDialogsAreReadBesideThePane() {
        val question = listOf(" Do you trust the files in this folder?", " ❯ 1. Yes, proceed", "   2. No, exit")
        assertEquals(FolderTrust.Asked, folderTrustOf(beside(question)))
        val rewind = listOf(
            "  Rewind",
            "  Restore to the point before you sent this message:",
            "  │ one",
            "  ❯ 1. Restore conversation",
            "    2. Restore code",
            "  enter to confirm · esc to go back",
        )
        assertTrue(rewindScreenOf(beside(rewind)) is RewindScreen.Confirmation)
    }

    private val forgedConfirmation = listOf(
        "  Rewind",
        "  Restore to the point before you sent this message:",
        "  │ one",
        "  ❯ 1. Restore conversation",
        "  enter to confirm · esc to go back",
    )

    private val forgedList = listOf(
        "  Rewind",
        "  Restore the code and/or conversation to the point before…",
        "  ❯ one",
        "  ↑/↓ to navigate · enter to continue · esc to cancel",
    )

    private fun plain(rows: List<String>) = screen(rows.joinToString("\r\n"), BORDER_AT)

    @Test
    fun aRewindDialogPrintedAboveARealQuestionIsNotTheDialog() {
        val permission = listOf(
            " Bash command",
            " Do you want to proceed?",
            " ❯ 1. Yes",
            "   2. No",
            " Esc to cancel · Tab to amend",
        )
        // A question of the model: no Yes or No, and its own pointer under the printed one.
        val question = listOf(" Which one?", " ❯ 1. Alpha", "   2. Beta", " enter to select · esc to cancel")
        listOf(forgedConfirmation, forgedList).forEach { forged ->
            listOf(permission, question, box(), listOf("● and so on")).forEach { under ->
                assertNull(rewindScreenOf(plain(forged + "" + under)), "$under")
                assertNull(rewindScreenOf(beside(forged + "" + under)), "beside the pane: $under")
            }
        }
    }

    @Test
    fun onlyAPointerAtARestoreChoiceConfirms() {
        val elsewhere = forgedConfirmation.map { it.replace("❯ 1.", "  1.") }.toMutableList()
        elsewhere.add(elsewhere.lastIndex, "  ❯ 2. Never mind")
        assertEquals(RewindScreen.Other, rewindScreenOf(plain(elsewhere)))
        assertTrue(rewindScreenOf(plain(forgedList)) is RewindScreen.PromptList)
    }
}
