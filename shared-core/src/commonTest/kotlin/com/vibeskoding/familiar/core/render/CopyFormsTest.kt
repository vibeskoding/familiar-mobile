@file:Suppress("StringShouldBeRawString") // reason: the breaks and control characters are the data under test

package com.vibeskoding.familiar.core.render

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class CopyFormsTest {
    private fun table(vararg cells: String, source: String = "| h |\n|---|") = MarkdownBlock.Table(
        cells.map { RichLine("h") },
        cells.map { ColumnAlignment.Start },
        listOf(cells.map { RichLine(it) }),
        source,
    )

    @Test
    fun aCellASpreadsheetWouldRunBecomesText() {
        val formulas = listOf(
            "=1+1", "-2+3+cmd", "+1+1", "@SUM(A1)", " =x", "\"=x", "\u00A0=x", "\uFEFF=x", "\uFF1D1+1", "--1",
            "=HYPERLINK(\"http://evil\")",
        )
        formulas.forEach { assertEquals("'$it", formulaSafe(it), it) }
    }

    @Test
    fun aNumberALoneSignAndProseStay() {
        val numbers = listOf("-12.5", "+3", "-1,000.00", "-5%", " -7 ")
        val plain = numbers + listOf("-", "=", " + ", "@", "a=b", "x - y", "", "\u00E9")
        plain.forEach { assertEquals(it, formulaSafe(it), it) }
    }

    @Test
    fun everyFormOfATableHoldsTheSafeCell() {
        val block = table("=a", "b,c")

        assertEquals("h\th\n'=a\tb,c", tabSeparated(block))
        assertEquals("h,h\n'=a,\"b,c\"", commaSeparated(block))
        assertTrue(htmlOf(listOf(block)).contains(">'=a</td>"))
        assertEquals("h\th\n'=a\tb,c", readableText(listOf(block)))
    }

    @Test
    fun aBreakInsideACellNeverStartsARowOrACellOfItsOwn() {
        val block = table("a\t=b\n=c", "d;=e", "say \"hi\"")

        assertEquals("h\th\th\na =b =c\td;'=e\tsay \"hi\"", tabSeparated(block))
        assertEquals("h,h,h\na =b =c,\"d;'=e\",\"say \"\"hi\"\"\"", commaSeparated(block))
    }

    @Test
    fun noDelimiterSplitsAFormulaOutOfACell() {
        // A field of its own, whichever delimiter a spreadsheet splits at, that starts like a formula.
        // A sign with nothing after it runs nothing.
        val formulaField = Regex("""(^|[;,\t])[\s"]*[=+@](?![;,\t"]|$)""", RegexOption.MULTILINE)
        val tables = listOf(
            table("x;=cmd", "y, \"@a", "z"),
            table("x", "a ;\t +b"),
            table("x;", "=", "cmd"),
            table("=", "cmd"),
        )
        val forms = tables.flatMap { listOf(tabSeparated(it), commaSeparated(it), readableText(listOf(it))) } +
            tableMarkdown(table("x", source = "| x;=cmd | y,+a |\n|--|--|"))

        forms.forEach { assertFalse(formulaField.containsMatchIn(it), it) }
        assertEquals("h,h\n'=,cmd", commaSeparated(table("=", "cmd")))
    }

    @Test
    fun aNumberAfterADelimiterStays() {
        assertEquals("h\na;-5", tabSeparated(table("a;-5")))
        assertEquals("h\n\"1,-2\"", commaSeparated(table("1,-2")))
    }

    @Test
    fun aLineBreakInACellNeverBreaksTheCellOfTheFormattedForm() {
        val html = htmlOf(listOf(table("a\n=b\t@c")))

        assertFalse(html.contains("<br>"), html)
        assertTrue(html.contains(">a =b @c</td>"), html)
    }

    @Test
    fun aPasteCarriesNoKeyOfItsOwn() {
        assertEquals("a\\u001B[201~b\nc\\u000Dd\te\\u0000", pasteSafe("a\u001B[201~b\r\nc\rd\te\u0000"))
    }

    @Test
    fun aShortRowIsFilledToTheHeader() {
        val block = MarkdownBlock.Table(
            listOf(RichLine("a"), RichLine("b")),
            listOf(ColumnAlignment.Start, ColumnAlignment.End),
            listOf(listOf(RichLine("1"))),
            "",
        )

        assertEquals("a,b\n1,", commaSeparated(block))
    }

    @Test
    fun theMarkdownOfATableSplitsNoFormulaOut() {
        val block = table("x", source = "h | i\n--|--\n=1 | a\t=2\n| =3 |")

        assertEquals("h | i\n--|--\n'=1 | a =2\n| '=3 |", tableMarkdown(block))
    }

    @Test
    fun everyCellOfAMarkdownTableIsMadeSafe() {
        val cases = listOf(
            "| a | b |\n|--|--|\n| =1+1 | -5 |" to "| a | b |\n|--|--|\n| '=1+1 | -5 |",
            "a | b\n:-|-:\n=cmd | \uFF1Dx" to "a | b\n:-|-:\n'=cmd | '\uFF1Dx",
            "> | =a |\n> |---|\n> | @b |" to "> | '=a |\n> |---|\n> | '@b |",
            "| x \\| =y | **-12.5** |" to "| x \\| =y | **-12.5** |",
            "| `+1+1` | **=HYPERLINK()** | [=x](y) |" to "| '`+1+1` | '**=HYPERLINK()** | '[=x](y) |",
        )
        cases.forEach { (source, safe) -> assertEquals(safe, tableMarkdown(table("x", source = source))) }
    }

    /** Reads every run of lines with a pipe as a table of one column, at its real place, but none in [skipped]. */
    private fun parserSkipping(skipped: IntRange, start: (Int) -> Int = { it }) = MarkdownParser { source ->
        Regex("""(?:^\|.*\|$\n?)+""", RegexOption.MULTILINE).findAll(source)
            .filter { it.range.first !in skipped }
            .map { found ->
                val lines = found.value.trimEnd('\n').split('\n')
                val cells = lines.map { listOf(RichLine(it.trim('|', ' '))) }
                MarkdownBlock.Table(
                    cells.first(),
                    listOf(ColumnAlignment.Start),
                    cells.drop(2),
                    found.value.trimEnd('\n'),
                    start(found.range.first),
                )
            }
            .toList()
    }

    private val drawn = "| a |\n|---|\n| =1 |"
    private val twice = "```\n$drawn\n```\n\n$drawn\n"

    @Test
    fun theTableIsGuardedWhereItStandsAndNotAnEqualTextBeforeIt() {
        val copy = markdownCopy(twice, parserSkipping(skipped = 0..10))

        assertEquals("```\n$drawn\n```\n\n| a |\n|---|\n| '=1 |\n", copy)
    }

    @Test
    fun aTableWhosePlaceIsNotKnownGuardsEverythingFromThereOn() {
        val source = "$drawn\n\n$drawn"
        val safe = "| a |\n|---|\n| '=1 |"
        listOf<(Int) -> Int>({ -1 }, { it + 1 }, { 0 }).forEach { start ->
            assertEquals("$safe\n\n$safe", markdownCopy(source, parserSkipping(IntRange.EMPTY, start)))
        }
    }

    @Test
    fun htmlEscapesEveryTextAndCode() {
        val html = htmlOf(
            listOf(
                MarkdownBlock.Paragraph(RichLine("<img src=x> & \"q\"\nnext")),
                MarkdownBlock.Code("x", "</code><script>"),
                MarkdownBlock.Source("<b>"),
            ),
        )

        val pre = "<pre style=\"white-space: pre-wrap; font-family: monospace\">"
        assertEquals(
            "<p>&lt;img src=x&gt; &amp; &quot;q&quot;<br>next</p>" +
                "$pre<code>&lt;/code&gt;&lt;script&gt;</code></pre>" +
                "$pre<code>&lt;b&gt;</code></pre>",
            html,
        )
    }

    @Test
    fun aLinkLeadsOnlyToTheWebOrToMail() {
        fun link(target: String) =
            htmlOf(listOf(MarkdownBlock.Paragraph(RichLine("go", listOf(InlineSpan(0, 2, InlineStyle.Link(target)))))))

        assertEquals("<p><a href=\"https://a.example/?q=&quot;x\">go</a></p>", link("https://a.example/?q=\"x"))
        assertEquals("<p><a href=\"mailto:a@b.example\">go</a></p>", link("mailto:a@b.example"))
        val others = listOf("javascript:alert(1)", "file:///etc/passwd", "intent://x", "src/a.kt", "https://a b", "")
        (others + "https://a\u202E.example").forEach { assertEquals("<p>go</p>", link(it), it) }
    }

    @Test
    fun spansLieWithinEachOther() {
        val line = RichLine(
            "abcdef",
            listOf(
                InlineSpan(1, 3, InlineStyle.Italic),
                InlineSpan(0, 4, InlineStyle.Bold),
                InlineSpan(2, 6, InlineStyle.Code),
                InlineSpan(5, 9, InlineStyle.Strike),
            ),
        )

        assertEquals(
            "<p><strong>a<em>b<code style=\"font-family: monospace\">c</code></em>d</strong>ef</p>",
            htmlOf(listOf(MarkdownBlock.Paragraph(line))),
        )
    }

    @Test
    fun listsHeadingsAndQuotesKeepTheirForm() {
        fun item(marker: String, done: Boolean?, text: String) =
            MarkdownItem(marker, done, listOf(MarkdownBlock.Paragraph(RichLine(text))))
        val blocks = listOf(
            MarkdownBlock.Heading(2, RichLine("Title")),
            MarkdownBlock.Items(listOf(item("3.", null, "three"), item("4.", null, "four"))),
            MarkdownBlock.Items(listOf(item("\u2022", true, "done"), item("\u2022", false, "open"))),
            MarkdownBlock.Quote(listOf(MarkdownBlock.Paragraph(RichLine("said")))),
            MarkdownBlock.Rule,
        )

        assertEquals(
            "<h2>Title</h2><ol start=\"3\"><li>three</li><li>four</li></ol>" +
                "<ul><li>[x] done</li><li>[ ] open</li></ul><blockquote><p>said</p></blockquote><hr>",
            htmlOf(blocks),
        )
        assertEquals(
            "Title\n\n3. three\n4. four\n\n\u2022 [x] done\n\u2022 [ ] open\n\nsaid\n\n---",
            readableText(blocks),
        )
    }
}
