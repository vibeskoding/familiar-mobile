package com.vibeskoding.familiar.core.digest

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

// reason: the escape sequences are the test data (separators, white space)
@Suppress("StringShouldBeRawString")
class DigestMessageTest {
    private val block =
        "{\"v\":1,\"items\":[{\"kind\":\"question\",\"id\":\"O-4\",\"text\":\"Allow?\"," +
            "\"options\":[{\"label\":\"yes\"}]}]}"

    private fun fenced(open: String = "```familiar-digest", close: String = "```") = "$open\n$block\n$close"

    private fun keys(text: String?) = readDigestMessage(text).items.map { it.key }

    @Test
    fun anEmptyOrNonTextReplyHoldsNothing() {
        for (text in listOf(null, "", "plain", "familiar-digest in a sentence")) {
            assertEquals(MessageSource.None, readDigestMessage(text).source, text)
        }
    }

    @Test
    fun theFenceNeedsTheExactTagAndAtMostThreeSpacesOfIndent() {
        assertEquals(listOf("q:O-4"), keys(fenced()))
        assertEquals(listOf("q:O-4"), keys(fenced("~~~familiar-digest", "~~~")))
        assertEquals(listOf("q:O-4"), keys(fenced("   ```familiar-digest", "   ```")))
        assertEquals(emptyList(), keys(fenced("    ```familiar-digest", "    ```")))
        assertEquals(emptyList(), keys(fenced("\t```familiar-digest")))
        assertEquals(emptyList(), keys(fenced("```Familiar-Digest")))
        assertEquals(emptyList(), keys(fenced("```familiar-digest-2")))
        assertEquals(emptyList(), keys("> ```familiar-digest\n> $block\n> ```"))
    }

    @Test
    fun theInfoStringIsTrimmedWithJavaScriptWhiteSpace() {
        assertEquals(listOf("q:O-4"), keys(fenced("```familiar-digest\u00a0")))
        assertEquals(listOf("q:O-4"), keys(fenced("```\u3000familiar-digest")))
        assertEquals(emptyList(), keys(fenced("```familiar-digest\u200b")))
        assertEquals(emptyList(), keys(fenced("```familiar-digest\u0085")))
        assertEquals(emptyList(), keys(fenced("```familiar-digest\u2028")), "a line separator in the opening line")
    }

    @Test
    fun aClosingFenceNeedsTheSameCharacterAndNothingAfterIt() {
        val unclosed = listOf(BlockNote.Unclosed)
        assertEquals(unclosed, readDigestMessage(fenced(close = "~~~")).notes)
        assertEquals(unclosed, readDigestMessage(fenced("~~~familiar-digest", "```")).notes)
        assertEquals(unclosed, readDigestMessage(fenced(close = "``` x")).notes)
        assertEquals(unclosed, readDigestMessage(fenced(close = "\t```")).notes)
        assertEquals(listOf("q:O-4"), keys(fenced(close = "``````")))
        assertEquals(listOf("q:O-4"), keys(fenced(close = "```\t ")))
    }

    @Test
    fun aBacktickFenceMayNotHoldABacktickInItsInfoString() {
        assertEquals(emptyList(), keys(fenced("```familiar-digest`")))
        assertEquals(emptyList(), keys(fenced("~~~familiar-digest`", "~~~")))
    }

    @Test
    fun linesEndAtCrLfLfOrALoneCr() {
        assertEquals(listOf("", "a", "b", "c", ""), splitLines("\r\na\nb\rc\r\n"))
        assertEquals(listOf("a", "", "b"), splitLines("a\r\rb"))
        assertEquals(listOf(""), splitLines(""))
        assertEquals(listOf("a\u2028b\u0085c"), splitLines("a\u2028b\u0085c"))
        assertEquals(listOf("q:O-4"), keys(fenced().replace("\n", "\r")))
    }

