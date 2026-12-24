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

/**
 * A part of the screens of one computer that another feature draws, such as the step of the setup that installs the
 * approval cards. [onDone] says that the person finished it or left it out.
 */
fun interface ComputerSlot {
    @Composable
    fun Content(computerId: Long, navigator: Navigator, modifier: Modifier, onDone: () -> Unit)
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

/**
 * Draws the body of a block of a reply from its source text. The chat owns the header of the block and the switch
 * between the source and this preview (US-198.5).
 */
fun interface BlockSlot {
    @Composable
    fun Content(source: String, modifier: Modifier)
}

/**
 * The blocks of a reply that the files feature draws and the chat shows (US-154, US-202, US-231). The chat offers a
 * preview only for a kind that has a slot; without one the block stays source. Which of the three drawing slots a
 * fence takes is `drawingKind` of `core/document`.
 */
data class DrawnBlocks(
    /** `mermaid` fences. */
    val diagram: BlockSlot? = null,
    /** Formulas. */
    val formula: BlockSlot? = null,
    /** `json` fences, as a tree. */
    val json: BlockSlot? = null,
    /** SVG source, as a picture. */
    val svg: BlockSlot? = null,
    /** draw.io files, with a page picker. */
    val drawio: BlockSlot? = null,
    /** Excalidraw scenes. */
    val excalidraw: BlockSlot? = null,
)

/** The parts the chat screen shows but does not own. */
data class ChatSlots(
    /** Message box, queue, chips and pickers. */
    val composer: SessionSlot,
    /** The open requests of the session, above the message box. */
    val decisions: SessionSlot,
    /** Messages on their way to the computer: the last item of the message list, never part of the dock (US-194). */
    val outgoing: SessionSlot,
    /** What happened in the session while the person was away (US-177); it draws nothing when there is nothing. */
    val digest: SessionSlot = SessionSlot { _, _, _ -> },
    /** The drawn blocks of a reply; a kind without a slot stays source. */
    val blocks: DrawnBlocks = DrawnBlocks(),
)
