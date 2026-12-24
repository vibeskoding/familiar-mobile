package com.vibeskoding.familiar.app.chat

import com.vibeskoding.familiar.app.feature.AppServices
import com.vibeskoding.familiar.app.feature.ChatSlots
import com.vibeskoding.familiar.app.feature.Destination
import com.vibeskoding.familiar.app.feature.Feature
import com.vibeskoding.familiar.app.feature.PendingFeature
import com.vibeskoding.familiar.host.fake.FakeActivityFeed
import com.vibeskoding.familiar.host.transcript.SessionActivityFeed

/**
 * The conversation and its reader.
 *
 * Package P5 of docs/build/parallel-plan.md. It must not read a port of [services] while it is built.
 */
class ChatWiring(val services: AppServices, val slots: ChatSlots) {
    /** What a conversation does now. */
    val activity: SessionActivityFeed = FakeActivityFeed()

    /** The screens of this feature. */
    val feature: Feature = PendingFeature(
        setOf(
            Destination.Chat::class,
        ),
    )
}
