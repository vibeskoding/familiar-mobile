package com.vibeskoding.familiar.app.ui.home

import androidx.compose.runtime.Immutable
import com.vibeskoding.familiar.app.presentation.computers.SaveResult
import com.vibeskoding.familiar.core.computer.Computer
import com.vibeskoding.familiar.core.computer.ComputerForm

/** Everything the user can do on the screens; the state holder implements it. */
@Immutable
data class HomeActions(
    val save: suspend (ComputerForm) -> SaveResult,
    val select: (Computer) -> Unit,
    val remove: (Computer) -> Unit,
    val refresh: () -> Unit,
    val trustIdentity: () -> Unit,
    val loadPhoneKey: () -> Unit,
    val copy: (String) -> Unit,
    val share: (String) -> Unit,
)
