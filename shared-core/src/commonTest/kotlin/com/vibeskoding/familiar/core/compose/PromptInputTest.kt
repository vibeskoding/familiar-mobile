package com.vibeskoding.familiar.core.compose

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class PromptInputTest {
    @Test
    fun keepsEverythingAPersonCanSee() {
        val texts = listOf("👩‍👩‍👧 family", "שלום עולם", "漢字かな", "/command --now", "@src/a b.kt", "tab\there")
        for (text in texts + "mark\u200Fof direction") assertEquals(text, promptText(text))
    }

    @Test
    fun dropsWhatCouldActOnATerminalOrHideText() {
        assertEquals("[201~x", promptText("\u001B[201~x"))
        assertEquals("[200~", promptText("\u009B[200~"))
        for (hidden in listOf('\u0000', '\u007F', '\u202E', '\u2066')) assertEquals("ab", promptText("a${hidden}b"))
        for (lineBreak in listOf("\r\n", "\r", "\u2028")) assertEquals("a\nb", promptText("a${lineBreak}b"))
        assertEquals("", promptText(" \t\u0000 "))
    }

    @Test
    fun knowsATextTheComputerWouldRun() {
        for (text in listOf("!ls", "  !ls", "!")) assertTrue(readsAsShellCommand(text), text)
        for (text in listOf("", "ls!", "say !ls", "/run", "[!ls]")) assertFalse(readsAsShellCommand(text), text)
    }

    @Test
    fun anInvisibleCharacterDoesNotHideTheMarkOfACommand() {
        for (hidden in listOf('\u200B', '\uFEFF', '\u2060', '\u200E', '\u200F', '\u00AD', '\u061C', '\u0001')) {
            val name = hidden.code.toString(radix = 16)
            assertTrue(readsAsShellCommand("$hidden!ls"), name)
            assertTrue(readsAsShellCommand(" $hidden $hidden\n!ls"), name)
            assertFalse(readsAsShellCommand("${hidden}ls !x"), name)
            assertFalse(readsAsShellCommand("$hidden"), name)
        }
        assertTrue(readsAsShellCommand("\uFF01ls"))
        assertTrue(readsAsShellCommand("\u200B\uFF01ls"))
        assertFalse(readsAsShellCommand("\u00A1hola!"))
    }

    @Test
    fun knowsASideQuestionAndNothingThatOnlyNamesOne() {
        for (text in listOf("/btw what is this", "/btw", "/BTW x", " /btw\nx", "\u200B/btw x", "/btw: x")) {
            assertTrue(isSideQuestion(text), text)
            assertEquals(PromptBar.SideQuestion, barOf(text), text)
        }
        for (text in listOf("", "btw what", "say /btw x", "/btws x", "/btw-x", "//btw x", "/by the way")) {
            assertFalse(isSideQuestion(text), text)
        }
        assertEquals(PromptBar.ShellCommand, barOf("!/btw"))
        assertEquals(null, barOf("/model x"))
    }

    @Test
    fun aCharacterThatDrawsNothingHidesNoMarkWhereverItComesFrom() {
        // A tag character outside the first plane, a variation selector, a joiner of graphemes and a Hangul filler.
        listOf("\uDB40\uDC01", "\uFE0F", "\u034F", "\u3164").forEach { unseen ->
            assertTrue(readsAsShellCommand(unseen + "!ls"), unseen.map { it.code }.toString())
            assertTrue(isSideQuestion(unseen + unseen + "/btw why"), unseen.map { it.code }.toString())
            assertFalse(readsAsShellCommand(unseen + "ls!"))
        }
        // A character a person sees stays one, also when it takes two units.
        assertFalse(readsAsShellCommand("\uD83D\uDE42!ls"))
        assertFalse(isSideQuestion("\uD83D\uDE42/btw why"))
    }

    @Test
    fun onlyTheBareCommandsDetach() {
        assertTrue(isDetachCommand("/exit"))
        assertTrue(isDetachCommand("/quit"))
        val messages = listOf("/exit now", "/exits", "say /exit", "/EXIT", "!/exit", "")
        for (text in messages) assertFalse(isDetachCommand(text), text)
    }
}
