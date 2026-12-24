package com.vibeskoding.familiar.adapter.cli.hooks

import com.vibeskoding.familiar.core.approval.CardEvent
import com.vibeskoding.familiar.core.approval.PendingDecision
import com.vibeskoding.familiar.core.approval.PersonAnswer
import com.vibeskoding.familiar.core.approval.decision
import com.vibeskoding.familiar.core.approval.isOpen
import com.vibeskoding.familiar.core.connection.ConnectionState
import com.vibeskoding.familiar.core.result.Outcome
import com.vibeskoding.familiar.core.result.errorOrNull
import com.vibeskoding.familiar.core.result.mapError
import com.vibeskoding.familiar.core.session.SessionRef
import com.vibeskoding.familiar.core.signing.Sha256
import com.vibeskoding.familiar.host.agent.HostError
import com.vibeskoding.familiar.host.approval.AnswerError
import com.vibeskoding.familiar.host.approval.ApprovalCard
import com.vibeskoding.familiar.host.approval.DecisionCards
import com.vibeskoding.familiar.host.connection.HostConnections
import com.vibeskoding.familiar.host.records.ApprovalLog
import com.vibeskoding.familiar.host.security.ApprovalKeys
import com.vibeskoding.familiar.host.time.WallClock
import com.vibeskoding.familiar.host.transcript.ConversationReader
import kotlinx.coroutines.Job
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import kotlin.time.Duration.Companion.seconds

/** What the desk signs with, tells the time by and writes to. */
public class DeskTools(
    public val records: HookRecords,
    public val keys: ApprovalKeys,
    public val sha256: Sha256,
    public val clock: WallClock,
    public val log: ApprovalLog,
    public val conversations: ConversationReader,
)

/**
 * The cards of every computer (pattern: repository over the hook protocol). [run] watches each computer that is online
 * and has this phone's files: it renews the lease and reads the events. The card shows only what was read from the
 * computer byte for byte, and an answer is sent only after the files on the computer were checked again.
 */
public class HookDesk(
    private val connections: HostConnections,
    private val packages: HostHookPackages,
    private val tools: DeskTools,
) : DecisionCards {
    private val cards = CardList(tools.clock)
    private val facts = SessionFacts()
    private val sender = AnswerSender(connections, packages, tools)

    override fun cards(): Flow<List<ApprovalCard>> = cards.all

    override fun terminalOnly(): Flow<Set<SessionRef>> = facts.withoutCard.asStateFlow()

    override fun modes(): Flow<Map<SessionRef, String>> = facts.modes.asStateFlow()

    override fun pending(): Flow<List<PendingDecision>> = cards.all
        .map { all -> all.filter { it.state.isOpen }.map { it.request.decision } }
        .distinctUntilChanged()

    /** Watches until it is cancelled; the caller starts it once for the life of the process. */
    public suspend fun run(): Unit = coroutineScope {
        val watching = mutableMapOf<Long, Job>()
        combine(connections.states(), tools.records.computers()) { states, installed ->
            installed.filter { states[it] is ConnectionState.Online }.toSet()
        }.distinctUntilChanged().collect { wanted ->
            (watching.keys - wanted).forEach { watching.remove(it)?.cancel() }
            (wanted - watching.keys).forEach { watching[it] = launch { watch(it) } }
        }
    }

    /** No lease is held while the command of the computer is too old: its hook then never waits for this phone. */
    private suspend fun watch(computerId: Long): Unit =
        packages.supported(computerId).distinctUntilChanged().collectLatest { isSupported ->
            if (isSupported) watchSupported(computerId) else packages.verify(computerId)
        }

    private suspend fun watchSupported(computerId: Long): Unit = coroutineScope {
        launch {
            while (true) {
                packages.verify(computerId)
                delay(LOOK_EVERY)
            }
        }
        val feed = HookFeed(computerId, connections, packages, tools, cards, facts)
        while (true) {
            feed.follow(this)
            delay(FOLLOW_AGAIN)
        }
    }

    override suspend fun deny(decisionId: String): Outcome<Unit, HostError> =
        answer(decisionId, PersonAnswer.Deny, reason = "").mapError { error ->
            (error as? AnswerError.Host)?.cause ?: HostError.Rejected("the request takes no answer")
        }

    override suspend fun answer(id: String, answer: PersonAnswer, reason: String): Outcome<Unit, AnswerError> {
        val request = cards.find(id)?.request
        if (request == null || !cards.take(id, answer.decision)) return Outcome.Failure(AnswerError.NotOpen)
        // Also when the screen goes away while the system asks for the person: the card is free again.
        var event: CardEvent? = CardEvent.Withdrawn
        try {
            val sent = sender.send(request, answer, reason)
            event = sent.errorOrNull()?.let(::eventOf)
            return sent
        } finally {
            event?.let { cards.apply(id, it) }
        }
    }

    private fun eventOf(error: AnswerError): CardEvent = when (error) {
        AnswerError.NotOpen -> CardEvent.TooLate
        is AnswerError.Host -> CardEvent.NotSent
        AnswerError.CardsOff, AnswerError.DoesNotFit, is AnswerError.TooLong, is AnswerError.Key -> CardEvent.Withdrawn
    }

    private companion object {
        val LOOK_EVERY = 15.seconds
        val FOLLOW_AGAIN = 2.seconds
    }
}
