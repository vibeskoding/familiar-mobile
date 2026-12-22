package com.vibeskoding.familiar.core.text

import kotlin.test.Test
import kotlin.test.assertEquals

// reason: the escape sequences are the test data (control characters, JSON escapes)
@Suppress("StringShouldBeRawString")
class CleanNameTest {
    private val smile = "\uD83D\uDE00"

    @Test
    fun nullAndEmptyAreTheEmptyName() {
        assertEquals("", cleanName(null))
        assertEquals("", cleanName(""))
        assertEquals("", cleanName("   \n\t "))
    }

    @Test
    fun whitespaceCollapsesAndTheEndsAreTrimmed() {
        assertEquals("a b c", cleanName("  a\t\t b \r\n c  "))
    }

    @Test
    fun everyJavaScriptWhitespaceCharacterIsASpace() {
        val whitespace = "\u000b\u000c\u00a0\u1680\u2000\u2005\u200a\u2028\u2029\u202f\u205f\u3000\ufeff"
        for (char in whitespace) assertEquals("a b", cleanName("a${char}b"), "U+" + char.code.toString(16))
    }

    @Test
    fun charactersThatAreNotJavaScriptWhitespaceAreRemovedNotSpaced() {
        for (char in listOf('\u0085', '\u001c', '\u200b', '\u2060', '\u00ad', '\u061c')) {
            assertEquals("ab", cleanName("a${char}b"), "U+" + char.code.toString(16))
        }
    }

    @Test
    fun theMongolianVowelSeparatorIsNeitherWhitespaceNorInvisible() {
        assertEquals("a\u180eb", cleanName("a\u180eb"))
    }

    @Test
    fun controlsAndBidiOverridesAreRemoved() {
        assertEquals("a[31m bc", cleanName("a\u001b[31m\r\nb\u202ec"))
        assertEquals("abc", cleanName("a\u2066b\u2069c"))
        assertEquals("ab", cleanName("a\u007fb"))
    }

    @Test
    fun anInvisibleCharacterBetweenSpacesDoesNotLeaveTwo() {
        assertEquals("a b", cleanName("a \u200b b"))
        assertEquals("a", cleanName("\u200b a \u200b"))
    }

    @Test
    fun tagCharactersAreRemovedAsAPair() {
        assertEquals("ab", cleanName("a\uDB40\uDC41b"))
        assertEquals("a\uDB40b", cleanName("a\uDB40b"))
        assertEquals("a\uDB40\uDC80b", cleanName("a\uDB40\uDC80b"))
    }

    @Test
    fun joinersAndRightToLeftTextStay() {
        val family = "\uD83D\uDC68\u200d\uD83D\uDC69\u200d\uD83D\uDC67"
        assertEquals(family, cleanName(family))
        assertEquals("\u0645\u06cc\u200c\u062e", cleanName("\u0645\u06cc\u200c\u062e"))
        assertEquals("日本語 $smile", cleanName("日本語 $smile"))
    }

    @Test
    fun noLengthIsCut() {
        for (length in listOf(199, 200, 201, 300, 5000)) {
            assertEquals("x".repeat(length), cleanName("x".repeat(length)), "length=$length")
        }
        assertEquals(smile.repeat(150), cleanName(smile.repeat(150)))
        assertEquals("x".repeat(199) + smile, cleanName("x".repeat(199) + smile))
        assertEquals("x".repeat(200) + " y", cleanName("x".repeat(200) + "   y"))
    }

    @Test
    fun aLeadingDashAndAnEqualsSignStay() {
        assertEquals("--dangerously-skip-permissions", cleanName("--dangerously-skip-permissions"))
        assertEquals("-p", cleanName("  -p  "))
        assertEquals("-p", cleanName("\u200b-p"))
        assertEquals("a=b=c", cleanName("a=b=c"))
    }

    @Test
    fun aLoneSurrogateAtTheEndOfAShortNameIsKept() {
        assertEquals("a\uD83D", cleanName("a\uD83D"))
    }

    @Test
    fun cleaningIsIdempotent() {
        for (raw in listOf("  a\u202eb \n", smile.repeat(150), "x".repeat(250), "a\uDB40\uDC41 b")) {
            assertEquals(cleanName(raw), cleanName(cleanName(raw)))
        }
    }
}
