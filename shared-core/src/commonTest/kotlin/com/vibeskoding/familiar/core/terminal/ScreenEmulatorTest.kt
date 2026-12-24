package com.vibeskoding.familiar.core.terminal

import kotlin.random.Random
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertTrue

private const val E = "\u001B"
private const val NL = "\r\n"

class ScreenEmulatorTest {
    private fun emulator(text: String, columns: Int = 10, height: Int = 4) =
        ScreenEmulator(columns, height).apply { feed(text.encodeToByteArray()) }

    private fun lines(text: String, columns: Int = 10, height: Int = 4): List<String> =
        emulator(text, columns, height).screen().rows.map { it.text }

    @Test
    fun textWrapsAndTheScreenScrolls() {
        assertEquals(listOf("abcdefghij", "kl", "", ""), lines("abcdefghijkl"))
        assertEquals(listOf("b", "c", "d", "e"), lines("a${NL}b${NL}c${NL}d${NL}e"))
    }

    @Test
    fun theLastColumnWrapsOnlyWithTheNextCharacter() {
        val screen = emulator("abcdefghij").screen()
        assertEquals(0 to 9, screen.cursorRow to screen.cursorColumn)
        assertEquals(listOf("Xbcdefghij", "", "", ""), lines("abcdefghij\rX"))
    }

    @Test
    fun cursorFunctionsStayInsideTheScreen() {
        assertEquals(listOf("", "", "", "         x"), lines("$E[999;999Hx"))
        assertEquals(listOf("x", "", "", ""), lines("$E[3;3H$E[99A$E[99Dx"))
        assertEquals(listOf("", " x", "", ""), lines("$E[2;2Hx"))
    }

    @Test
    fun aPartOfTheScreenIsAsWideAsItsLastRow() {
        val screen = emulator("abcdefghij${NL}klm${NL}nopqrst").screen()
        val top = screen.leftOf(3, rowCount = 2)
        assertEquals(listOf("abc", "klm", "nopqrst", ""), top.rows.map { it.text })
        assertEquals(10, top.columns)
        assertEquals("", top.rows.first().glyph(3))
        assertFalse(top.rows.first().hasBackground(9))
        val whole = screen.leftOf(3, rowCount = 4)
        assertEquals(listOf("abc", "klm", "nop", ""), whole.rows.map { it.text })
        assertEquals(3, whole.columns)
        assertFailsWith<IllegalArgumentException> { screen.leftOf(0, rowCount = 1) }
        assertFailsWith<IllegalArgumentException> { screen.leftOf(3, rowCount = 5) }
    }

    @Test
    fun erasedTextIsGone() {
        assertEquals(listOf("ab", "", "", ""), lines("abcdef$E[3G$E[K"))
        assertEquals(listOf("   def", "", "", ""), lines("abcdef$E[3G$E[1K"))
        assertEquals(listOf("", "", "", ""), lines("abc${NL}def$E[2J"))
        assertEquals(listOf("a", "", "", ""), lines("abc${NL}def$E[1;2H$E[J"))
        assertEquals(listOf("a  d", "", "", ""), lines("abcd$E[2G$E[2X"))
    }

    @Test
    fun cellsAndLinesAreInsertedAndDeleted() {
        assertEquals("a  bcd", lines("abcd$E[2G$E[2@").first())
        assertEquals("ad", lines("abcd$E[2G$E[2P").first())
        assertEquals(listOf("1", "", "2", "3"), lines("1${NL}2${NL}3${NL}4$E[2;1H$E[L"))
        assertEquals(listOf("1", "3", "4", ""), lines("1${NL}2${NL}3${NL}4$E[2;1H$E[M"))
    }

    @Test
    fun aScrollRegionKeepsTheRowsAroundIt() {
        assertEquals(listOf("1", "3", "x", "4"), lines("1${NL}2${NL}3${NL}4$E[2;3r$E[3;1H\nx"))
    }

    @Test
    fun wideCharactersTakeTwoColumnsAndAreNeverHalf() {
        val row = emulator("日本x").screen().rows.first()
        assertEquals("日本x", row.text)
        assertEquals(listOf("日", "", "本", "", "x"), (0..4).map(row::glyph))
        assertEquals(" y本", lines("日本$E[2Gy").first())
        assertEquals(listOf("abcdefghi", "日", "", ""), lines("abcdefghi日"))
    }

    @Test
    fun marksJoinTheCharacterBeforeThem() {
        val row = emulator("e\u0301a❤\uFE0Fb").screen().rows.first()
        assertEquals(listOf("e\u0301", "a", "❤\uFE0F", "b"), (0..3).map(row::glyph))
    }

    @Test
    fun theAlternateScreenIsEmptyAndTheFirstOneComesBack() {
        assertEquals(listOf("alt", "", "", ""), lines("first$E[?1049h$E[Halt"))
        assertEquals(listOf("firstX", "", "", ""), lines("first$E[?1049h$E[Halt$E[?1049lX"))
    }

    @Test
    fun coloursBecomeTones() {
        val text = "a$E[38;5;8mb$E[31mc$E[38;2;255;255;255md$E[38:2::120:122:119me$E[0;7mf$E[0;44mg$E[mh"
        val row = emulator(text).screen().rows.first()
        val tones = listOf(
            CellTone.Text,
            CellTone.Grey,
            CellTone.Colour,
            CellTone.Text,
            CellTone.Grey,
            CellTone.Text,
            CellTone.Text,
        )
        assertEquals(tones, (0..6).map(row::tone))
        assertEquals(listOf(4, 5, 6, 7).map { it in 5..6 }, listOf(4, 5, 6, 7).map(row::hasBackground))
    }

    @Test
    fun dimTextIsSecondary() {
        val row = emulator("a$E[2mb$E[22mc").screen().rows.first()
        assertEquals(listOf(CellTone.Text, CellTone.Grey, CellTone.Text), (0..2).map(row::tone))
    }

    @Test
    fun hiddenTextIsNotRead() {
        assertEquals("a   b", lines("a$E[8mxyz$E[28mb").first())
    }

    @Test
    fun anUnfinishedFrameAndAHiddenCursorAreTold() {
        val emulator = emulator("$E[?2026h$E[?25lx")
        assertTrue(emulator.isDrawing)
        assertFalse(emulator.screen().isCursorVisible)
        emulator.feed("$E[?2026l$E[?25h".encodeToByteArray())
        assertFalse(emulator.isDrawing)
        assertTrue(emulator.screen().isCursorVisible)
    }

    @Test
    fun aCopyDoesNotChangeAfterwards() {
        val emulator = emulator("before")
        val screen = emulator.screen()
        emulator.feed("$E[2J".encodeToByteArray())
        assertEquals("before", screen.rows.first().text)
    }

    @Test
    fun randomOutputNeverFailsOnAnySize() {
        val random = Random(3)
        val alphabet = "$E[?;0123456789ABCDEFGHJKLMPSTXrmhlsu@b日e\u0301$NL\t\b".encodeToByteArray()
        listOf(1 to 1, 2 to 1, 1 to 5, 7 to 3, 80 to 24).forEach { (columns, height) ->
            val emulator = ScreenEmulator(columns, height)
            repeat(300) { emulator.feed(ByteArray(200) { alphabet[random.nextInt(alphabet.size)] }) }
            val screen = emulator.screen()
            assertEquals(height, screen.rows.size)
            assertTrue(screen.cursorRow in 0 until height && screen.cursorColumn in 0 until columns)
        }
    }
}
