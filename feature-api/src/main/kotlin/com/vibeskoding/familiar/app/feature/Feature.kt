package com.vibeskoding.familiar.app.feature

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import com.vibeskoding.familiar.core.session.SessionRef

/** A feature module as the shell sees it: the destinations it owns and how to draw them. */
interface Feature {
    fun owns(destination: Destination): Boolean

    /** Draws [destination], one that this feature [owns]. It fills the pane the shell gives it. */
    @Composable
    fun Content(destination: Destination, navigator: Navigator, modifier: Modifier)
}

/** A part of a session's screen that another feature draws. */
fun interface SessionSlot {
    @Composable
    fun Content(session: SessionRef, navigator: Navigator, modifier: Modifier)
}

/** The parts the chat screen shows but does not own. */
data class ChatSlots(
    /** Message box, queue, chips and pickers. */
    val composer: SessionSlot,
    /** The open requests of the session, above the message box. */
    val decisions: SessionSlot,
    /** Messages on their way to the computer: the last item of the message list, never part of the dock (US-194). */
    val outgoing: SessionSlot,
)
