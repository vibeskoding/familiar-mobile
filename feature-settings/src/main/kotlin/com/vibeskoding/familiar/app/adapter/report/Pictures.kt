package com.vibeskoding.familiar.app.adapter.report

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.ImageDecoder
import android.graphics.Paint
import android.net.Uri
import androidx.core.graphics.createBitmap
import com.vibeskoding.familiar.core.report.BlackoutBox
import java.io.ByteArrayOutputStream
import java.io.IOException
import kotlin.math.roundToInt

/** Many phones cannot draw a larger bitmap as one texture: a technical safeguard for the longer side, in pixels. */
internal const val LONGEST_SIDE = 4_096
private const val PNG_QUALITY = 100

/**
/** Many phones cannot draw a larger bitmap: a technical safeguard for the longer side, in pixels. */
 * so no metadata, location or thumbnail of the original can travel with it.
 */
internal class Pictures(private val context: Context) {
    /** The pixels of the picture at [source], or null when it is not a picture that can be read. */
    // reason: every failure means the same to the person, and the message could name a folder of theirs
    @Suppress("SwallowedException")
    fun load(source: Uri): Bitmap? = try {
        ImageDecoder.decodeBitmap(ImageDecoder.createSource(context.contentResolver, source)) { decoder, info, _ ->
            decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
            val longest = maxOf(info.size.width, info.size.height)
            if (longest > LONGEST_SIDE) {
                val share = LONGEST_SIDE.toFloat() / longest
                decoder.setTargetSize(
                    maxOf(1, (info.size.width * share).roundToInt()),
                    maxOf(1, (info.size.height * share).roundToInt()),
                )
            }
        }
    } catch (_: IOException) {
        null
    } catch (_: SecurityException) {
        null
    }

    /** [picture] with every box painted black into its pixels, as a PNG. O(pixels). */
    fun png(picture: Bitmap, boxes: List<BlackoutBox>): ByteArray {
        val painted = painted(picture, boxes)
        return ByteArrayOutputStream().use { out ->
            painted.compress(Bitmap.CompressFormat.PNG, PNG_QUALITY, out)
            painted.recycle()
            out.toByteArray()
        }
    }

    /**
     * The pixels that are encoded: those of [picture] with every box black, drawn into a new sRGB bitmap. A copy would
     * keep a gain map, which a bright screen draws over the pixels and which holds the shape of what was boxed.
     */
    fun painted(picture: Bitmap, boxes: List<BlackoutBox>): Bitmap {
        val painted = createBitmap(picture.width, picture.height, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(painted)
        canvas.drawBitmap(picture, 0f, 0f, null)
        val black = Paint().apply { color = Color.BLACK }
        boxes.forEach {
            canvas.drawRect(
                it.left.toFloat(),
                it.top.toFloat(),
                (it.left + it.width).toFloat(),
                (it.top + it.height).toFloat(),
                black,
            )
        }
        return painted
    }
}
