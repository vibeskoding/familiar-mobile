package com.vibeskoding.familiar.core.layout

import com.vibeskoding.familiar.core.design.Dp
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

class ShellPanesTest {
    private val widths = listOf(300, 360, 599, 600, 839, 840, 863, 864, 1023, 1024, 1199, 1200, 1280, 1920)
    private val listMin = Dp.of(200)

    private fun span(start: Int, end: Int) = Span(Dp.of(start), Dp.of(end))

    private fun book(width: Int, height: Int = 800) =
        WindowShape(Dp.of(width), Dp.of(height), Fold(FoldAxis.Vertical, span(width / 2 - 10, width / 2 + 10)))

    private fun table(width: Int, height: Int = 800) =
        WindowShape(Dp.of(width), Dp.of(height), Fold(FoldAxis.Horizontal, span(height / 2 - 10, height / 2 + 10)))

    private fun flat(width: Int, height: Int = 800) = WindowShape(Dp.of(width), Dp.of(height))

    private fun panes(
        window: WindowShape,
        open: OpenPanes,
        wanted: SidebarMode = SidebarMode.Open,
        min: Dp = listMin,
    ) = shellPanes(window, open, wanted, min)

    @Test
    fun aNarrowWindowShowsOnePaneAndTheListBecomesASidebarFrom840() {
        assertEquals(span(0, 839), panes(flat(839), OpenPanes.ListOnly).list)
        val narrow = panes(flat(839), OpenPanes.Main())
        assertEquals(null to span(0, 839), narrow.list to narrow.main)
        val wide = panes(flat(840), OpenPanes.Main())
        assertEquals(span(0, 320) to span(320, 840), wide.list to wide.main)
        assertEquals(span(320, 840), panes(flat(840), OpenPanes.ListOnly).main)
        assertEquals(span(0, 64), panes(flat(840), OpenPanes.Main(), SidebarMode.Rail).list)
    }

    @Test
    fun aSidebarTooNarrowForTheTextSizeBecomesOnePane() {
        assertEquals(span(0, 320), panes(flat(1280), OpenPanes.Main(), min = Dp.of(320)).list)
        assertNull(panes(flat(1280), OpenPanes.Main(), min = Dp.of(321)).list)
    }

    @Test
    fun supportStandsBesideTheChatOnlyWhenBothKeepTheirWidth() {
        val beside = widths.associateWith { width ->
            SupportKind.entries.filter { kind ->
                val found = panes(flat(width), OpenPanes.Main(kind))
                found.main != null && found.support != null
            }
        }
        val none = emptyList<SupportKind>()
        val files = listOf(SupportKind.Files)
        val both = SupportKind.entries.toList()
        val expected = mapOf(
            300 to none, 360 to none, 599 to none, 600 to none, 839 to none, 840 to files, 863 to files, 864 to files,
            1023 to files, 1024 to both, 1199 to both, 1200 to both, 1280 to both, 1920 to both,
        )
        assertEquals(expected, beside)
    }

    @Test
    fun theSidebarBecomesARailOnlyWhenThatMakesTheRoom() {
        fun mode(width: Int, kind: SupportKind) = panes(flat(width), OpenPanes.Main(kind)).sidebar
        assertEquals(SidebarMode.Rail, mode(1039, SupportKind.Files))
        assertEquals(SidebarMode.Open, mode(1040, SupportKind.Files))
        assertEquals(SidebarMode.Open, mode(1023, SupportKind.Terminal))
        assertEquals(SidebarMode.Rail, mode(1024, SupportKind.Terminal))
        assertEquals(SidebarMode.Rail, mode(1279, SupportKind.Terminal))
        assertEquals(SidebarMode.Open, mode(1280, SupportKind.Terminal))
    }

    @Test
    fun supportReplacesTheChatWhenItDoesNotFit() {
        val found = panes(flat(360), OpenPanes.Main(SupportKind.Terminal))
        assertEquals(null to span(0, 360), found.main to found.support)
    }

    @Test
    fun aBookPutsTheListLeftOfTheHingeAndTheSessionRightOfIt() {
        val found = panes(book(700), OpenPanes.Main())
        assertEquals(span(0, 340) to span(360, 700), found.list to found.main)
        assertNull(panes(book(300), OpenPanes.Main()).list)
        val support = panes(book(1200), OpenPanes.Main(SupportKind.Terminal))
        assertEquals(span(0, 590) to span(610, 1200), support.main to support.support)
    }

    @Test
    fun aBookKeepsTheChatBesideAToolOnlyWhenBothHalvesAreWideEnough() {
        fun chatIsBeside(width: Int, tool: SupportKind) = panes(book(width), OpenPanes.Main(tool)).main != null
        assertEquals(listOf(false, true), listOf(818, 820).map { chatIsBeside(it, SupportKind.Files) })
        assertEquals(listOf(false, true), listOf(1138, 1140).map { chatIsBeside(it, SupportKind.Terminal) })
    }

    @Test
    fun noPaneAndNoOverlayTouchesTheHingeOrLeavesTheWindow() {
        val opens = listOf(OpenPanes.ListOnly, OpenPanes.Main()) + SupportKind.entries.map { OpenPanes.Main(it) }
        val shapes = widths.flatMap { width ->
            listOf(360, 400, 800).flatMap { listOf(flat(width, it), book(width, it), table(width, it)) }
        }
        val found = shapes.flatMap { shape ->
            opens.flatMap { open -> SidebarMode.entries.map { mode -> shape to panes(shape, open, mode) } }
        }
        found.forEach { (shape, panes) -> assertTrue(isSound(shape, panes), "$shape -> $panes") }
        shapes.forEach { shape ->
            val overlay = shape.overlayArea
            assertTrue(offHinge(shape, listOf(overlay.across), listOf(overlay.down)), "$shape $overlay")
        }
    }

    /** At least one pane, each inside the window and wider than nothing, none over another or over the hinge. */
    private fun isSound(window: WindowShape, panes: ShellPanes): Boolean {
        val across = listOfNotNull(panes.list, panes.main, panes.support)
        val inside = across.all { it.start >= Dp.of(0) && it.end <= window.width && it.size > Dp.of(0) }
        val apart = across.zipWithNext().all { (left, right) -> left.end <= right.start }
        return across.isNotEmpty() && inside && apart && offHinge(window, across, listOf(panes.down))
    }

    private fun offHinge(window: WindowShape, across: List<Span>, down: List<Span>): Boolean {
        val fold = window.fold ?: return true
        val spans = if (fold.axis == FoldAxis.Vertical) across else down
        return spans.all { it.end <= fold.hinge.start || it.start >= fold.hinge.end }
    }

    @Test
    fun theBarIsLowerUpToAHeightOf480() {
        val heights = mapOf(479 to 40, 480 to 40, 481 to 48, 800 to 48)
        assertEquals(heights.mapValues { Dp.of(it.value) }, heights.mapValues { flat(800, it.key).appBar.compact })
    }
}
