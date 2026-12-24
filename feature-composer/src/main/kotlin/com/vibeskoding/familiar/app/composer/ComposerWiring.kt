package com.vibeskoding.familiar.app.composer

import com.vibeskoding.familiar.app.feature.AppServices
import com.vibeskoding.familiar.app.feature.SessionSlot
import com.vibeskoding.familiar.app.feature.pendingSlot
import com.vibeskoding.familiar.host.composer.PromptDesk
import com.vibeskoding.familiar.host.fake.FakePromptDesk

/**
 * The message box, the queue, commands and setup.
 *
 * Package P6 of docs/build/parallel-plan.md. It must not read a port of [services] while it is built.
 */
class ComposerWiring(val services: AppServices) {
    /** The messages on their way to the computer. */
    val prompts: PromptDesk = FakePromptDesk()

    /** Message box, queue, chips and pickers of a session. */
    val composer: SessionSlot = pendingSlot

    /** Messages on their way to the computer, drawn by the chat as the last item of its list (US-194). */
    val outgoing: SessionSlot = pendingSlot
}
