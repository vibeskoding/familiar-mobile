// reason: this file is the token table; every literal is a named design token from the accepted prototype.
@file:Suppress("MagicNumber")

package com.vibeskoding.familiar.core.design

/** Corner radii. Boxes (cards, composer, popovers, chips, buttons, bubbles) are 8 dp; list rows are square (DEC-93). */
public object ShapeTokens {
    public val box: Dp = Dp.of(8)
    public val switchThumb: Dp = Dp.of(6)
    public val listRow: Dp = Dp.of(0)

    /** Dots and avatars up to this size are drawn as circles. */
    public val circleMaxSize: Dp = Dp.of(8)
}

/** Bar heights (DEC-99). */
public object BarTokens {
    public val appBar: Dp = Dp.of(48)

    /** App bar height when the window is at most [compactHeightMax] tall (DEC-66). */
    public val appBarCompactHeight: Dp = Dp.of(40)
    public val compactHeightMax: Dp = Dp.of(480)
    public val toolbar: Dp = Dp.of(36)
    public val subBar: Dp = Dp.of(36)
    public val sheetHead: Dp = Dp.of(44)
    public val popupHead: Dp = Dp.of(44)
}

/** Row heights (DEC-80, DEC-81, DEC-99). */
public object RowTokens {
    public val oneLine: Dp = Dp.of(36)
    public val twoLine: Dp = Dp.of(52)
    public val threeLine: Dp = Dp.of(68)
    public val sessionTwoLineCompact: Dp = Dp.of(60)
    public val sessionThreeLineCompact: Dp = Dp.of(76)
    public val explorerTree: Dp = Dp.of(32)
    public val menuPointer: Dp = Dp.of(32)
    public val menuTouch: Dp = Dp.of(40)
    public val cardOption: Dp = Dp.of(36)
}

/** Control sizes (DEC-83, DEC-91, DEC-101). */
public object ControlTokens {
    public val iconButtonVisual: Dp = Dp.of(32)
    public val buttonVisual: Dp = Dp.of(32)
    public val hitTouch: Dp = Dp.of(48)
    public val hitFinePointer: Dp = Dp.of(40)
    public val chip: Dp = Dp.of(28)
    public val textInput: Dp = Dp.of(36)
    public val composerMinHeight: Dp = Dp.of(48)
    public val composerFooter: Dp = Dp.of(36)
}

/** Icon sizes (DEC-86, DEC-99): 16 dp in rows and menus, 20 dp in bars. */
public object IconTokens {
    public val row: Dp = Dp.of(16)
    public val bar: Dp = Dp.of(20)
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

/** The 4 dp spacing grid and the paddings and gaps built on it (`--fam-space-*`, `--fam-pad`, `--fam-gap-*`). */
public object SpacingTokens {
    public val s1: Dp = Dp.of(4)
    public val s2: Dp = Dp.of(8)
    public val s3: Dp = Dp.of(12)
    public val s4: Dp = Dp.of(16)
    public val s5: Dp = Dp.of(20)
    public val s6: Dp = Dp.of(24)
    public val s7: Dp = Dp.of(32)
    public val s8: Dp = Dp.of(48)
    public val padding: Dp = Dp.of(12)
    public val gapBlock: Dp = Dp.of(8)
    public val gapSection: Dp = Dp.of(12)
}

/**
 * Text sizes of the prototype (`--fam-text-*`, `--fam-fs-*`). The roles are fixed by one visual pass before the first
 * screen merges (TE-166); until then these are the measured sizes. [LARGE_TEXT_SCALE_CAP] is the largest font scale
 * applied to the two biggest sizes.
 */
public object TypeTokens {
    public val extraSmall: Sp = Sp(11f)
    public val small: Sp = Sp(12.5f)
    public val medium: Sp = Sp(14f)
    public val large: Sp = Sp(16f)
    public val extraLarge: Sp = Sp(20f)
    public val doubleExtraLarge: Sp = Sp(24f)
    public val title: Sp = Sp(20f)
    public val section: Sp = Sp(11f)
    public val row: Sp = Sp(14.5f)
    public val meta: Sp = Sp(12.5f)
    public val chat: Sp = Sp(15f)

    /** Line height as a multiple of the text size; assistant text uses [ASSISTANT_LEADING]. */
    public const val LEADING: Float = 1.35f
    public const val ASSISTANT_LEADING: Float = 1.5f
    public const val LARGE_TEXT_SCALE_CAP: Float = 1.5f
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
