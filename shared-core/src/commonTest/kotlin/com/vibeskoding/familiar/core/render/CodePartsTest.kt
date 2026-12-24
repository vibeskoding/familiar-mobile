package com.vibeskoding.familiar.core.render

import kotlin.test.Test
import kotlin.test.assertEquals

class CodePartsTest {
    private fun partsOf(lines: Int): List<MarkdownBlock.CodePart> =
        codeParts(MarkdownBlock.Code("kt", List(lines) { "line $it" }.joinToString("\n")))

    @Test
    fun nothingIsLeftOutAndOnlyTheEndsAreEnds() {
        val parts = partsOf(200)
        assertEquals(parts.first().whole.text, parts.joinToString("\n") { it.text })
        assertEquals(listOf(true) + List(parts.size - 1) { false }, parts.map { it.isFirst })
        assertEquals(List(parts.size - 1) { false } + true, parts.map { it.isLast })
        assertEquals("line 0", plainText(parts.first()).lineSequence().first())
    }

    @Test
    fun aShortBlockIsOnePart() {
        for (code in listOf(MarkdownBlock.Code(null, ""), MarkdownBlock.Code("kt", "a\n"))) {
            val whole = MarkdownBlock.CodePart(code, code.text, isFirst = true, isLast = true)
            assertEquals(listOf(whole), codeParts(code))
        }
    }
}
