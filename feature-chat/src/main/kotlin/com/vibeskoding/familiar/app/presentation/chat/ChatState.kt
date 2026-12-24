package com.vibeskoding.familiar.app.presentation.chat

import androidx.compose.runtime.Immutable
import com.vibeskoding.familiar.host.agent.HostError

/** Why a conversation cannot be read, as the screen words it. */
enum class ChatProblem { NotConnected, NotFound, TooSlow, Other }

/** The part of the conversation before the first row. */
enum class Older { None, More, Loading, Failed }

/** What the chat screen shows. */
@Immutable
sealed interface ChatState {
    data object Loading : ChatState

    data class Failed(val problem: ChatProblem) : ChatState

    /** The conversation has no message. */
    data object Empty : ChatState

    data class Content(val rows: List<ChatRow>, val older: Older) : ChatState
}

internal fun problemOf(error: HostError): ChatProblem = when (error) {
    HostError.NotConnected -> ChatProblem.NotConnected
    is HostError.NotFound -> ChatProblem.NotFound
    HostError.TimedOut -> ChatProblem.TooSlow
    is HostError.Failed, is HostError.Rejected, is HostError.Unsupported -> ChatProblem.Other
}
