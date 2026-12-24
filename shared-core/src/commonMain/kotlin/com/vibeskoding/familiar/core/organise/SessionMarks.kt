package com.vibeskoding.familiar.core.organise

import com.vibeskoding.familiar.core.session.ArchiveMark
import com.vibeskoding.familiar.core.session.SessionRef

/** A group the person made. The [id] stays when the group is renamed. */
public data class SessionGroup(val id: String, val name: String)

/**
 * What the phone keeps about sessions, and the computer never sees (DEC-32): the [archived] ones, the person's own
 * [groups] in the order they were made, and the group of each [member] by its id.
 */
public data class SessionMarks(
    val archived: Set<SessionRef> = emptySet(),
    val groups: List<SessionGroup> = emptyList(),
    val member: Map<SessionRef, String> = emptyMap(),
) {
    /** The group of [session]; a session whose group was deleted is in none. */
    public fun groupOf(session: SessionRef): SessionGroup? = member[session]?.let { id -> groups.find { it.id == id } }

    public fun markOf(session: SessionRef): ArchiveMark =
        if (session in archived) ArchiveMark.Archived else ArchiveMark.Listed
}

/** What the headings of the list stand for (US-096.1). */
public enum class ListGrouping { Status, Project }

/** The six orders of familiar-vscode (US-095.4). "Needs you" always has the longest wait first. */
public enum class ListSort { NameUp, NameDown, NewestFirst, OldestFirst, NeedsYouFirst, NeedsYouLast }

/** How the person wants to see the list; kept until it is changed. */
public data class ListView(
    val grouping: ListGrouping = ListGrouping.Status,
    val sort: ListSort = ListSort.NeedsYouFirst,
    val isBackgroundOnly: Boolean = false,
)
