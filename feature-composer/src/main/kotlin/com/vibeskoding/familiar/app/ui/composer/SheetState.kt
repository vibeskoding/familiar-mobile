package com.vibeskoding.familiar.app.ui.composer

import androidx.compose.runtime.Composable
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue

/** Whether a sheet is open, where more than its own button opens it. */
@Stable
internal class SheetState(open: MutableState<Boolean>) {
    var isOpen by open
}

@Composable
internal fun rememberSheetState(): SheetState {
    val open = rememberSaveable { mutableStateOf(false) }
    return SheetState(open)
}
