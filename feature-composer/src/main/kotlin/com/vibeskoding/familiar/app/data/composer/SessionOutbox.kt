package com.vibeskoding.familiar.app.data.composer

import com.vibeskoding.familiar.core.compose.Outbox
import com.vibeskoding.familiar.core.compose.OutboxEvent
import com.vibeskoding.familiar.core.compose.OutboxState
import com.vibeskoding.familiar.core.compose.OutgoingPrompt
import com.vibeskoding.familiar.core.compose.Typing
import com.vibeskoding.familiar.core.result.Outcome
import com.vibeskoding.familiar.core.session.SessionRef
import com.vibeskoding.familiar.core.session.TurnState
import com.vibeskoding.familiar.host.composer.ComposerPorts
import com.vibeskoding.familiar.host.composer.OutboxView
import com.vibeskoding.familiar.host.composer.SendProblem
import com.vibeskoding.familiar.host.session.WakeError
import com.vibeskoding.familiar.host.terminal.TypeError
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.delay
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/**
 * Runs the rules of [Outbox] for one [session] (pattern: actor). One coroutine applies every event in order, stores the
 * result and only then lets a second one type, so what is typed was always stored as being sent before its first key.
 * It listens to the computer only while the session is looked at or has something left to do.
 */
internal class SessionOutbox(
    private val session: SessionRef,
    private val ports: ComposerPorts,
    private val scope: CoroutineScope,
    initial: OutboxState,
    private val keep: OutboxKeeper,
) {
    private val shown = MutableStateFlow(OutboxView(initial))
    private val report = OutboxReport(ports.problems)
    private val viewers = MutableStateFlow(0)
    private val events = Channel<OutboxEvent>(Channel.UNLIMITED)
    private val toType = Channel<Pair<OutgoingPrompt, String?>>(Channel.UNLIMITED)
    private val current = MutableStateFlow<Pair<String, Job>?>(null)

    val view: StateFlow<OutboxView> = shown.asStateFlow()

    init {
        scope.launch { apply(initial) }
        scope.launch { for ((prompt, unanswered) in toType) type(prompt, unanswered) }
        scope.launch {
            combine(viewers, shown) { count, view -> count > 0 || !view.outbox.atRest }
                .distinctUntilChanged()
                .collectLatest { needed -> if (needed) listen() else forgetSession() }
        }
    }

    /** The view, for as long as somebody looks at the session. */
    fun watched(): Flow<OutboxView> = flow {
        viewers.update { it + 1 }
        try {
            emitAll(view)
        } finally {
            viewers.update { it - 1 }
        }
    }

    /** Applies [event] after everything posted before it. */
    fun post(event: OutboxEvent) {
        events.trySend(event)
    }

    /** Stops typing the message [id]. If its last key had not left, it was not sent; that cannot be told from here. */
    fun cancel(id: String) {
        current.value?.takeIf { it.first == id }?.second?.cancel()
    }

    private suspend fun apply(initial: OutboxState) {
        var stored = initial
        var timer: Job? = null
        for (event in events) {
            val before = view.value.outbox
            val step = Outbox.step(before, event, ports.clock.nowMillis())
            shown.update { it.copy(outbox = step.state, problem = it.problem.takeUnless { event.settlesProblem() }) }
            report.stepped(event, before, step.state)
            val saved = keep.save(stored, step.state)
            if (saved) stored = step.state
            step.type?.let {
                if (saved) {
                    toType.send(it to before.unanswered)
                } else {
                    fail(SendProblem.NotStored, OutboxEvent.Impossible(it.id))
                }
            }
            timer?.cancel()
            timer = step.tickAtMillis?.let(::tickAt)
            when {
                !step.startsSession -> Unit
                saved -> scope.launch { startSession() }
                else -> fail(SendProblem.NotStored, OutboxEvent.NotWoken)
            }
        }
    }

    private fun tickAt(millis: Long): Job = scope.launch {
        delay(millis - ports.clock.nowMillis())
        events.send(OutboxEvent.Tick)
    }

    /** Starts a process for the session. The launch goes on when nobody waits for it any more. */
    private suspend fun startSession() {
        shown.update { it.copy(problem = null) }
        val error = when (val woken = ports.sessions().wake(session)) {
            is Outcome.Failure -> woken.error

            // Another session is a copy, and a message never goes to a conversation the person did not choose.
            is Outcome.Success -> WakeError.Copied(isRemoved = false).takeIf { woken.value != session }
        }
        if (error == null) post(OutboxEvent.Woken) else fail(SendProblem.NotStarted(error), OutboxEvent.NotWoken)
    }

    private fun fail(problem: SendProblem, event: OutboxEvent) {
        show(problem)
        post(event)
    }

    private fun show(problem: SendProblem) {
        shown.update { it.copy(problem = problem) }
        report.failed(problem, view.value.outbox)
    }

    private suspend fun type(prompt: OutgoingPrompt, unanswered: String?) = coroutineScope {
        // The driver tells its progress from the first key on, so none of it means that nothing was typed.
        var wasTyped = false
        val typing = async(start = CoroutineStart.LAZY) {
            ports.terminal().submit(session, prompt.typedText, unanswered) { share ->
                wasTyped = true
                shown.update { it.copy(typing = Typing(prompt.id, share)) }
            }
        }
        current.value = prompt.id to typing
        typing.join()
        currentCoroutineContext().ensureActive()
        current.value = null
        val outcome = if (typing.isCancelled) null else typing.await()
        if (outcome is Outcome.Failure) show(SendProblem.Refused(outcome.error))
        shown.update { it.copy(typing = null) }
        events.send(eventOf(prompt.id, outcome, wasTyped))
    }

    private suspend fun listen(): Unit = coroutineScope {
        // First and at once: a prompt that was typed before this collection began is not reported as new.
        launch(start = CoroutineStart.UNDISPATCHED) {
            ports.activity().newItems(session).collect { events.send(OutboxEvent.Seen(it)) }
        }
        launch { ports.asleep(session).collect { events.send(OutboxEvent.Asleep(it)) } }
        launch { ports.connected(session.computerId).collect { events.send(OutboxEvent.Connected(it)) } }
        launch { ports.autoCompact.collect { events.send(OutboxEvent.AutoCompact(it)) } }
        launch { ports.activity().turn(session).collect { events.send(OutboxEvent.Turn(it)) } }
    }

    /** Nobody listens any more, so what was known about the session may be wrong when the next message comes. */
    private suspend fun forgetSession() {
        events.send(OutboxEvent.Turn(TurnState.Unknown))
        events.send(OutboxEvent.Connected(false))
        events.send(OutboxEvent.Asleep(false))
    }
}

private fun OutboxEvent.settlesProblem(): Boolean = this is OutboxEvent.Typed || this is OutboxEvent.Remove

/** What the answer of the driver means for the message [id]; without one the typing was cancelled. */
private fun eventOf(id: String, outcome: Outcome<Unit, TypeError>?, wasTyped: Boolean): OutboxEvent = when (outcome) {
    null -> OutboxEvent.Uncertain(id)
    is Outcome.Success -> OutboxEvent.Typed(id)
    is Outcome.Failure -> afterError(id, outcome.error, wasTyped)
}

/** What an error of the driver means for the message: only [TypeError.Uncertain] leaves room for a double. */
private fun afterError(id: String, error: TypeError, wasTyped: Boolean): OutboxEvent = when (error) {
    TypeError.Uncertain -> OutboxEvent.Uncertain(id)

    TypeError.NotAtPrompt, TypeError.TurnRuns, TypeError.HeldElsewhere, is TypeError.TypedElsewhere,
    is TypeError.Host,
    ->
        OutboxEvent.Refused(id, wasTyped)

    TypeError.UnknownScreen, TypeError.NotOffered, TypeError.NothingToType, is TypeError.PassesLooserMode ->
        OutboxEvent.Impossible(id)
}
