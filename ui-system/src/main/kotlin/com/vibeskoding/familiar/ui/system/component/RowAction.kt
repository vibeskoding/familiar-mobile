package com.vibeskoding.familiar.ui.system.component

import androidx.compose.runtime.Immutable
import com.vibeskoding.familiar.ui.system.icons.UiAction

/** A button that a row keeps behind its end, see [SwipeReveal]; [label] is its accessible name. */
@Immutable
data class RowAction(val action: UiAction, val label: String, val onClick: () -> Unit)
