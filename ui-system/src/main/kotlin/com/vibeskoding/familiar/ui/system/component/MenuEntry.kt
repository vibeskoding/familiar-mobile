package com.vibeskoding.familiar.ui.system.component

import androidx.compose.runtime.Immutable
import com.vibeskoding.familiar.ui.system.icons.UiAction

/** How a menu row stands out. */
enum class EntryWeight { Plain, Danger }

/** Whether a menu row is one of several choices, and if so whether it is the chosen one. */
enum class EntryChoice { None, Off, On }

/** One row of a menu. The [action] picks the icon, so the same action looks the same in every menu. */
@Immutable
data class MenuEntry(
    val action: UiAction,
    val label: String,
    val onClick: () -> Unit,
    val weight: EntryWeight = EntryWeight.Plain,
    val choice: EntryChoice = EntryChoice.None,
    val enabled: Boolean = true,
)
