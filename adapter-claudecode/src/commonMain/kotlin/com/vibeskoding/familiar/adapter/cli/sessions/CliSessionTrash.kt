package com.vibeskoding.familiar.adapter.cli.sessions

import com.vibeskoding.familiar.core.model.isSessionUuid
import com.vibeskoding.familiar.core.result.Outcome
import com.vibeskoding.familiar.core.result.flatMap
import com.vibeskoding.familiar.core.result.map
import com.vibeskoding.familiar.core.result.mapError
import com.vibeskoding.familiar.core.session.DeletePlan
import com.vibeskoding.familiar.core.session.PlannedItem
import com.vibeskoding.familiar.core.session.SessionRow
import com.vibeskoding.familiar.core.session.TrashEntry
import com.vibeskoding.familiar.core.session.TrashItem
import com.vibeskoding.familiar.core.session.TrashKind
import com.vibeskoding.familiar.host.agent.HostError
import com.vibeskoding.familiar.host.connection.HostLink
import com.vibeskoding.familiar.host.session.ChangeError
import com.vibeskoding.familiar.host.session.SessionTrash
import com.vibeskoding.familiar.host.transport.ScriptOutput
import kotlin.time.Duration

/** The kind, the files, the bytes and the path, after the mark. */
private const val ITEM_FIELDS = 4

private const val ENTRY_FIELDS = 3

private const val RECORD_FIELDS = 3

/** Where an `F` line names the trash folder. */
private const val FOLDER_FIELD = 3

/** Linux takes no single argument of 128 KiB or more. */
private const val ARGUMENT_BYTES = 131_072

/** The last words of a script that failed, for the person to read. */
private const val ERROR_TAIL = 800

private typealias Lines = Outcome<List<List<String>>, ChangeError>

private fun moveScript(plan: DeletePlan, sessionId: String, cwd: String, title: String): String {
    val items = plan.items.map { it.item }
    return moveToTrashScript(items.map(TrashItem::path), manifestRest(sessionId, cwd, title, items))
}

/** The folders of the jobs whose record says that they are of this session, not only mentions it somewhere. */
private fun jobFoldersOf(lines: List<List<String>>, sessionId: String): Set<String> =
    lines.filter { it.first() == TrashMark.RECORD && it.size == RECORD_FIELDS }
        .filter { (_, _, record) -> JobRecord.parse(record)?.owner.equals(sessionId, ignoreCase = true) }
        .mapTo(mutableSetOf()) { (_, id) -> "jobs/$id" }

/**
 * The trash of a computer, the same folders familiar-vscode uses (DEC-114). Everything read from the computer, also the
 * manifests, is checked before it names anything in a script.
 */
public object CliSessionTrash : SessionTrash {
    override suspend fun plan(link: HostLink, row: SessionRow): Outcome<DeletePlan, ChangeError> {
        val sessionId = row.sessionId?.takeIf(::isSessionUuid)
            ?: return Outcome.Failure(ChangeError.Host(HostError.Rejected("not a session id")))
        return SessionJobs(link, sessionId).rows().flatMap { rows ->
            val jobs = rows.filter { it.isJob }
            val running = jobs.filter { it.hasProcess }.mapNotNullTo(mutableSetOf()) { it.id }
            linesFrom(link, planTrashScript(sessionId), READ_TIMEOUT)
                .flatMap { planOf(it, sessionId) }
                .map { plan -> plan.copy(running = running, jobsLeft = leftBy(plan, jobs)) }
        }
    }

    /** The ids of the listed [jobs] whose folder [plan] does not move. */
    private fun leftBy(plan: DeletePlan, jobs: List<SessionRow>): Set<String> {
        val planned = plan.items.mapTo(mutableSetOf()) { it.item.path }
        return jobs.mapNotNull { it.id }.filterTo(mutableSetOf()) { "jobs/$it" !in planned }
    }

    override suspend fun entries(link: HostLink): Outcome<List<TrashEntry>, ChangeError> =
        linesFrom(link, listTrashScript(), READ_TIMEOUT).flatMap { lines ->
            val entries = lines.filter { it.first() == TrashMark.ENTRY && it.size == ENTRY_FIELDS }
                .filter { isTrashFolder(it[1]) }
                .map { TrashEntry(it[1], manifestOf(it[2])) }
            // The names carry the time of the delete, also those of a folder that cannot be read.
            Outcome.Success(entries.sortedByDescending { it.folder })
        }

