package com.vibeskoding.familiar.core.render

import com.vibeskoding.familiar.core.design.Argb
import com.vibeskoding.familiar.core.design.contrastRatio
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

private const val ESC = "\u001b"
private const val MARK = "\u241b"
private const val MANY = 100_000
private const val READABLE = 4.5
private val RED = Argb.rgb(0xCD3131)

class TerminalTextTest {
    private fun textOf(raw: String) = terminalText(raw).text

    private fun colourOf(sequence: String): Pair<Argb?, Argb?>? =
        terminalText("$ESC[${sequence}mx").colours.singleOrNull()?.let { it.foreground to it.background }

    @Test
    fun aTextWithoutSequencesIsShownAsItIs() {
        assertEquals(TerminalText("a\tb\nc"), terminalText("a\tb\nc"))
        assertEquals(TerminalText(""), terminalText(""))
        assertEquals("a\\u202Eb", textOf("a\u202eb"))
    }

    @Test
    fun coloursCoverExactlyTheirTextAndAreNotSeen() {
        val seen = terminalText("a $ESC[31mred$ESC[0m b")
        assertEquals(TerminalText("a red b", emptyList(), listOf(ColourRun(2, 5, RED, null))), seen)
    }

    @Test
    fun everyKindOfColourIsRead() {
        val expected = mapOf(
            "91" to (Argb.rgb(0xF14C4C) to null),
            "41" to (null to RED),
            "38;5;1" to (RED to null),
            "38;5;16" to (Argb.rgb(0x000000) to null),
            "38;5;208" to (Argb.rgb(0xFF8700) to null),
            "38;5;231" to (Argb.rgb(0xFFFFFF) to null),
            "38;5;232" to (Argb.rgb(0x080808) to null),
            "48;5;255" to (null to Argb.rgb(0xEEEEEE)),
            "38;2;1;2;3" to (Argb.rgb(0x010203) to null),
            "38:2::1:2:3" to (Argb.rgb(0x010203) to null),
        )
        for ((sequence, colours) in expected) assertEquals(colours, colourOf(sequence), sequence)
        for (plain in listOf("", "0", "1", "38;5;256", "31;39", "31;0")) assertEquals(null, colourOf(plain), plain)
    }

    @Test
    fun anyOtherSequenceIsOneMarkInItsPlace() {
        val others = listOf(
            "$ESC[2K", "$ESC[?25l", "$ESC[1;1H", "$ESC[>4;1m", "$ESC[1 q", "$ESC]0;title\u0007",
            "$ESC]8;;http://x$ESC\\", "$ESC(B", "${ESC}c", "$ESC[2K$ESC[1G",
        )
        for (other in others) {
            val seen = terminalText("a${other}b")
            assertEquals(TerminalText("a${MARK}b", listOf(TextMark(1, 2))), seen, other)
        }
    }

    @Test
    fun nothingIsConcealed() {
        assertEquals("ls; reboot", textOf("ls$ESC[8m; reboot$ESC[28m"))
        assertEquals("10%\\u000D20%", textOf("10%\r20%"))
        assertEquals("a\nb", textOf("a\r\nb"))
    }

    @Test
    fun aSequenceThatDoesNotEndHidesNothing() {
        val lines = textOf("a$ESC]0;title\nrest\u0007").lines()
        assertEquals(listOf("""a\u001B]0;title""", """rest\u0007"""), lines)
        assertEquals("a\\u001B[31", textOf("a$ESC[31"))
        assertEquals("\\u001B[3\u00e9", textOf("$ESC[3\u00e9"))
        assertEquals("a\\u001B", textOf("a$ESC"))
        assertEquals("\\u001Bx", textOf("$ESC$ESC[31mx"))
    }

    @Test
    fun manyOpenStringsAreReadInOnePass() {
        assertEquals(MANY * "\\u001B]".length, textOf("$ESC]".repeat(MANY)).length)
    }

    @Test
    fun piecesKeepTheirColoursAndMarks() {
        val whole = terminalText("$ESC[31m" + List(200) { "line $it" }.joinToString("\n") + "\u202e$ESC[0m end")
        val pieces = whole.pieces()
        assertTrue(pieces.size > 1)
        assertEquals(textPieces(whole.text), pieces.map { it.text })
        assertEquals(ColourRun(0, pieces.first().text.length, RED, null), pieces.first().colours.single())
        val last = pieces.last()
        val mark = last.marks.single()
        assertEquals("\\u202E", last.text.substring(mark.start, mark.end))
        assertEquals(mark.end, last.colours.single().end)
        assertEquals(listOf(TerminalText("")), TerminalText("").pieces())
    }

    @Test
    fun everyColourIsReadableOnEveryBackground() {
        val backgrounds = listOf(0xFFFFFFL, 0x1E1E1EL, 0x000000L, 0x777777L, 0xE5E510L).map(Argb::rgb)
        for (index in 0..255) {
            val colour = terminalText("$ESC[38;5;${index}mx").colours.single().foreground ?: error("no colour $index")
            for (background in backgrounds) {
                assertTrue(contrastRatio(colour.readableOn(background), background) >= READABLE, "$index")
            }
        }
        assertEquals(RED, RED.readableOn(Argb.rgb(0xFFFFFF)))
    }
}
