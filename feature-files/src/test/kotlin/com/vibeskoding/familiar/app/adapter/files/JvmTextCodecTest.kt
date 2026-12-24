package com.vibeskoding.familiar.app.adapter.files

import com.vibeskoding.familiar.core.files.TextEncoding
import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class JvmTextCodecTest {
    private val codec = JvmTextCodec()

    private fun decode(encoding: TextEncoding, vararg windows: ByteArray): String {
        val decoder = codec.decoder(encoding)
        return windows.joinToString("") { decoder.decode(it) } + decoder.finish()
    }

    private val samples = mapOf(
        TextEncoding.Utf8 to "caf\u00e9 \u4f60\u597d \ud83d\ude00\r\n",
        TextEncoding.Utf8WithMark to "caf\u00e9\n",
        TextEncoding.Utf16Le to "\u4f60 \ud83d\ude00",
        TextEncoding.Utf16LeWithMark to "\u4f60 \ud83d\ude00",
        TextEncoding.Utf16Be to "a\u4f60",
        TextEncoding.Utf16BeWithMark to "a\u4f60",
        TextEncoding.Latin1 to "caf\u00e9\r",
        TextEncoding.Windows1252 to "it\u2019s",
        TextEncoding.ShiftJis to "\u65e5\u672c\u8a9e abc",
        TextEncoding.Gbk to "\u4f60\u597d abc",
    )

    @Test
    fun everyEncodingRoundTripsAtEveryCut() {
        assertEquals(TextEncoding.entries.toSet(), samples.keys)
        samples.forEach { (encoding, text) ->
            val bytes = assertNotNull(codec.encode(text, encoding), "$encoding")
            for (cut in 0..bytes.size) {
                val read = decode(encoding, bytes.copyOf(cut), bytes.copyOfRange(cut, bytes.size))
                assertEquals(text, read, "$encoding cut at $cut")
            }
        }
    }

    @Test
    fun theMarkIsWrittenOnce() {
        val bytes = assertNotNull(codec.encode("a", TextEncoding.Utf8WithMark))
        assertContentEquals(byteArrayOf(0xEF.toByte(), 0xBB.toByte(), 0xBF.toByte(), 0x61), bytes)
        assertEquals("\uFEFFa", decode(TextEncoding.Utf8WithMark, TextEncoding.Utf8WithMark.markBytes, bytes))
    }

    @Test
    fun aBadByteShowsAndMarksTheTextLossy() {
        val decoder = codec.decoder(TextEncoding.Utf8)
        assertEquals("a\uFFFDb", decoder.decode(byteArrayOf(0x61, 0xFF.toByte(), 0x62)))
        assertTrue(decoder.lossy)
        val good = codec.decoder(TextEncoding.Utf8)
        good.decode("ok".encodeToByteArray())
        assertFalse(good.lossy)
        val cut = codec.decoder(TextEncoding.Utf8)
        assertEquals("", cut.decode(byteArrayOf(0xC3.toByte())))
        assertEquals("\uFFFD", cut.finish())
        assertTrue(cut.lossy)
    }

    @Test
    fun aCharacterTheEncodingLacksIsNotReplaced() {
        assertNull(codec.encode("\u4f60", TextEncoding.Latin1))
        assertNull(codec.encode("\ud83d", TextEncoding.Utf8))
        assertContentEquals(ByteArray(0), codec.encode("", TextEncoding.Utf8))
    }
}
