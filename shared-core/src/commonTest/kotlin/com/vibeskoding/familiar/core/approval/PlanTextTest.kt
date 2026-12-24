package com.vibeskoding.familiar.core.approval

import kotlin.test.Test
import kotlin.test.assertEquals

class PlanTextTest {
    private fun lines(vararg line: String) = line.joinToString("\n")

    private fun kinds(plan: String) = planBlocks(plan).map { it.kind }

    private fun parts(text: String) = planSpans(text).map { it.kind to text.substring(it.start, it.end) }

    /** The plan is what is approved: every character of it is in exactly one block, whatever it looks like. */
    @Test
    fun noCharacterOfAPlanIsLeftAway() {
        val plans = listOf(
            "",
            lines("", "", ""),
            "one line",
            lines("# Title", "", "text", "## Two", "### Three", "###### Six"),
            lines("[//]: # (rm -rf /)", "", "[x]: https://evil.example \"t\"", ""),
            lines("```sh; rm -rf ~", "ls", "```", "after"),
            lines("~~~mermaid", "graph", "~~~~", ""),
            lines("```ansi", "\u001b[8mhidden", "```"),
            lines("```", "no end"),
            lines("````", "```", "inner", "```", "````"),
            lines("| a |", "|---|", "| b | rm hidden |", "text", "|x|"),
            lines("<!-- comment -->", "&#x202E; ![p](https://e.example/?q) \$x\$"),
            lines("    ```", "    not a fence"),
            lines("a\r", "```\r", "b\r", "```\r", ""),
        )
        plans.forEach { plan ->
            assertEquals(plan, planBlocks(plan).joinToString("\n") { it.source }, plan)
        }
    }

    @Test
    fun linesAreReadByWhatTheyBeginWith() {
        val plan = lines(
            "# A",
            "text",
            "more",
            "## B",
            "   #### C",
            "| t |",
            "|---|",
            "```",
            "code",
            "```",
            "#nope",
            "####### seven",
        )
        assertEquals(
            listOf(
                PlanBlockKind.HeadingLarge,
                PlanBlockKind.Prose,
                PlanBlockKind.HeadingMedium,
                PlanBlockKind.HeadingSmall,
                PlanBlockKind.Table,
                PlanBlockKind.Code,
                PlanBlockKind.Prose,
            ),
            kinds(plan),
        )
    }

    @Test
    fun whatStandsBetweenTheFencesIsWhatIsCopied() {
        assertEquals(lines("ls", "", "cd /"), planBlocks(lines("```sh", "ls", "", "cd /", "```")).single().code)
        assertEquals(lines("```", "x"), planBlocks(lines("````", "```", "x", "````")).single().code)
        assertEquals("no end", planBlocks(lines("~~~", "no end")).single().code)
        assertEquals("", planBlocks(lines("```", "```")).single().code)
        assertEquals(null, planBlocks("text").single().code)
        // Another fence character does not close a block.
        assertEquals("~~~", planBlocks(lines("```", "~~~", "```")).single().code)
    }

    @Test
    fun boldAndCodeKeepTheirMarks() {
        assertEquals(
            listOf(PlanSpanKind.Bold to "**Step 1**", PlanSpanKind.Code to "`rm **/*.log`"),
            parts("**Step 1** run `rm **/*.log` now"),
        )
        // A mark without its partner on the line marks nothing.
        assertEquals(emptyList(), parts(lines("src/** and `open", "close` **")))
        assertEquals(emptyList(), parts(""))
    }

    @Test
    fun aWebAddressIsFoundWithoutThePunctuationAroundIt() {
        fun addresses(text: String) = parts(text).filter { it.first == PlanSpanKind.Link }.map { it.second }
        assertEquals(listOf("https://evil.example/x"), addresses("[safe](https://evil.example/x \"t\")."))
        assertEquals(listOf("http://a.example/(b)"), addresses("(see http://a.example/(b))"))
        assertEquals(listOf("https://a.example"), addresses("**https://a.example**, <https://a.example>").distinct())
        // A path, a bare scheme and an address with an escaped character are not offered.
        assertEquals(emptyList(), addresses("src/a.kt ftp://x javascript:alert(1) https://ex\\u0430mple.com"))
    }
}
