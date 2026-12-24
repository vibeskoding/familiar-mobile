package com.vibeskoding.familiar.ui.system.theme

import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import com.vibeskoding.familiar.core.design.Palette
import com.vibeskoding.familiar.core.design.Themes

private val LocalPalette = staticCompositionLocalOf { Themes.light }

/**
 * Provides the Familiar theme to [content]. The [palette] is the measured token data from `shared-core`; this function
 * only binds it to Compose. Screens read colours through [FamiliarTheme.palette] and never define a value of their own.
 */
@Composable
fun FamiliarTheme(
    palette: Palette = if (isSystemInDarkTheme()) Themes.dark else Themes.light,
    content: @Composable () -> Unit,
) {
    val feedback = remember(palette) { PointerFeedback(palette.surface.foreground.toColor()) }
    CompositionLocalProvider(LocalPalette provides palette, LocalIndication provides feedback, content = content)
}

/** Accessors for the current theme, in the style of `MaterialTheme`. */
object FamiliarTheme {
    /** The active palette; recomposes readers when the theme switches. */
    val palette: Palette
        @Composable
        @ReadOnlyComposable
        get() = LocalPalette.current
}
