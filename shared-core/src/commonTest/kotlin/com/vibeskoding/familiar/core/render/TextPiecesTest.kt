package com.vibeskoding.familiar.core.render

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

private const val CHARS = 4_000
private const val LINES = 80

class TextPiecesTest {
    @Test
    fun aShortTextIsOnePiece() {
        for (text in listOf("", "a", "a\n", "\n", "a\n\nb", "x".repeat(CHARS))) {
            assertEquals(listOf(text), textPieces(text))
        }
    }

    @Test
    fun aLongLineIsCutAtTheLimitAndNothingIsLost() {
        assertEquals(listOf(CHARS, 1), textPieces("x".repeat(CHARS + 1)).map { it.length })
        val text = "x".repeat(CHARS * 3 + 7)
        assertEquals(text, textPieces(text).joinToString(""))
    }

    @Test
    fun aPieceEndsAtTheLastLineFeedThatFits() {
        val line = "y".repeat(CHARS - 10)
        assertEquals(listOf("a\n$line".substringBefore('\n'), line + "zzzzzzzzzz"), textPieces("a\n${line}zzzzzzzzzz"))
    }

    @Test
    fun manyShortLinesAreCutByLinesAndJoinBack() {
        val text = List(LINES * 5 + 3) { "$it" }.joinToString("\n")
        val pieces = textPieces(text)
        assertTrue(pieces.all { piece -> piece.count { it == '\n' } < LINES })
        assertEquals(text, pieces.joinToString("\n"))
        assertEquals("\n".repeat(LINES * 4), textPieces("\n".repeat(LINES * 4)).joinToString("\n"))
    }

    @Test
    fun aSurrogatePairIsNeverSplit() {
        val text = "x".repeat(CHARS - 1) + "\ud83d\ude00" + "x"
        assertEquals(listOf(CHARS - 1, 3), textPieces(text).map { it.length })
    }

    @Test
    fun aHugeTextIsCutInOnePass() {
        assertEquals(1_000, textPieces("x".repeat(CHARS * 1_000)).size)
    }
}
