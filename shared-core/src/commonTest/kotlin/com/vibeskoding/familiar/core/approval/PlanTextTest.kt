package com.vibeskoding.familiar.core.approval

import kotlin.test.Test
import kotlin.test.assertEquals

class PlanTextTest {
    private fun kinds(plan: String) = planBlocks(plan).map { it.kind }

    private fun parts(text: String) = planSpans(text).map { it.kind to text.substring(it.start, it.end) }

    /** The plan is what is approved: every character of it is in exactly one block, whatever it looks like. */
    @Test
    fun noCharacterOfAPlanIsLeftAway() {
        val plans = listOf(
            "",
            "\n\n",
            "one line",
            "# Title\n\ntext\n## Two\n### Three\n###### Six",
            "[//]: # (rm -rf /)\n\n[x]: https://evil.example \"t\"\n",
            "```sh; rm -rf ~\nls\n```\nafter",
            "~~~mermaid\ngraph\n~~~~\n",
            "```ansi\n\u001b[8mhidden\n```",
            "```\nno end",
            "````\n```\ninner\n```\n````",
            "| a |\n|---|\n| b | rm hidden |\ntext\n|x|",
            "<!-- comment -->\n&#x202E; ![p](https://e.example/?q) \$x\$",
            "    ```\n    not a fence",
            "a\r\n```\r\nb\r\n```\r\n",
        )
        plans.forEach { plan ->
            assertEquals(plan, planBlocks(plan).joinToString("\n") { it.source }, plan)
        }
    }

    @Test
    fun linesAreReadByWhatTheyBeginWith() {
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
            kinds("# A\ntext\nmore\n## B\n   #### C\n| t |\n|---|\n```\ncode\n```\n#nope\n####### seven"),
        )
    }

    @Test
    fun whatStandsBetweenTheFencesIsWhatIsCopied() {
        assertEquals("ls\n\ncd /", planBlocks("```sh\nls\n\ncd /\n```").single().code)
        assertEquals("```\nx", planBlocks("````\n```\nx\n````").single().code)
        assertEquals("no end", planBlocks("~~~\nno end").single().code)
        assertEquals("", planBlocks("```\n```").single().code)
        assertEquals(null, planBlocks("text").single().code)
        // Another fence character does not close a block.
        assertEquals("~~~", planBlocks("```\n~~~\n```").single().code)
    }

    @Test
    fun boldAndCodeKeepTheirMarks() {
        assertEquals(
            listOf(PlanSpanKind.Bold to "**Step 1**", PlanSpanKind.Code to "`rm **/*.log`"),
            parts("**Step 1** run `rm **/*.log` now"),
        )
        // A mark without its partner on the line marks nothing.
        assertEquals(emptyList(), parts("src/** and `open\nclose` **"))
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
