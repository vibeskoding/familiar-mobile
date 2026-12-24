package com.vibeskoding.familiar.ui.system.theme

import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import com.vibeskoding.familiar.core.design.Sp
import com.vibeskoding.familiar.core.design.TypeTokens

/** What a text is for; the size, weight and family follow from it. */
enum class TextRole(private val size: Sp, private val weight: FontWeight, private val family: FontFamily) {
    /** The one title of a screen or panel. */
    Title(TypeTokens.title, FontWeight.SemiBold, FontFamily.SansSerif),

    /** The name of the place in a bar, and the title of a row. */
    Row(TypeTokens.row, FontWeight.Medium, FontFamily.SansSerif),
    Body(TypeTokens.medium, FontWeight.Normal, FontFamily.SansSerif),
    Meta(TypeTokens.meta, FontWeight.Normal, FontFamily.SansSerif),
    Section(TypeTokens.meta, FontWeight.SemiBold, FontFamily.SansSerif),

    /** Keys, fingerprints and commands. */
    Code(TypeTokens.meta, FontWeight.Normal, FontFamily.Monospace),
    ;

    /** The Compose style; it has no colour, which depends on where the text stands. */
    val style: TextStyle = TextStyle(
        fontSize = size.toTextUnit(),
        lineHeight = size.toTextUnit() * TypeTokens.LEADING,
        fontWeight = weight,
        fontFamily = family,
    )
}
