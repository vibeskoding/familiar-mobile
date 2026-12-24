package com.vibeskoding.familiar.ui.system.theme

import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.text.TextStyle
import com.vibeskoding.familiar.core.design.ChatLines
import com.vibeskoding.familiar.core.design.DisplayDensity
import com.vibeskoding.familiar.core.design.Palette
import com.vibeskoding.familiar.core.design.Themes

private val LocalPalette = staticCompositionLocalOf { Themes.light }
private val LocalDisplayDensity = staticCompositionLocalOf { DisplayDensity.Normal }
private val LocalTextStyles = staticCompositionLocalOf { TextRole.styles(DisplayDensity.Normal, ChatLines.DEFAULT) }

/**
 * Provides the Familiar theme to [content]. The [palette] is the measured token data from `shared-core`; this function
 * only binds it to Compose. [density] decides how much room lengths and texts take, and [chatLineHeight] how far
 * apart the lines of the chat stand. Screens read colours through [FamiliarTheme.palette] and never define a value of
 * their own.
 */
@Composable
fun FamiliarTheme(
    palette: Palette = if (isSystemInDarkTheme()) Themes.dark else Themes.light,
    density: DisplayDensity = DisplayDensity.Normal,
    chatLineHeight: Float = ChatLines.DEFAULT,
    content: @Composable () -> Unit,
) {
    val feedback = remember(palette) { PointerFeedback(palette.surface.foreground.toColor()) }
    val styles = remember(density, chatLineHeight) { TextRole.styles(density, chatLineHeight) }
    CompositionLocalProvider(
        LocalPalette provides palette,
        LocalDisplayDensity provides density,
        LocalTextStyles provides styles,
        LocalIndication provides feedback,
        content = content,
    )
}

/** Accessors for the current theme, in the style of `MaterialTheme`. */
object FamiliarTheme {
    /** The active palette; recomposes readers when the theme switches. */
    val palette: Palette
        @Composable
        @ReadOnlyComposable
        get() = LocalPalette.current

    /** How much room the person gives the content; recomposes readers when it changes. */
    val density: DisplayDensity
        @Composable
        @ReadOnlyComposable
        get() = LocalDisplayDensity.current

    internal val textStyles: Map<TextRole, TextStyle>
        @Composable
        @ReadOnlyComposable
        get() = LocalTextStyles.current
}
