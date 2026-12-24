package com.vibeskoding.familiar.core.document

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertTrue

private const val LF = "\n"
private const val CR = "\r"

class TextLinesTest {
    private fun cut(vararg parts: String): List<ShownLine> {
        val cutter = LineCutter()
        return parts.flatMap(cutter::add) + cutter.finish()
    }

    private fun texts(vararg parts: String) = cut(*parts).map { it.text }

    @Test
    fun everyKindOfLineEndCounts() {
        assertEquals(listOf("a", "b", "", "c", "d"), texts("a${LF}b$CR$LF${CR}c${CR}d"))
        assertEquals(listOf(1, 2, 3), cut("a${LF}b${LF}c$LF").map { it.number })
        assertEquals(emptyList(), texts(""))
        assertEquals(listOf(""), texts("\n"))
    }

    @Test
    fun aCutBetweenPartsChangesNothing() {
        val text = "one$CR${LF}two${CR}three$LF${LF}four"
        for (at in 0..text.length) {
            assertEquals(cut(text), cut(text.take(at), text.drop(at)), "cut at $at")
        }
    }

    @Test
    fun aLongLineComesInPieces() {
        assertEquals(1, cut("x".repeat(LINE_PIECE_CHARS)).size)
        val rows = cut("x".repeat(LINE_PIECE_CHARS + 1) + "\ny")
        assertEquals(listOf(true, false, true), rows.map { it.starts })
        assertEquals(listOf(1, 1, 2), rows.map { it.number })
        assertEquals("x".repeat(LINE_PIECE_CHARS + 1) + "\ny", rows.joinedText())
    }

    @Test
    fun aPieceNeverCutsACharacterInTwo() {
        val rows = cut("x".repeat(LINE_PIECE_CHARS - 1) + "\ud83d\ude00z")
        assertTrue(rows.first().text.endsWith("\ud83d\ude00"))
        assertEquals("z", rows.last().text)
    }

    @Test
    fun pagesReadAsOneList() {
        val all = cut((1..100).joinToString("\n"))
        val pages = all.chunked(7).fold(TextLines.empty) { lines, page -> lines + page }
        assertEquals(all, pages.toList())
        assertEquals(100, (pages + emptyList()).size)
        assertEquals(49, pages.rowOf(50))
        assertEquals(99, pages.rowOf(1000))
        assertEquals(0, TextLines.empty.rowOf(5))
        assertFailsWith<IndexOutOfBoundsException> { pages[100] }
        assertFailsWith<IndexOutOfBoundsException> { TextLines.empty[0] }
    }

    @Test
    fun aLineIsFoundByItsFirstPiece() {
        val rows = TextLines.empty + cut("a\n" + "x".repeat(LINE_PIECE_CHARS * 2) + "\nb")
        assertEquals(1, rows.rowOf(2))
        assertEquals(3, rows.rowOf(3))
    }
}
