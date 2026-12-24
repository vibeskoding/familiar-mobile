package com.vibeskoding.familiar.host.composer

import com.vibeskoding.familiar.core.connection.ConnectionState
import com.vibeskoding.familiar.core.report.ProblemRecorder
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

/** What the app as a whole gives this feature. */
public class ComposerPlatform(
    public val clock: WallClock,
    public val settings: SettingsStore,
    public val problems: () -> ProblemRecorder,
)

/** What this feature needs from the others. A port is read on use, because the features are built lazily. */
public class ComposerPorts(
    platform: ComposerPlatform,
    private val connections: () -> HostConnections,
    public val terminal: () -> SessionTerminal,
    public val activity: () -> SessionActivityFeed,
    public val sessions: () -> SessionDirectory,
) {
    public val clock: WallClock = platform.clock
    public val settings: SettingsStore = platform.settings
    public val problems: () -> ProblemRecorder = platform.problems
    public val autoCompact: Flow<Boolean> = settings.observe(Settings.autoCompact)

    /** Whether the computer can be used now; emits now and after every change. */
    public fun connected(computerId: Long): Flow<Boolean> =
        connections().states().map { it[computerId] is ConnectionState.Online }.distinctUntilChanged()

    /** Whether [session] is known to have no process, so that one must be started before a message can be typed. */
    public fun asleep(session: SessionRef): Flow<Boolean> =
        sessions().session(session).map { it?.row?.hasProcess == false }.distinctUntilChanged()
}
