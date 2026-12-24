@file:Suppress("StringShouldBeRawString") // reason: the line breaks are the data under test

package com.vibeskoding.familiar.core.render

import kotlin.test.Test
import kotlin.test.assertEquals

class QuoteRunTest {
    @Test
    fun quotedLinesAreRunsWithoutTheirMarks() {
        assertEquals(
            listOf(QuoteRun(true, "a\n\nb"), QuoteRun(false, "mine > yours\n"), QuoteRun(true, "> deep")),
            quoteRuns("> a\n>\n>b\nmine > yours\n\n>> deep"),
        )
    }

    @Test
    fun aTextWithoutQuotesIsOneRun() {
        assertEquals(listOf(QuoteRun(false, "x > y\n  > indented")), quoteRuns("x > y\n  > indented"))
        assertEquals(listOf(QuoteRun(false, "")), quoteRuns(""))
    }
}
