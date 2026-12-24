package com.vibeskoding.familiar.app.composer

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import com.vibeskoding.familiar.app.data.composer.Drafts
import com.vibeskoding.familiar.app.data.composer.OutboxDesk
import com.vibeskoding.familiar.app.data.composer.OutboxPorts
import com.vibeskoding.familiar.app.data.composer.OutboxStore
import com.vibeskoding.familiar.app.feature.AppServices
import com.vibeskoding.familiar.app.feature.SessionSlot
import com.vibeskoding.familiar.app.presentation.composer.ComposerPresenter
import com.vibeskoding.familiar.app.presentation.composer.MentionPresenter
import com.vibeskoding.familiar.app.ui.composer.ComposerDock
import com.vibeskoding.familiar.app.ui.composer.OutgoingList
import com.vibeskoding.familiar.core.session.SessionRef
import com.vibeskoding.familiar.host.composer.MentionSource
import com.vibeskoding.familiar.host.composer.PromptDesk
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers

/**
 * The message box, the queue, commands and setup.
 *
 * Package P6 of docs/build/parallel-plan.md. It must not read a port of [services] while it is built.
 */
class ComposerWiring(val services: AppServices, work: CoroutineDispatcher = Dispatchers.Default) {
    private val drafts by lazy {
        Drafts(services.platform.phoneState, services.platform.scope, Dispatchers.Main)
    }

    private val desk by lazy {
        val platform = services.platform
        val ports = OutboxPorts(
            clock = platform.clock,
            settings = platform.settings,
            connections = { services.connections },
            terminal = { services.terminal },
            activity = { services.activity },
            sessions = { services.sessions },
        )
        OutboxDesk(ports, platform.scope, OutboxStore(platform.phoneState), drafts).also(OutboxDesk::start)
    }

    /** The messages on their way to the computer. */
    val prompts: PromptDesk get() = desk

    /** Message box, queue, chips and pickers of a session. */
    val composer: SessionSlot = SessionSlot { session, _, modifier ->
        val mentions = remember(session) {
            val source = { MentionSource(services.connections) }
            MentionPresenter(session, source, { services.sessions }, work)
        }
        ComposerDock(presenterOf(session), mentions, { drafts.of(session) }, modifier)
    }

    /** Messages on their way to the computer, drawn by the chat as the last item of its list (US-194). */
    val outgoing: SessionSlot = SessionSlot { session, _, modifier -> OutgoingList(presenterOf(session), modifier) }

    @Composable
    private fun presenterOf(session: SessionRef): ComposerPresenter = remember(session) {
        ComposerPresenter(
            session = session,
            desk = desk,
            terminal = { services.terminal },
            sessions = { services.sessions },
            scope = services.platform.scope,
            settings = services.platform.settings,
        )
    }
}
