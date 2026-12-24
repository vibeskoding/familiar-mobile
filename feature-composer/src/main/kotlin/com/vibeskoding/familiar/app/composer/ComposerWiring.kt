package com.vibeskoding.familiar.app.composer

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import com.vibeskoding.familiar.app.data.composer.Drafts
import com.vibeskoding.familiar.app.data.composer.OutboxDesk
import com.vibeskoding.familiar.app.data.composer.OutboxStore
import com.vibeskoding.familiar.app.feature.AppServices
import com.vibeskoding.familiar.app.feature.Destination
import com.vibeskoding.familiar.app.feature.SessionSlot
import com.vibeskoding.familiar.app.presentation.composer.ComposerPresenter
import com.vibeskoding.familiar.app.presentation.composer.MentionPresenter
import com.vibeskoding.familiar.app.ui.composer.ComposerDock
import com.vibeskoding.familiar.app.ui.composer.ComposerPlaces
import com.vibeskoding.familiar.app.ui.composer.OutgoingList
import com.vibeskoding.familiar.core.session.SessionRef
import com.vibeskoding.familiar.host.composer.ComposerPlatform
import com.vibeskoding.familiar.host.composer.ComposerPorts
import com.vibeskoding.familiar.host.composer.MentionSource
import com.vibeskoding.familiar.host.composer.PromptDesk
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers

/**
 * The message box, the queue, commands and setup.
 *
 * Package P6 of docs/build/parallel-plan.md. It must not read a port of [services] while it is built.
 */
class ComposerWiring(
    val services: AppServices,
    work: CoroutineDispatcher = Dispatchers.Default,
    /** The Approvals button of package P3, drawn in the footer of the box (DEC-194); empty until the shell joins it. */
    approvals: SessionSlot = SessionSlot { _, _, _ -> },
) {
    private val drafts by lazy {
        Drafts(services.platform.phoneState, services.platform.scope, Dispatchers.Main)
    }

    private val ports by lazy {
        ComposerPorts(
            platform = ComposerPlatform(services.platform.clock, services.platform.settings) { services.problems },
            connections = { services.connections },
            terminal = { services.terminal },
            activity = { services.activity },
            sessions = { services.sessions },
        )
    }

    private val desk by lazy {
        val platform = services.platform
        OutboxDesk(ports, platform.scope, OutboxStore(platform.phoneState), drafts).also(OutboxDesk::start)
    }

    /** The messages on their way to the computer. */
    val prompts: PromptDesk get() = desk

    /** Message box, queue, chips and pickers of a session. */
    val composer: SessionSlot = SessionSlot { session, navigator, modifier ->
        val mentions = remember(session) {
            val source = { MentionSource(services.connections) }
            MentionPresenter(session, source, { services.sessions }, work)
        }
        val places = ComposerPlaces(
            sessions = { navigator.open(Destination.Sessions) },
            terminal = { navigator.open(Destination.Terminal(session)) },
        )
        ComposerDock(presenterOf(session), mentions, { drafts.of(session) }, places, modifier) {
            approvals.Content(session, navigator, Modifier)
        }
    }

    /** Messages on their way to the computer, drawn by the chat as the last item of its list (US-194). */
    val outgoing: SessionSlot = SessionSlot { session, _, modifier -> OutgoingList(presenterOf(session), modifier) }

    @Composable
    private fun presenterOf(session: SessionRef): ComposerPresenter = remember(session) {
        ComposerPresenter(session, desk, ports, services.platform.scope)
    }
}
