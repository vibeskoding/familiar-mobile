package com.vibeskoding.familiar.core.project

import com.vibeskoding.familiar.core.session.SessionRow
import kotlin.test.Test
import kotlin.test.assertEquals

class ProjectsTest {
    private fun row(folder: String?, at: Long? = null, started: Long? = null) =
        SessionRow(cwd = folder, lastActivity = at, startedAt = started)

    @Test
    fun everyFolderIsListedOnceWithItsSessionsNewestFirst() {
        val rows = listOf(
            row("/w/old", 1),
            row("/w/né w", 5),
            row("/w/old/", 3),
            row("/w/none"),
            row("/w/a", started = 4),
        )
        val expected = listOf(
            ProjectSessions("/w/né w", 1, 5),
            ProjectSessions("/w/a", 1, 4),
            ProjectSessions("/w/old", 2, 3),
            ProjectSessions("/w/none", 1, null),
        )
        assertEquals(expected, projectsOf(rows))
    }

    @Test
    fun foldersWithTheSameEncodedNameStayApart() {
        assertEquals(listOf("/w/a-b", "/w/a/b"), projectsOf(listOf(row("/w/a/b"), row("/w/a-b"))).map { it.folder })
    }

    @Test
    fun aSessionWithoutARealFolderIsNoProject() {
        assertEquals(emptyList(), projectsOf(listOf(row(null), row(""), row("w/a"), row("~"))))
        assertEquals(emptyList(), projectsOf(emptyList()))
        assertEquals(listOf("/"), projectsOf(listOf(row("/"), row("//"))).map { it.folder })
    }
}
