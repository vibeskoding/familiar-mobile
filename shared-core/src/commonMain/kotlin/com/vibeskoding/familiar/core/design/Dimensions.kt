// reason: this file is the token table; every literal is a named design token from the accepted prototype.
@file:Suppress("MagicNumber")

package com.vibeskoding.familiar.core.design

/** Corner radii. Boxes (cards, composer, popovers, chips, buttons, bubbles) are 8 dp; list rows are square (DEC-93). */
public object ShapeTokens {
    public val box: Dp = Dp.of(8)
    public val switchThumb: Dp = Dp.of(6)

    /** A rule, and the edge of a table and of a code block. */
    public val line: Dp = Dp.of(1)

    /** The dashes of the edge around something that is not final yet. */
    public val dash: Dp = Dp.of(4)

    /** The line around a control that has the keyboard focus. */
    public val focusEdge: Dp = Dp.of(2)
    public val listRow: Dp = Dp.of(0)

    /** Dots and avatars up to this size are drawn as circles. */
    public val circleMaxSize: Dp = Dp.of(8)
}

/** Bar heights (DEC-99). */
public object BarTokens {
    public val appBar: DensityDp = DensityDp.of(48, 60)

    /** App bar height when the window is at most [compactHeightMax] tall (DEC-66). */
    public val appBarCompactHeight: DensityDp = DensityDp.of(40, 48)
    public val compactHeightMax: Dp = Dp.of(480)
    public val toolbar: DensityDp = DensityDp.of(36, 48)
    public val subBar: DensityDp = DensityDp.of(36, 48)
    public val sheetHead: DensityDp = DensityDp.of(44, 56)
    public val popupHead: DensityDp = DensityDp.of(44, 56)
}

/** Row heights (DEC-80, DEC-81, DEC-99). */
public object RowTokens {
    public val oneLine: DensityDp = DensityDp.of(36, 48)
    public val twoLine: DensityDp = DensityDp.of(52, 68)
    public val threeLine: DensityDp = DensityDp.of(68, 88)
    public val sessionTwoLineCompact: DensityDp = DensityDp.of(60, 76)
    public val sessionThreeLineCompact: DensityDp = DensityDp.of(76, 96)
    public val explorerTree: DensityDp = DensityDp.of(32, 48)
    public val menuPointer: DensityDp = DensityDp.of(32, 40)
    public val menuTouch: DensityDp = DensityDp.of(40, 48)
    public val cardOption: DensityDp = DensityDp.of(36, 48)

    /** A section of the session list; a tap folds it. */
    public val sectionHeader: DensityDp = DensityDp.of(48, 48)
}

/** Control sizes (DEC-83, DEC-91, DEC-101). */
public object ControlTokens {
    public val iconButtonVisual: DensityDp = DensityDp.of(32, 40)
    public val buttonVisual: DensityDp = DensityDp.of(32, 40)
    public val hitTouch: Dp = Dp.of(48)
    public val hitFinePointer: Dp = Dp.of(40)
    public val chip: DensityDp = DensityDp.of(28, 36)
    public val textField: DensityDp = DensityDp.of(48, 56)
    public val composerMinHeight: DensityDp = DensityDp.of(48, 56)
    public val composerFooter: DensityDp = DensityDp.of(36, 48)
}

/** Icon sizes (DEC-86, DEC-99): 16 dp in rows and menus, 20 dp in bars. */
public object IconTokens {
    public val row: DensityDp = DensityDp.of(16, 20)
    public val bar: DensityDp = DensityDp.of(20, 24)
}

/** Readable width caps (DEC-94, DEC-97, DEC-103). */
public object CapTokens {
    public val content: Dp = Dp.of(720)
    public val bottomSheet: Dp = Dp.of(640)
    public val dialog: Dp = Dp.of(560)
    public val pickerMaxWidth: Dp = Dp.of(400)
    public val pickerWideMaxWidth: Dp = Dp.of(520)
    public val pickerWindowMargin: Dp = Dp.of(32)
    public val pickerMaxHeight: Dp = Dp.of(560)
    public val menuMaxWidth: Dp = Dp.of(280)
}

/** Window widths where the layout changes (architecture section 3.3). */
public object WindowTokens {
    public val compactMin: Dp = Dp.of(0)
    public val mediumMin: Dp = Dp.of(600)

    /** From this width the session list is a permanent sidebar beside the main pane. */
    public val expandedMin: Dp = Dp.of(840)
    public val largeMin: Dp = Dp.of(1200)
}

