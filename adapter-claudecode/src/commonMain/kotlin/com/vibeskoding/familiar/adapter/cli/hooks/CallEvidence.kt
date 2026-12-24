package com.vibeskoding.familiar.adapter.cli.hooks

import com.vibeskoding.familiar.core.approval.ApprovalRequest
import com.vibeskoding.familiar.core.result.getOrNull
import com.vibeskoding.familiar.core.transcript.ConversationEntry
import com.vibeskoding.familiar.core.transcript.ToolStep
import com.vibeskoding.familiar.host.transcript.ConversationLines
import com.vibeskoding.familiar.host.transcript.ConversationReader
import com.vibeskoding.familiar.host.transcript.ConversationUpdate
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.mapNotNull
import kotlinx.coroutines.withTimeoutOrNull
import kotlin.time.Duration.Companion.seconds

/**
 * What the transcript says about the calls that equal a request (DEC-228). A request names no call, and the end of a
 * call names no request, so the same tool with the same input is no proof: an equal call may have run without asking.
 * The answer is only ever used to close a card, never to give one.
 */
internal class CallEvidence(private val conversations: ConversationReader) {
    /**
     * True as soon as the transcript shows that a call equal to [request] ended and that no equal one is still open.
     * False when it does not show it in time. The calls of a sub-agent are not in this transcript, so its cards wait
     * for the end of their hook or of the turn.
     */
    suspend fun allEnded(request: ApprovalRequest): Boolean {
        if (request.origin.agent != null) return false
        val calls = EqualCalls(request)
        return withTimeoutOrNull(PATIENCE) {
            conversations.follow(request.decision.session).mapNotNull { it.getOrNull() }.first(calls::proveTheEnd)
        } != null
    }

    private companion object {
        /** The event of a call can come before the line with its result. */
        val PATIENCE = 5.seconds
    }
}

/** The calls equal to [request], folded over what is read. O(calls and results read). */
private class EqualCalls(private val request: ApprovalRequest) {
    private val input = request.fields.associate { it.name to it.value }
    private val equal = mutableSetOf<String>()
    private val ended = mutableSetOf<String>()

    /** A line that was too large to be read may hold a call. */
    private var isHidden = false

    fun proveTheEnd(update: ConversationUpdate): Boolean {
        when (update) {
            is ConversationUpdate.Opened -> {
                equal.clear()
                ended.clear()
                isHidden = false
                read(update.page.lines)
            }

            is ConversationUpdate.Grown -> read(update.lines)
        }
        return !isHidden && equal.isNotEmpty() && ended.containsAll(equal)
    }

    private fun read(lines: ConversationLines) {
        lines.entries.forEach { entry ->
            when (entry) {
                is ConversationEntry.Large -> isHidden = true

                is ConversationEntry.Said -> entry.steps.filter(::isEqual).forEach { equal += it.id }

                // What the agent remembers after a compaction is a text and holds no call.
                is ConversationEntry.Summary -> Unit
            }
        }
        ended += lines.results.keys
    }

    private fun isEqual(step: ToolStep): Boolean =
        step.name == request.tool && step.input.associate { it.name to it.value } == input
}