    @Test
    fun aBlockNoteSaysWhyABlockWasNotUsed() {
        val text = "```familiar-digest\n{\"v\":2,\"items\":[]}\n```\n" +
            "```familiar-digest\nnope\n```\n```familiar-digest\n{\"v\":2.0}"
        val message = readDigestMessage(text)
        assertEquals(listOf(BlockNote.OtherVersion(2.0), BlockNote.Unreadable, BlockNote.Unclosed), message.notes)
        assertEquals(MessageSource.Fence, message.source)
    }

    @Test
    fun aRepeatedKeyAcrossBlocksKeepsNoneOfItsItems() {
        val message = readDigestMessage(fenced() + "\n" + fenced())
        assertEquals(emptyList(), message.items)
        val duplicate = InvalidItem(-1, "key", InvalidReason.Duplicate)
        assertEquals(listOf(duplicate, duplicate), message.invalid)
    }

    @Test
    fun theNumberedListGivesDecisionsOnlyAndTheLastLineOfANumberWins() {
        val message = readDigestMessage("Decided for you\n1. a\n2. b\n1. c\n0. z\n3.  \n4. d")
        assertEquals(MessageSource.Text, message.source)
        assertEquals(listOf("d:2" to "b", "d:1" to "c", "d:4" to "d"), message.items.map { it.key to it.text })
        assertTrue(message.items.all { it is DigestDecision && it.fromList && it.undoable })
    }

    @Test
    fun theHeadingFormsAreTheOnesTheSpecNames() {
        val headings = listOf(
            "Decided for you",
            "decided for you:",
            "## Decided for you",
            "###### Decided for you",
            "**Decided for you**",
            "   DECIDED FOR YOU",
            "\u00a0Decided for you",
        )
        for (heading in headings) assertEquals(listOf("d:1"), keys("$heading\n1. a"), heading)
        val notHeadings = listOf(
            "    Decided for you",
            "####### Decided for you",
            "#Decided for you",
            "- Decided for you",
            "> Decided for you",
            "Decided for you now",
            "Decided for you:**",
        )
        for (heading in notHeadings) assertEquals(emptyList(), keys("$heading\n1. a"), heading)
    }

    @Test
    fun aListLineNeedsASeparatorAndNoLineSeparatorInItsText() {
        assertEquals(listOf("d:1"), keys("Decided for you\n1.\u00a0a"))
        assertEquals(listOf("d:1"), keys("Decided for you\n1.  \u2028x\n"), "white space may hold the separator")
        assertEquals(listOf("d:1"), keys("Decided for you\n1. a\n2. a\u2028b"))
        assertEquals(listOf("d:3", "d:4", "d:5", "d:6"), keys("Decided for you\n#3 a\n#4: b\n#5. c\n#6) d\n#7x e"))
        assertEquals(
            listOf("d:7", "d:123456789"),
            keys("Decided for you\n000000007. a\n123456789. b\n1234567890. c"),
        )
    }

    @Test
    fun theListEndsAtAFenceAndASecondHeadingIsReadOnlyWhenTheFirstGaveNothing() {
        assertEquals(listOf("d:1"), keys("Decided for you\n1. a\n```\n2. b\n```"))
        assertEquals(listOf("d:1"), keys("Decided for you\nnone\n\nDecided for you\n1. a"))
        assertEquals(listOf("d:1"), keys("Decided for you\n1. a\n\nDecided for you\n2. b"))
        assertEquals(listOf("d:3"), keys("Decided for you\n0. a\n\nDecided for you\n3. b"))
        assertEquals(emptyList(), keys("```\nDecided for you\n1. a"))
    }

    @Test
    fun hostileTextIsReadInLinearTime() {
        val n = 300_000
        val shapes = listOf(
            " ".repeat(n) + "Decided for you",
            "#".repeat(n) + " Decided for you",
            "```\n".repeat(n / 4),
            "`".repeat(n),
            "Decided for you\n1." + " ".repeat(n) + "\n",
            "Decided for you\n" + "1. a\n".repeat(n / 5),
            "familiar-digest ".repeat(n / 16),
            "\n".repeat(n),
            "```familiar-digest\n" + "[".repeat(n) + "\n```",
        )
        for (text in shapes) readDigestMessage(text)
    }
}
