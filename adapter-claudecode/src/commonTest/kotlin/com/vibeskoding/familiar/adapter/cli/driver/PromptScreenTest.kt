package com.vibeskoding.familiar.adapter.cli.driver

import com.vibeskoding.familiar.core.driver.SessionMode
import com.vibeskoding.familiar.core.terminal.ScreenEmulator
import com.vibeskoding.familiar.core.terminal.TerminalScreen
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class PromptScreenTest {
    private val rule = "─".repeat(COLUMNS)

    private fun screen(vararg lines: String): TerminalScreen =
        ScreenEmulator(COLUMNS, ROWS).apply { feed(lines.joinToString("\r\n").encodeToByteArray()) }.screen()

    private fun box(draft: String, footer: String = "  ⏸ manual mode on") =
        screen("● done", rule, "❯ $draft", rule, footer)

    @Test
    fun theBoxIsReadWithItsDraftAndMode() {
        assertEquals(PromptScreen("", isWorking = false, mode = SessionMode.AskFirst), promptScreenOf(box("")))
        val wrapped = screen(rule, "❯ first line", "  second", rule, "  ⏵⏵ auto mode on")
        assertEquals("first line second", assertNotNull(promptScreenOf(wrapped)).draft)
        assertEquals(SessionMode.Auto, promptScreenOf(wrapped)?.mode)
    }

    @Test
    fun aHintIsNotADraftButTypedTextIs() {
        listOf(
            "\u001B[2mTry \"fix the test\"\u001B[0m",
            "\u001B[7mT\u001B[0mry \"fix the test\"",
            "\u001B[7mP\u001B[0mress up to edit queued messages",
            "\u001B[7mR\u001B[0;2mun the tests\u001B[0m",
        ).forEach { assertEquals("", promptScreenOf(box(it))?.draft, it) }
        val cursorOnFirst = screen(rule, "❯ Try \"fix the test\"", rule, "\u001B[2;3H")
        assertEquals("", promptScreenOf(cursorOnFirst)?.draft)
        val typed = listOf("Try \"fix the test\"", "Press up twice", "Try \"x\"\u001B[7m \u001B[0m")
        (typed + listOf("try it", "x", "\u001B[7mR\u001B[0mun the tests")).forEach {
            assertTrue(assertNotNull(promptScreenOf(box(it))).draft.isNotEmpty(), it)
        }
    }

    @Test
    fun aDialogIsNeverTheBox() {
        val quotedBox = arrayOf(rule, "❯ ", rule)
        listOf(
            screen(*PERMISSION_DIALOG.toTypedArray()),
            screen(*quotedBox, *PERMISSION_DIALOG.toTypedArray()),
            screen(*quotedBox, " Do you trust the files in this folder?", " ❯ 1. Yes"),
            screen(*quotedBox, "  Would you like to proceed?"),
            screen(*quotedBox, "  Enter to select · Esc to cancel"),
            screen("  $rule", "  ❯ ", "  $rule"),
            screen("❯ ", rule),
            screen(rule, rule),
            screen(rule, "● text", rule),
            screen("a", "b"),
            screen(),
        ).forEachIndexed { index, screen -> assertNull(promptScreenOf(screen), "screen $index") }
    }

    @Test
    fun aRuleOfAnotherWidthOrAFullFooterIsNotTheBox() {
        assertNull(promptScreenOf(screen(rule, "❯ ", rule.dropLast(1), "  ⏸ manual mode on")))
        assertNotNull(promptScreenOf(screen(rule, "❯ ", rule, *Array(12) { "  agent $it" })))
        assertNull(promptScreenOf(screen(rule, "❯ ", rule, *Array(13) { "  agent $it" })))
    }

    @Test
    fun aRunningTurnIsSeen() {
        assertTrue(assertNotNull(promptScreenOf(box("", "  ⏸ manual mode on · esc to interrupt"))).isWorking)
        fun isWorking(status: String) = assertNotNull(promptScreenOf(screen(status, "", rule, "❯ ", rule))).isWorking
        listOf("✻ Thinking… (3s · ↓ 9 tokens)", "* Thinking… (1h 2m 3s)", "· Thinking… (esc to interrupt)")
            .forEach { assertTrue(isWorking(it), it) }
        listOf("", "✻ Worked for 3s", "  press esc to interrupt", "● Press esc to interrupt it", "  ✻ Thinking… (3s)")
            .forEach { assertFalse(isWorking(it), it) }
    }

    @Test
    fun aModeNamedInTheConversationIsNotTheMode() {
        val named = screen("  ⏵⏵ bypass permissions on", rule, "❯ ", rule, "  ? for shortcuts")
        assertNull(assertNotNull(promptScreenOf(named)).mode)
        assertNull(promptScreenOf(box("", "  the ⏵⏵ auto mode on")).let { assertNotNull(it).mode })
    }

    @Test
    fun rowsOfTheRewindListAreMatchedByTheirWords() {
        assertEquals("Fix it", firstLineOf("""<pasted_content id="ac2e">${'\n'}  Fix   it""" + "\nplease"))
        assertTrue(isRowOf("Fix it", "Fix it"))
        assertTrue(isRowOf("Fix the whole th…", "Fix the whole thing"))
        listOf("Fix" to "Fix it", "Fix it now" to "Fix it", "…" to "Fix it", "" to "").forEach { (shown, first) ->
            assertFalse(isRowOf(shown, first), "$shown / $first")
        }
        assertTrue(isQuoteOf("Fix the whole thi ng and", "Fix the whole thing\nand more"))
        assertFalse(isQuoteOf("Fix that", "Fix the whole thing"))
        assertFalse(isQuoteOf("…", "Fix"))
    }

    @Test
    fun aConfirmationWithTwoEqualChoicesIsNotTrusted() {
        val head = arrayOf("  Rewind", "  Restore to the point before you sent this message:", "  │ one")
        val foot = "  enter to confirm · esc to go back"
        val good = screen(*head, "  ❯ 1. Restore conversation", "    2. Restore code", foot)
        assertTrue(rewindScreenOf(good) is RewindScreen.Confirmation)
        listOf("    1. Restore code", "    2. Restore conversation").forEach {
            assertEquals(RewindScreen.Other, rewindScreenOf(screen(*head, "  ❯ 1. Restore conversation", it, foot)))
        }
    }

    @Test
    fun sizesAndVersionsAreReadStrictly() {
        assertEquals(80, terminalSizeOf("24 80\n")?.columns)
        listOf("", "0 80", "24 0", "24 2001", "24 80 1", "a b", "-1 80").forEach { assertNull(terminalSizeOf(it), it) }
        assertEquals("2.1.348", versionOf("2.1.348 (the program)\n"))
        listOf("", "2.1", "v2.1.348", "2.1.348-beta", "2.1.348.1").forEach { assertNull(versionOf(it), it) }
    }
}
