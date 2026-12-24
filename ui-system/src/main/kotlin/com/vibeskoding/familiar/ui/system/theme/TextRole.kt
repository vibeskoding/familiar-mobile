package com.vibeskoding.familiar.ui.system.theme

import androidx.compose.runtime.Composable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import com.vibeskoding.familiar.core.design.ChatLines
import com.vibeskoding.familiar.core.design.DensityText
import com.vibeskoding.familiar.core.design.DisplayDensity
import com.vibeskoding.familiar.core.design.TextSize
import com.vibeskoding.familiar.core.design.TypeTokens

/** What a text is for; the size, weight and family follow from it. */
enum class TextRole(
    private val sizeAt: (density: DisplayDensity, chatLineHeight: Float) -> TextSize,
    private val weight: FontWeight = FontWeight.Normal,
    private val family: FontFamily = FontFamily.SansSerif,
) {
    /** The one title of a screen or panel. */
    Title(TypeTokens.title, FontWeight.SemiBold),

    /** The name of the place in a bar, and the title of a row. */
    Row(TypeTokens.row, FontWeight.Medium),
    Body(TypeTokens.medium),
    Meta(TypeTokens.meta),
    Section(TypeTokens.meta, FontWeight.SemiBold),

    /** Replies and what the person said; its lines stand as far apart as the person wants. */
    Chat(ChatLines::chat),

    /** What the person types. */
    Message(TypeTokens.message),

    /** The headings of a reply: the first level, the second, and all below. */
    HeadingLarge(TypeTokens.extraLarge, FontWeight.SemiBold),
    HeadingMedium(TypeTokens.large, FontWeight.SemiBold),
    HeadingSmall(TypeTokens.headingSmall, FontWeight.SemiBold),

    /** Code in the chat and in viewers. */
    ChatCode(ChatLines::code, family = FontFamily.Monospace),

    /** Keys, fingerprints and commands. */
    Code(TypeTokens.code, family = FontFamily.Monospace),
    ;

    constructor(
        text: DensityText,
        weight: FontWeight = FontWeight.Normal,
        family: FontFamily = FontFamily.SansSerif,
    ) : this({ density, _ -> text.at(density) }, weight, family)

    /** The Compose style of the theme; it has no colour, which depends on where the text stands. */
    val style: TextStyle
        @Composable
        @ReadOnlyComposable
        get() = FamiliarTheme.textStyles.getValue(this)

    internal fun styleAt(density: DisplayDensity, chatLineHeight: Float): TextStyle {
        val size = sizeAt(density, chatLineHeight)
        return TextStyle(
            fontSize = size.size.toTextUnit(),
            lineHeight = size.line.toTextUnit(),
            fontWeight = weight,
            fontFamily = family,
        )
    }

    internal companion object {
        fun styles(density: DisplayDensity, chatLineHeight: Float): Map<TextRole, TextStyle> =
            entries.associateWith { it.styleAt(density, chatLineHeight) }
    }
}
