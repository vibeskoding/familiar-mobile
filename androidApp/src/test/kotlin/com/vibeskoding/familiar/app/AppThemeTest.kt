package com.vibeskoding.familiar.app

import android.app.UiModeManager
import com.vibeskoding.familiar.core.design.DisplayDensity
import com.vibeskoding.familiar.core.settings.DensityChoice
import com.vibeskoding.familiar.core.settings.Settings
import com.vibeskoding.familiar.core.settings.ThemeChoice
import kotlin.test.Test
import kotlin.test.assertEquals

class AppThemeTest {
    @Test
    fun everyChoiceHasItsModeAndTheDefaultFollowsThePhone() {
        val modes = ThemeChoice.entries.associateWith(::nightModeOf)
        val expected = mapOf(
            ThemeChoice.System to UiModeManager.MODE_NIGHT_AUTO,
            ThemeChoice.Light to UiModeManager.MODE_NIGHT_NO,
            ThemeChoice.Dark to UiModeManager.MODE_NIGHT_YES,
        )
        assertEquals(expected, modes)
    }

    @Test
    fun everyDensityChoiceHasItsDensityAndTheDefaultIsNormal() {
        val expected =
            mapOf(DensityChoice.Normal to DisplayDensity.Normal, DensityChoice.Compact to DisplayDensity.Compact)
        assertEquals(expected, DensityChoice.entries.associateWith(::densityOf))
        assertEquals(DisplayDensity.Normal, densityOf(DensityChoice.of(Settings.density.default)))
    }
}
