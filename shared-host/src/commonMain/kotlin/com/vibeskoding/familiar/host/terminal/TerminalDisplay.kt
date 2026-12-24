package com.vibeskoding.familiar.host.terminal

import com.vibeskoding.familiar.core.terminal.TerminalKey
import kotlinx.coroutines.flow.StateFlow

/** What a [TerminalDisplay] reports, in order. */
public interface DisplayEvents {
    /** The person typed; [bytes] are encoded for the program. */
    public fun typed(bytes: ByteArray)

    /** The view was laid out with room for [size]. */
    public fun resized(size: TerminalSize)
}

/** Draws one terminal and turns keys into bytes; the scrollback lives in it. */
public interface TerminalDisplay {
    /** Whether the next key is typed with Ctrl; that key turns it off again. */
    public val isCtrlHeld: StateFlow<Boolean>

    /** Draws [bytes], which passed the output filter; in order, from one coroutine at a time. */
    public fun draw(bytes: ByteArray)

    /** Types [key] as the program currently expects it. */
    public fun press(key: TerminalKey)

    /** Holds Ctrl for the next key, or lets it go. */
    public fun toggleCtrl()

    /** Types [text] as one paste. Control characters are removed before it is written. */
    public fun paste(text: String)

    /** Copies the text the person selected, if any. */
    public fun copySelection()

    /** Releases the native memory; nothing may be drawn after it. */
    public fun close()
}
