package com.vibeskoding.familiar.core.layout

import com.vibeskoding.familiar.core.design.Dp
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class FoldedDockTest {
    private val hinge = Span(Dp.of(390), Dp.of(410))

    private fun window(axis: FoldAxis) = WindowShape(Dp.of(600), Dp.of(800), Fold(axis, hinge))

    @Test
    fun theDockStartsBelowTheGapUnderTheHinge() {
        val expected = FoldedDock(lowerHalf = Dp.of(410), dock = Dp.of(366))
        assertEquals(expected, window(FoldAxis.Horizontal).foldedDock(covered = Dp.of(0)))
    }

    @Test
    fun aKeyboardThatLeavesTooLittleRoomMovesTheDockAboveTheFold() {
        val table = window(FoldAxis.Horizontal)
        assertEquals(Dp.of(96), table.foldedDock(covered = Dp.of(270))?.dock)
        assertEquals(FoldedDock(Dp.of(139), dock = null), table.foldedDock(covered = Dp.of(271)))
        assertEquals(FoldedDock(Dp.of(0), dock = null), table.foldedDock(covered = Dp.of(500)))
    }

    @Test
    fun aFlatWindowAndABookHaveNoDock() {
        assertNull(window(FoldAxis.Vertical).foldedDock(covered = Dp.of(0)))
        assertNull(window(FoldAxis.Horizontal).copy(fold = null).foldedDock(covered = Dp.of(0)))
    }
}
