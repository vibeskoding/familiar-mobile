package com.vibeskoding.familiar.core.design

import kotlin.test.Test
import kotlin.test.assertEquals

class DisplayDensityTest {
    private val length = DensityDp.of(compact = 8, normal = 12)

    @Test
    fun aLengthHasOneValueForEachDensity() {
        val found = DisplayDensity.entries.associateWith { length.at(it) }
        assertEquals(mapOf(DisplayDensity.Compact to Dp.of(8), DisplayDensity.Normal to Dp.of(12)), found)
    }

    @Test
    fun lengthsAddUpForEachDensity() {
        assertEquals(DensityDp.of(compact = 10, normal = 14), length + Dp.of(2))
        assertEquals(DensityDp.of(compact = 9, normal = 15), length + DensityDp.of(compact = 1, normal = 3))
    }
}
