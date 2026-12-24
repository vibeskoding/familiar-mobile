@file:Suppress("StringShouldBeRawString") // reason: the breaks and control characters are the data under test

package com.vibeskoding.familiar.ui.system.render

import com.vibeskoding.familiar.core.render.AlertKind
import com.vibeskoding.familiar.core.render.ColumnAlignment
import com.vibeskoding.familiar.core.render.InlineSpan
import com.vibeskoding.familiar.core.render.InlineStyle
import com.vibeskoding.familiar.core.render.MarkdownBlock
import com.vibeskoding.familiar.core.render.RichLine
import com.vibeskoding.familiar.core.render.htmlOf
import com.vibeskoding.familiar.core.render.markdownCopy
import com.vibeskoding.familiar.core.render.readableText
import com.vibeskoding.familiar.core.render.spreadsheetSafe
import org.junit.jupiter.api.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertTrue

private const val DEEP = 1_000
private const val MIB = 1024 * 1024

private const val TICKS = "```"

class NativeMarkdownTest {
    private fun parse(source: String) = NativeMarkdown.parse(source)

    private inline fun <reified T : MarkdownBlock> single(source: String): T = assertIs<T>(parse(source).single())

    private fun line(source: String): RichLine = single<MarkdownBlock.Paragraph>(source).line

    @Test
    fun everyKindOfBlockIsRead() {
        val lines = listOf(
            "# T", "", "text", "", "> q", "", "- a", "- b", "", "---", "",
            "```kotlin x", "val a", "", "```", "", "    old",
        )
        val blocks = parse(lines.joinToString("\n"))
        assertEquals(MarkdownBlock.Heading(1, RichLine("T")), blocks[0])
        assertEquals(MarkdownBlock.Paragraph(RichLine("text")), blocks[1])
        assertEquals(MarkdownBlock.Quote(listOf(MarkdownBlock.Paragraph(RichLine("q")))), blocks[2])
        assertEquals(2, assertIs<MarkdownBlock.Items>(blocks[3]).items.size)
        assertEquals(MarkdownBlock.Rule, blocks[4])
        val code = blocks.filterIsInstance<MarkdownBlock.Code>().map { it.language to it.text }
        assertEquals(listOf("kotlin" to "val a\n", null to "old"), code)
        assertEquals(emptyList(), parse(""))
    }

    @Test
    fun aListKeepsItsNumbersAndItsTasks() {
        val numbered = single<MarkdownBlock.Items>("7) a\n8) b\n")
        assertEquals(listOf("7)", "8)"), numbered.items.map { it.marker })
        val tasks = single<MarkdownBlock.Items>(listOf("- [x] a", "- [ ] b", "- c").joinToString("\n"))
        assertEquals(listOf(true, false, null), tasks.items.map { it.isDone })
        assertEquals(MarkdownBlock.Paragraph(RichLine("a")), tasks.items.first().blocks.single())
    }

    @Test
    fun inlineStylesCoverExactlyTheirText() {
        val line = line("a **b *c*** `d*` ~~e~~ [f](http://g)")
        assertEquals("a b c d* e f", line.text)
        val styled = line.spans.associate { line.text.substring(it.start, it.end) to it.style }
        assertEquals(
            mapOf(
                "b c" to InlineStyle.Bold,
                "c" to InlineStyle.Italic,
                "d*" to InlineStyle.Code,
                "e" to InlineStyle.Strike,
                "f" to InlineStyle.Link("http://g"),
            ),
            styled,
        )
    }

    @Test
    fun rawHtmlIsText() {
        assertEquals("a <b onclick=x>b</b>", line("a <b onclick=x>b</b>").text)
        val script = listOf("<script>", "alert(1)", "</script>").joinToString("\n")
        val block = single<MarkdownBlock.Source>(script)
        assertEquals(script, block.text.trimEnd())
    }

    @Test
    fun aPictureIsItsTextAndItsAddress() {
        assertEquals("a cat (https://x/y.png)", line("![a cat](https://x/y.png)").text)
        assertEquals("https://x/y.png", line("![](https://x/y.png)").text)
    }

    @Test
    fun hiddenCharactersAreMarkedAndJoinersOfAScriptStay() {
        val line = line("a\u202eb")
        assertEquals(RichLine("""a\u202Eb""", listOf(InlineSpan(1, 7, InlineStyle.Hidden))), line)
        val persian = "\u0645\u06cc\u200c\u062e\u0648\u0627\u0647\u0645"
        assertEquals(persian, line(persian).text)
        assertEquals("""a\u200Cb""", line("a\u200cb").text)
        assertEquals("\u0645\\u200C\u062e", line("`\u0645\u200c\u062e`").text)
    }

    @Test
    fun aTableHasItsColumnsAndARaggedRowIsCutOrShort() {
        val source = listOf("| a | b | c |", "|:--|:-:|--:|", "| 1 | 2 | 3 | 4 |", """| `x\|y` |""").joinToString("\n")
        val table = single<MarkdownBlock.Table>(source)
        assertEquals(listOf("a", "b", "c"), table.header.map { it.text })
        assertEquals(listOf(ColumnAlignment.Start, ColumnAlignment.Centre, ColumnAlignment.End), table.alignments)
        assertEquals(listOf("1", "2", "3"), table.rows.first().map { it.text })
        assertEquals("x|y", table.rows.last().first().text)
        assertEquals(source.trimEnd(), table.source.trimEnd())
        assertEquals(emptyList(), single<MarkdownBlock.Table>("| a |\n|---|\n").rows)
    }

