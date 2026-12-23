package com.vibeskoding.familiar.core.digest

import com.vibeskoding.familiar.core.text.isBlankJs
import com.vibeskoding.familiar.core.text.isJsSpace
import com.vibeskoding.familiar.core.text.trimJs
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

// reason: the escape sequences are the test data (control, bidi and invisible characters)
@Suppress("StringShouldBeRawString")
class DigestCharsTest {
    private fun cp(codePoint: Int): String = buildString {
        if (codePoint > 0xffff) {
            val offset = codePoint - 0x10000
            append((0xd800 + (offset shr 10)).toChar())
            append((0xdc00 + (offset and 0x3ff)).toChar())
        } else {
            append(codePoint.toChar())
        }
    }

    private fun unsafe(codePoint: Int): Boolean = hasUnsafe("a${cp(codePoint)}b")

    @Test
    fun theWhitespaceSetIsExactlyJavaScripts() {
        val expected = (0x09..0x0d) + 0x20 + 0xa0 + 0x1680 + (0x2000..0x200a) + 0x2028 + 0x2029 + 0x202f + 0x205f +
            0x3000 + 0xfeff
        val actual = (0..0xffff).filter { it.toChar().isJsSpace() }
        assertEquals(expected, actual)
    }

    @Test
    fun trimmingUsesThatSetAndNotKotlins() {
        assertEquals("a", "\u3000\ufeff a\u00a0\u2029".trimJs())
        assertEquals("\u0085a\u0085", "\u0085a\u0085".trimJs(), "U+0085 is not JavaScript white space")
        assertEquals("\u001ca", "\u001ca".trimJs(), "U+001C is not either")
        assertEquals("\u180e", "\u180e".trimJs(), "U+180E has not been white space since Unicode 6.3")
        assertTrue("\u2003\u3000".isBlankJs())
        assertTrue("".isBlankJs())
        assertFalse("\u200b".isBlankJs())
    }

    @Test
    fun everyControlAndSeparatorIsUnsafeAndTheirNeighboursAreNot() {
        for (codePoint in (0..0x1f) + (0x7f..0x9f) + listOf(0x2028, 0x2029, 0x2800, 0xfff9, 0xfffa, 0xfffb, 0xfff8)) {
            assertTrue(unsafe(codePoint), codePoint.toString(16))
        }
        for (codePoint in listOf(0x20, 0x7e, 0xa0, 0xa1, 0x2027, 0x27ff, 0x2801, 0xfffc, 0x1f600, 0x10ffff)) {
            assertFalse(unsafe(codePoint), codePoint.toString(16))
        }
    }

    @Test
    fun everyDefaultIgnorableRangeIsUnsafeAtBothEndsAndSafeBesideIt() {
        val ranges = listOf(
            0xad..0xad, 0x34f..0x34f, 0x61c..0x61c, 0x115f..0x1160, 0x17b4..0x17b5, 0x180b..0x180f, 0x200b..0x200f,
            0x202a..0x202e, 0x2060..0x206f, 0x3164..0x3164, 0xfe00..0xfe0f, 0xfeff..0xfeff, 0xffa0..0xffa0,
            0xfff0..0xfff8, 0x1bca0..0x1bca3, 0x1d173..0x1d17a, 0xe0000..0xe0fff,
        )
        for (range in ranges) {
            val name = range.first.toString(16)
            assertTrue(unsafe(range.first), "first of $name")
            assertTrue(unsafe(range.last), "last of $name")
            val before = range.first - 1
            val after = range.last + 1
            if (before > 0x2029 && ranges.none { before in it }) assertFalse(unsafe(before), "before $name")
            if (after !in 0xfff9..0xfffb && ranges.none { after in it }) assertFalse(unsafe(after), "after $name")
        }
    }

    @Test
    fun aLoneSurrogateIsUnsafeAndAPairIsNot() {
        assertTrue(hasUnsafe("a\ud800"))
        assertTrue(hasUnsafe("\udc00b"))
        assertTrue(hasUnsafe("\udc00\ud800"))
        assertFalse(hasUnsafe("\ud83d\ude00"))
        assertFalse(hasUnsafe("x\ud83d\ude00y"))
    }

    @Test
    fun theEmojiSelectorIsSafeOnlyDirectlyAfterAPictographicCharacter() {
        assertFalse(hasUnsafe("\u2764\ufe0f"))
        assertFalse(hasUnsafe("\u00a9\ufe0f"))
        assertFalse(hasUnsafe("\ud83d\udc4d\ufe0f"), "an astral pictograph")
        assertFalse(hasUnsafe("\u2764\ufe0e"))
        val unsafe = listOf(
            "a\ufe0f",
            "1\ufe0f\u20e3",
            "\ufe0f",
            " \ufe0f",
            "\u2764\ufe0f\ufe0f",
            "\u2764\u200d\ufe0f",
            "\u2764\ufe00",
        )
        for (text in unsafe) assertTrue(hasUnsafe(text), text)
    }

    @Test
    fun ordinaryTextInManyScriptsIsSafeAndAJoinerIsNot() {
        val safe = listOf(
            "caf\u00e9",
            "e\u0301",
            "\u05e9\u05dc\u05d5\u05dd",
            "\u0645\u0631\u062d\u0628\u0627",
            "\u4f60\u597d",
            "x y",
        )
        for (text in safe) assertFalse(hasUnsafe(text), text)
        assertTrue(hasUnsafe("\ud83d\udc68\u200d\ud83d\udc69"), "a zero-width joiner is hidden")
    }

    @Test
    fun anIdIsAsciiAndNeedsAFirstAlphanumeric() {
        for (id in listOf("O-4", "Q.1", "a:b", "0", "A", "a_b", "A:", "x".repeat(10_000))) {
            assertTrue(
                isDigestId(id),
                id,
            )
        }
        val bad = listOf("", "-x", ".x", ":x", "_x", "a b", "a\n", "\u00d6", "\uff10", "a/b", "a#b")
        for (id in bad) assertFalse(isDigestId(id), id)
    }

    @Test
    fun theLetterAndNumberTableCoversTheScriptsTheMentionRuleNeeds() {
        val inside =
            listOf('a'.code, 'Z'.code, '5'.code, 0xe9, 0x3b1, 0x434, 0x5e9, 0x645, 0x4f60, 0x663, 0xb2, 0x2160, 0xbd)
        for (codePoint in inside + listOf(0x1d400, 0x20000)) {
            assertTrue(
                isLetterOrNumber(codePoint),
                codePoint.toString(16),
            )
        }
        val outside = listOf('_'.code, '.'.code, '@'.code, ' '.code, '-'.code, '$'.code, 0x301, 0x1f600, 0x2764)
        for (codePoint in outside) assertFalse(isLetterOrNumber(codePoint), codePoint.toString(16))
    }

    @Test
    fun codePointHelpersHandlePairsAndLoneSurrogates() {
        assertEquals(0x1f600, "\ud83d\ude00".codePointAtUnit(0))
        assertEquals(0xd83d, "\ud83dx".codePointAtUnit(0))
        assertEquals(0xde00, "\ude00".codePointAtUnit(0))
        assertEquals(0x1f600, "a\ud83d\ude00".codePointBeforeUnit(3))
        assertEquals(0xde00, "\ude00".codePointBeforeUnit(1))
        assertNull("a".codePointBeforeUnit(0))
        assertEquals(2, unitsOf(0x1f600))
        assertEquals(1, unitsOf(0xffff))
    }
}
