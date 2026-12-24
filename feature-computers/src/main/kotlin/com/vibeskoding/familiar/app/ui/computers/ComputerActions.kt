package com.vibeskoding.familiar.app.ui.computers

import androidx.compose.runtime.Immutable
import com.vibeskoding.familiar.app.presentation.computers.ConnectionBlocker
import com.vibeskoding.familiar.app.presentation.computers.SaveResult
import com.vibeskoding.familiar.core.computer.Computer
import com.vibeskoding.familiar.core.computer.ComputerForm

/** Carries a text to the computer: onto the clipboard, or through the share sheet of the phone. */
@Immutable
data class TextActions(val copy: (String) -> Unit, val share: (String) -> Unit)

/** What the person can do on the list of computers. */
@Immutable
data class ComputersActions(
    val back: () -> Unit,
    val add: () -> Unit,
    val open: (Computer) -> Unit,
    val remove: (Computer) -> Unit,
    val removeWithKey: (Computer) -> Unit,
    val putReportAway: () -> Unit,
    val putStopAway: () -> Unit,
    val text: TextActions,
)

/** What the form to add a computer does. [save] checks what was typed and stores it. */
@Immutable
data class AddComputerActions(
    val save: suspend (ComputerForm) -> SaveResult,
    val saved: (Computer) -> Unit,
    val cancel: () -> Unit,
)

/**
 * What the person can do about one computer. [trust] gives `false` when the answer could not be stored. A place that
 * offers no [rename] or no [replaceKey] shows no control for it.
 */
@Immutable
data class DetailsActions(
    val leave: () -> Unit,
    val retry: () -> Unit,
    val trust: (ConnectionBlocker.VerifyIdentity) -> Unit,
    val text: TextActions,
    val rename: (suspend (String) -> SaveResult)? = null,
    val replaceKey: ((ConnectionBlocker.IdentityChanged) -> Unit)? = null,
    /** Adds the key line with the password of the person, which the receiver overwrites (US-005). */
    val installWithPassword: ((password: CharArray, line: String) -> Unit)? = null,
)
