// reason: this file is a token table; every literal is a named design token from the accepted prototype.
@file:Suppress("MagicNumber")

package com.vibeskoding.familiar.core.design

/** The on/off switch and the tick box of an option row. */
public object SwitchTokens {
    public val trackWidth: DensityDp = DensityDp.of(36, 44)
    public val trackHeight: DensityDp = DensityDp.of(20, 24)
    public val thumb: DensityDp = DensityDp.of(16, 20)
    public val inset: Dp = Dp.of(2)
    public val check: DensityDp = DensityDp.of(16, 20)
}

/** Menus, banners and messages that float above a pane. */
public object OverlayTokens {
    public val menuMinWidth: Dp = Dp.of(200)
    public val menuSection: DensityDp = DensityDp.of(24, 32)
    public val banner: DensityDp = DensityDp.of(32, 40)
    public val messageMaxWidth: Dp = Dp.of(480)
    public val elevation: Dp = Dp.of(8)

    /** The largest share of the window height that a sheet takes; the rest shows what is below it. */
    public const val SHEET_HEIGHT_SHARE: Float = 0.9f
}
