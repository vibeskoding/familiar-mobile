package com.vibeskoding.familiar.app.presentation.chat

import androidx.compose.runtime.Immutable

/** What the panel shows of the work of one agent. */
@Immutable
sealed interface AgentWork {
    data object Loading : AgentWork

    data class Failed(val problem: ChatProblem) : AgentWork

    /**
     * What it answered ([report]), what it was asked ([prompt]) and its tool [calls], oldest first. [shown] calls of
     * [total] are in [calls]; [older] says how to get at the others.
     */
    data class Content(
        val report: AgentReport,
        val prompt: List<ChatRow>,
        val calls: List<ChatRow>,
        val shown: Int,
        val total: Long,
        val older: Older,
        val problem: ChatProblem? = null,
    ) : AgentWork
}

/** The last thing an agent wrote, once it is over. */
@Immutable
sealed interface AgentReport {
    /** The agent still works. */
    data object Pending : AgentReport

    /** The agent is over and the last thing it did was no answer. */
    data object None : AgentReport

    data class Written(val rows: List<ChatRow>) : AgentReport
}

/** One agent and its [work]; [agent] is `null` while the list of agents is not known. */
@Immutable
data class AgentDetail(val agent: AgentLine?, val work: AgentWork)

/** Where the agents panel is. */
sealed interface AgentPlace {
    data object Closed : AgentPlace

    data object List : AgentPlace

    /** At one agent; [detail] is what is known of it. */
    data class One(val detail: AgentDetail) : AgentPlace
}
