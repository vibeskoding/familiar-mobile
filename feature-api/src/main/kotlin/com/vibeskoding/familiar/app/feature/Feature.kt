package com.vibeskoding.familiar.app.feature

import androidx.compose.foundation.layout.Column
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import com.vibeskoding.familiar.core.session.SessionRef

/** A feature module as the shell sees it: the destinations it owns and how to draw them. */
interface Feature {
    fun owns(destination: Destination): Boolean

    /**
     * Whether [destination] is drawn with a `DockedColumn`. On a phone that stands half folded on a table such a place
     * gets both halves; every other place stays above the fold (US-130.2).
     */
    fun hasDock(destination: Destination): Boolean = false

    /** Draws [destination], one that this feature [owns]. It fills the pane the shell gives it. */
    @Composable
    fun Content(destination: Destination, navigator: Navigator, modifier: Modifier)
}

/** A part of a session's screen that another feature draws. */
fun interface SessionSlot {
    @Composable
    fun Content(session: SessionRef, navigator: Navigator, modifier: Modifier)
}

/** A part of the whole window that a feature draws above the panes; it draws nothing while it has nothing to say. */
fun interface AppSlot {
    @Composable
    fun Content(navigator: Navigator, modifier: Modifier)
}

/** Every one of [slots] that has something to say, one under the other, the first on top. */
fun stacked(vararg slots: AppSlot): AppSlot = AppSlot { navigator, modifier ->
    Column(modifier, horizontalAlignment = Alignment.CenterHorizontally) {
        slots.forEach { it.Content(navigator, Modifier) }
    }
}

/** Draws a block of a reply from its source text. */
fun interface BlockSlot {
    @Composable
    fun Content(source: String, modifier: Modifier)
}

/** The blocks of a reply that the files feature draws and the chat shows (US-154). */
data class DrawnBlocks(val diagram: BlockSlot, val formula: BlockSlot)

/** The parts the chat screen shows but does not own. */
data class ChatSlots(
    /** Message box, queue, chips and pickers. */
    val composer: SessionSlot,
    /** The open requests of the session, above the message box. */
    val decisions: SessionSlot,
    /** Messages on their way to the computer: the last item of the message list, never part of the dock (US-194). */
    val outgoing: SessionSlot,
)
