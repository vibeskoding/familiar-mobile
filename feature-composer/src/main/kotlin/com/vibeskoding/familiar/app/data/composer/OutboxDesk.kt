package com.vibeskoding.familiar.app.data.composer

import com.vibeskoding.familiar.core.compose.OutboxEvent
import com.vibeskoding.familiar.core.compose.OutboxState
import com.vibeskoding.familiar.core.compose.OutgoingPrompt
import com.vibeskoding.familiar.core.compose.PromptKind
import com.vibeskoding.familiar.core.compose.readsAsShellCommand
import com.vibeskoding.familiar.core.result.Outcome
import com.vibeskoding.familiar.core.session.SessionRef
import com.vibeskoding.familiar.host.composer.ComposerPorts
import com.vibeskoding.familiar.host.composer.OutboxView
import com.vibeskoding.familiar.host.composer.PromptDesk
import com.vibeskoding.familiar.host.composer.PromptOutbox
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.util.UUID

/**
 * The outbox of every session. It lives as long as the process, so a held message goes out while another screen is
 * shown. A session that was used stays in memory: its state is small and it listens to nothing while it is at rest.
 */
internal class OutboxDesk(
    private val ports: ComposerPorts,
    private val scope: CoroutineScope,
    private val store: OutboxStore,
    private val drafts: Drafts,
) : PromptDesk,
    PromptOutbox {
    private val lock = Mutex()
    private val open = mutableMapOf<SessionRef, SessionOutbox>()
    private var stored: Map<SessionRef, OutboxState>? = null

    /** Every event of a person in the order it was made, so two quick messages cannot overtake each other. */
    private val inbox = Channel<Pair<SessionRef, OutboxEvent>>(Channel.UNLIMITED)

    /** Takes up the messages that waited when the app stopped, and what is told from now on. */
    fun start() {
        scope.launch { for ((session, event) in inbox) of(session).post(event) }
        scope.launch {
            val waiting = lock.withLock { read().orEmpty().filterValues { it.items.isNotEmpty() }.keys }
            waiting.forEach { of(it) }
        }
    }

    override fun outgoing(session: SessionRef): Flow<List<OutgoingPrompt>> =
        view(session).map { it.outbox.items }.distinctUntilChanged()

    override fun view(session: SessionRef): Flow<OutboxView> = flow { emitAll(of(session).watched()) }

    /** A text the computer would run as a command goes into the message box, where the person sees it. */
    override suspend fun send(session: SessionRef, text: String): Unit =
        if (readsAsShellCommand(text)) draft(session, text) else tell(session, OutboxEvent.Send(written(text)))

    override fun tell(session: SessionRef, event: OutboxEvent) {
        inbox.trySend(session to event)
    }

    override suspend fun cancel(session: SessionRef, id: String): Unit = of(session).cancel(id)

    override suspend fun draft(session: SessionRef, text: String): Unit = drafts.append(session, text)

    override fun written(text: String, kind: PromptKind): OutgoingPrompt = OutgoingPrompt(
        id = UUID.randomUUID().toString(),
        text = text,
        kind = kind,
        createdAtMillis = ports.clock.nowMillis(),
    )

    private suspend fun of(session: SessionRef): SessionOutbox = lock.withLock {
        open.getOrPut(session) {
            val past = read()
            // What could not be read is not written over: such a session types nothing and says why.
            val keeper = OutboxKeeper { before, after ->
                past != null && store.save(session, before, after) is Outcome.Success
            }
            SessionOutbox(session, ports, scope, past?.get(session) ?: OutboxState(), keeper)
        }
    }

    /** The stored messages, or null while the phone's store cannot be read; then the next session reads it again. */
    private suspend fun read(): Map<SessionRef, OutboxState>? = stored ?: when (val loaded = store.load()) {
        is Outcome.Success -> loaded.value.also { stored = it }
        is Outcome.Failure -> null
    }
}
