package com.vibeskoding.familiar.adapter.cli.hooks

import com.vibeskoding.familiar.core.approval.ApprovalRequest
import com.vibeskoding.familiar.core.approval.CardEvent
import com.vibeskoding.familiar.core.approval.CardState
import com.vibeskoding.familiar.core.approval.isOpen
import com.vibeskoding.familiar.core.result.getOrNull
import com.vibeskoding.familiar.core.session.SessionRef
import com.vibeskoding.familiar.core.signing.hex
import com.vibeskoding.familiar.host.approval.CardsState
import com.vibeskoding.familiar.host.connection.FollowUse
import com.vibeskoding.familiar.host.connection.HostConnections
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlin.time.Duration.Companion.seconds

/** True while the hook files on the computer may be trusted with a card and an answer. */
internal val CardsState.takesAnswers: Boolean
    get() = when (this) {
        CardsState.Watching, CardsState.Outdated -> true

        CardsState.AppTooOld,
        CardsState.Changed,
        is CardsState.CliTooOld,
        CardsState.NotChecked,
        is CardsState.NewPhones,
        is CardsState.Off,
        -> false
    }

/** What the events say about the sessions, beside the cards. */
internal class SessionFacts {
    /** Sessions with a request that has no card. */
    val withoutCard = MutableStateFlow<Set<SessionRef>>(emptySet())

    /** The permission mode each session last reported. */
    val modes = MutableStateFlow<Map<SessionRef, String>>(emptyMap())
}

/** Turns the event lines of one computer into cards. It belongs to one watch and is not shared between threads. */
internal class HookFeed(
    private val computerId: Long,
    private val connections: HostConnections,
    private val packages: HostHookPackages,
    private val tools: DeskTools,
    private val cards: CardList,
    private val facts: SessionFacts,
) {
    private val reader = RequestReader(tools.sha256)
    private val evidence = CallEvidence(tools.conversations)

    /** The last lines that were handled. A new connection repeats the latest ones, and an old end must not end anew. */
    private val handled = LinkedHashSet<String>()

    /** Reads the events until the connection or the script ends. The last events come first, so nothing is missed. */
    suspend fun follow(scope: CoroutineScope) {
        val place = tools.records.of(computerId)?.place ?: return
        val link = connections.link(computerId).getOrNull() ?: return
        link.follow(HookScripts.follow(place), FollowUse.Events).collect { read ->
            read.getOrNull()?.takeIf(::isNew)?.let(HookEvent::parse)?.let { onEvent(it, scope) }
        }
    }

    private fun isNew(line: String): Boolean {
        val added = handled.add(line)
        if (handled.size > HANDLED_KEPT) handled.remove(handled.first())
        return added
    }

    private suspend fun onEvent(event: HookEvent, scope: CoroutineScope) {
        val session = SessionRef(computerId, event.session)
        when (event) {
            is HookEvent.Asked -> onAsked(session, event, scope)
            is HookEvent.TooLarge -> facts.withoutCard.update { it + session }
            is HookEvent.Ended -> onEnded(event)
            is HookEvent.Happened -> onHappened(session, event, scope)
        }
    }

    private suspend fun onAsked(session: SessionRef, asked: HookEvent.Asked, scope: CoroutineScope) {
        val seen = packages.verify(computerId).getOrNull()
        val left = asked.until - (seen?.hostNow ?: asked.until)
        if (seen == null || !seen.state.takesAnswers || left <= 0) return
        val request = read(session, asked, seen.record.place)
        if (request == null) {
            facts.withoutCard.update { it + session }
        } else {
            cards.add(request)
            scope.launch {
                delay(left.seconds + EXPIRY_GRACE)
                cards.apply(asked.id, CardEvent.NoAnswer)
            }
        }
    }

    /** The request itself. One that is not what the hook announced gets no card. */
    private suspend fun read(session: SessionRef, asked: HookEvent.Asked, place: HookPlace): ApprovalRequest? {
        val ticket = RequestTicket(computerId, asked.id, tools.clock.nowMillis())
        return connections.link(computerId).getOrNull()?.files
            ?.read(place.request(asked.id), offset = 0L, length = RequestReader.MAX_REQUEST_BYTES + 1)
            ?.getOrNull()
            ?.let { reader.read(ticket, it) }
            ?.takeIf { it.hash == asked.hash && it.decision.session == session }
    }

    private fun onEnded(event: HookEvent.Ended) = cards.apply(event.id, closedBy(event.reason))

    private suspend fun onHappened(session: SessionRef, event: HookEvent.Happened, scope: CoroutineScope) {
        event.mode?.let { mode -> facts.modes.update { it + (session to mode) } }
        facts.withoutCard.update { it - session }
        val waiting = cards.all.value.filter { it.request.decision.session == session && it.state.isWaiting }
        val end = HookEntries.TURN_ENDS[event.event]
        if (end != null) {
            waiting.forEach { close(it.request, end) }
        } else {
            waiting.filter { it.request.isAlike(event) }.forEach { card ->
                scope.launch { if (evidence.allEnded(card.request)) close(card.request, CardEvent.SeenOnComputer) }
            }
        }
    }

    /** A call of the same agent, tool and input ended: a reason to look closer, but no proof (DEC-228). */
    private fun ApprovalRequest.isAlike(event: HookEvent.Happened): Boolean = event.event in HookEntries.CALL_ENDS &&
        event.agent == origin.agent && event.use == ToolUse(tool, tools.sha256.hex(input))

    /** An answer of this phone that is on its way says so itself, in the line that ends the hook. */
    private val CardState.isWaiting: Boolean get() = isOpen && this !is CardState.Sending

    private suspend fun close(request: ApprovalRequest, event: CardEvent) {
        val id = request.decision.id
        if (cards.find(id)?.state?.isWaiting != true) return
        cards.apply(id, event)
        cancel(id)
    }

    /** Tells the hook to stop waiting. It would stop by itself soon, so a failure changes nothing. */
    private suspend fun cancel(id: String) {
        val place = tools.records.of(computerId)?.place ?: return
        connections.link(computerId).getOrNull()?.files?.replace(place.cancel(id), ByteArray(0), expectedSha256 = null)
    }

    private companion object {
        /** More than a new connection repeats: the last events and the requests before them that still wait. */
        const val HANDLED_KEPT = 4 * HookScripts.LAST_EVENTS

        /** The hook's own end line says why it ended; this only closes a card whose line never came. */
        val EXPIRY_GRACE = 3.seconds
    }
}

/** What the end of a hook means for its card. Only a cause that the hook itself saw is named (DEC-227). */
private fun closedBy(end: HookEnd): CardEvent = when (end) {
    HookEnd.Decided -> CardEvent.Accepted
    HookEnd.Orphaned -> CardEvent.TurnEnded
    HookEnd.Refused -> CardEvent.Refused
    HookEnd.TimedOut -> CardEvent.NoAnswer
    HookEnd.Cancelled, HookEnd.Removed, HookEnd.Stopped -> CardEvent.Ended
}
