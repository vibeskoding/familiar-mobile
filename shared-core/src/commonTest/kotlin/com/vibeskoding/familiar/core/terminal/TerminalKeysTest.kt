package com.vibeskoding.familiar.core.terminal

import kotlin.test.Test
import kotlin.test.assertEquals

class TerminalKeysTest {
    @Test
    fun theProgramGetsEveryKeyWithoutCtrlAndShift() {
        val chords = listOf(
            KeyChord(null),
            KeyChord('c'),
            KeyChord('f', isCtrl = true),
            KeyChord('p', isCtrl = true),
            KeyChord('c', isCtrl = true),
            KeyChord('-', isCtrl = true),
            KeyChord('C', isShift = true),
            KeyChord('v', isShift = true, isAlt = true),
            KeyChord('v', isCtrl = true, isAlt = true),
            KeyChord('v', isCtrl = true, isShift = true, isAlt = true),
        )
        assertEquals(emptyList(), chords.filter { routeOf(it) != KeyRoute.Program })
    }

    @Test
    fun ctrlAndShiftIsTheAppsInEitherCase() {
        val expected = mapOf(
            'c' to TerminalShortcut.Copy,
            'C' to TerminalShortcut.Copy,
            'V' to TerminalShortcut.Paste,
            '+' to TerminalShortcut.LargerText,
            '=' to TerminalShortcut.LargerText,
            '-' to TerminalShortcut.SmallerText,
            '_' to TerminalShortcut.SmallerText,
        )
        expected.forEach { (symbol, shortcut) -> assertEquals(KeyRoute.App(shortcut), route(symbol)) }
    }

    @Test
    fun anUnknownChordOfTheAppIsNeverTyped() {
        listOf('x', '\u00E9', '1', null).forEach { assertEquals(KeyRoute.App(null), route(it)) }
    }

    private fun route(symbol: Char?) = routeOf(KeyChord(symbol, isCtrl = true, isShift = true))
}
