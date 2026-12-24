package com.vibeskoding.familiar.app.adapter.files

import android.graphics.Bitmap
import android.graphics.ColorSpace
import android.graphics.ImageDecoder
import android.os.SharedMemory
import com.vibeskoding.familiar.core.document.PictureProblem
import com.vibeskoding.familiar.core.document.PixelSize
import com.vibeskoding.familiar.core.document.fittedInto
import com.vibeskoding.familiar.core.document.isDecodable
import java.io.IOException
import java.nio.ByteBuffer

/** Ends a decode after the bounds and before the pixels. */
private class TooManyPixels : IOException()

/**
 * Decodes [request] with the decoder of Android, no larger than its box. Runs in the process of [PictureService] only.
 * O(p) time and memory for p pixels of the smaller picture; Android may need more time for the pixels it skips.
 */
internal fun decodePicture(request: PictureRequest): PictureAnswer = try {
    val input = request.input.mapReadOnly()
    try {
        input.limit(request.length)
        val bitmap = decodeWithin(input, request.box)
        writePixels(bitmap, request.output)
        PictureAnswer.Done(PixelSize(bitmap.width, bitmap.height))
    } finally {
        SharedMemory.unmap(input)
    }
} catch (_: TooManyPixels) {
    PictureAnswer.Failed(PictureProblem.TooLarge)
} catch (_: IOException) {
    val known = ImageDecoder.isMimeTypeSupported(request.mime)
    PictureAnswer.Failed(if (known) PictureProblem.Broken else PictureProblem.Unsupported)
}

private fun decodeWithin(input: ByteBuffer, box: PixelSize): Bitmap {
    val decoded = ImageDecoder.decodeBitmap(ImageDecoder.createSource(input)) { decoder, info, _ ->
        val real = PixelSize(info.size.width, info.size.height)
        if (!real.isDecodable()) throw TooManyPixels()
        val target = real.fittedInto(box)
        decoder.setTargetSize(target.width, target.height)
        decoder.setTargetColorSpace(ColorSpace.get(ColorSpace.Named.SRGB))
        decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
    }
    // A picture with more than 8 bits per colour comes in a wider layout than the one the app expects.
    return if (decoded.config == Bitmap.Config.ARGB_8888) decoded else decoded.copy(Bitmap.Config.ARGB_8888, false)
}

private fun writePixels(bitmap: Bitmap, output: SharedMemory) {
    val pixels = output.mapReadWrite()
    try {
        bitmap.copyPixelsToBuffer(pixels)
    } finally {
        SharedMemory.unmap(pixels)
    }
}
