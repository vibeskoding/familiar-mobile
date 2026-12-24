package com.vibeskoding.familiar.app.data.composer

import com.vibeskoding.familiar.core.connection.ConnectionState
import com.vibeskoding.familiar.core.session.SessionRef
import com.vibeskoding.familiar.core.settings.Settings
import com.vibeskoding.familiar.host.connection.HostConnections
import com.vibeskoding.familiar.host.data.SettingsStore
import com.vibeskoding.familiar.host.session.SessionDirectory
import com.vibeskoding.familiar.host.terminal.SessionTerminal
import com.vibeskoding.familiar.host.time.WallClock
import com.vibeskoding.familiar.host.transcript.SessionActivityFeed
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map

/** What this feature needs from the others. A port is read on use, because the features are built lazily. */
internal class ComposerPorts(
    val clock: WallClock,
    val settings: SettingsStore,
    private val connections: () -> HostConnections,
    val terminal: () -> SessionTerminal,
    val activity: () -> SessionActivityFeed,
    val sessions: () -> SessionDirectory,
) {
    val autoCompact: Flow<Boolean> = settings.observe(Settings.autoCompact)

    /** Whether the computer can be used now; emits now and after every change. */
    fun connected(computerId: Long): Flow<Boolean> =
        connections().states().map { it[computerId] is ConnectionState.Online }.distinctUntilChanged()

    /** Whether [session] is known to have no process, so that one must be started before a message can be typed. */
    fun asleep(session: SessionRef): Flow<Boolean> =
        sessions().session(session).map { it?.row?.hasProcess == false }.distinctUntilChanged()
}
