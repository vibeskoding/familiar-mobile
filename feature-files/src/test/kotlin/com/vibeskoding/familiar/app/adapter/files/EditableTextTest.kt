package com.vibeskoding.familiar.app.adapter.files

import com.vibeskoding.familiar.core.document.EditableText
import com.vibeskoding.familiar.core.document.LineEnd
import com.vibeskoding.familiar.core.files.TextEncoding
import kotlin.random.Random
import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull

/** The rules of US-083.2 and US-083.3 with the real character sets. */
class EditableTextTest {
    private val codec = JvmTextCodec()

    /** Characters that every tested character set of the encoding has. */
    private fun lettersOf(encoding: TextEncoding): List<String> = when (encoding.charset) {
        "Shift_JIS" -> listOf("a", " ", "\u65E5", "\u672C", "\u30A2")
        "GBK" -> listOf("a", " ", "\u4E2D", "\u6587")
        "windows-1252" -> listOf("a", " ", "\u00E9", "\u20AC")
        "ISO-8859-1" -> listOf("a", " ", "\u00E9", "\u00FF")
        else -> listOf("a", " ", "\u00E9", "\u65E5", "\uD83D\uDE00", "\u0627")
    }

    private fun open(raw: String, encoding: TextEncoding = TextEncoding.Utf8): EditableText =
        assertNotNull(EditableText.open(assertNotNull(codec.encode(raw, encoding)), encoding, codec), encoding.name)

    @Test
    fun savingWithoutAnEditGivesTheSameBytes() {
        val random = Random(20261224)
        val ends = listOf(listOf("\n"), listOf("\r\n"), listOf("\r"), listOf("\n", "\r\n", "\r"))
        for (encoding in TextEncoding.entries) {
            for (kinds in ends) {
                repeat(20) { round ->
                    val lines = List(random.nextInt(12)) {
                        List(random.nextInt(6)) { lettersOf(encoding).random(random) }.joinToString("") + kinds.random(
                            random,
                        )
                    }
                    val raw = lines.joinToString("") + if (round % 2 == 0) "end" else ""
                    val bytes = assertNotNull(codec.encode(raw, encoding))
                    val opened = assertNotNull(EditableText.open(bytes, encoding, codec), "${encoding.name}: $raw")
                    assertContentEquals(bytes, codec.encode(opened.toFile(opened.text), encoding), encoding.name)
                }
            }
        }
    }

    /** One sign for each line end: `|` is a line feed, `~` a carriage return, `#` both. */
    private fun String.ends() = replace("#", "\r\n").replace('|', '\n').replace('~', '\r')

    @Test
    fun theEditorSeesOnlyLineFeeds() {
        assertEquals("a|b|c|d".ends(), open("a#b~c|d".ends()).text)
        assertEquals(listOf(LineEnd.CrLf, LineEnd.Lf), open("a#b|c#d".ends()).lineEnds)
        assertEquals(emptyList(), open("one line").lineEnds)
    }

    @Test
    fun anEditedLineKeepsItsEndInAMixedFile() {
        val raw = "a#b|c~d#"
        assertEquals("a#X|c~d#".ends(), open(raw.ends()).toFile("a|X|c|d|".ends()))
        assertEquals("X#b|c~Y#".ends(), open(raw.ends()).toFile("X|b|c|Y|".ends()))
    }

    @Test
    fun aNewLineTakesTheEndOfTheOneBefore() {
        val raw = "a#b|c~d"
        assertEquals("a#new#b|c~d".ends(), open(raw.ends()).toFile("a|new|b|c|d".ends()))
        assertEquals("a#b|c~d~new".ends(), open(raw.ends()).toFile("a|b|c|d|new".ends()))
        assertEquals("new#a#b|c~d".ends(), open(raw.ends()).toFile("new|a|b|c|d".ends()))
    }

    @Test
    fun aRemovedLineTakesItsEndAlong() {
        assertEquals("a#c~d".ends(), open("a#b|c~d".ends()).toFile("a|c|d".ends()))
        assertEquals("", open("a#b|c".ends()).toFile(""))
    }

    @Test
    fun aFileWithOneKindOfEndKeepsIt() {
        assertEquals("x#y#z".ends(), open("a#b".ends()).toFile("x|y|z".ends()))
        assertEquals("a~b~c".ends(), open("a~b".ends()).toFile("a|b|c".ends()))
        assertEquals("a|b".ends(), open("a".ends()).toFile("a|b".ends()))
    }

    @Test
    fun pastedLineEndsBecomeThoseOfTheFile() {
        assertEquals("a|b|c".ends(), open("a|b".ends()).toFile("a#b#c".ends()))
        assertEquals("a#b#c".ends(), open("a#b".ends()).toFile("a|b#c".ends()))
    }

    @Test
    fun bytesThatWouldNotSurviveASaveDoNotOpen() {
        assertNull(EditableText.open(byteArrayOf(0x61, 0xFF.toByte()), TextEncoding.Utf8, codec))
        assertNull(EditableText.open(byteArrayOf(0xE6.toByte(), 0x97.toByte()), TextEncoding.Utf8, codec))
        assertNotNull(EditableText.open(byteArrayOf(), TextEncoding.Utf8, codec))
    }

    @Test
    fun aCharacterTheEncodingLacksCannotBeSaved() {
        val opened = open("a", TextEncoding.Latin1)
        assertNull(codec.encode(opened.toFile("\u20AC"), opened.encoding))
    }
}
