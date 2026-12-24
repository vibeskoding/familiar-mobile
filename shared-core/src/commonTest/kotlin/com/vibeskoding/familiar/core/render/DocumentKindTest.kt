@file:Suppress("StringShouldBeRawString") // reason: the line breaks are the data under test

package com.vibeskoding.familiar.core.render

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class DocumentKindTest {
    private fun kindOf(language: String?, text: String) = documentKind(MarkdownBlock.Code(language, text))

    private val mail = "Subject: Plan for Monday\n\nHi team,\nwe will start the move on Monday morning at nine."
    private val letter = "Dear Ana,\n\nThank you for the notes you sent to me yesterday."
    private val prose = "The first part of the work is done and reviewed.\n" +
        "The second part starts when the first is shipped."

    @Test
    fun theWordOfTheFenceDecidesFirst() {
        assertEquals(DocumentKind.Email, kindOf("email", "x = 1;"))
        assertEquals(DocumentKind.Letter, kindOf("Letter", ""))
        assertEquals(DocumentKind.Markdown, kindOf("markdown", "# a"))
        assertEquals(DocumentKind.Markdown, kindOf("MD", "a"))
    }

    @Test
    fun proseInATextFenceIsADocument() {
        assertEquals(DocumentKind.Text, kindOf("text", prose))
        assertEquals(DocumentKind.Text, kindOf("txt", letter))
        assertNull(kindOf("text", "One sentence alone is not enough to be a document."))
        assertNull(kindOf("text", ""))
    }

    @Test
    fun withoutAWordOnlyAMessageIsOne() {
        assertEquals(DocumentKind.Email, kindOf(null, mail))
        assertEquals(DocumentKind.Letter, kindOf(null, letter))
        assertNull(kindOf(null, prose))
        assertNull(kindOf(null, "Dear Ana,"))
    }

    @Test
    fun codeLogsAndTablesStayCode() {
        val notProse = listOf(
            "    indented line that reads like a sentence of prose.\n$prose",
            "> quoted line of a mail that was sent to us yesterday.\n$prose",
            "| a | b |\n$prose",
            "2026-12-25 10:00 the server started and is ready now.\n$prose",
            "\u251C\u2500\u2500 src\n$prose",
            "import the data and then check every row of it.\n$prose",
        )
        notProse.forEach { assertNull(kindOf("text", it), it) }
        assertNull(kindOf("kotlin", prose))
        assertNull(kindOf("json", letter))
    }
}
