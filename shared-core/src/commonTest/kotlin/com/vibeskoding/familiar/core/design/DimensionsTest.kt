package com.vibeskoding.familiar.core.design

import kotlin.test.Test
import kotlin.test.assertEquals

/** Compares every dimension token with the table in section 3.4 of the architecture outline (0 differences allowed). */
class DimensionsTest {
    private fun assertDp(expected: Int, actual: Dp, name: String) = assertEquals(
        expected.toFloat(),
        actual.value,
        "$name in dp",
    )

    @Test
    fun shapeBoxesAreEightAndListRowsAreSquare() {
        assertDp(8, ShapeTokens.box, "box")
        assertDp(6, ShapeTokens.switchThumb, "switch thumb")
        assertDp(0, ShapeTokens.listRow, "list row")
        assertDp(8, ShapeTokens.circleMaxSize, "circle max size")
    }

    @Test
    fun barsMatchTheTable() {
        assertDp(48, BarTokens.appBar, "app bar")
        assertDp(40, BarTokens.appBarCompactHeight, "app bar compact height")
        assertDp(480, BarTokens.compactHeightMax, "compact height limit")
        assertDp(36, BarTokens.toolbar, "toolbar")
        assertDp(36, BarTokens.subBar, "sub-bar")
        assertDp(44, BarTokens.sheetHead, "sheet head")
        assertDp(44, BarTokens.popupHead, "popup head")
    }

    @Test
    fun rowsMatchTheTable() {
        assertDp(36, RowTokens.oneLine, "one line")
        assertDp(52, RowTokens.twoLine, "two line")
        assertDp(68, RowTokens.threeLine, "three line")
        assertDp(60, RowTokens.sessionTwoLineCompact, "session two line")
        assertDp(76, RowTokens.sessionThreeLineCompact, "session three line")
        assertDp(32, RowTokens.explorerTree, "explorer tree")
        assertDp(32, RowTokens.menuPointer, "menu pointer")
        assertDp(40, RowTokens.menuTouch, "menu touch")
        assertDp(36, RowTokens.cardOption, "card option")
    }

    @Test
    fun controlsMatchTheTable() {
        assertDp(32, ControlTokens.iconButtonVisual, "icon button")
        assertDp(32, ControlTokens.buttonVisual, "button")
        assertDp(48, ControlTokens.hitTouch, "touch hit")
        assertDp(40, ControlTokens.hitFinePointer, "fine pointer hit")
        assertDp(28, ControlTokens.chip, "chip")
        assertDp(36, ControlTokens.textInput, "text input")
        assertDp(48, ControlTokens.composerMinHeight, "composer")
        assertDp(36, ControlTokens.composerFooter, "composer footer")
    }

    @Test
    fun iconsAreSixteenInRowsAndTwentyInBars() {
        assertDp(16, IconTokens.row, "row icon")
        assertDp(20, IconTokens.bar, "bar icon")
    }

    @Test
    fun capsAndPanesMatchTheTable() {
        assertDp(720, CapTokens.content, "content")
        assertDp(640, CapTokens.bottomSheet, "bottom sheet")
        assertDp(560, CapTokens.dialog, "dialog")
        assertDp(400, CapTokens.pickerMaxWidth, "picker")
        assertDp(520, CapTokens.pickerWideMaxWidth, "wide picker")
        assertDp(32, CapTokens.pickerWindowMargin, "picker margin")
        assertDp(560, CapTokens.pickerMaxHeight, "picker height")
        assertDp(280, CapTokens.menuMaxWidth, "menu")
        assertDp(320, PaneTokens.sidebar, "sidebar")
        assertDp(64, PaneTokens.rail, "rail")
        assertDp(360, PaneTokens.drawerMax, "drawer")
        assertDp(560, PaneTokens.supportMinTerminal, "terminal pane")
        assertDp(320, PaneTokens.supportMinFiles, "files pane")
        assertDp(400, PaneTokens.chatMinBesidePane, "chat beside pane")
    }

    @Test
    fun spacingFollowsTheFourDpGridOfThePrototype() {
        val grid = listOf(
            SpacingTokens.s1,
            SpacingTokens.s2,
            SpacingTokens.s3,
            SpacingTokens.s4,
            SpacingTokens.s5,
            SpacingTokens.s6,
            SpacingTokens.s7,
            SpacingTokens.s8,
        )
        assertEquals(listOf(4, 8, 12, 16, 20, 24, 32, 48), grid.map { it.value.toInt() })
        assertDp(12, SpacingTokens.padding, "padding")
        assertDp(8, SpacingTokens.gapBlock, "block gap")
        assertDp(12, SpacingTokens.gapSection, "section gap")
        assertEquals(0.85f, PaneTokens.DRAWER_SHARE)
    }

    @Test
    fun textSizesMatchThePrototype() {
        val sizes = listOf(
            TypeTokens.extraSmall, TypeTokens.small, TypeTokens.medium, TypeTokens.large, TypeTokens.extraLarge,
            TypeTokens.doubleExtraLarge, TypeTokens.title, TypeTokens.section, TypeTokens.row, TypeTokens.meta,
            TypeTokens.chat,
        )
        assertEquals(listOf(11f, 12.5f, 14f, 16f, 20f, 24f, 20f, 11f, 14.5f, 12.5f, 15f), sizes.map { it.value })
        assertEquals(1.35f, TypeTokens.LEADING)
        assertEquals(1.5f, TypeTokens.ASSISTANT_LEADING)
        assertEquals(1.5f, TypeTokens.LARGE_TEXT_SCALE_CAP)
    }

    @Test
    fun motionDurationsAreZeroUnderReducedMotion() {
        assertEquals(500L, PointerTokens.tooltipDelay.value)
        assertEquals(100L, MotionTokens.fast.value)
        assertEquals(200L, MotionTokens.medium.value)
        assertEquals(320L, MotionTokens.slow.value)
        for (token in listOf(MotionTokens.fast, MotionTokens.medium, MotionTokens.slow)) {
            assertEquals(Millis.ZERO, MotionTokens.resolve(token, ReducedMotion.On))
            assertEquals(token, MotionTokens.resolve(token, ReducedMotion.Off))
        }
    }
}
