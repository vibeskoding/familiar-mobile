// reason: this file is a token table; every literal is a named design token from the accepted prototype.
@file:Suppress("MagicNumber")

package com.vibeskoding.familiar.core.design

/** The on/off switch and the tick box of an option row. */
public object SwitchTokens {
    public val trackWidth: Dp = Dp.of(36)
    public val trackHeight: Dp = Dp.of(20)
    public val thumb: Dp = Dp.of(16)
    public val inset: Dp = Dp.of(2)
    public val check: Dp = Dp.of(16)
}

/** Menus, banners and messages that float above a pane. */
public object OverlayTokens {
    public val menuMinWidth: Dp = Dp.of(200)
    public val menuSection: Dp = Dp.of(24)
    public val banner: Dp = Dp.of(32)
    public val messageMaxWidth: Dp = Dp.of(480)
    public val elevation: Dp = Dp.of(8)

    /** The largest share of the window height that a sheet takes; the rest shows what is below it. */
    public const val SHEET_HEIGHT_SHARE: Float = 0.9f
}
