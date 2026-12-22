package com.vibeskoding.familiar.core.digest

import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue

// reason: the escape sequences are the test data (white space, surrogates)
@Suppress("StringShouldBeRawString")
class DigestRoutingTest {
    @Test
    fun aMentionAfterACommaBracketQuoteOrSpaceCounts() {
        val mentions =
            listOf(
                "yes,@file",
                "(@file)",
                "\"@file\"",
                "[@file]",
                "@file",
                "see @src/a.js now",
                "-@x",
                "@@x",
                "\ud83d\ude00@x",
            )
        for (label in mentions) assertTrue(needsComposer(label), label)
    }

    @Test
    fun aMentionInsideAWordOrAnAddressDoesNot() {
        val plain = listOf("user@host", "a@b.com", "x.@file", "_@x", "1@x", "@", "a @", "@ x", "@\u3000x", "a@b@c")
        for (label in plain) assertFalse(needsComposer(label), label)
    }

    @Test
    fun aLetterOrNumberOfAnyScriptBeforeTheAtMakesItPartOfAWord() {
        val bmp =
            listOf(
                "\u00e9@x",
                "\u03b1@x",
                "\u0434@x",
                "\u05e9@x",
                "\u0645@x",
                "\u4f60@x",
                "\u0663@x",
                "\u00b2@x",
                "\u2160@x",
            )
        for (label in bmp) assertFalse(needsComposer(label), label)
        for (label in listOf("\ud835\udc00@x", "\ud840\udc00@x", "\ud835\udfd8@x")) {
            assertFalse(needsComposer(label), "astral letter or digit: $label")
        }
        assertTrue(needsComposer("\udc00@x"), "a lone surrogate is not a letter")
    }

    @Test
    fun theImageTokenNeedsADigit() {
        assertTrue(needsComposer("[Image #1]"))
        assertTrue(needsComposer("see [Image #12] here"))
        assertTrue(needsComposer("[Image #x] [Image #3]"), "a second occurrence is found")
        val near = listOf(
            "[Image #]",
            "[Image #x]",
            "[image #1]",
            "Image #1",
            "[Image 1]",
            "[Image  #1]",
            "[Image #\u0661]",
        )
        for (label in near) assertFalse(needsComposer(label), label)
    }

    @Test
    fun aSlashOrBangAfterWhiteSpaceStartsACommand() {
        for (label in listOf("/compact", "  /x", "\u00a0!x", "\u3000/x", "/", "!", "!!")) {
            assertTrue(
                needsComposer(label),
                label,
            )
        }
        for (label in listOf("a/b", "yes!", "1/2", " a /b", "\u200b/x", "\u00ad!x")) {
            assertFalse(
                needsComposer(label),
                label,
            )
        }
        assertTrue(needsComposer("\ufeff/x"), "U+FEFF is white space, as in JavaScript")
    }

    @Test
    fun theLengthThresholdCountsCodeUnits() {
        assertFalse(needsComposer("a".repeat(REVIEW_LABEL_UNITS - 1)))
        assertFalse(needsComposer("a".repeat(REVIEW_LABEL_UNITS)))
        assertTrue(needsComposer("a".repeat(REVIEW_LABEL_UNITS + 1)))
        assertFalse(needsComposer("\ud83d\ude00".repeat(REVIEW_LABEL_UNITS / 2)))
        assertTrue(needsComposer("\ud83d\ude00".repeat(REVIEW_LABEL_UNITS / 2) + "a"))
        assertTrue(needsComposer("a".repeat(500_000)), "a very long label is only routed, never cut")
    }

    @Test
    fun aLineFeedNeedsTheComposerAndOrdinaryLabelsDoNot() {
        assertTrue(needsComposer("a\nb"))
        for (label in listOf("yes", "no", "Use Mermaid", "caf\u00e9", "\u4f60\u597d", "10%", "x: y", "")) {
            assertFalse(needsComposer(label), label)
        }
    }

    @Test
    fun aHostileLabelIsReadInLinearTime() {
        assertTrue(needsComposer("a@".repeat(200_000)), "long, so a draft; the point is that it ends")
        assertTrue(needsComposer(" ".repeat(300_000) + "/x"))
        assertTrue(needsComposer("[Image #".repeat(30_000)))
    }
}
