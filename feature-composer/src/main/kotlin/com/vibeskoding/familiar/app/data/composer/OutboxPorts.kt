package com.vibeskoding.familiar.app.data.composer

import com.vibeskoding.familiar.core.connection.ConnectionState
import com.vibeskoding.familiar.core.settings.Settings
import com.vibeskoding.familiar.host.connection.HostConnections
import com.vibeskoding.familiar.host.data.SettingsStore
import com.vibeskoding.familiar.host.terminal.SessionTerminal
import com.vibeskoding.familiar.host.time.WallClock
import com.vibeskoding.familiar.host.transcript.SessionActivityFeed
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map

/** What the outbox needs from other features. A port is read on use, because the features are built lazily. */
internal class OutboxPorts(
    val clock: WallClock,
    settings: SettingsStore,
    private val connections: () -> HostConnections,
    val terminal: () -> SessionTerminal,
    val activity: () -> SessionActivityFeed,
) {
    val autoCompact: Flow<Boolean> = settings.observe(Settings.autoCompact)

    /** Whether the computer can be used now; emits now and after every change. */
    fun connected(computerId: Long): Flow<Boolean> =
        connections().states().map { it[computerId] is ConnectionState.Online }.distinctUntilChanged()
}
