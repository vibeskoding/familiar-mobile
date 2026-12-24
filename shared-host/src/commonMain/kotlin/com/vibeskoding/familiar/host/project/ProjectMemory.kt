package com.vibeskoding.familiar.host.project

import com.vibeskoding.familiar.core.project.ProjectRef
import com.vibeskoding.familiar.core.project.RememberedProjects
import com.vibeskoding.familiar.core.project.tidyPath
import com.vibeskoding.familiar.core.result.getOrNull
import com.vibeskoding.familiar.host.data.PhoneState
import com.vibeskoding.familiar.host.time.WallClock
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map

private const val NAMESPACE = "projects"
private const val CURRENT = "current"
private const val PICKED = "picked"
private const val REMOVED = "removed"
private const val LAST = "last"
private const val SEPARATOR = ':'

/**
 * Keeps the person's projects on the phone (US-046). Nothing of it reaches the computer, and a running session never
 * changes with it. A folder is a part of the key, after the computer, so any character in it is safe.
 */
public class ProjectMemory(private val phoneState: PhoneState, private val clock: WallClock) {
    public fun remembered(): Flow<RememberedProjects> = phoneState.entries(NAMESPACE)
        .map { rememberedIn(it.getOrNull().orEmpty()) }
        .distinctUntilChanged()

    /** Makes [project] the current one of its computer, and the most recent one. */
    public suspend fun choose(project: ProjectRef) {
        val chosen = project.copy(folder = tidyPath(project.folder))
        val changes = mapOf(
            "$CURRENT$SEPARATOR${chosen.computerId}" to chosen.folder,
            keyOf(PICKED, chosen) to clock.nowMillis().toString(),
            keyOf(REMOVED, chosen) to null,
            LAST to chosen.computerId.toString(),
        )
        phoneState.write(NAMESPACE, changes)
    }

    /** Takes [project] off the list until it is chosen again or a newer session runs in it (US-044.3). */
    public suspend fun remove(project: ProjectRef) {
        val changes = mapOf(keyOf(PICKED, project) to null, keyOf(REMOVED, project) to clock.nowMillis().toString())
        phoneState.write(NAMESPACE, changes)
    }

    private fun keyOf(kind: String, project: ProjectRef) =
        "$kind$SEPARATOR${project.computerId}$SEPARATOR${project.folder}"
}

/** O(entries). A key that this version does not know is skipped. */
private fun rememberedIn(entries: Map<String, String>): RememberedProjects {
    val current = mutableMapOf<Long, String>()
    val picked = mutableMapOf<ProjectRef, Long>()
    val removed = mutableMapOf<ProjectRef, Long>()
    entries.forEach { (key, value) ->
        val parts = key.split(SEPARATOR, limit = 3)
        val computer = parts.getOrNull(1)?.toLongOrNull()
        val project = parts.getOrNull(2)?.let { folder -> computer?.let { ProjectRef(it, folder) } }
        val time = value.toLongOrNull()
        when (parts.first()) {
            CURRENT -> computer?.let { current[it] = value }
            PICKED -> if (project != null && time != null) picked[project] = time
            REMOVED -> if (project != null && time != null) removed[project] = time
        }
    }
    val last = entries[LAST]?.toLongOrNull()?.let { id -> current[id]?.let { ProjectRef(id, it) } }
    return RememberedProjects(current, picked, removed, last)
}
