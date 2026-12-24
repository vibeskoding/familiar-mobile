package com.vibeskoding.familiar.app.composer.data

import com.vibeskoding.familiar.app.feature.AppServices
import com.vibeskoding.familiar.core.connection.ConnectionState
import com.vibeskoding.familiar.core.settings.Settings
import com.vibeskoding.familiar.host.terminal.SessionTerminal
import com.vibeskoding.familiar.host.time.WallClock
import com.vibeskoding.familiar.host.transcript.SessionActivityFeed
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map

/** What the outbox needs from other features. A port is read on use, because the features are built lazily. */
internal class OutboxPorts(private val services: AppServices) {
    val clock: WallClock get() = services.platform.clock
    val autoCompact: Flow<Boolean> get() = services.platform.settings.observe(Settings.autoCompact)

    fun terminal(): SessionTerminal = services.terminal

    fun activity(): SessionActivityFeed = services.activity

    /** Whether the computer can be used now; emits now and after every change. */
    fun connected(computerId: Long): Flow<Boolean> =
        services.connections.states().map { it[computerId] is ConnectionState.Online }.distinctUntilChanged()
}
