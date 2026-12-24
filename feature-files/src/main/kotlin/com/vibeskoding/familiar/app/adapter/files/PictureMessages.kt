package com.vibeskoding.familiar.app.adapter.files

import android.os.Bundle
import android.os.Message
import android.os.SharedMemory
import com.vibeskoding.familiar.core.document.PictureProblem
import com.vibeskoding.familiar.core.document.PixelSize

private const val KEY_MIME = "mime"
private const val KEY_INPUT = "input"
private const val KEY_LENGTH = "length"
private const val KEY_OUTPUT = "output"
private const val KEY_WIDTH = "width"
private const val KEY_HEIGHT = "height"

/** The answer code of a finished picture; every other code is one more than the place of a [PictureProblem]. */
private const val DONE = 0

/** What the decoder process gets: [length] bytes in [input], and [output] with room for the pixels of [box]. */
internal class PictureRequest(
    val mime: String,
    val input: SharedMemory,
    val length: Int,
    val output: SharedMemory,
    val box: PixelSize,
) {
    fun toBundle(): Bundle = Bundle().apply {
        putString(KEY_MIME, mime)
        putParcelable(KEY_INPUT, input)
        putInt(KEY_LENGTH, length)
        putParcelable(KEY_OUTPUT, output)
        putInt(KEY_WIDTH, box.width)
        putInt(KEY_HEIGHT, box.height)
    }

    companion object {
        /** The request in [bundle], or null when a part is missing. */
        fun from(bundle: Bundle): PictureRequest? {
            val mime = bundle.getString(KEY_MIME)
            val input = bundle.getParcelable(KEY_INPUT, SharedMemory::class.java)
            val output = bundle.getParcelable(KEY_OUTPUT, SharedMemory::class.java)
            if (mime == null || input == null || output == null) return null
            val box = PixelSize(bundle.getInt(KEY_WIDTH), bundle.getInt(KEY_HEIGHT))
            return PictureRequest(mime, input, bundle.getInt(KEY_LENGTH), output, box)
        }
    }
}

/** What the decoder process says. */
internal sealed interface PictureAnswer {
    /** The pixels are in the output of the request. */
    data class Done(val size: PixelSize) : PictureAnswer

    data class Failed(val problem: PictureProblem) : PictureAnswer

    fun toMessage(): Message = when (this) {
        is Done -> Message.obtain(null, DONE, size.width, size.height)
        is Failed -> Message.obtain(null, problem.ordinal + 1)
    }

    companion object {
        /** An unknown code can only come from a broken decoder. */
        fun from(message: Message): PictureAnswer = when (message.what) {
            DONE -> Done(PixelSize(message.arg1, message.arg2))
            else -> Failed(PictureProblem.entries.getOrNull(message.what - 1) ?: PictureProblem.Broken)
        }
    }
}
