package com.vibeskoding.familiar.host.session

import com.vibeskoding.familiar.core.model.SessionId
import com.vibeskoding.familiar.core.organise.ListGrouping
import com.vibeskoding.familiar.core.organise.ListSort
import com.vibeskoding.familiar.core.organise.ListView
import com.vibeskoding.familiar.core.organise.SessionGroup
import com.vibeskoding.familiar.core.organise.SessionMarks
import com.vibeskoding.familiar.core.result.getOrNull
import com.vibeskoding.familiar.core.session.SessionRef
import com.vibeskoding.familiar.host.data.PhoneState
import com.vibeskoding.familiar.host.time.WallClock
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map

internal const val MARK_NAMESPACE: String = "session-marks"
private const val ARCHIVED = "archived"
internal const val MARK_GROUP: String = "group"
internal const val MARK_MEMBER: String = "member"
private const val GROUPING = "grouping"
private const val SORT = "sort"
private const val BACKGROUND_ONLY = "background-only"
internal const val MARK_SEPARATOR: Char = ':'
private const val KEY_PARTS = 3

/**
 * Keeps the person's order of the sessions on the phone: archive marks, the group of each session and the way the list
 * is shown (US-094 to US-096); [GroupMemory] keeps the groups. Nothing of it reaches the computer.
 */
public class SessionMemory(private val phoneState: PhoneState, private val clock: WallClock) {
    private val entries: Flow<Map<String, String>> =
        phoneState.entries(MARK_NAMESPACE).map { it.getOrNull().orEmpty() }.distinctUntilChanged()

    public fun marks(): Flow<SessionMarks> = entries.map(::marksIn).distinctUntilChanged()

    public fun view(): Flow<ListView> = entries.map(::viewIn).distinctUntilChanged()

    public suspend fun show(view: ListView) {
        val changes = mapOf(
            GROUPING to view.grouping.name,
            SORT to view.sort.name,
            BACKGROUND_ONLY to view.isBackgroundOnly.toString(),
        )
        phoneState.write(MARK_NAMESPACE, changes)
    }

    public suspend fun archive(sessions: Collection<SessionRef>) {
        val now = clock.nowMillis().toString()
        phoneState.write(MARK_NAMESPACE, sessions.associate { markKeyOf(ARCHIVED, it) to now })
    }

    public suspend fun unarchive(sessions: Collection<SessionRef>) {
        phoneState.write(MARK_NAMESPACE, sessions.associate { markKeyOf(ARCHIVED, it) to null })
    }

    /** Puts [sessions] into the group with the id [groupId], or into none for null. */
    public suspend fun assign(sessions: Collection<SessionRef>, groupId: String?) {
        phoneState.write(MARK_NAMESPACE, sessions.associate { markKeyOf(MARK_MEMBER, it) to groupId })
    }

    /** Drops every mark of a session that does not exist any more. */
    public suspend fun forget(session: SessionRef) {
        phoneState.write(MARK_NAMESPACE, listOf(ARCHIVED, MARK_MEMBER).associate { markKeyOf(it, session) to null })
    }
}

/** A session id is the last part of a key, so any character in it is safe. */
internal fun markKeyOf(kind: String, session: SessionRef): String =
    "$kind$MARK_SEPARATOR${session.computerId}$MARK_SEPARATOR${session.sessionId.value}"

/** O(entries). A key that this version does not know is skipped. */
private fun marksIn(entries: Map<String, String>): SessionMarks {
    val archived = mutableSetOf<SessionRef>()
    val member = mutableMapOf<SessionRef, String>()
    val groups = mutableListOf<SessionGroup>()
    entries.forEach { (key, value) ->
        val parts = key.split(MARK_SEPARATOR, limit = KEY_PARTS)
        val session = sessionIn(parts)
        when (parts.first()) {
            ARCHIVED -> if (session != null) archived += session
            MARK_MEMBER -> if (session != null) member[session] = value
            MARK_GROUP -> if (parts.size == 2) groups += SessionGroup(parts[1], value)
        }
    }
    return SessionMarks(archived, groups.sortedBy { it.id.toLongOrNull() ?: Long.MAX_VALUE }, member)
}

private fun sessionIn(parts: List<String>): SessionRef? {
    val computer = parts.getOrNull(1)?.toLongOrNull()
    val session = parts.getOrNull(2)?.let { SessionId.parse(it).getOrNull() }
    return if (computer != null && session != null) SessionRef(computer, session) else null
}

private fun viewIn(entries: Map<String, String>): ListView = ListView(
    grouping = ListGrouping.entries.find { it.name == entries[GROUPING] } ?: ListGrouping.Status,
    sort = ListSort.entries.find { it.name == entries[SORT] } ?: ListSort.NeedsYouFirst,
    isBackgroundOnly = entries[BACKGROUND_ONLY].toBoolean(),
)
