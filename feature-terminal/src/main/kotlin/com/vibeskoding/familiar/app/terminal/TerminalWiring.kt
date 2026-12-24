package com.vibeskoding.familiar.app.terminal

import com.vibeskoding.familiar.adapter.cli.driver.DrivenTerminal
import com.vibeskoding.familiar.app.feature.AppServices
import com.vibeskoding.familiar.app.feature.Destination
import com.vibeskoding.familiar.app.feature.Feature
import com.vibeskoding.familiar.app.feature.PendingFeature
import com.vibeskoding.familiar.host.terminal.SessionTerminal

/**
 * The terminal view and the one way to type into a session.
 *
 * Package P7 of docs/build/parallel-plan.md. It must not read a port of [services] while it is built.
 */
class TerminalWiring(val services: AppServices) {
    /** Types into sessions; every key needs a known screen. */
    val sessionTerminal: SessionTerminal by lazy { DrivenTerminal(services.connections, services.sessions) }

    /** The screens of this feature. */
    val feature: Feature = PendingFeature(
        setOf(
            Destination.Terminal::class,
            Destination.AgentTerminal::class,
        ),
    )
}
