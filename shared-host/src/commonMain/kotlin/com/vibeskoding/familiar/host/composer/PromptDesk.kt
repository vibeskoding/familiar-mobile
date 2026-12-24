package com.vibeskoding.familiar.host.composer

import com.vibeskoding.familiar.core.compose.OutgoingPrompt
import com.vibeskoding.familiar.core.session.SessionRef
import kotlinx.coroutines.flow.Flow

/** The messages of each session on their way to the computer. Only a person's action may call [send] or [draft]. */
public interface PromptDesk {
    /** The messages that are not in the transcript yet, in sending order. */
    public fun outgoing(session: SessionRef): Flow<List<OutgoingPrompt>>

    /** Sends [text] now, or holds it until the session takes a message. The text is never lost or refused. */
    public suspend fun send(session: SessionRef, text: String)

    /** Puts [text] into the message box of [session] after what is there, for the person to edit and send. */
    public suspend fun draft(session: SessionRef, text: String)
}
