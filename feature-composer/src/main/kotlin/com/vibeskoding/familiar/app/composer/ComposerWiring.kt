package com.vibeskoding.familiar.app.composer

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import com.vibeskoding.familiar.app.composer.data.Drafts
import com.vibeskoding.familiar.app.composer.data.OutboxDesk
import com.vibeskoding.familiar.app.composer.data.OutboxPorts
import com.vibeskoding.familiar.app.composer.data.OutboxStore
import com.vibeskoding.familiar.app.composer.presentation.ComposerPresenter
import com.vibeskoding.familiar.app.composer.ui.ComposerDock
import com.vibeskoding.familiar.app.composer.ui.OutgoingList
import com.vibeskoding.familiar.app.feature.AppServices
import com.vibeskoding.familiar.app.feature.SessionSlot
import com.vibeskoding.familiar.core.session.SessionRef
import com.vibeskoding.familiar.host.composer.PromptDesk
import kotlinx.coroutines.Dispatchers

/**
 * The message box, the queue, commands and setup.
 *
 * Package P6 of docs/build/parallel-plan.md. It must not read a port of [services] while it is built.
 */
class ComposerWiring(val services: AppServices) {
    private val drafts by lazy {
        Drafts(services.platform.phoneState, services.platform.scope, Dispatchers.Main)
    }

    private val desk by lazy {
        OutboxDesk(OutboxPorts(services), services.platform.scope, OutboxStore(services.platform.phoneState), drafts)
            .also(OutboxDesk::start)
    }

    /** The messages on their way to the computer. */
    val prompts: PromptDesk get() = desk

    /** Message box, queue, chips and pickers of a session. */
    val composer: SessionSlot = SessionSlot { session, _, modifier ->
        ComposerDock(presenterOf(session), { drafts.of(session) }, modifier)
    }

    /** Messages on their way to the computer, drawn by the chat as the last item of its list (US-194). */
    val outgoing: SessionSlot = SessionSlot { session, _, modifier -> OutgoingList(presenterOf(session), modifier) }

    @Composable
    private fun presenterOf(session: SessionRef): ComposerPresenter = remember(session) {
        ComposerPresenter(session, desk, { services.terminal }, services.platform.scope, services.platform.settings)
    }
}
