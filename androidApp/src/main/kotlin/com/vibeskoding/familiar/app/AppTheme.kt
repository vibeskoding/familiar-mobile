package com.vibeskoding.familiar.app

import android.app.UiModeManager
import android.content.Context
import com.vibeskoding.familiar.core.design.ChatLines
import com.vibeskoding.familiar.core.design.DisplayDensity
import com.vibeskoding.familiar.core.settings.ChatLineHeight
import com.vibeskoding.familiar.core.settings.DensityChoice
import com.vibeskoding.familiar.core.settings.Settings
import com.vibeskoding.familiar.core.settings.ThemeChoice
import com.vibeskoding.familiar.host.data.SettingsStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map

/**
 * Hands the theme the person chose to the system, which keeps it for this app: the start screen, the system bars,
 * system dialogs and `isSystemInDarkTheme` then all follow it, also at the next start before the store is read.
 */
internal suspend fun followThemeChoice(context: Context, settings: SettingsStore) {
    val system = context.getSystemService(UiModeManager::class.java)
    settings.observe(Settings.theme).map(ThemeChoice::of).distinctUntilChanged().collect { choice ->
        system.setApplicationNightMode(nightModeOf(choice))
    }
}

/** How the person wants the app to look: the room for the content, and how far apart the lines of the chat stand. */
internal data class Appearance(val density: DisplayDensity, val chatLineHeight: Float)

/** The choices now and after every change. */
internal fun appearances(settings: SettingsStore): Flow<Appearance> =
    combine(settings.observe(Settings.density), settings.observe(Settings.chatLineHeight)) { density, lines ->
        Appearance(densityOf(DensityChoice.of(density)), ChatLineHeight.of(lines) ?: ChatLines.DEFAULT)
    }.distinctUntilChanged()

internal fun densityOf(choice: DensityChoice): DisplayDensity = when (choice) {
    DensityChoice.Normal -> DisplayDensity.Normal
    DensityChoice.Compact -> DisplayDensity.Compact
}

/** For one app, the automatic mode means that the app has no mode of its own and follows the phone. */
internal fun nightModeOf(choice: ThemeChoice): Int = when (choice) {
    ThemeChoice.System -> UiModeManager.MODE_NIGHT_AUTO
    ThemeChoice.Light -> UiModeManager.MODE_NIGHT_NO
    ThemeChoice.Dark -> UiModeManager.MODE_NIGHT_YES
}
