package com.vibeskoding.familiar.core.document

import com.vibeskoding.familiar.core.files.TextEncoding

/** Turns the bytes of one file into text, window by window. A character that a window cuts waits for the next one. */
public interface StreamDecoder {
    /** True when a byte so far had no character; the text shows a replacement and must not be saved. */
    public val lossy: Boolean

    /** The characters that [bytes] complete. */
    public fun decode(bytes: ByteArray): String

    /** What is left at the end of the file. */
    public fun finish(): String
}

/** The character sets of the platform (pattern: ports and adapters). */
public interface TextCodec {
    /** A decoder for one file; it removes the byte order mark of [encoding]. */
    public fun decoder(encoding: TextEncoding): StreamDecoder

    /** [text] in [encoding] with its byte order mark, or null when a character does not exist in it. */
    public fun encode(text: String, encoding: TextEncoding): ByteArray?
}