    @Test
    fun deepNestingKeepsItsTextWithoutDeepBlocks() {
        assertTrue("end" in parse(">".repeat(DEEP) + " end").toString())
        val emphasis = line("*a ".repeat(DEEP) + "end" + "*".repeat(DEEP))
        assertTrue("end" in emphasis.text)
    }

    @Test
    fun aLargeMessageIsReadWhole() {
        val word = "word *and* `code` "
        val text = single<MarkdownBlock.Paragraph>(word.repeat(MIB / word.length)).line.text
        assertEquals(MIB / word.length, Regex("word").findAll(text).count())
    }

    @Test
    fun aPathIsMarkedInTextAndInCodeButNotInALink() {
        val line = line("see `src/a.kt` or /etc/hosts or [/b/c.kt](http://x)")
        val paths = line.spans.filter { it.style is InlineStyle.Path }.map { line.text.substring(it.start, it.end) }
        assertEquals(listOf("src/a.kt", "/etc/hosts"), paths)
    }

    @Test
    fun onlyAPathOutsideTheProjectHasANoteBehindIt() {
        val line = line("**`/etc/hosts` b** /p/a.kt /etc/x.y")
        val noted = withNotes(line, "/p", "!")
        assertEquals("/etc/hosts! b /p/a.kt /etc/x.y!", noted.text)
        val texts = noted.spans.map { noted.text.substring(it.start, it.end) }
        assertEquals(listOf("/etc/hosts", "/etc/hosts! b", "/etc/hosts", "/p/a.kt", "/etc/x.y"), texts)
        assertEquals(line, withNotes(line, project = null, note = "!"))
    }

    @Test
    fun theTableThatIsGuardedIsTheOneThatIsDrawnAsATable() {
        val table = "a | b\n--|--\n=1 | 2"
        val source = "$TICKS\n$table\n$TICKS\n\n$table"
        val safe = "a | b\n--|--\n'=1 | 2"

        assertEquals("$TICKS\n$table\n$TICKS\n\n$safe", markdownCopy(source, NativeMarkdown))
    }

    @Test
    fun aTableInAListOrAQuoteIsGuardedToo() {
        val source = listOf("- item", "", "  | a |", "  |---|", "  | =1 |", "", "> | b |", "> |---|", "> | **=2** |")
        val safe = listOf("- item", "", "  | a |", "  |---|", "  | '=1 |", "", "> | b |", "> |---|", "> | '**=2** |")

        val copy = markdownCopy(source.joinToString("\n"), NativeMarkdown)

        assertEquals(safe.joinToString("\n"), copy)
    }

    @Test
    fun onlySpacesAndTabsMayStandBesideAClosingFence() {
        for (other in listOf("\u00A0", "\uFEFF", " x")) {
            val code = NativeMarkdown.parse("$TICKS\nnpm test\n$TICKS$other\ndeploy\n$TICKS").single()
            val text = (code as MarkdownBlock.Code).text.trimEnd('\n')
            assertEquals("npm test\n$TICKS$other\ndeploy", text, other)
        }
        val closed = NativeMarkdown.parse("$TICKS\nnpm test\n $TICKS \t\nafter")
        assertEquals(2, closed.size)
    }

    @Test
    fun aQuoteThatStartsWithAMarkIsANote() {
        val note = single<MarkdownBlock.Quote>("> [!NOTE]\n> read this")

        assertEquals(AlertKind.Note, note.alert)
        assertEquals(listOf(MarkdownBlock.Paragraph(RichLine("read this"))), note.blocks)
        assertEquals(AlertKind.Caution, single<MarkdownBlock.Quote>("> [!caution]\n>\n> hot").alert)
        assertEquals(1, single<MarkdownBlock.Quote>("> [!TIP]\n>\n> one").blocks.size)
    }

    @Test
    fun aMarkAloneEscapedOrLaterStaysAQuote() {
        val sources = listOf("> [!NOTE]", "> \\[!NOTE]\n> x", "> x\n> [!NOTE]", "> [!NOTE] same", "> [!NO]\n> x")
        for (source in sources) {
            val quote = single<MarkdownBlock.Quote>(source)
            assertEquals(null, quote.alert, source)
            assertTrue("[!" in quote.blocks.toString(), source)
        }
    }

    @Test
    fun brokenCsvBlocksAreReadAsCodeAndEveryCopyOfThemIsGuarded() {
        val broken = listOf("a,\"open\n=1+1,b", "\"", "\"\"\",;=x", "=a\"b,\"c\n\n,,,\n\t@z", "")
        for (language in listOf("csv", "TSV")) {
            for (text in broken) {
                val source = "```$language\n$text\n```"
                val blocks = parse(source)
                assertIs<MarkdownBlock.Code>(blocks.single())
                val copies = listOf(
                    spreadsheetSafe(language, text),
                    readableText(blocks),
                    htmlOf(blocks),
                    markdownCopy(source, NativeMarkdown),
                )
                for (copy in copies) {
                    assertTrue(copy.lines().none { it.startsWith("=1") || it.startsWith("=a") }, copy)
                    assertTrue(",;=x" !in copy && "\t@z" !in copy, copy)
                }
            }
        }
    }
}
