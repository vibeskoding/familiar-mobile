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
            idle = Argb.rgb(0x6A45D9),
            working = Argb.rgb(0xB85A00),
            workingText = Argb.rgb(0x9E4D00),
            waiting = Argb.rgb(0x8A6D00),
            waitingText = Argb.rgb(0x7A6000),
            done = Argb.rgb(0x1E7A32),
            stopped = Argb.rgb(0xC62828),
            archived = Argb.rgb(0x6B6B6B),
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
        terminal = TerminalColours(
            background = Argb.rgb(0xFAFAFA),
            foreground = Argb.rgb(0x333333),
            cursor = Argb.rgb(0x005FB8),
            ansi = ansi(
                0x000000, 0xCD3131, 0x107C10, 0x949800,
                0x0451A5, 0xBC05BC, 0x0598BC, 0x555555,
                0x666666, 0xCD3131, 0x14CE14, 0xB5BA00,
                0x0451A5, 0xBC05BC, 0x0598BC, 0xA5A5A5,
            ),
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
            idle = Argb.rgb(0x8B6CF0),
            working = Argb.rgb(0xF27B21),
            workingText = Argb.rgb(0xF27B21),
            waiting = Argb.rgb(0xEBC000),
            waitingText = Argb.rgb(0xEBC000),
            done = Argb.rgb(0x40A34D),
            stopped = Argb.rgb(0xE24C4B),
            archived = Argb.rgb(0x8E8E8E),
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
        terminal = TerminalColours(
            background = Argb.rgb(0x181818),
            foreground = Argb.rgb(0xCCCCCC),
            cursor = Argb.rgb(0xAEAFAD),
            ansi = ansi(
                0x000000, 0xCD3131, 0x0DBC79, 0xE5E510,
                0x2472C8, 0xBC3FBC, 0x11A8CD, 0xE5E5E5,
                0x666666, 0xF14C4C, 0x23D18B, 0xF5F543,
                0x3B8EEA, 0xD670D6, 0x29B8DB, 0xE5E5E5,
            ),
        ),
    )
}

private fun ansi(vararg colours: Int): List<Argb> = colours.map { Argb.rgb(it.toLong()) }
