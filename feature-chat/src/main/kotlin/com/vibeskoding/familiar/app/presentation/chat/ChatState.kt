package com.vibeskoding.familiar.app.presentation.chat

import androidx.compose.runtime.Immutable
import com.vibeskoding.familiar.core.session.TurnState
import com.vibeskoding.familiar.core.transcript.AgentRun
import com.vibeskoding.familiar.core.transcript.AgentState
import com.vibeskoding.familiar.core.transcript.ConversationProgress
import com.vibeskoding.familiar.core.transcript.ToolKind
import com.vibeskoding.familiar.host.agent.HostError

/** Why a conversation cannot be read, as the screen words it. */
enum class ChatProblem { NotConnected, NotFound, TooSlow, Other }

/** The part of the conversation before the first row. */
enum class Older { None, More, Loading, Failed }

/**
 * What the running turn does: it started at [startedAtMillis] and wrote [tokens] tokens. [doing] is the last tool that
 * runs and [agents] of those that run are agents. What the conversation does not say is `null`.
 */
@Immutable
data class Working(val startedAtMillis: Long?, val tokens: Long, val doing: ToolKind?, val agents: Int)

/** What the chat screen shows. */
@Immutable
sealed interface ChatState {
    data object Loading : ChatState

    data class Failed(val problem: ChatProblem) : ChatState

    /** The conversation has no message. */
    data object Empty : ChatState

    /**
     * [problem] says why new messages cannot be seen now, and [working] what the running turn does; else `null`.
     * [contextWindow] is how many tokens the context can hold, as far as the last request said.
     */
    data class Content(
        val rows: List<ChatRow>,
        val older: Older,
        val problem: ChatProblem? = null,
        val working: Working? = null,
        val contextWindow: Long? = null,
    ) : ChatState
}

/** Nothing works unless the session is proven to, so a turn that waits or was lost never looks busy (US-023.3). */
internal fun workingOf(
    progress: ConversationProgress,
    turn: TurnState,
    agents: Map<String, AgentRun> = emptyMap(),
): Working? {
    if (turn != TurnState.Working) return null
    val kinds = progress.openCalls.values
    return Working(
        startedAtMillis = progress.turn?.startedAtMillis,
        tokens = progress.turn?.tokens ?: 0L,
        doing = kinds.lastOrNull(),
        // An agent that works beside the conversation has no open call, and a call just made has no agent yet.
        agents = maxOf(
            kinds.count { it == ToolKind.Agent },
            agents.values.count { it.state == AgentState.Running },
        ),
    )
}

internal fun problemOf(error: HostError): ChatProblem = when (error) {
    HostError.NotConnected -> ChatProblem.NotConnected
    is HostError.NotFound -> ChatProblem.NotFound
    HostError.TimedOut -> ChatProblem.TooSlow
    is HostError.Failed, is HostError.Rejected, is HostError.Unsupported -> ChatProblem.Other
}
