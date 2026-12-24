package com.vibeskoding.familiar.app.adapter.files

import com.vibeskoding.familiar.core.document.StreamDecoder
import com.vibeskoding.familiar.core.document.TextCodec
import com.vibeskoding.familiar.core.files.TextEncoding
import java.nio.ByteBuffer
import java.nio.CharBuffer
import java.nio.charset.CharacterCodingException
import java.nio.charset.Charset
import java.nio.charset.CodingErrorAction

private const val REPLACEMENT = "\uFFFD"

/** The character sets of the Java runtime. */
class JvmTextCodec : TextCodec {
    override fun decoder(encoding: TextEncoding): StreamDecoder =
        JvmStreamDecoder(Charset.forName(encoding.charset), encoding.markBytes)

    override fun encode(text: String, encoding: TextEncoding): ByteArray? = try {
        val bytes = Charset.forName(encoding.charset).newEncoder()
            .onMalformedInput(CodingErrorAction.REPORT)
            .onUnmappableCharacter(CodingErrorAction.REPORT)
            .encode(CharBuffer.wrap(text))
        encoding.markBytes + ByteArray(bytes.remaining()).also(bytes::get)
    } catch (_: CharacterCodingException) {
        null
    }
}

/** Bytes that do not complete a character wait in [rest]; there are never more than a few. */
private class JvmStreamDecoder(charset: Charset, private val mark: ByteArray) : StreamDecoder {
    private val decoder = charset.newDecoder()
        .onMalformedInput(CodingErrorAction.REPORT)
        .onUnmappableCharacter(CodingErrorAction.REPORT)
    private var rest = ByteArray(0)
    private var atStart = true

    override var lossy: Boolean = false
        private set

    override fun decode(bytes: ByteArray): String = read(bytes, atEnd = false)

    override fun finish(): String = read(ByteArray(0), atEnd = true)

    private fun read(bytes: ByteArray, atEnd: Boolean): String {
        val all = rest + bytes
        if (atStart && all.size < mark.size && !atEnd) {
            rest = all
            return ""
        }
        val skipped = if (atStart && all.size >= mark.size && mark.indices.all { all[it] == mark[it] }) mark.size else 0
        atStart = false
        return convert(ByteBuffer.wrap(all, skipped, all.size - skipped), atEnd)
    }

    private fun convert(input: ByteBuffer, atEnd: Boolean): String {
        val output = CharBuffer.allocate((input.remaining() * decoder.maxCharsPerByte()).toInt() + REPLACEMENT.length)
        var result = decoder.decode(input, output, atEnd)
        val text = StringBuilder()
        while (result.isError) {
            lossy = true
            input.position(input.position() + result.length())
            text.append(output.flip()).append(REPLACEMENT)
            output.clear()
            result = decoder.decode(input, output, atEnd)
        }
        rest = ByteArray(input.remaining()).also(input::get)
        return text.append(output.flip()).toString()
    }
}
