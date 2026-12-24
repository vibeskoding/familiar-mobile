package com.vibeskoding.familiar.host.files

import com.vibeskoding.familiar.core.document.Picture
import com.vibeskoding.familiar.core.document.PictureProblem
import com.vibeskoding.familiar.core.document.PixelSize
import com.vibeskoding.familiar.core.files.FileFormat
import com.vibeskoding.familiar.core.result.Outcome
import kotlinx.coroutines.flow.Flow

/** The bytes of one picture: [size] of them at most, in order. They come from the computer and are untrusted. */
public class PictureSource(
    public val format: FileFormat,
    public val size: Long,
    public val bytes: Flow<Outcome<ByteArray, FileError>>,
)

/** Why there is no picture. */
public sealed interface PictureError {
    /** The bytes did not arrive. */
    public data class Unread(val cause: FileError) : PictureError

    public data class Undecoded(val problem: PictureProblem) : PictureError
}

/**
 * Decodes pictures away from the app (SR-45): the bytes are untrusted, so whoever implements this must keep a decoder
 * that they take over from the keys, the files and the network of the app.
 */
public fun interface PictureDecoder {
    /** The picture of [source] in its shape, no larger than [box]. */
    public suspend fun decode(source: PictureSource, box: PixelSize): Outcome<Picture, PictureError>
}
