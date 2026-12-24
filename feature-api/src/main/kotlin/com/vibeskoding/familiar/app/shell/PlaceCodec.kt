package com.vibeskoding.familiar.app.shell

import com.vibeskoding.familiar.app.feature.Destination
import com.vibeskoding.familiar.core.model.SessionId
import com.vibeskoding.familiar.core.report.ProblemCode
import com.vibeskoding.familiar.core.result.getOrNull
import com.vibeskoding.familiar.core.session.SessionRef

/**
 * A [Destination] as a list of texts, for the saved state of the process. Reading is defensive: a place that a newer or
 * older build wrote and this one does not know is dropped, never a crash at the start.
 */
internal object PlaceCodec {
    fun encode(place: Destination): List<String?> = when (place) {
        Destination.Sessions -> listOf("sessions")
        Destination.Search -> listOf("search")
        Destination.NewSession -> listOf("new-session")
        is Destination.Project -> listOf("project", place.computerId.toString(), place.folder)
        is Destination.Chat -> listOf("chat") + texts(place.session)
        is Destination.Agents -> listOf("agents") + texts(place.session)
        is Destination.Terminal -> listOf("terminal") + texts(place.session)
        is Destination.AgentTerminal -> listOf("agent-terminal", place.computerId.toString())
        is Destination.FolderTerminal -> listOf("folder-terminal", place.computerId.toString(), place.folder)
        is Destination.Files -> listOf("files") + texts(place.session) + place.path
        is Destination.FileView -> listOf("file") + texts(place.session) + place.path + place.line?.toString()
        is Destination.Changes -> listOf("changes") + texts(place.session)
        is Destination.Decision -> listOf("decision", place.id)
        Destination.ApprovalHistory -> listOf("approval-history")
        Destination.Computers -> listOf("computers")
        Destination.AddComputer -> listOf("add-computer")
        is Destination.ComputerDetails -> listOf("computer", place.computerId.toString())
        is Destination.ComputerCards -> listOf("computer-cards", place.computerId.toString())
        Destination.Settings -> listOf("settings")
        Destination.About -> listOf("about")
        is Destination.Report -> listOf("report", place.code?.key)
    }

    fun decode(texts: List<String?>): Destination? = simple[texts.firstOrNull()] ?: withArguments(texts)

    private val simple: Map<String?, Destination> = listOf(
        Destination.Sessions,
        Destination.Search,
        Destination.NewSession,
        Destination.ApprovalHistory,
        Destination.Computers,
        Destination.AddComputer,
        Destination.Settings,
        Destination.About,
    ).associateBy { encode(it).first() }

    private fun withArguments(texts: List<String?>): Destination? {
        val first = texts.getOrNull(1)
        return when (texts.firstOrNull()) {
            "report" -> reportOf(first)
            "decision" -> first?.let(Destination::Decision)
            "agent-terminal" -> first?.toLongOrNull()?.let(Destination::AgentTerminal)
            "folder-terminal" -> ofFolder(texts, Destination::FolderTerminal)
            "project" -> ofFolder(texts, Destination::Project)
            "computer" -> first?.toLongOrNull()?.let(Destination::ComputerDetails)
            "computer-cards" -> first?.toLongOrNull()?.let(Destination::ComputerCards)
            else -> sessionOf(texts)?.let { ofSession(texts, it) }
        }
    }

    private fun reportOf(key: String?): Destination? {
        val code = ProblemCode.entries.find { it.key == key }
        return Destination.Report(code).takeIf { code != null || key == null }
    }

    private fun ofFolder(texts: List<String?>, place: (Long, String) -> Destination): Destination? {
        val computerId = texts.getOrNull(1)?.toLongOrNull()
        val folder = texts.getOrNull(FOLDER)
        return if (computerId != null && folder != null) place(computerId, folder) else null
    }

    private fun ofSession(texts: List<String?>, session: SessionRef): Destination? {
        val path = texts.getOrNull(PATH)
        return when (texts.first()) {
            "chat" -> Destination.Chat(session)
            "agents" -> Destination.Agents(session)
            "terminal" -> Destination.Terminal(session)
            "files" -> Destination.Files(session, path)
            "file" -> path?.let { Destination.FileView(session, it, texts.getOrNull(LINE)?.toIntOrNull()) }
            "changes" -> Destination.Changes(session)
            else -> null
        }
    }

    private fun texts(session: SessionRef) = listOf(session.computerId.toString(), session.sessionId.value)

    private fun sessionOf(texts: List<String?>): SessionRef? {
        val computerId = texts.getOrNull(1)?.toLongOrNull()
        val sessionId = texts.getOrNull(2)?.let { SessionId.parse(it).getOrNull() }
        return if (computerId != null && sessionId != null) SessionRef(computerId, sessionId) else null
    }

    private const val FOLDER = 2
    private const val PATH = 3
    private const val LINE = 4
}
