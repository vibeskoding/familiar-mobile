package com.vibeskoding.familiar.app.adapter.report

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Color
import android.graphics.Gainmap
import android.net.Uri
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.vibeskoding.familiar.core.report.BlackoutBox
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull

private const val SIDE = 20

@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [36])
class PicturesTest {
    private val context = ApplicationProvider.getApplicationContext<android.content.Context>()
    private val pictures = Pictures(context)

    private fun white() = Bitmap.createBitmap(SIDE, SIDE, Bitmap.Config.ARGB_8888).apply { eraseColor(Color.WHITE) }

    private fun file(name: String, bytes: ByteArray): Pair<File, Uri> {
        val file = File(context.cacheDir, name).apply { writeBytes(bytes) }
        return file to Uri.fromFile(file)
    }

    @Test
    fun boxedPixelsAreBlackAndTheOthersAndTheOriginalStay() {
        val original = white()
        val png = pictures.png(original, listOf(BlackoutBox(2, 3, 4, 5)))
        val written = assertNotNull(BitmapFactory.decodeByteArray(png, 0, png.size))
        for (x in 0 until SIDE) {
            for (y in 0 until SIDE) {
                val expected = if (x in 2..5 && y in 3..7) Color.BLACK else Color.WHITE
                assertEquals(expected, written.getPixel(x, y), "$x,$y")
            }
        }
        assertEquals(Color.WHITE, original.getPixel(2, 3))
    }

    @Test
    fun nothingOfTheFileTravelsWithThePixels() {
        val marker = "Exif-location-of-the-owner"
        val source = pictures.png(white(), emptyList()) + marker.encodeToByteArray()
        val (file, uri) = file("marked.png", source)
        val loaded = assertNotNull(pictures.load(uri))
        val png = pictures.png(loaded, emptyList())
        assertFalse(marker in png.toString(Charsets.ISO_8859_1))
        assertContentEquals(source, file.readBytes())
    }

    @Test
    fun aGainMapDoesNotBringTheBoxedPixelsBack() {
        val bright = white().apply { gainmap = Gainmap(Bitmap.createBitmap(SIDE, SIDE, Bitmap.Config.ALPHA_8)) }
        val painted = pictures.painted(bright, listOf(BlackoutBox(0, 0, SIDE, SIDE)))
        // A gain map is drawn over the pixels on a bright screen and keeps the shape of what was there.
        assertFalse(painted.hasGainmap())
        assertEquals(Color.BLACK, painted.getPixel(1, 1))
    }

    @Test
    fun aFileThatIsNoPictureIsRefused() {
        assertNull(pictures.load(file("notes.png", "not a picture".encodeToByteArray()).second))
        assertNull(pictures.load(Uri.fromFile(File(context.cacheDir, "missing.png"))))
    }
}
