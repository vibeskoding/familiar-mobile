package com.vibeskoding.familiar.host.project

import com.vibeskoding.familiar.core.project.ProjectRef
import com.vibeskoding.familiar.core.project.RememberedProjects
import com.vibeskoding.familiar.core.project.tidyPath
import com.vibeskoding.familiar.core.result.getOrNull
import com.vibeskoding.familiar.core.text.cleanName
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
private const val PINNED = "pinned"
private const val ALIAS = "alias"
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

    /** Keeps [project] at the top of every list of projects. */
    public suspend fun pin(project: ProjectRef) {
        phoneState.write(NAMESPACE, mapOf(keyOf(PINNED, project) to PINNED, keyOf(REMOVED, project) to null))
    }

    public suspend fun unpin(project: ProjectRef) {
        phoneState.write(NAMESPACE, mapOf(keyOf(PINNED, project) to null))
    }

    /** Calls [project] by a short [name] of any length; one without a visible character gives it back its own name. */
    public suspend fun rename(project: ProjectRef, name: String) {
        phoneState.write(NAMESPACE, mapOf(keyOf(ALIAS, project) to cleanName(name).ifEmpty { null }))
    }

    private fun keyOf(kind: String, project: ProjectRef) =
        "$kind$SEPARATOR${project.computerId}$SEPARATOR${project.folder}"
}

private data class Kept(val kind: String, val project: ProjectRef, val value: String)

/** O(entries). A key that this version does not know is skipped. */
private fun rememberedIn(entries: Map<String, String>): RememberedProjects {
    val current = entries.mapNotNull { (key, folder) -> computerIn(key)?.let { it to folder } }.toMap()
    val kept = entries.mapNotNull { (key, value) -> keptIn(key, value) }.groupBy { it.kind }
    val last = entries[LAST]?.toLongOrNull()?.let { id -> current[id]?.let { ProjectRef(id, it) } }
    return RememberedProjects(
        current = current,
        picked = timesIn(kept[PICKED]),
        removed = timesIn(kept[REMOVED]),
        last = last,
        pinned = kept[PINNED].orEmpty().mapTo(mutableSetOf()) { it.project },
        aliases = kept[ALIAS].orEmpty().associate { it.project to it.value },
    )
}

/** The computer of a key that names its current project. */
private fun computerIn(key: String): Long? =
    key.takeIf { it.startsWith("$CURRENT$SEPARATOR") }?.substringAfter(SEPARATOR)?.toLongOrNull()

private fun keptIn(key: String, value: String): Kept? {
    val parts = key.split(SEPARATOR, limit = 3)
    val computer = parts.getOrNull(1)?.toLongOrNull()
    val folder = parts.getOrNull(2)
    return if (computer != null && folder != null) Kept(parts.first(), ProjectRef(computer, folder), value) else null
}

private fun timesIn(kept: List<Kept>?): Map<ProjectRef, Long> =
    kept.orEmpty().mapNotNull { entry -> entry.value.toLongOrNull()?.let { entry.project to it } }.toMap()
