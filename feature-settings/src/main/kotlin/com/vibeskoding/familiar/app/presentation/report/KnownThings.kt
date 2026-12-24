package com.vibeskoding.familiar.app.presentation.report

import com.vibeskoding.familiar.core.computer.Computer
import com.vibeskoding.familiar.core.report.redact.ChatLines
import com.vibeskoding.familiar.core.report.redact.KnownName
import com.vibeskoding.familiar.core.report.redact.KnownNames
import com.vibeskoding.familiar.core.report.redact.NameKind
import com.vibeskoding.familiar.core.result.getOrNull
import com.vibeskoding.familiar.core.session.SessionRow
import com.vibeskoding.familiar.host.computer.ComputerRepository
import com.vibeskoding.familiar.host.session.SessionDirectory
import kotlinx.coroutines.flow.first

/** Two words of a title name the session too when both are at least this long. */
private const val TITLE_WORD_LENGTH = 5

private val spaces = Regex("""\s+""")

/**
 * The names this phone knows, which a report must not carry (US-212.2): computers, hosts, users, projects, paths,
 * session titles and the phone's own name. Null when the computers cannot be read: without their names nothing may
 * leave the phone. O(total length of the names).
 */
internal suspend fun knownThings(
    computers: ComputerRepository,
    sessions: SessionDirectory,
    deviceNames: List<String>,
    chat: ChatLines = ChatLines.none,
): KnownNames? {
    val saved = computers.computers().first().getOrNull() ?: return null
    val names = buildList {
        saved.forEach { addAll(namesOf(it)) }
        sessions.sessions().first().forEach { entry ->
            add(KnownName(entry.computerLabel, NameKind.Computer))
            addAll(namesOf(entry.row))
        }
        deviceNames.forEach { add(KnownName(it, NameKind.Device)) }
    }
    return KnownNames(names.distinct(), chat)
}

private fun namesOf(computer: Computer) = listOf(
    KnownName(computer.label, NameKind.Computer),
    KnownName(computer.address.host, NameKind.Host),
    KnownName(computer.address.username, NameKind.User),
)

private fun namesOf(row: SessionRow): List<KnownName> = buildList {
    row.cwd?.let { folder ->
        add(KnownName(folder, NameKind.Path))
        val base = folder.trimEnd('/').substringAfterLast('/')
        // A folder with a plain word for a name is not one: hiding every "work" would leave the report unreadable.
        if (base.any { !it.isLetter() }) add(KnownName(base, NameKind.Project))
    }
    listOfNotNull(row.title, row.name).forEach { title ->
        add(KnownName(title, NameKind.Session))
        title.split(spaces).zipWithNext()
            .filter { (first, second) -> first.length >= TITLE_WORD_LENGTH && second.length >= TITLE_WORD_LENGTH }
            .forEach { (first, second) -> add(KnownName("$first $second", NameKind.Session)) }
    }
}
