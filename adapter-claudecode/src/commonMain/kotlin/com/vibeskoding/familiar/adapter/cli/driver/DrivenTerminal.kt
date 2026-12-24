package com.vibeskoding.familiar.adapter.cli.driver

import com.vibeskoding.familiar.core.compose.PromptBar
import com.vibeskoding.familiar.core.compose.barOf
import com.vibeskoding.familiar.core.driver.SessionMode
import com.vibeskoding.familiar.core.result.Outcome
import com.vibeskoding.familiar.core.result.flatMap
import com.vibeskoding.familiar.core.result.getOrNull
import com.vibeskoding.familiar.core.result.map
import com.vibeskoding.familiar.core.result.mapError
import com.vibeskoding.familiar.core.session.SessionRef
import com.vibeskoding.familiar.core.session.SessionRow
import com.vibeskoding.familiar.core.session.TurnState
import com.vibeskoding.familiar.core.terminal.PasteText
import com.vibeskoding.familiar.core.transcript.turnStateOf
import com.vibeskoding.familiar.host.connection.HostConnections
import com.vibeskoding.familiar.host.session.SessionDirectory
import com.vibeskoding.familiar.host.terminal.GuardedAction
import com.vibeskoding.familiar.host.terminal.GuardedFlow
import com.vibeskoding.familiar.host.terminal.SeenMode
import com.vibeskoding.familiar.host.terminal.SessionTerminal
import com.vibeskoding.familiar.host.terminal.TypeError
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update

/**
 * The CLI versions whose message box was recorded, with the flows whose screens were recorded too. On any other version
 * no key is pressed at all; a flow that is missing is hidden and refused. No screen of the shell mode was recorded yet,
 * and its box may not look like the box of a message, so [GuardedAction.RunCommand] is missing everywhere.
 * [GuardedAction.Rewind] is missing until the match of its screen withstands forged text (security review 2026-12-25).
 */
internal val PROVEN: Map<String, Set<GuardedAction>> = mapOf(
    "2.1.348" to setOf(GuardedAction.SwitchMode),
    "2.1.357" to emptySet(),
)

/**
 * Types into sessions of the CLI through `attach` (pattern: ports and adapters). It attaches for one action with the
 * size the session has, reads the screen before every key, and detaches in every case.
 */
public class DrivenTerminal internal constructor(
    private val connections: HostConnections,
    sessions: SessionDirectory,
    private val proven: Map<String, Set<GuardedAction>>,
    locks: SessionLocks = SessionLocks(),
) : SessionTerminal {
    public constructor(
        connections: HostConnections,
        sessions: SessionDirectory,
        locks: SessionLocks = SessionLocks(),
    ) : this(connections, sessions, PROVEN, locks)

    private val attacher = SessionAttacher(connections, sessions, locks)
    private val replies =
        ReplyWatch(connections, sessions, locks) { versionOn(it).getOrNull() in proven.keys }
    private val seen = MutableStateFlow<Map<SessionRef, SeenMode>>(emptyMap())

    override fun offered(session: SessionRef): Flow<Set<GuardedAction>> = flow {
        emit(emptySet())
        versionOn(session).getOrNull()?.let { emit(proven[it].orEmpty()) }
    }

    override suspend fun submit(
        session: SessionRef,
        text: String,
        unanswered: String?,
        onProgress: (Float) -> Unit,
    ): Outcome<Unit, TypeError> {
        val paste = PasteText.of(text) ?: return Outcome.Failure(TypeError.NothingToType)
        return onRecorded(session) { version ->
            val mayType = when (barOf(text)) {
                null -> true
                PromptBar.ShellCommand -> GuardedAction.RunCommand in proven[version].orEmpty()
                PromptBar.SideQuestion -> false
            }
            if (!mayType) return@onRecorded Outcome.Failure(TypeError.UnknownScreen)
            attached(session) { attached ->
                requireIdle(attached.row)
                val ours = listOfNotNull(unanswered, text)
                MessageDrive(attached.screen).submit(paste, ours, attached::requireStillIdle, onProgress)
            }
        }
    }

    override suspend fun interrupt(session: SessionRef): Outcome<Unit, TypeError> = onRecorded(session) {
        attached(session) { target -> MessageDrive(target.screen).interrupt(isBusy(target.row)) }
    }

    override fun seenMode(session: SessionRef): Flow<SeenMode?> = seen.map { it[session] }.distinctUntilChanged()

    override suspend fun mode(session: SessionRef): Outcome<SessionMode, TypeError> =
        attached(session) { ModeDrive(it.screen, cycle = null).current() }

    override suspend fun perform(session: SessionRef, flow: GuardedFlow): Outcome<Unit, TypeError> =
        onRecorded(session) { version ->
            if (flow.action in proven[version].orEmpty()) {
                perform(session, flow, version)
            } else {
                Outcome.Failure(TypeError.UnknownScreen)
            }
        }

    private suspend fun perform(session: SessionRef, flow: GuardedFlow, version: String): Outcome<Unit, TypeError> =
        attached(session) { attached ->
            requireIdle(attached.row)
            when (flow) {
                is GuardedFlow.SwitchMode ->
                    ModeDrive(attached.screen, modeCycleOf(version)).switch(flow, attached::requireStillIdle)

                is GuardedFlow.Rewind ->
                    RewindDrive(attached.screen).rewind(flow.prompt, flow.scope, attached::requireStillIdle)

                // Their screens were never recorded, so no version proves them and the check above refuses them.
                is GuardedFlow.Fork, is GuardedFlow.StopAgent, is GuardedFlow.StopTask, is GuardedFlow.TakeBack,
                GuardedFlow.SendToBackground, GuardedFlow.TrustFolder,
                -> stop(TypeError.UnknownScreen)
            }
        }

    /** Runs [drive] on [session] and keeps the mode its screen shows after it, however it ended. */
    private suspend fun <T> attached(session: SessionRef, drive: suspend (Attachment) -> T): Outcome<T, TypeError> =
        attacher.attached(session) { attached ->
            try {
                drive(attached)
            } finally {
                val mode = attached.screen.shownMode()
                val pid = attached.row.pid
                seen.update { if (mode == null || pid == null) it - session else it + (session to SeenMode(mode, pid)) }
            }
        }

    /** Read where the message box of the version was recorded; on another one there are never lines. */
    override fun liveReply(session: SessionRef): Flow<List<String>> = replies.lines(session)

    /** Runs [act] with the CLI version when its message box was recorded; else nothing is attached or pressed. */
    private suspend fun onRecorded(
        session: SessionRef,
        act: suspend (String) -> Outcome<Unit, TypeError>,
    ): Outcome<Unit, TypeError> = versionOn(session).flatMap { version ->
        if (version != null && version in proven) act(version) else Outcome.Failure(TypeError.UnknownScreen)
    }

    /** The version on the computer of [session], or null when the command does not name one. */
    private suspend fun versionOn(session: SessionRef): Outcome<String?, TypeError> =
        connections.link(session.computerId)
            .flatMap { it.run(AttachScripts.VERSION, SCRIPT_LIMIT) }
            .map { output -> versionOf(output.stdout).takeIf { output.exitCode == 0 } }
            .mapError { TypeError.Host(it) }
}

/** What the list says, because a streaming reply hides the status on the screen. */
private fun isBusy(row: SessionRow): Boolean = turnStateOf(row, progress = null) == TurnState.Working
