package com.vibeskoding.familiar.app

import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import com.vibeskoding.familiar.core.design.Dp
import com.vibeskoding.familiar.core.layout.Fold
import com.vibeskoding.familiar.core.layout.FoldAxis
import com.vibeskoding.familiar.core.layout.Span
import kotlin.test.Test
import kotlin.test.assertEquals

class ActivityFoldTest {
    private fun fold(start: Int, end: Int) = Fold(FoldAxis.Vertical, Span(Dp.of(start), Dp.of(end)))

    @Test
    fun aVerticalHingeIsMeasuredFromTheSideWhereReadingStarts() {
        val window = WindowMeasure(Density(2f), LayoutDirection.Ltr, widthPixels = 1000)
        assertEquals(fold(200, 220), verticalFold(400, 440, window))
        assertEquals(fold(280, 300), verticalFold(400, 440, window.copy(direction = LayoutDirection.Rtl)))
    }
}
