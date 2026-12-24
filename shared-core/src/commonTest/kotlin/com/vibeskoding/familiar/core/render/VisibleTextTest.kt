package com.vibeskoding.familiar.core.render

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertSame
import kotlin.test.assertTrue

private const val MANY = 200_000

class VisibleTextTest {
    private fun shown(raw: String): String = visibleText(raw).text

    private fun of(vararg codePoints: Int): String = buildString {
        for (codePoint in codePoints) {
            if (codePoint > 0xffff) {
                append(((codePoint - 0x10000) shr 10).plus(0xd800).toChar())
                append(((codePoint - 0x10000) and 0x3ff).plus(0xdc00).toChar())
            } else {
                append(codePoint.toChar())
            }
        }
    }

    @Test
    fun aHiddenCharacterIsAnEscapeWithAMark() {
        val seen = visibleText("rm " + of(0x202e) + "x")
        assertEquals("rm \\u202Ex", seen.text)
        assertEquals(listOf(TextMark(3, 9)), seen.marks)
    }

    @Test
    fun everyKindOfHiddenCharacterIsShown() {
        val hidden = listOf(
            0x0, 0x8, 0xb, 0xd, 0x1b, 0x1f, 0x7f, 0x85, 0x9b, 0xad, 0x34f, 0x61c, 0x200b, 0x200c, 0x200d, 0x200e,
            0x2028, 0x2029, 0x202a, 0x2060, 0x2066, 0x2069, 0x2800, 0x3164, 0xfe0f, 0xfeff, 0xfff9, 0xd800, 0xdc00,
        )
        for (codePoint in hidden) {
            val hex = codePoint.toString(16).uppercase().padStart(4, '0')
            assertEquals("a\\u${hex}b", shown("a${of(codePoint)}b"))
        }
        assertEquals("a\\u{E0041}b", shown("a${of(0xe0041)}b"))
    }

    @Test
    fun plainTextIsReturnedAsItIs() {
        for (text in listOf("", "a\tb\nc", "\u00e9 e\u0301 \u4f60 \u0634 \\u202E ~ \u00a0", of(0x1f600))) {
            val seen = visibleText(text)
            assertSame(text, seen.text)
            assertTrue(seen.marks.isEmpty())
        }
    }

    @Test
    fun theJoinersOfAnEmojiStayAndTheSameJoinersElsewhereDoNot() {
        val family = of(0x1f468, 0x200d, 0x1f469, 0x200d, 0x1f467)
        val dressed = of(0x1f469, 0x1f3fd, 0x200d, 0x1f4bb)
        for (emoji in listOf(family, dressed, of(0x2764, 0xfe0f), "1" + of(0xfe0f, 0x20e3))) {
            assertEquals(emoji, shown(emoji))
        }
        assertEquals(of(0x1f468) + "\\u200Drm", shown(of(0x1f468, 0x200d) + "rm"))
        assertEquals("1\\uFE0F2", shown("1" + of(0xfe0f) + "2"))
        assertEquals(of(0x2764, 0xfe0f) + "\\uFE0F", shown(of(0x2764, 0xfe0f, 0xfe0f)))
        assertEquals(of(0x1f468) + "\\u200D", shown(of(0x1f468, 0x200d)))
    }

    @Test
    fun aRunOfHiddenCharactersIsOneMarkAndStaysLinear() {
        val seen = visibleText(of(0x202e).repeat(MANY))
        assertEquals(listOf(TextMark(0, MANY * 6)), seen.marks)
        assertEquals(MANY, visibleText(("a" + of(0x200b)).repeat(MANY)).marks.size)
    }

    @Test
    fun aJoinerStaysOnlyInProseAndOnlyInsideAScriptThatSpellsWithIt() {
        val persian = of(0x645, 0x6cc, 0x200c, 0x62e)
        val hindi = of(0x915, 0x94d, 0x200d, 0x937)
        for (word in listOf(persian, hindi)) {
            assertEquals(VisibleText(word, emptyList()), visibleProse(word))
            assertTrue(visibleText(word).marks.isNotEmpty())
        }
        for (text in listOf("a" + of(0x200c) + "b", of(0x645, 0x200c), of(0x200d, 0x645), of(0x645, 0x200b, 0x62e))) {
            assertEquals(visibleText(text), visibleProse(text))
            assertTrue(visibleProse(text).marks.isNotEmpty())
        }
    }
}
