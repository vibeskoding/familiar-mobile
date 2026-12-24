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
    fun onlyTheBareCommandsDetach() {
        assertTrue(isDetachCommand("/exit"))
        assertTrue(isDetachCommand("/quit"))
        val messages = listOf("/exit now", "/exits", "say /exit", "/EXIT", "!/exit", "")
        for (text in messages) assertFalse(isDetachCommand(text), text)
    }
}
