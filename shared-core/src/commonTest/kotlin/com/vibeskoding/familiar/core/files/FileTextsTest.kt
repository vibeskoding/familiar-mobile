package com.vibeskoding.familiar.core.files

import com.vibeskoding.familiar.core.design.Themes
import com.vibeskoding.familiar.core.design.contrastRatio
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class FileTextsTest {
    @Test
    fun hiddenCharactersAreWrittenOut() {
        assertEquals("a<U+202E>b<U+000A><U+200B>", visibleText("a\u202Eb\n\u200B"))
        assertEquals("<U+FEFF><U+0085>", visibleText("\uFEFF\u0085"))
    }

    @Test
    fun visibleTextStaysAsItIs() {
        listOf("", "plain name.txt", "\u4f60\u597d", "\ud83d\ude00", "\u0627\u0644").forEach {
            assertEquals(it, visibleText(it))
        }
    }

    @Test
    fun sizesUseTheLargestUnit() {
        assertEquals(ShownSize(0, SizeUnit.Bytes), shownSize(0))
        assertEquals(ShownSize(10_230, SizeUnit.Bytes), shownSize(1023))
        assertEquals(ShownSize(10, SizeUnit.KiB), shownSize(1024))
        assertEquals(ShownSize(15, SizeUnit.KiB), shownSize(1536))
        assertEquals(ShownSize(10_239, SizeUnit.KiB), shownSize(1024 * 1024 - 1))
        assertEquals(ShownSize(10, SizeUnit.MiB), shownSize(1024 * 1024))
        assertEquals(SizeUnit.TiB, shownSize(Long.MAX_VALUE).unit)
    }

    @Test
    fun aLinkNamesAFileOrNothing() {
        assertEquals("/p/docs/b.md", linkedPath("/p/docs/a.md", "b.md#part"))
        assertEquals("/p/docs/../c.md", linkedPath("/p/docs/a.md", "../c.md"))
        assertEquals("/etc/hosts", linkedPath("/p/a.md", "/etc/hosts"))
        listOf("https://a.b", "javascript:alert(1)", "intent://x", "//a.b/c", "#part", "", "mailto:a@b.c")
            .forEach { assertEquals(null, linkedPath("/p/a.md", it), it) }
    }

    @Test
    fun gitColoursAreReadable() {
        for (mark in GitMark.entries.minus(GitMark.Ignored)) {
            assertTrue(contrastRatio(GitColours.Light.of(mark), Themes.light.surface.background) >= 4.5, "$mark")
            assertTrue(contrastRatio(GitColours.Dark.of(mark), Themes.dark.surface.background) >= 3.0, "$mark")
        }
    }
}
