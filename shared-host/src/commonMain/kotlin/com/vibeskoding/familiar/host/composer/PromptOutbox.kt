package com.vibeskoding.familiar.host.composer

import com.vibeskoding.familiar.core.compose.OutboxEvent
import com.vibeskoding.familiar.core.compose.OutboxState
import com.vibeskoding.familiar.core.compose.OutgoingPrompt
import com.vibeskoding.familiar.core.compose.PromptKind
import com.vibeskoding.familiar.core.compose.Typing
import com.vibeskoding.familiar.core.session.SessionRef
import kotlinx.coroutines.flow.Flow

/** The messages of one session with everything that is known about them. */
public data class OutboxView(
    val outbox: OutboxState = OutboxState(),
    val typing: Typing? = null,
    val problem: SendProblem? = null,
)

/** The outbox as the message box uses it; other features only need a [PromptDesk]. */
public interface PromptOutbox {
    /** The messages of [session]; emits now and after every change. The session is followed while it is collected. */
    public fun view(session: SessionRef): Flow<OutboxView>

    /** A new message of the person with [text], written now. It is sent or queued with [tell]. */
    public fun written(text: String, kind: PromptKind = OutgoingPrompt.kindOf(text)): OutgoingPrompt

    /** Applies the person's [event] to the messages of [session], after everything told before. */
    public fun tell(session: SessionRef, event: OutboxEvent)

    /** Stops typing the message [id] of [session]. */
    public suspend fun cancel(session: SessionRef, id: String)
}
