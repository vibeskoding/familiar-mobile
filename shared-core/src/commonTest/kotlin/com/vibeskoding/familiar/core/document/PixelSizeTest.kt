package com.vibeskoding.familiar.core.document

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class PixelSizeTest {
    private val box = PixelSize(1000, 2000)

    @Test
    fun fiftyMegapixelsDecodeAndOneMoreDoesNot() {
        assertTrue(PixelSize(10_000, 5_000).isDecodable())
        assertTrue(PixelSize(50_000_000, 1).isDecodable())
        assertFalse(PixelSize(50_000_001, 1).isDecodable())
        assertFalse(PixelSize(Int.MAX_VALUE, Int.MAX_VALUE).isDecodable())
    }

    @Test
    fun aSizeWithoutPixelsIsNoPicture() {
        assertFalse(PixelSize(0, 10).isDecodable())
        assertFalse(PixelSize(10, 0).isDecodable())
        assertFalse(PixelSize(-1, -1).isDecodable())
    }

    @Test
    fun aPictureShrinksToTheBoxInItsShape() {
        assertEquals(PixelSize(1000, 500), PixelSize(4000, 2000).fittedInto(box))
        assertEquals(PixelSize(500, 2000), PixelSize(1000, 4000).fittedInto(box))
        assertEquals(box, PixelSize(2000, 4000).fittedInto(box))
    }

    @Test
    fun aSmallPictureKeepsItsSize() {
        assertEquals(PixelSize(1, 1), PixelSize(1, 1).fittedInto(box))
        assertEquals(box, box.fittedInto(box))
    }

    @Test
    fun aLineKeepsOnePixel() {
        assertEquals(PixelSize(1000, 1), PixelSize(50_000_000, 1).fittedInto(box))
        assertEquals(PixelSize(1, 2000), PixelSize(1, 50_000_000).fittedInto(box))
    }

    @Test
    fun anAnswerMustFitTheBoxAndTheRoom() {
        val room = box.pixels * BYTES_PER_PIXEL
        assertTrue(box.isAnswerFor(box, room))
        assertTrue(PixelSize(1, 1).isAnswerFor(box, room))
        assertFalse(box.isAnswerFor(box, room - 1))
        assertFalse(PixelSize(1001, 1).isAnswerFor(box, room))
        assertFalse(PixelSize(1, 2001).isAnswerFor(box, room))
        assertFalse(PixelSize(0, 1).isAnswerFor(box, room))
        assertFalse(PixelSize(1, -1).isAnswerFor(box, room))
    }
}