/** Pane sizes (DEC-69, DEC-71, DEC-102). */
public object PaneTokens {
    public val sidebar: Dp = Dp.of(320)
    public val rail: Dp = Dp.of(64)
    public val drawerMax: Dp = Dp.of(360)

    /** A drag that starts this close to the edge of the window opens the drawer. */
    public val drawerEdge: Dp = Dp.of(24)
    public val supportMinTerminal: Dp = Dp.of(560)
    public val supportMinFiles: Dp = Dp.of(320)
    public val chatMinBesidePane: Dp = Dp.of(400)

    /** Nothing that is touched stands closer to a fold on a table (LS-11). */
    public val dockGap: Dp = Dp.of(24)

    /** The least height for controls below a fold: a message box with its footer. */
    public val dockMin: Dp = Dp.of(96)

    /** The modal drawer takes this share of the window width, up to [drawerMax]. */
    public const val DRAWER_SHARE: Float = 0.85f
}

/**
 * Insets and gaps by what they are for (section 3.3 of `docs/design/ui-standard.md`). A screen uses these names. The
 * steps [s1] to [s8] are the scale below them: [s2] is 8 dp at both densities, because it stands for gaps that grow
 * and for gaps that do not.
 */
public object SpacingTokens {
    public val s1: DensityDp = DensityDp.of(4, 4)
    public val s2: DensityDp = DensityDp.of(8, 8)
    public val s3: DensityDp = DensityDp.of(12, 16)
    public val s4: DensityDp = DensityDp.of(16, 16)
    public val s5: DensityDp = DensityDp.of(20, 20)
    public val s6: DensityDp = DensityDp.of(24, 24)
    public val s7: DensityDp = DensityDp.of(32, 32)
    public val s8: DensityDp = DensityDp.of(48, 48)

    /** The side inset of rows, sheets, menus, cards, bars and code. */
    public val edge: DensityDp = DensityDp.of(12, 16)

    /** The side inset of session rows, confirmations and forms. */
    public val edgeWide: DensityDp = DensityDp.of(16, 16)

    /** From the icon of a row to its text. */
    public val rowIcon: DensityDp = DensityDp.of(12, 16)

    /** Between the blocks of the chat, and between the parts of a card. */
    public val block: DensityDp = DensityDp.of(8, 12)
    public val section: DensityDp = DensityDp.of(12, 16)

    /** Above and below the text of a session row, of a message of the person and of code. */
    public val rowPad: DensityDp = DensityDp.of(8, 12)

    /** At the sides of a line of code in a viewer or a difference, and of a table cell. */
    public val linePad: DensityDp = DensityDp.of(8, 12)

    /** At the sides of a button. */
    public val buttonPad: DensityDp = DensityDp.of(12, 16)

    /** At the sides of a chip. */
    public val chipPad: DensityDp = DensityDp.of(8, 12)
    public val cardButtonGap: DensityDp = DensityDp.of(8, 12)
    public val dialogButtonGap: DensityDp = DensityDp.of(12, 16)

    /** From an icon to its label, and from fact to fact. */
    public val inline: DensityDp = DensityDp.of(8, 8)

    /** From a title to its second line, and between the items of a list. */
    public val tight: DensityDp = DensityDp.of(4, 4)

    /** [edge], [block] and [section] under the names of the first screens. */
    public val padding: DensityDp get() = edge
    public val gapBlock: DensityDp get() = block
    public val gapSection: DensityDp get() = section
}

/** Motion durations (DEC-70, DEC-95); every one is [Millis.ZERO] under reduced motion. */
public object MotionTokens {
    public val fast: Millis = Millis(100L)
    public val medium: Millis = Millis(200L)
    public val slow: Millis = Millis(320L)

    /** One turn of the arc that marks a working session. */
    public val turn: Millis = Millis(1_400L)

    /** The duration to use for [token] given the user's reduced-motion setting. */
    public fun resolve(token: Millis, reducedMotion: ReducedMotion): Millis = when (reducedMotion) {
        ReducedMotion.On -> Millis.ZERO
        ReducedMotion.Off -> token
    }
}

/** How strongly the text colour covers an element under a pointer or a finger, and the wait before its name shows. */
public object PointerTokens {
    public const val HOVER_SHARE: Float = 0.06f
    public const val PRESS_SHARE: Float = 0.12f
    public val tooltipDelay: Millis = Millis(500L)
}

/** The user's reduced-motion setting, as a type rather than a boolean flag. */
public enum class ReducedMotion { On, Off }