    override suspend fun restore(link: HostLink, entry: TrashEntry): Outcome<Unit, ChangeError> {
        val manifest = entry.manifest
        val isGood = manifest != null && isTrashFolder(entry.folder) && isSessionUuid(manifest.sessionId) &&
            manifest.items.all { it.kind.fits(it.path, manifest.sessionId) }
        if (!isGood) return Outcome.Failure(ChangeError.TrashDamaged)
        val script = restoreTrashScript(entry.folder, manifest.sessionId, manifest.items.map(TrashItem::path))
        return linesFrom(link, script, LAUNCH_TIMEOUT).flatMap(::movedIn)
    }

    /** Moves the items of [plan], which [plan] made for this session, into a new trash folder. */
    internal suspend fun move(
        link: HostLink,
        plan: DeletePlan,
        sessionId: String,
        cwd: String,
        title: String,
    ): Outcome<Unit, ChangeError> =
        linesFrom(link, moveScript(plan, sessionId, cwd, title), LAUNCH_TIMEOUT).flatMap(::movedIn)

    /**
     * True when the script that moves [plan] can be run at all: a shell takes it as one argument, which the system
     * bounds. Asked before anything is stopped.
     */
    internal fun canWriteDown(plan: DeletePlan, sessionId: String, cwd: String, title: String): Boolean =
        moveScript(plan, sessionId, cwd, title).encodeToByteArray().size < ARGUMENT_BYTES

    private suspend fun linesFrom(link: HostLink, script: String, timeout: Duration): Lines =
        link.run(script, timeout).mapError { ChangeError.Host(it) }.flatMap(::fieldsOf)

    private fun fieldsOf(output: ScriptOutput): Lines = if (output.exitCode != 0) {
        Outcome.Failure(ChangeError.Host(HostError.Failed(output.stderr.takeLast(ERROR_TAIL))))
    } else {
        val lines = output.stdout.lineSequence().filter(String::isNotEmpty).map { it.split('\t') }.toList()
        if (lines.any { it.first() == TrashMark.OUTSIDE }) {
            Outcome.Failure(ChangeError.Outside)
        } else {
            Outcome.Success(lines)
        }
    }

    private fun planOf(lines: List<List<String>>, sessionId: String): Outcome<DeletePlan, ChangeError> {
        val root = lines.firstOrNull { it.first() == TrashMark.ROOT }?.getOrNull(1)
        val jobs = jobFoldersOf(lines, sessionId)
        val items = lines.filter { it.first() == TrashMark.ITEM }.mapNotNull { plannedItem(it, sessionId) }
            .filter { it.item.kind != TrashKind.Job || it.item.path in jobs }
        return when {
            root == null -> Outcome.Failure(ChangeError.Host(HostError.Failed("no answer")))
            items.isEmpty() -> Outcome.Failure(ChangeError.NothingToDelete)
            else -> Outcome.Success(DeletePlan(root, items))
        }
    }

    private fun plannedItem(fields: List<String>, sessionId: String): PlannedItem? {
        val (word, files, bytes, path) = fields.drop(1).takeIf { it.size == ITEM_FIELDS } ?: return null
        return trashKindOf(word)?.takeIf { it.fits(path, sessionId) }?.let { kind ->
            PlannedItem(TrashItem(kind, path), files.toLongOrNull() ?: 0L, bytes.toLongOrNull() ?: 0L)
        }
    }

    private fun movedIn(lines: List<List<String>>): Outcome<Unit, ChangeError> {
        val last = lines.lastOrNull().orEmpty()
        return when (last.firstOrNull()) {
            TrashMark.MOVED -> Outcome.Success(Unit)

            TrashMark.IN_THE_WAY -> Outcome.Failure(ChangeError.InTheWay)

            TrashMark.MISSING -> Outcome.Failure(ChangeError.TrashDamaged)

            TrashMark.FAILED -> Outcome.Failure(
                ChangeError.NotMoved(
                    path = last.getOrElse(1) { "" },
                    putBack = last.getOrNull(2) == "1",
                    folder = last.getOrNull(FOLDER_FIELD)?.takeIf(::isTrashFolder).orEmpty(),
                ),
            )

            else -> Outcome.Failure(ChangeError.Host(HostError.Failed("no answer")))
        }
    }
}
