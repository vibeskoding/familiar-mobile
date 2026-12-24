package com.vibeskoding.familiar.core.design

import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.roundToInt
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** Both columns of section 3 of `docs/design/ui-standard.md`, and the ratio between them (section 2). */
class DensityTablesTest {
    private fun numbers(token: DensityDp) = token.compact.value.toInt() to token.normal.value.toInt()

    private fun assertTable(vararg rows: Pair<DensityDp, Pair<Int, Int>>) =
        assertEquals(rows.map { it.second }, rows.map { numbers(it.first) })

    /** Heights that follow the ratio of 5 to 4, up to the next multiple of 4 dp. */
    private val heights = listOf(
        BarTokens.appBar to (48 to 60),
        BarTokens.toolbar to (36 to 48),
        BarTokens.subBar to (36 to 48),
        BarTokens.sheetHead to (44 to 56),
        BarTokens.popupHead to (44 to 56),
        RowTokens.oneLine to (36 to 48),
        RowTokens.twoLine to (52 to 68),
        RowTokens.threeLine to (68 to 88),
        RowTokens.sessionTwoLineCompact to (60 to 76),
        RowTokens.sessionThreeLineCompact to (76 to 96),
        RowTokens.menuPointer to (32 to 40),
        RowTokens.cardOption to (36 to 48),
        OverlayTokens.menuSection to (24 to 32),
        OverlayTokens.banner to (32 to 40),
        ControlTokens.buttonVisual to (32 to 40),
        ControlTokens.iconButtonVisual to (32 to 40),
        ControlTokens.chip to (28 to 36),
        ControlTokens.composerFooter to (36 to 48),
    )

    /** The five heights that already hold a finger, or where height is scarce, and the label that holds one. */
    private val exceptions = listOf(
        RowTokens.menuTouch to (40 to 48),
        RowTokens.explorerTree to (32 to 48),
        ControlTokens.textField to (48 to 56),
        ControlTokens.composerMinHeight to (48 to 56),
        RowTokens.sectionHeader to (48 to 48),
        BarTokens.appBarCompactHeight to (40 to 48),
    )

    private val marks = listOf(
        IconTokens.row to (16 to 20),
        IconTokens.bar to (20 to 24),
        SwitchTokens.trackWidth to (36 to 44),
        SwitchTokens.trackHeight to (20 to 24),
        SwitchTokens.thumb to (16 to 20),
        SwitchTokens.check to (16 to 20),
    )

    private val gaps = listOf(
        SpacingTokens.edge to (12 to 16),
        SpacingTokens.edgeWide to (16 to 16),
        SpacingTokens.rowIcon to (12 to 16),
        SpacingTokens.block to (8 to 12),
        SpacingTokens.section to (12 to 16),
        SpacingTokens.rowPad to (8 to 12),
        SpacingTokens.buttonPad to (12 to 16),
        SpacingTokens.chipPad to (8 to 12),
        SpacingTokens.linePad to (8 to 12),
        SpacingTokens.cardButtonGap to (8 to 12),
        SpacingTokens.dialogButtonGap to (12 to 16),
    )

    @Test
    fun everyLengthHasTheTwoValuesOfTheStandard() {
        assertTable(*(heights + exceptions + marks + gaps).toTypedArray())
        assertTable(SpacingTokens.inline to (8 to 8), SpacingTokens.tight to (4 to 4))
        assertEquals(
            listOf(SpacingTokens.edge, SpacingTokens.block, SpacingTokens.section),
            listOf(SpacingTokens.padding, SpacingTokens.gapBlock, SpacingTokens.gapSection),
        )
    }

    @Test
    fun theNormalLengthsFollowTheRatioFromTheCompactOnes() {
        heights.forEach { (token, row) -> assertEquals(ceil(row.first * 1.25 / 4).toInt() * 4, row.second, "$token") }
        marks.forEach { (token, row) -> assertTrue(abs(row.first * 1.25 - row.second) <= 2, "$token") }
        gaps.forEach { (token, row) -> assertEquals(minOf(row.first + 4, 16), row.second, "$token") }
        assertTrue(exceptions.none { (_, row) -> ceil(row.first * 1.25 / 4).toInt() * 4 == row.second })
    }

    @Test
    fun aRowThatIsTappedInTheNormalDensityHoldsAFinger() {
        val rows = listOf(
            RowTokens.oneLine,
            RowTokens.twoLine,
            RowTokens.menuTouch,
            RowTokens.explorerTree,
            RowTokens.cardOption,
            RowTokens.sectionHeader,
            ControlTokens.textField,
        )
        assertTrue(rows.all { it.normal >= ControlTokens.hitTouch })
    }

    @Test
    fun everyTextHasTheTwoSizesOfTheStandard() {
        val found = with(TypeTokens) {
            val interfaceTexts = listOf(title, row, medium, meta)
            interfaceTexts + chat + message + extraLarge + large + headingSmall + chatCode + code + extraSmall
        }
        val compact = listOf(20f, 14.5f, 14f, 12.5f, 15f, 15f, 20f, 16f, 15f, 13.05f, 12.5f, 11f)
        assertEquals(compact, found.map { it.compact.size.value })
        val others = (found - TypeTokens.chat).map { it.compact }
        assertTrue(others.all { it.line.value == it.size.value * TypeTokens.LEADING })
        val normal = listOf(22, 16, 16, 14, 16, 16, 22, 18, 16, 14, 14, 12)
        val lines = listOf(28, 24, 24, 20, 24, 24, 28, 24, 24, 19, 19, 16)
        assertEquals(normal.zip(lines), found.map { it.normal.size.value.toInt() to it.normal.line.value.toInt() })
        assertEquals(normal, compact.map { (it * 9 / 8 / 2).roundToInt() * 2 })
    }

    @Test
    fun theLinesOfTheChatFollowThePersonAndCodeFollowsTheChat() {
        fun lines(density: DisplayDensity, height: Float) =
            ChatLines.chat(density, height).line.value to ChatLines.code(density, height).line.value
        assertEquals(24f to 19f, lines(DisplayDensity.Normal, ChatLines.DEFAULT))
        assertEquals(22.5f to TypeTokens.chatCode.compact.line.value, lines(DisplayDensity.Compact, ChatLines.DEFAULT))
        val (chat, code) = lines(DisplayDensity.Normal, 1.8f)
        assertEquals(28.8f, chat, absoluteTolerance = 0.01f)
        assertEquals(22.8f, code, absoluteTolerance = 0.01f)
        assertEquals(14f * 1.2f, lines(DisplayDensity.Normal, 1.2f).second, "the letters do not touch")
    }
}
