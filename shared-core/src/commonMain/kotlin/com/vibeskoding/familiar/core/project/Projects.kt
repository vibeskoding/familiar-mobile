package com.vibeskoding.familiar.core.project

import com.vibeskoding.familiar.core.session.SessionRow

/** A folder on one computer that the person works in. [folder] is the real path a session ran in, never a guess. */
public data class ProjectRef(val computerId: Long, val folder: String)

/** A folder with sessions (US-044.1). [lastActiveAt] is the newest activity, or null when no session tells one. */
public data class ProjectSessions(val folder: String, val count: Int, val lastActiveAt: Long?)

/**
 * The folders of [rows], the most recently used first. The path comes from the session itself, so two folders whose
 * encoded names are the same (`a-b` and `a/b`) stay two. O(n log n) time for n rows.
 */
public fun projectsOf(rows: List<SessionRow>): List<ProjectSessions> = rows
    .filter { isAbsolutePath(it.cwd) }
    .groupBy { tidyPath(it.cwd.orEmpty()) }
    .map { (folder, inside) -> ProjectSessions(folder, inside.size, inside.mapNotNull { it.lastActiveAt }.maxOrNull()) }
    .sortedWith(compareByDescending<ProjectSessions> { it.lastActiveAt ?: Long.MIN_VALUE }.thenBy { it.folder })
