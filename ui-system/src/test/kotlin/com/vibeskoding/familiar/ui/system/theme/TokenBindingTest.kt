package com.vibeskoding.familiar.ui.system.theme

import com.vibeskoding.familiar.core.design.Argb
import com.vibeskoding.familiar.core.design.Dp
import com.vibeskoding.familiar.core.design.Sp
import kotlin.test.Test
import kotlin.test.assertEquals

class TokenBindingTest {
    @Test
    fun anOpaqueColourKeepsItsChannels() {
        val colour = Argb.rgb(0x005FB8).toColor()
        assertEquals(0x00 / 255f, colour.red, EPSILON)
        assertEquals(0x5F / 255f, colour.green, EPSILON)
        assertEquals(0xB8 / 255f, colour.blue, EPSILON)
        assertEquals(1f, colour.alpha, EPSILON)
    }

    @Test
    fun theAlphaChannelIsKept() {
        val scrim = Argb(0x66000000).toColor()
        assertEquals(0x66 / 255f, scrim.alpha, EPSILON)
        assertEquals(0f, scrim.red, EPSILON)
    }

    @Test
    fun lengthsAndTextSizesKeepTheirValue() {
        assertEquals(8f, Dp.of(8).toComposeDp().value)
        assertEquals(12.5f, Sp(12.5f).toTextUnit().value)
    }

    private companion object {
        const val EPSILON = 0.001f
    }
}
