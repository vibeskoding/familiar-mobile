package com.vibeskoding.familiar.adapter.cli.driver

import com.vibeskoding.familiar.core.driver.SessionMode
import com.vibeskoding.familiar.core.result.Outcome
import com.vibeskoding.familiar.core.session.SessionRef
import com.vibeskoding.familiar.core.session.SessionState
import com.vibeskoding.familiar.core.session.stateOf
import com.vibeskoding.familiar.core.terminal.PasteText
import com.vibeskoding.familiar.host.connection.HostConnections
import com.vibeskoding.familiar.host.connection.HostLink
import com.vibeskoding.familiar.host.session.SessionDirectory
import com.vibeskoding.familiar.host.terminal.GuardedAction
import com.vibeskoding.familiar.host.terminal.GuardedFlow
import com.vibeskoding.familiar.host.terminal.SessionTerminal
import com.vibeskoding.familiar.host.terminal.TypeError
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOf

/** The flows whose screens were recorded, by CLI version. A flow that is missing is hidden and refused. */
private val PROVEN: Map<String, Set<GuardedAction>> = mapOf(
    "2.1.348" to setOf(GuardedAction.SwitchMode, GuardedAction.Rewind),
    "2.1.357" to setOf(GuardedAction.Rewind),
)

/**
 * Types into sessions of the CLI through `attach` (pattern: ports and adapters). It attaches for one action with the
 * size the session has, reads the screen before every key, and detaches in every case.
 */
public class DrivenTerminal(private val connections: HostConnections, sessions: SessionDirectory) :
    SessionTerminal {
    private val attacher = SessionAttacher(connections, sessions)

    override fun offered(session: SessionRef): Flow<Set<GuardedAction>> = flow {
        emit(emptySet())
        val link = connections.link(session.computerId)
        if (link is Outcome.Success) emit(PROVEN[versionOn(link.value)].orEmpty())
    }

    override suspend fun submit(
        session: SessionRef,
        text: String,
        unanswered: String?,
        onProgress: (Float) -> Unit,
    ): Outcome<Unit, TypeError> {
        val paste = PasteText.of(text) ?: return Outcome.Failure(TypeError.NothingToType)
        return attacher.attached(session) { _, screen -> MessageDrive(screen).submit(paste, unanswered, onProgress) }
    }

    override suspend fun interrupt(session: SessionRef): Outcome<Unit, TypeError> =
        attacher.attached(session) { row, screen ->
            MessageDrive(screen).interrupt(isBusy = stateOf(row) == SessionState.Working)
        }

    override suspend fun mode(session: SessionRef): Outcome<SessionMode, TypeError> =
        attacher.attached(session) { _, screen -> ModeDrive(screen, cycle = null).current() }

    override suspend fun perform(session: SessionRef, flow: GuardedFlow): Outcome<Unit, TypeError> =
        when (val link = connections.link(session.computerId)) {
            is Outcome.Success -> perform(session, flow, versionOn(link.value))
            is Outcome.Failure -> Outcome.Failure(TypeError.Host(link.error))
        }

    private suspend fun perform(session: SessionRef, flow: GuardedFlow, version: String?): Outcome<Unit, TypeError> {
        if (flow.action !in PROVEN[version].orEmpty()) return Outcome.Failure(TypeError.UnknownScreen)
        return attacher.attached(session) { _, screen ->
            when (flow) {
                is GuardedFlow.SwitchMode -> ModeDrive(screen, modeCycleOf(version)).switch(flow)

                is GuardedFlow.Rewind -> RewindDrive(screen).rewind(flow.prompt, flow.scope)

                // Their screens were never recorded, so no version proves them and the check above refuses them.
                is GuardedFlow.Fork, is GuardedFlow.StopAgent, is GuardedFlow.StopTask, is GuardedFlow.TakeBack,
                GuardedFlow.SendToBackground, GuardedFlow.TrustFolder,
                -> stop(TypeError.UnknownScreen)
            }
        }
    }

    /** Not read from the screen yet: the reply shows when the transcript has it. */
    override fun liveReply(session: SessionRef): Flow<List<String>> = flowOf(emptyList())

    private suspend fun versionOn(link: HostLink): String? =
        when (val output = link.run(AttachScripts.VERSION, SCRIPT_LIMIT)) {
            is Outcome.Success -> versionOf(output.value.stdout).takeIf { output.value.exitCode == 0 }
            is Outcome.Failure -> null
        }
}
