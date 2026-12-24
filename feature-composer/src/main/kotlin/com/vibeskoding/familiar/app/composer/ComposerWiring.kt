package com.vibeskoding.familiar.app.composer

import com.vibeskoding.familiar.app.composer.data.Drafts
import com.vibeskoding.familiar.app.composer.data.OutboxDesk
import com.vibeskoding.familiar.app.composer.data.OutboxPorts
import com.vibeskoding.familiar.app.composer.data.OutboxStore
import com.vibeskoding.familiar.app.feature.AppServices
import com.vibeskoding.familiar.app.feature.SessionSlot
import com.vibeskoding.familiar.app.feature.pendingSlot
import com.vibeskoding.familiar.host.composer.PromptDesk
import kotlinx.coroutines.Dispatchers

/**
 * The message box, the queue, commands and setup.
 *
 * Package P6 of docs/build/parallel-plan.md. It must not read a port of [services] while it is built.
 */
class ComposerWiring(val services: AppServices) {
    private val drafts by lazy {
        Drafts(services.platform.phoneState, services.platform.scope, Dispatchers.Main.immediate)
    }

    private val desk by lazy {
        OutboxDesk(OutboxPorts(services), services.platform.scope, OutboxStore(services.platform.phoneState), drafts)
            .also(OutboxDesk::start)
    }

    /** The messages on their way to the computer. */
    val prompts: PromptDesk get() = desk

    /** Message box, queue, chips and pickers of a session. */
    val composer: SessionSlot = pendingSlot

    /** Messages on their way to the computer, drawn by the chat as the last item of its list (US-194). */
    val outgoing: SessionSlot = pendingSlot
}
