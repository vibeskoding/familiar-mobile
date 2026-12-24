package com.vibeskoding.familiar.core.report

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertSame
import kotlin.test.assertTrue

class BlackoutTest {
    private val picture = Blackout(width = 400, height = 200)
    private val one = picture.drag(10, 20, 110, 70)

    @Test
    fun aDragInAnyDirectionGivesTheSameBox() {
        val box = BlackoutBox(10, 20, 100, 50)
        assertEquals(listOf(box), one.boxes)
        assertEquals(listOf(box), picture.drag(110, 70, 10, 20).boxes)
    }

    @Test
    fun aDragOverTheEdgeStopsThereAndOneWithoutAPixelAddsNothing() {
        assertEquals(listOf(BlackoutBox(0, 0, 400, 200)), picture.drag(-5, -5, 900, 900).boxes)
        assertSame(picture, picture.drag(30, 30, 30, 90))
        assertSame(picture, picture.drag(30, 30, 90, 30))
        assertSame(picture, picture.drag(500, 10, 600, 20))
    }

    @Test
    fun theKeyboardAddsABoxInTheMiddleAlsoToATinyPicture() {
        assertEquals(listOf(BlackoutBox(150, 75, 100, 50)), picture.addCentred().boxes)
        assertEquals(listOf(BlackoutBox(0, 0, 1, 1)), Blackout(1, 1).addCentred().boxes)
        assertEquals(8, picture.step)
        assertEquals(1, Blackout(3, 3).step)
    }

    @Test
    fun aBoxMovesAndGrowsOnlyInsideThePicture() {
        assertEquals(BlackoutBox(18, 12, 100, 50), one.move(0, 8, -8).boxes.single())
        assertEquals(BlackoutBox(0, 150, 100, 50), one.move(0, -999, 999).boxes.single())
        assertEquals(BlackoutBox(10, 20, 390, 180), one.resize(0, 999, 999).boxes.single())
        assertEquals(BlackoutBox(10, 20, 1, 1), one.resize(0, -999, -999).boxes.single())
    }

    @Test
    fun aChangeOfNoBoxOrWithoutEffectChangesNothing() {
        assertSame(one, one.move(1, 5, 5))
        assertSame(one, one.resize(-1, 5, 5))
        assertSame(one, one.remove(1))
        assertSame(one, one.move(0, 0, 0))
    }

    @Test
    fun undoTakesBackOneChangeAtATime() {
        val removed = one.move(0, 8, 0).remove(0)
        assertTrue(removed.boxes.isEmpty())
        assertEquals(18, removed.undo().boxes.single().left)
        assertEquals(one.boxes, removed.undo().undo().boxes)
        val none = removed.undo().undo().undo()
        assertTrue(none.boxes.isEmpty())
        assertFalse(none.canUndo)
        assertSame(picture, picture.undo())
    }
}
