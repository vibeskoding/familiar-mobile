package com.vibeskoding.familiar.app.computers

import com.vibeskoding.familiar.app.feature.AppServices
import com.vibeskoding.familiar.app.feature.Destination
import com.vibeskoding.familiar.app.feature.Feature
import com.vibeskoding.familiar.app.feature.PendingFeature
import com.vibeskoding.familiar.host.connection.HostConnections
import com.vibeskoding.familiar.host.fake.FakeConnections

/**
 * Computers, connections, notifications and the background service.
 *
 * Package P2 of docs/build/parallel-plan.md. It must not read a port of [services] while it is built.
 */
class ComputersWiring(val services: AppServices) {
    /** The connection manager of the process. */
    val connections: HostConnections = FakeConnections()

    /** The screens of this feature. */
    val feature: Feature = PendingFeature(
        setOf(
            Destination.Computers::class,
            Destination.AddComputer::class,
            Destination.ComputerDetails::class,
        ),
    )
}
