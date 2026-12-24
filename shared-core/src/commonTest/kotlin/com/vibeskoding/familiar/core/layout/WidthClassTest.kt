package com.vibeskoding.familiar.core.layout

import com.vibeskoding.familiar.core.design.Dp
import kotlin.test.Test
import kotlin.test.assertEquals

class WidthClassTest {
    @Test
    fun theClassChangesExactlyAtItsBoundary() {
        val expected = mapOf(
            0f to WidthClass.Compact,
            320f to WidthClass.Compact,
            599.9f to WidthClass.Compact,
            600f to WidthClass.Medium,
            839.9f to WidthClass.Medium,
            840f to WidthClass.Expanded,
            1199.9f to WidthClass.Expanded,
            1200f to WidthClass.Large,
            2560f to WidthClass.Large,
        )
        assertEquals(expected, expected.mapValues { (width, _) -> WidthClass.of(Dp(width)) })
    }
}
