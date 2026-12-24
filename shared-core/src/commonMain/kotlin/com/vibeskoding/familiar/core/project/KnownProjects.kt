package com.vibeskoding.familiar.core.project

import com.vibeskoding.familiar.core.session.SessionRow

/**
 * What the phone remembers about projects: the [current] one of each computer, the time at which each was [picked],
 * the ones the person took off the list ([removed]), and the project that was chosen [last] on any computer.
 */
public data class RememberedProjects(
    val current: Map<Long, String> = emptyMap(),
    val picked: Map<ProjectRef, Long> = emptyMap(),
    val removed: Map<ProjectRef, Long> = emptyMap(),
    val last: ProjectRef? = null,
)

/** One project the person can choose. [pickedAt] is null when it is known only from its [sessions]. */
public data class KnownProject(
    val ref: ProjectRef,
    val sessions: ProjectSessions?,
    val pickedAt: Long?,
    val isCurrent: Boolean,
)

/**
 * The projects of every computer in [rows]: first the ones picked on this phone, the newest first, then the others with
 * sessions by their last activity (US-044). A project that was taken off the list comes back with a newer session.
 * O(n log n) time for n rows and remembered projects.
 */
public fun knownProjects(rows: Map<Long, List<SessionRow>>, remembered: RememberedProjects): List<KnownProject> {
    val withSessions = rows.flatMap { (computer, all) -> projectsOf(all).map { ProjectRef(computer, it.folder) to it } }
        .toMap()
    val picked = remembered.picked.filterKeys { it.computerId in rows }
    return (picked.keys + withSessions.keys)
        .filterNot { isRemoved(remembered.removed[it], withSessions[it]) }
        .map { KnownProject(it, withSessions[it], picked[it], remembered.current[it.computerId] == it.folder) }
        .sortedWith(
            compareByDescending<KnownProject> { it.pickedAt ?: Long.MIN_VALUE }
                .thenByDescending { it.sessions?.lastActiveAt ?: Long.MIN_VALUE }
                .thenBy { it.ref.folder },
        )
}

private fun isRemoved(removedAt: Long?, sessions: ProjectSessions?): Boolean =
    removedAt != null && (sessions?.lastActiveAt ?: Long.MIN_VALUE) <= removedAt

/** The project that a new session starts in when the person has not said another one; null when none is known. */
public fun projectToStartIn(known: List<KnownProject>, last: ProjectRef?): ProjectRef? =
    known.firstOrNull { it.ref == last }?.ref ?: known.firstOrNull()?.ref
