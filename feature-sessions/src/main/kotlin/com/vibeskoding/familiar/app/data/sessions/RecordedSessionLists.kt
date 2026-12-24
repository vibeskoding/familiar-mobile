package com.vibeskoding.familiar.app.data.sessions

import com.vibeskoding.familiar.app.feature.records.CachedSession
import com.vibeskoding.familiar.app.feature.records.SessionCache
import com.vibeskoding.familiar.app.feature.records.SessionCursor
import com.vibeskoding.familiar.core.model.SessionId
import com.vibeskoding.familiar.core.result.getOrNull
import com.vibeskoding.familiar.core.session.SessionRow
import com.vibeskoding.familiar.core.session.SessionState
import com.vibeskoding.familiar.core.session.stateOf
import com.vibeskoding.familiar.host.data.PhoneState
import com.vibeskoding.familiar.host.session.ComputerSessions
import com.vibeskoding.familiar.host.session.SessionListCache
import kotlinx.coroutines.flow.first

private const val NAMESPACE = "sessions.read_at"
private const val PAGE_SIZE = 500

/** The most characters the table takes of a title and of a folder. */
private const val MAX_TITLE = 1024
private const val MAX_FOLDER = 4096

/**
 * The kept session lists in the phone's shared table, and the time each was read in [phoneState]. A kept row has its
 * title, state, folder and time only, so the list is for display: a new reading never builds on it. Any storage
 * problem counts as no kept list, because the computer gives it again. The table is opened at the first use.
 */
internal class RecordedSessionLists(table: () -> SessionCache, private val phoneState: PhoneState) :
    SessionListCache {
    private val table by lazy(table)

    /** O(rows), read in pages. */
    override suspend fun load(computerId: Long): ComputerSessions? {
        val readAt = phoneState.entries(NAMESPACE).first().getOrNull()?.get("$computerId")?.toLongOrNull()
        val rows = if (readAt == null) null else allRows(computerId)
        return rows?.let { ComputerSessions(computerId, it, readAt) }
    }

    override suspend fun save(list: ComputerSessions) {
        val rows = list.rows.orEmpty().mapNotNull(::cachedOf).distinctBy { it.sessionId }
        table.replace(list.computerId, rows)
        phoneState.write(NAMESPACE, mapOf("${list.computerId}" to list.readAtMillis?.toString()))
    }

    /** Null when a page cannot be read: a list with a gap would look like the whole one. */
    private suspend fun allRows(computerId: Long): List<SessionRow>? {
        val rows = mutableListOf<SessionRow>()
        var cursor: SessionCursor? = null
        var page: List<CachedSession>?
        do {
            page = table.page(computerId, cursor, PAGE_SIZE).getOrNull()
            page?.mapTo(rows, ::rowOf)
            cursor = page?.lastOrNull()?.let { SessionCursor(it.lastActivityAtMs, it.sessionId) }
        } while (page?.size == PAGE_SIZE)
        return rows.takeIf { page != null }
    }
}

/** Null for a row that has no usable id: nothing could open it later. */
private fun cachedOf(row: SessionRow): CachedSession? =
    (row.sessionId ?: row.id)?.let { SessionId.parse(it).getOrNull() }?.let { id ->
        CachedSession(
            sessionId = id.value,
            title = (row.title ?: row.name).orEmpty().take(MAX_TITLE),
            state = stateOf(row),
            folder = row.cwd.orEmpty().take(MAX_FOLDER),
            lastActivityAtMs = (row.lastActiveAt ?: 0L).coerceAtLeast(0L),
        )
    }

/** A row that shows as it did: [stateOf] gives the kept state back. */
private fun rowOf(cached: CachedSession): SessionRow {
    val row = SessionRow(
        sessionId = cached.sessionId,
        cwd = cached.folder.ifEmpty { null },
        title = cached.title.ifEmpty { null },
        lastActivity = cached.lastActivityAtMs,
    )
    return when (cached.state) {
        SessionState.Panel -> row.copy(inOtherWindow = true)
        SessionState.Working -> row.copy(kind = SessionRow.KIND_BACKGROUND, status = "busy")
        SessionState.Waiting -> row.copy(endState = "waiting")
        SessionState.Done -> row.copy(endState = "done")
        SessionState.Stopped -> row.copy(endState = "failed")
        SessionState.Interrupted -> row.copy(endState = "interrupted")
        SessionState.Rewound -> row.copy(rewoundTo = cached.sessionId)
        SessionState.Saved -> row
    }
}
