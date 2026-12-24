package com.vibeskoding.familiar.app.ui.sessions

import androidx.compose.runtime.Immutable
import com.vibeskoding.familiar.app.presentation.sessions.ListEvent
import com.vibeskoding.familiar.core.session.SessionEntry
import com.vibeskoding.familiar.core.session.SessionRef

/** What the person can do on the session list. */
@Immutable
data class SessionListActions(
    val onOpen: (SessionRef) -> Unit,
    val onCopy: (CopiedText) -> Unit,
    val onRefresh: () -> Unit,
    val onNewSession: () -> Unit,
    val onComputers: () -> Unit,
    val onAddComputer: () -> Unit,
    val onComputer: (Long) -> Unit,
    val onSettings: () -> Unit,
    /** The person looks for another folder for the session. */
    val onMove: (SessionEntry) -> Unit = {},
    val onEvent: (ListEvent) -> Unit = {},
)

/** A text on its way to the clipboard; a folder can name a customer or a secret project, so it is handled with care. */
sealed interface CopiedText {
    val text: String

    data class Plain(override val text: String) : CopiedText

    data class Sensitive(override val text: String) : CopiedText
}
