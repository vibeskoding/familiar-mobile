package com.vibeskoding.familiar.app.ui.computers

import androidx.compose.runtime.Immutable
import com.vibeskoding.familiar.app.presentation.computers.ConnectionBlocker
import com.vibeskoding.familiar.app.presentation.computers.PasswordInstall
import com.vibeskoding.familiar.app.presentation.computers.PhoneKeyState
import com.vibeskoding.familiar.core.computer.Computer

/**
 * What the screen of a [blocker] shows. [ranCommand]: the person said the install command ran, and it did not help.
 * [notStored]: the trust of the last tap could not be saved.
 */
@Immutable
internal data class BlockerUi(
    val blocker: ConnectionBlocker,
    val computer: Computer,
    val phoneKey: PhoneKeyState,
    val ranCommand: Boolean,
    val notStored: Boolean,
    /** The networks the phone is in now, for the limit of the key line (US-003.3). */
    val networks: List<String> = emptyList(),
    val password: PasswordInstall = PasswordInstall.Idle,
)
