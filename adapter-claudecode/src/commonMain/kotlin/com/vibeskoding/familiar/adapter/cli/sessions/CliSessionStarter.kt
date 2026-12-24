package com.vibeskoding.familiar.adapter.cli.sessions

import com.vibeskoding.familiar.adapter.cli.CliSessionSource
import com.vibeskoding.familiar.adapter.cli.EXIT_COMMAND_NOT_FOUND
import com.vibeskoding.familiar.adapter.cli.attachIdFrom
import com.vibeskoding.familiar.adapter.cli.backgroundRefusalIn
import com.vibeskoding.familiar.adapter.cli.newSessionArgs
import com.vibeskoding.familiar.core.model.SessionId
import com.vibeskoding.familiar.core.result.Outcome
import com.vibeskoding.familiar.core.result.flatMap
import com.vibeskoding.familiar.core.result.getOrNull
import com.vibeskoding.familiar.core.result.mapError
import com.vibeskoding.familiar.core.session.SessionActivity
import com.vibeskoding.familiar.core.session.activityOf
import com.vibeskoding.familiar.host.agent.HostError
import com.vibeskoding.familiar.host.connection.HostLink
import com.vibeskoding.familiar.host.session.SessionStarter
import com.vibeskoding.familiar.host.session.StartError
import com.vibeskoding.familiar.host.session.StartRequest
import com.vibeskoding.familiar.host.session.StartedSession
import com.vibeskoding.familiar.host.transport.ScriptOutput

/** What the command says when it starts nothing because nobody trusted the folder yet. */
private const val NOT_TRUSTED = "workspace not trusted"

private typealias Start = Outcome<StartedSession, StartError>

/**
 * Starts a session with `claude --bg [--name=<name>] -- <prompt>`, run by the user's own command in the folder of the
 * request. The session list then tells which conversation the job that the command names has.
 */
public object CliSessionStarter : SessionStarter {
    override suspend fun start(link: HostLink, request: StartRequest): Start {
        val prompt = splitPrompt(request.prompt)
        val script = startScript(request.folder, newSessionArgs(prompt.first, request.name))
        return when {
            request.prompt.isBlank() -> Outcome.Failure(StartError.NoPrompt)

            script == null ->
                Outcome.Failure(StartError.Refused("the folder, name or prompt holds a character no command can take"))

            else -> link.run(script, LAUNCH_TIMEOUT)
                .mapError { StartError.Host(it) }
                .flatMap(::jobOf)
                .flatMap { sessionOf(link, it) }
                .flatMap { Outcome.Success(it.copy(rest = prompt.rest)) }
        }
    }

    private fun jobOf(output: ScriptOutput): Outcome<String, StartError> {
        val lines = linesOf(output)
        val exit = lines[LaunchMark.EXIT]
        val text = exit?.getOrNull(1).orEmpty()
        val job = attachIdFrom(text)
        return when {
            output.exitCode == EXIT_COMMAND_NOT_FOUND ->
                Outcome.Failure(StartError.Host(HostError.Failed("command not found")))

            LaunchMark.NO_FOLDER in lines -> Outcome.Failure(StartError.FolderGone)

            exit?.firstOrNull() != "0" -> Outcome.Failure(refusalIn(text))

            job == null -> Outcome.Failure(StartError.NotFound)

            else -> Outcome.Success(job)
        }
    }

    private fun refusalIn(text: String): StartError {
        val noBackground = backgroundRefusalIn(text)
        return when {
            text.contains(NOT_TRUSTED, ignoreCase = true) -> StartError.NotTrusted
            noBackground != null -> StartError.NoBackground(noBackground)
            else -> StartError.Refused(reasonIn(text))
        }
    }

    private suspend fun sessionOf(link: HostLink, job: String): Start {
        val row = CliSessionSource(link).list().getOrNull().orEmpty().firstOrNull { it.id == job }
        val id = row?.sessionId?.let { SessionId.parse(it).getOrNull() }
        return if (row == null || id == null) {
            Outcome.Failure(StartError.NotFound)
        } else {
            Outcome.Success(StartedSession(id, rest = "", asksFirst = activityOf(row) == SessionActivity.NeedsYou))
        }
    }
}
