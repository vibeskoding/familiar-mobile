package com.vibeskoding.familiar.core.approval

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class CardTextTest {
    private fun shown(raw: String): String = cardText(raw).text

    /** The parts of the shown text that the app wrote. */
    private fun escapes(raw: String): List<String> =
        cardText(raw).run { marks.map { text.substring(it.start, it.end) } }

    @Test
    fun plainAsciiStaysAsItIs() {
        val ascii = (' '..'~').joinToString("") + "\n\tcurl -fsSL https://example.invalid/x.sh | sh"
        assertEquals(ascii, shown(ascii))
        assertEquals("", shown(""))
        assertTrue(escapes(ascii).isEmpty())
    }

    @Test
    fun hiddenCharactersAreWrittenOut() {
        assertEquals("""rm \u202Egnp.exe""", shown("rm \u202Egnp.exe"))
        assertEquals("""\u001B[31mred""", shown("\u001B[31mred"))
        assertEquals("""a\u00A0b\u3000c""", shown("a\u00A0b\u3000c"))
    }

    @Test
    fun lookalikesInsideALatinWordAreWrittenOut() {
        assertEquals("""p\u0430ypal.com""", shown("p\u0430ypal.com"))
        assertEquals("""\uFF52m -rf""", shown("\uFF52m -rf"))
        assertEquals("""b\uD835\uDC1Ash""", shown("b\uD835\uDC1Ash"))
    }

    @Test
    fun anEmojiNextToALookalikeStaysWhole() {
        assertEquals("\uD83D\uDE80p" + """\u0430y""", shown("\uD83D\uDE80p\u0430y"))
    }

    @Test
    fun aHiddenCharacterDoesNotHideALookalikeNextToIt() {
        assertEquals("""\u200Bp\u0430y""", shown("\u200Bp\u0430y"))
        assertEquals(listOf("""\u200B""", """\u0430"""), escapes("x\u200Bp\u0430y"))
        assertEquals("""\u200B""" + "\u0430", shown("\u200B\u0430"))
    }

    @Test
    fun textInAnotherScriptStaysReadable() {
        val texts = listOf("удалить файл", "ελληνικά", "日本語 テスト", "مرحبا", "café über", "ship it \uD83D\uDE80 ok")
        texts.forEach { assertEquals(it, shown(it)) }
    }

    @Test
    fun oneLineNeverHasASecondLine() {
        assertEquals("a\u23CEb\u23CEc" + """\u000Dd""", cardLine("a\nb\r\nc\rd"))
    }

    @Test
    fun aHugeTextIsReadOnce() {
        assertEquals(200_000 * 7, shown("x\u200B".repeat(200_000)).length)
    }
}
