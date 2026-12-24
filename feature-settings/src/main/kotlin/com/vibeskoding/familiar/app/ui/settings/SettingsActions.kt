package com.vibeskoding.familiar.app.ui.settings

import androidx.compose.runtime.Immutable
import com.vibeskoding.familiar.app.presentation.settings.ChoiceItem
import com.vibeskoding.familiar.app.presentation.settings.PlaceItem
import com.vibeskoding.familiar.app.presentation.settings.SliderItem
import com.vibeskoding.familiar.app.presentation.settings.SwitchItem
import com.vibeskoding.familiar.app.ui.update.UpdateActions
import com.vibeskoding.familiar.core.computer.Computer
import com.vibeskoding.familiar.core.settings.StoredChoice

/** Everything a person can do on the settings screen. */
@Immutable
class SettingsActions(
    val moves: SettingsMoves,
    val switch: (SwitchItem, Boolean) -> Unit,
    val choose: (ChoiceItem, StoredChoice) -> Unit,
    val slide: (SliderItem, String) -> Unit,
    /** Clears the cache of one computer, or of all when it is null. */
    val clear: (Computer?) -> Unit,
    val updates: UpdateActions,
)

/** The ways out of the settings screen. */
@Immutable
class SettingsMoves(val back: () -> Unit, val open: (PlaceItem) -> Unit, val about: () -> Unit, val report: () -> Unit)
