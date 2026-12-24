package com.vibeskoding.familiar.app.presentation.settings

import androidx.compose.runtime.Immutable
import com.vibeskoding.familiar.app.presentation.update.UpdatesUi
import com.vibeskoding.familiar.core.computer.Computer

/** One row with its value. */
@Immutable
sealed interface SettingsRow {
    data class Switch(val item: SwitchItem, val on: Boolean) : SettingsRow

    /** [chosen] is the key of one of the item's choices. */
    data class Choice(val item: ChoiceItem, val chosen: String) : SettingsRow

    /** [stored] is what the setting holds; the empty text follows what [item] follows. */
    data class Slider(val item: SliderItem, val stored: String) : SettingsRow

    data class Place(val item: PlaceItem) : SettingsRow

    /** The version and its update; a check needs [isCheckOn]. */
    data class Updates(val updates: UpdatesUi, val isCheckOn: Boolean) : SettingsRow

    /**
     * Clears what the phone keeps of [computer], or of every computer when it is null (US-082). [sizeBytes] is null
     * when nobody can say it.
     */
    data class Clear(val computer: Computer?, val sizeBytes: Long?) : SettingsRow
}

/** One category with at least one row. */
@Immutable
data class SectionUi(val section: SettingsSection, val rows: List<SettingsRow>)

/** The settings as the screen shows them; [failure] is the last change that did not reach the store. */
@Immutable
data class SettingsUi(
    val sections: List<SectionUi>,
    val failure: SettingsFailure? = null,
    val canReport: Boolean = false,
)

/** What could not be stored. The row still shows the old value. */
enum class SettingsFailure { NotSaved, NotCleared }
