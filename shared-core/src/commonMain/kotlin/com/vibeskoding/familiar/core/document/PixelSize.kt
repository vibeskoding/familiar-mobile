package com.vibeskoding.familiar.core.document

/** Largest picture that is decoded (US-063.2). A small file can claim any size, and the size decides the memory. */
public const val MAX_PICTURE_PIXELS: Long = 50_000_000

/** Bytes of one pixel of a decoded picture: red, green, blue and alpha. */
public const val BYTES_PER_PIXEL: Int = 4

/** Width and height in pixels. */
public data class PixelSize(val width: Int, val height: Int) {
    val pixels: Long get() = width.toLong() * height
}

/** False for a size that no real picture has and for one above [MAX_PICTURE_PIXELS]. */
public fun PixelSize.isDecodable(): Boolean = width > 0 && height > 0 && pixels <= MAX_PICTURE_PIXELS

/** This size made as small as [box] needs, in the same shape; a side never gets below one pixel. It never grows. */
public fun PixelSize.fittedInto(box: PixelSize): PixelSize = when {
    width <= box.width && height <= box.height -> this

    width.toLong() * box.height >= height.toLong() * box.width ->
        PixelSize(box.width, (height.toLong() * box.width / width).toInt().coerceAtLeast(1))

    else -> PixelSize((width.toLong() * box.height / height).toInt().coerceAtLeast(1), box.height)
}

/**
 * Whether a decoder may answer [this] for a picture that had to fit [box] and got [room] bytes for its pixels
 * (US-063.5). The decoder handles hostile bytes, so its answer is as untrusted as they are.
 */
public fun PixelSize.isAnswerFor(box: PixelSize, room: Long): Boolean =
    width in 1..box.width && height in 1..box.height && pixels * BYTES_PER_PIXEL <= room
