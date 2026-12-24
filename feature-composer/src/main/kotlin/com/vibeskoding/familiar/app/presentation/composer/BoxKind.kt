package com.vibeskoding.familiar.app.presentation.composer

import com.vibeskoding.familiar.core.compose.OutboxState
import com.vibeskoding.familiar.core.compose.QueueBlock

/** What the text in the box is. */
internal enum class BoxKind {
    Message,

    /** A command for the computer's shell (US-174). */
    Shell,
}

/** Why a command cannot be sent now. Unlike a message it never waits for the computer. */
internal enum class ShellRefusal { Offline, Card, Unknown }

/** The reason, or null when a command may be sent or queued behind the running turn. */
internal fun shellRefusal(outbox: OutboxState): ShellRefusal? = when (outbox.typingBlock) {
    null, QueueBlock.Asleep, QueueBlock.Compacting, QueueBlock.Working, QueueBlock.InFlight, QueueBlock.Person -> null
    QueueBlock.Offline -> ShellRefusal.Offline
    QueueBlock.Card -> ShellRefusal.Card
    QueueBlock.Unknown -> ShellRefusal.Unknown
}
