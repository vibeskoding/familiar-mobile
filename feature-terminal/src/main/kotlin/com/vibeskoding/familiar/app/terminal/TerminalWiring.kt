package com.vibeskoding.familiar.app.terminal

import com.vibeskoding.familiar.adapter.cli.driver.CliTerminals
import com.vibeskoding.familiar.adapter.cli.driver.DrivenTerminal
import com.vibeskoding.familiar.adapter.cli.driver.SessionLocks
import com.vibeskoding.familiar.app.adapter.terminal.EmulatorDisplay
import com.vibeskoding.familiar.app.feature.AppServices
import com.vibeskoding.familiar.app.feature.Feature
import com.vibeskoding.familiar.host.terminal.SessionTerminal

/**
 * The terminal view and the one way to type into a session.
 *
 * Package P7 of docs/build/parallel-plan.md. It must not read a port of [services] while it is built.
 */
class TerminalWiring(val services: AppServices) {
    /** One for the app: what types and what shows take turns on a session. */
    private val locks = SessionLocks()

    /** Types into sessions; every key needs a known screen. */
    val sessionTerminal: SessionTerminal by lazy { DrivenTerminal(services.connections, services.sessions, locks) }

    private val opener by lazy { CliTerminals(services.connections, services.sessions, locks) }

    /** The screens of this feature. */
    val feature: Feature = TerminalFeature(services, { opener }, ::EmulatorDisplay)
}
