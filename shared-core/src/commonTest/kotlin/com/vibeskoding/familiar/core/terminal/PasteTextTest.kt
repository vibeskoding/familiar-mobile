package com.vibeskoding.familiar.core.terminal

import kotlin.random.Random
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

class PasteTextTest {
    private fun body(text: String): String {
        val all = requireNotNull(PasteText.of(text)).pieces().joinToString("")
        assertTrue(all.startsWith("\u001B[200~") && all.endsWith(PasteText.END))
        return all.removePrefix("\u001B[200~").removeSuffix(PasteText.END)
    }

    @Test
    fun ordinaryTextIsKeptByteForByte() {
        listOf("a", "a\tb\nc", "\u05D0\u202Eabc", "日本語", "👨‍👩‍👧 ok", "-- --help", " a ").forEach {
            assertEquals(it, body(it))
        }
    }

    @Test
    fun aPasteCannotBeEndedFromInside() {
        assertEquals("[201~\nrm -rf /\n", body("\u001B[201~\rrm -rf /\r\n"))
        assertEquals("201~x", body("\u009B201~x"))
    }

    @Test
    fun onlyBlanksOrControlsGiveNoPaste() {
        listOf("", " ", "\n\t ", "\u0003\u0004", "\u001B", "\u0085\u007F").forEach { assertNull(PasteText.of(it)) }
    }

    @Test
    fun withoutControlsKeepsOnlyWhatIsNoKey() {
        val controls = ((0x00..0x1F) + (0x7F..0x9F)).map(Int::toChar).joinToString("")
        assertEquals("", withoutControls(controls))
        assertEquals("", withoutControls(""))
        // The neighbours of each range, a space, an accent, an emoji and a direction mark are all part of a password.
        val kept = " ~\u00A0\u00F1\uD83D\uDE00\u202E"
        assertEquals(kept, withoutControls(kept.toList().joinToString("\r")))
    }

    @Test
    fun aMentionAtTheEndGetsASpaceAndNothingElseDoes() {
        assertEquals("see @src/a.kt ", body("see @src/a.kt"))
        assertEquals("@\"a b\" ", body("@\"a b\""))
        listOf("me@example.org", "@a then", "@", "a @b\n").forEach { assertEquals(it, body(it)) }
    }

    @Test
    fun noControlCharacterSurvivesRandomText() {
        val random = Random(SEED)
        repeat(ROUNDS) {
            val text = CharArray(LENGTH) { random.nextInt(0, LAST_CHAR).toChar() }.concatToString()
            val clean = terminalSafe(text)
            assertTrue(clean.none { char -> char !in "\n\t" && (char < ' ' || char in '\u007F'..'\u009F') })
            assertEquals(clean, terminalSafe(clean))
        }
    }

    @Test
    fun aLongTextIsCutWithoutSplittingACharacter() {
        listOf(32_767, 32_768, 32_769, 300_000).forEach { size ->
            val text = "x".repeat(size - 1) + "😀".repeat(PAIRS)
            val pieces = requireNotNull(PasteText.of(text)).pieces().toList()
            assertEquals(text, pieces.drop(1).dropLast(1).joinToString(""))
            assertTrue(pieces.none { it.last().isHighSurrogate() || it.first().isLowSurrogate() })
        }
    }

    private companion object {
        const val SEED = 7
        const val ROUNDS = 200
        const val LENGTH = 400
        const val LAST_CHAR = 0x120
        const val PAIRS = 40_000
    }
}
