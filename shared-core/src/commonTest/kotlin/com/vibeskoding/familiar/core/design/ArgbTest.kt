package com.vibeskoding.familiar.core.design

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class ArgbTest {
    @Test
    fun splitsChannels() {
        val colour = Argb(0x80112233)
        assertEquals(0x80, colour.alpha)
        assertEquals(0x11, colour.red)
        assertEquals(0x22, colour.green)
        assertEquals(0x33, colour.blue)
    }

    @Test
    fun rgbIsOpaqueAndHexIsLowerCase() {
        assertTrue(Argb.rgb(0xD97757).isOpaque)
        assertEquals("#d97757", Argb.rgb(0xD97757).toHex())
        assertEquals("#000000", Argb.rgb(0x000000).toHex())
        assertEquals("#61616180", Argb(0x80616161).toHex())
        assertFalse(Argb(0x80616161).isOpaque)
    }

    @Test
    fun luminanceHasTheWcagEndpoints() {
        assertEquals(0.0, relativeLuminance(Argb.rgb(0x000000)), EPSILON)
        assertEquals(1.0, relativeLuminance(Argb.rgb(0xFFFFFF)), EPSILON)
    }

    @Test
    fun contrastMatchesPublishedWcagValues() {
        assertEquals(21.0, contrastRatio(Argb.rgb(0x000000), Argb.rgb(0xFFFFFF)), EPSILON)
        assertEquals(1.0, contrastRatio(Argb.rgb(0x777777), Argb.rgb(0x777777)), EPSILON)
        // #767676 on white is the well-known smallest grey that reaches 4.5:1 (4.54:1).
        assertEquals(4.54, contrastRatio(Argb.rgb(0x767676), Argb.rgb(0xFFFFFF)), CONTRAST_TOLERANCE)
    }

    @Test
    fun contrastIsSymmetric() {
        val a = Argb.rgb(0x005FB8)
        val b = Argb.rgb(0xF6F6F6)
        assertEquals(contrastRatio(a, b), contrastRatio(b, a), EPSILON)
    }

    @Test
    fun luminanceRejectsATransparentColour() {
        assertFailsWith<IllegalArgumentException> { relativeLuminance(Argb(0x80FFFFFF)) }
    }

    private companion object {
        const val EPSILON = 1e-9
        const val CONTRAST_TOLERANCE = 0.01
    }
}
