// reason: this file is the token table; every literal is a named design token from the accepted prototype.
@file:Suppress("MagicNumber")

package com.vibeskoding.familiar.core.design

/**
 * The two themes, as measured in the accepted prototype (`tokens.css`, DEC-100, DEC-101).
 *
 * One deliberate difference from the prototype: the light code background is `#ffffff`, the VS Code Light+ editor
 * background, instead of `#f8f8f8`. On `#f8f8f8` the Light+ number and type colours reach only 4.33:1 and 4.32:1,
 * below the 4.5:1 text gate; on `#ffffff` they reach 4.60:1 and 4.59:1 with the Light+ values unchanged.
 */
public object Themes {
    public val light: Palette = Palette(
        surface = SurfaceColours(
            background = Argb.rgb(0xFFFFFF),
            surface = Argb.rgb(0xF6F6F6),
            surfaceVariant = Argb.rgb(0xECECEC),
            sidebar = Argb.rgb(0xF3F3F3),
            foreground = Argb.rgb(0x1F1F1F),
            foregroundMuted = Argb.rgb(0x5A5A5A),
            border = Argb.rgb(0xD4D4D4),
            scrim = Argb(0x66000000),
        ),
        accent = AccentColours(
            accent = Argb.rgb(0x005FB8),
            onAccent = Argb.rgb(0xFFFFFF),
            focus = Argb.rgb(0x0090F1),
            danger = Argb.rgb(0xC4001A),
            warning = Argb.rgb(0x7A5900),
            success = Argb.rgb(0x1B6B1B),
        ),
        state = StateColours(
            panel = Argb.rgb(0x0063D3),
            waiting = Argb.rgb(0xD35F00),
            waitingText = Argb.rgb(0xB54B00),
            working = Argb.rgb(0x0063D3),
            done = Argb.rgb(0x388A34),
            stopped = Argb.rgb(0xE00000),
            saved = Argb.rgb(0x616161),
            interrupted = Argb.rgb(0x616161),
            rewound = Argb(0x80616161),
            brand = Argb.rgb(0xE86A00),
        ),
        code = CodeColours(
            background = Argb.rgb(0xFFFFFF),
            border = Argb.rgb(0xD4D4D4),
            keyword = Argb.rgb(0x0000FF),
            control = Argb.rgb(0xAF00DB),
            string = Argb.rgb(0xA31515),
            number = Argb.rgb(0x098658),
            comment = Argb.rgb(0x008000),
            function = Argb.rgb(0x795E26),
            type = Argb.rgb(0x267F99),
            variable = Argb.rgb(0x001080),
            tag = Argb.rgb(0x800000),
            attribute = Argb.rgb(0xE50000),
            punctuation = Argb.rgb(0x000000),
            diffAdd = Argb(0x1A9BB955),
            diffRemove = Argb(0x1AFF0000),
            diffAddWord = Argb(0x339BB955),
            diffRemoveWord = Argb(0x33FF0000),
        ),
    )

    public val dark: Palette = Palette(
        surface = SurfaceColours(
            background = Argb.rgb(0x1F1F1F),
            surface = Argb.rgb(0x272727),
            surfaceVariant = Argb.rgb(0x333333),
            sidebar = Argb.rgb(0x181818),
            foreground = Argb.rgb(0xCCCCCC),
            foregroundMuted = Argb.rgb(0x9D9D9D),
            border = Argb.rgb(0x454545),
            scrim = Argb(0x99000000),
        ),
        accent = AccentColours(
            accent = Argb.rgb(0x4DAAFC),
            onAccent = Argb.rgb(0x0B0B0B),
            focus = Argb.rgb(0x007FD4),
            danger = Argb.rgb(0xFF6B6B),
            warning = Argb.rgb(0xE5C07B),
            success = Argb.rgb(0x89D185),
        ),
        state = StateColours(
            panel = Argb.rgb(0x59A4F9),
            waiting = Argb.rgb(0xFF9A1F),
            waitingText = Argb.rgb(0xFF9A1F),
            working = Argb.rgb(0x59A4F9),
            done = Argb.rgb(0x89D185),
            stopped = Argb.rgb(0xFF3B3B),
            saved = Argb.rgb(0xCCCCCC),
            interrupted = Argb.rgb(0xCCCCCC),
            rewound = Argb(0x80CCCCCC),
            brand = Argb.rgb(0xFF9A1F),
        ),
        code = CodeColours(
            background = Argb.rgb(0x1E1E1E),
            border = Argb.rgb(0x454545),
            keyword = Argb.rgb(0x569CD6),
            control = Argb.rgb(0xC586C0),
            string = Argb.rgb(0xCE9178),
            number = Argb.rgb(0xB5CEA8),
            comment = Argb.rgb(0x6A9955),
            function = Argb.rgb(0xDCDCAA),
            type = Argb.rgb(0x4EC9B0),
            variable = Argb.rgb(0x9CDCFE),
            tag = Argb.rgb(0x569CD6),
            attribute = Argb.rgb(0x9CDCFE),
            punctuation = Argb.rgb(0xD4D4D4),
            diffAdd = Argb(0x1A9CCC2C),
            diffRemove = Argb(0x1AFF0000),
            diffAddWord = Argb(0x339CCC2C),
            diffRemoveWord = Argb(0x33FF0000),
        ),
    )
}
