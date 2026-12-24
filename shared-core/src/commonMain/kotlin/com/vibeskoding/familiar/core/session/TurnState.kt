package com.vibeskoding.familiar.core.session

/** What a session does now, as far as the phone can prove it. A prompt is typed only in [Idle]; else it is queued. */
public enum class TurnState {
    /** The prompt is empty and the session takes a message. */
    Idle,

    /** A turn runs. */
    Working,

    /** An approval, a question or a dialog waits for the person. No text may be typed: it could answer the dialog. */
    WaitingForPerson,

    /** The conversation is being compacted. */
    Compacting,

    /** No proof of any of the above. Treated like [WaitingForPerson]: nothing is typed. */
    Unknown,
}
