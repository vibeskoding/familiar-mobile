package com.vibeskoding.familiar.host.transcript

import com.vibeskoding.familiar.core.transcript.ConversationEntry
import com.vibeskoding.familiar.core.transcript.ConversationProgress
import com.vibeskoding.familiar.core.transcript.LineLink
import com.vibeskoding.familiar.core.transcript.ToolResult
import com.vibeskoding.familiar.host.agent.HostError

/** What following one conversation has given so far. */
public sealed interface LiveConversation {
    public data object Loading : LiveConversation

    /** Nothing was read yet; trying goes on. */
    public data class Failed(val error: HostError) : LiveConversation {
        /** The computer was asked and has no line of this conversation: its first one will be new. */
        public val isUnwritten: Boolean get() = error is HostError.NotFound
    }

    /**
     * The conversation from [earlier] on, oldest first. [opening] changes whenever everything read before is void, and
     * [newFrom] is the byte from which its lines were never seen before. [isCurrent] while every line the computer has
     * is here; else [problem] says why new lines cannot be seen, or they are being read.
     */
    public data class Open(
        val opening: Long,
        val entries: List<ConversationEntry>,
        val results: Map<String, ToolResult>,
        val links: List<LineLink>,
        val earlier: PageCursor?,
        val progress: ConversationProgress,
        val mark: TailMark,
        val newFrom: Long,
        val isCurrent: Boolean = true,
        val problem: HostError? = null,
    ) : LiveConversation
}

/** This state when nothing new can be seen because of [error]. */
public fun LiveConversation.failedBy(error: HostError): LiveConversation = when (this) {
    LiveConversation.Loading, is LiveConversation.Failed -> LiveConversation.Failed(error)
    is LiveConversation.Open -> copy(isCurrent = false, problem = error)
}

/**
 * This state after [update]; [opening] is the number a new opening gets. O(new lines), and one copy of the list of
 * entries (references only).
 */
public fun LiveConversation.after(update: ConversationUpdate, opening: () -> Long): LiveConversation {
    val open = this as? LiveConversation.Open
    return when (update) {
        is ConversationUpdate.Opened -> opened(update, open?.takeIf { update.continues }, opening())
        is ConversationUpdate.Grown -> open?.grown(update) ?: this
    }
}

private fun LiveConversation.Open.grown(update: ConversationUpdate.Grown) = copy(
    entries = if (update.lines.entries.isEmpty()) entries else entries + update.lines.entries,
    results = if (update.lines.results.isEmpty()) results else results + update.lines.results,
    links = if (update.lines.links.isEmpty()) links else links + update.lines.links,
    progress = progress.after(update.lines.signals),
    mark = update.mark,
    isCurrent = update.isCurrent,
    problem = null,
)

private fun opened(update: ConversationUpdate.Opened, before: LiveConversation.Open?, opening: Long) =
    LiveConversation.Open(
        opening = opening,
        entries = update.page.lines.entries,
        results = update.page.lines.results,
        links = update.page.lines.links,
        earlier = update.page.earlier,
        progress = ConversationProgress().after(update.page.lines.signals),
        mark = update.mark,
        newFrom = before?.mark?.end ?: update.mark.end,
    )
