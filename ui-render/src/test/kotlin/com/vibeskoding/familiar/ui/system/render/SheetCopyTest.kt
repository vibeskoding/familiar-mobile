@file:Suppress("StringShouldBeRawString") // reason: the line breaks are the data under test

package com.vibeskoding.familiar.ui.system.render

import com.vibeskoding.familiar.core.render.MarkdownBlock
import com.vibeskoding.familiar.core.render.markdownCopy
import com.vibeskoding.familiar.core.render.spreadsheetSafe
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

private const val FORMULA = "=1+1"
private const val GUARDED = "'=1+1"

/** The copy of a whole reply, pasted into a spreadsheet, runs nothing of a CSV or TSV block (US-230.3). */
class SheetCopyTest {
    private fun assertGuarded(vararg sources: String) {
        for (source in sources) {
            val copy = markdownCopy(source, NativeMarkdown)
            assertTrue(GUARDED in copy, "$source -> $copy")
            assertTrue(copy.lines().none { it.trim().startsWith(FORMULA) }, "$source -> $copy")
        }
    }

    @Test
    fun aFenceInAListOrInListsAndQuotesIsGuarded() = assertGuarded(
        "- ```csv\n  $FORMULA\n  ```",
        "1. ```csv\n   $FORMULA\n   ```",
        "- > ```csv\n  > a,$FORMULA\n  > ```",
        "> - item\n>\n>   ~~~tsv\n>   a\t$FORMULA\n>   ~~~",
    )

    @Test
    fun aLineThatDoesNotCloseTheFenceLeavesItGuarded() = assertGuarded(
        "```csv\n> ```\n$FORMULA\n```",
        "```csv\n    ```\n$FORMULA\n```",
        "````csv\n```\n$FORMULA\n````",
        "```csv\n$FORMULA",
    )

    @Test
    fun everyLineEndingOfTheParserIsOne() {
        assertGuarded("```csv\r$FORMULA\r```", "```csv\r\n$FORMULA\r\n```", "a\r\n\r\n```csv\ra\r$FORMULA\r\n```")
        assertEquals("a\r\n'$FORMULA\rb", spreadsheetSafe("csv", "a\r\n$FORMULA\rb"))
    }

    @Test
    fun theWordOfTheFenceIsItsFirstRunOfLettersDigitsAndHyphens() {
        for (info in listOf("csv\tx", "csv,x", "csv{.wide}", "CSV", "tsv;")) {
            val source = "```$info\n$FORMULA\n```"
            val code = NativeMarkdown.parse(source).single() as MarkdownBlock.Code
            assertEquals(GUARDED, spreadsheetSafe(code.language, code.text), info)
            assertGuarded(source)
        }
        assertEquals(FORMULA, spreadsheetSafe("csvx", FORMULA))
        assertEquals(FORMULA, spreadsheetSafe("csv-like", FORMULA))
    }

    @Test
    fun aFenceInsideADocumentOfMarkdownIsGuarded() = assertGuarded("````markdown\n```csv\n$FORMULA\n```\n````")

    @Test
    fun whatIsNoTableSourceStaysAsWritten() {
        val source = "- ```kotlin\n  $FORMULA\n  ```\n\n> ```\n> $FORMULA\n> ```"

        assertEquals(source, markdownCopy(source, NativeMarkdown))
    }
}
