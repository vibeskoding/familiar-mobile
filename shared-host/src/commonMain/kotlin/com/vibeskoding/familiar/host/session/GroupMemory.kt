package com.vibeskoding.familiar.host.session

import com.vibeskoding.familiar.core.organise.SessionGroup
import com.vibeskoding.familiar.core.session.SessionRef
import com.vibeskoding.familiar.core.text.cleanName
import com.vibeskoding.familiar.host.data.PhoneState
import com.vibeskoding.familiar.host.time.WallClock
import kotlinx.coroutines.flow.first

/** Keeps the person's own groups on the phone (US-096.2); [sessions] says which session is in which. */
public class GroupMemory(
    private val sessions: SessionMemory,
    private val phoneState: PhoneState,
    private val clock: WallClock,
) {
    /** Makes a group and returns it, or null when [name] has no visible character. */
    public suspend fun create(name: String): SessionGroup? {
        val clean = cleanName(name).ifEmpty { return null }
        val id = nextIdAfter(sessions.marks().first().groups.mapNotNull { it.id.toLongOrNull() }.maxOrNull())
        return SessionGroup(id, clean).also { keep(it) }
    }

    /** Gives [group] another name; a [name] without a visible character changes nothing. */
    public suspend fun rename(group: SessionGroup, name: String) {
        val clean = cleanName(name)
        if (clean.isNotEmpty()) keep(group.copy(name = clean))
    }

    /** Deletes [group] and returns the sessions that were in it; they are in none now. */
    public suspend fun delete(group: SessionGroup): List<SessionRef> {
        val members = sessions.marks().first().member.filterValues { it == group.id }.keys.toList()
        val changes = members.associate { markKeyOf(MARK_MEMBER, it) to null } + (groupKeyOf(group) to null)
        phoneState.write(MARK_NAMESPACE, changes)
        return members
    }

    /** Undoes [delete]. */
    public suspend fun restore(group: SessionGroup, members: List<SessionRef>) {
        val changes = members.associate { markKeyOf(MARK_MEMBER, it) to group.id } + (groupKeyOf(group) to group.name)
        phoneState.write(MARK_NAMESPACE, changes)
    }

    private suspend fun keep(group: SessionGroup) {
        phoneState.write(MARK_NAMESPACE, mapOf(groupKeyOf(group) to group.name))
    }

    /** The time, so that the ids are in the order of the groups; two groups of one moment still differ. */
    private fun nextIdAfter(last: Long?): String = maxOf(clock.nowMillis(), (last ?: 0) + 1).toString()

    private fun groupKeyOf(group: SessionGroup) = "$MARK_GROUP$MARK_SEPARATOR${group.id}"
}
