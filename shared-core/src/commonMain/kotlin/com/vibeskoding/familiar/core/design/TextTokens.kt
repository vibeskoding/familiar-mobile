// reason: this file is a token table; every literal is a named design token of docs/design/ui-standard.md.
@file:Suppress("MagicNumber")

package com.vibeskoding.familiar.core.design

/** A text size and the height of one line of it. */
public data class TextSize(val size: Sp, val line: Sp)

/** One text size for each [DisplayDensity]. */
public data class DensityText(val compact: TextSize, val normal: TextSize) {
    public fun at(density: DisplayDensity): TextSize = when (density) {
        DisplayDensity.Compact -> compact
        DisplayDensity.Normal -> normal
    }
}

/** Text sizes by what the text is for (section 3.1 of `docs/design/ui-standard.md`). */
public object TypeTokens {
    /** Line height as a multiple of the text size in the compact density, except for the text of the chat. */
    public const val LEADING: Float = 1.35f

    /** The largest font scale of the phone that the two biggest sizes follow. */
    public const val LARGE_TEXT_SCALE_CAP: Float = 1.5f

    public val title: DensityText = text(20f, normal = 22f to 28f)
    public val row: DensityText = text(14.5f, normal = 16f to 24f)

    /** The text of dialogs and menus. */
    public val medium: DensityText = text(14f, normal = 16f to 24f)
    public val meta: DensityText = text(12.5f, normal = 14f to 20f)

    /** Replies and what the person said; [ChatLines] gives the height of the lines. */
    public val chat: DensityText = DensityText(TextSize(Sp(15f), Sp(22.5f)), TextSize(Sp(16f), Sp(24f)))

    /** What the person types. */
    public val message: DensityText = text(15f, normal = 16f to 24f)

    /** The headings of a reply: the first level, the second, and all below. */
    public val extraLarge: DensityText = text(20f, normal = 22f to 28f)
    public val large: DensityText = text(16f, normal = 18f to 24f)
    public val headingSmall: DensityText = text(15f, normal = 16f to 24f)

    /** Code in the chat and in viewers, a little smaller than the text around it, so it never looks larger. */
    public val chatCode: DensityText = text(13.05f, normal = 14f to 19f)

    /** Keys, fingerprints, commands and the editor. */
    public val code: DensityText = text(12.5f, normal = 14f to 19f)

    /** The letter of a change in the file tree. */
    public val extraSmall: DensityText = text(11f, normal = 12f to 16f)

    private fun text(compact: Float, normal: Pair<Float, Float>) = DensityText(
        TextSize(Sp(compact), Sp(compact * LEADING)),
        TextSize(Sp(normal.first), Sp(normal.second)),
    )
}

/** How far apart the lines of the chat stand; the person chooses it (US-227), and code follows in proportion. */
public object ChatLines {
    public const val DEFAULT: Float = 1.5f
    public const val MIN: Float = 1.2f
    public const val MAX: Float = 1.8f

    /** Below this the letters of two lines of code would touch. */
    private const val CODE_MIN = 1.2f

    public fun chat(density: DisplayDensity, lineHeight: Float): TextSize {
        val size = TypeTokens.chat.at(density).size
        return TextSize(size, Sp(size.value * lineHeight))
    }

    public fun code(density: DisplayDensity, lineHeight: Float): TextSize {
        val code = TypeTokens.chatCode.at(density)
        return code.copy(line = Sp(maxOf(code.line.value * lineHeight / DEFAULT, code.size.value * CODE_MIN)))
    }
}
