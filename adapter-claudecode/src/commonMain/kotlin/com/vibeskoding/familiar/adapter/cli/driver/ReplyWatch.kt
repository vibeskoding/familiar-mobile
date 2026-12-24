package com.vibeskoding.familiar.adapter.cli.driver

import com.vibeskoding.familiar.adapter.cli.CliSessionSource
import com.vibeskoding.familiar.core.result.getOrNull
import com.vibeskoding.familiar.core.session.SessionRef
import com.vibeskoding.familiar.core.session.SessionRow
import com.vibeskoding.familiar.core.session.TurnState
import com.vibeskoding.familiar.core.terminal.ScreenEmulator
import com.vibeskoding.familiar.core.transcript.turnStateOf
import com.vibeskoding.familiar.host.connection.HostConnections
import com.vibeskoding.familiar.host.session.SessionDirectory
import com.vibeskoding.familiar.host.terminal.TerminalChannel
import com.vibeskoding.familiar.host.terminal.TerminalSize
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.FlowCollector
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.transformLatest
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

/**
 * The reply that is being written, from the screen of the session (DEC-187): while its turn runs, an attach of its own
 * only reads, with the size the session has, and ends with the turn or with the collector. It never writes a byte. A
 * screen it cannot read with confidence gives no lines.
 */
internal class ReplyWatch(
    private val connections: HostConnections,
    private val sessions: SessionDirectory,
    private val locks: SessionLocks,
    /** True when the screens of the CLI version on the session's computer were recorded. */
    private val isRecorded: suspend (SessionRef) -> Boolean,
) {
    /** The lines of the reply on the screen of [session], unwrapped; empty when there are none. */
    @OptIn(ExperimentalCoroutinesApi::class)
    fun lines(session: SessionRef): Flow<List<String>> = sessions.session(session)
        .map { entry -> entry?.row?.takeIf(::isWriting)?.pid }
        .distinctUntilChanged()
        .transformLatest { job ->
            emit(emptyList())
            if (job != null) watch(session)
        }
        .distinctUntilChanged()

    private fun isWriting(row: SessionRow) =
        !row.inPanel && !row.inOtherWindow && turnStateOf(row, progress = null) == TurnState.Working

    private suspend fun FlowCollector<List<String>>.watch(session: SessionRef) {
        if (!isRecorded(session)) return
        // Under the session's lock, so that the size is not read in the middle of an action or a view's attach.
        val (channel, size) = locks.of(session).withLock { attach(session) } ?: return
        try {
            read(channel, size)
        } finally {
            withContext(NonCancellable) { channel.close() }
        }
    }

    private suspend fun attach(session: SessionRef): Pair<TerminalChannel, TerminalSize>? {
        val link = connections.link(session.computerId).getOrNull() ?: return null
        val rows = CliSessionSource(link).list().getOrNull()
        val target = rows?.let { jobOf(session, it).getOrNull() }
        val asked = target?.let { link.run(AttachScripts.size(it), SCRIPT_LIMIT).getOrNull() }
        val size = asked?.let { terminalSizeOf(it.stdout) }
        return if (target == null || size == null) {
            null
        } else {
            link.openTerminal(AttachScripts.attach(target), size).getOrNull()?.let { it to size }
        }
    }

    /** O(bytes), and O(cells) for each complete frame. */
    private suspend fun FlowCollector<List<String>>.read(channel: TerminalChannel, size: TerminalSize) {
        val screen = ScreenEmulator(size.columns, size.rows)
        var previous: List<String>? = null
        channel.output.collect { bytes ->
            screen.feed(bytes)
            if (!screen.isDrawing) {
                val reply = replyOn(screen.screen(), previous)
                previous = reply?.lines ?: previous
                emit(reply?.text.orEmpty())
            }
        }
    }
}
