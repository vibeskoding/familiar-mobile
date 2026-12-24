package com.vibeskoding.familiar.app.sessions

import com.vibeskoding.familiar.app.feature.AppServices
import com.vibeskoding.familiar.app.feature.Destination
import com.vibeskoding.familiar.app.feature.Feature
import com.vibeskoding.familiar.app.feature.PendingFeature
import com.vibeskoding.familiar.host.fake.FakeSessionDirectory
import com.vibeskoding.familiar.host.session.SessionDirectory

/**
 * The session list, projects, agents, digest and search.
 *
 * Package P4 of docs/build/parallel-plan.md. It must not read a port of [services] while it is built.
 */
class SessionsWiring(val services: AppServices) {
    /** Every session of every computer. */
    val directory: SessionDirectory = FakeSessionDirectory()

    /** The screens of this feature. */
    val feature: Feature = PendingFeature(
        setOf(
            Destination.Sessions::class,
            Destination.Search::class,
            Destination.NewSession::class,
            Destination.Agents::class,
        ),
    )
}
