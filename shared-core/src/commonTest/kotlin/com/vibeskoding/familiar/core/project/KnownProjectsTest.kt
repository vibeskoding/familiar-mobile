package com.vibeskoding.familiar.core.project

import com.vibeskoding.familiar.core.session.SessionRow
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class KnownProjectsTest {
    @Test
    fun pinnedProjectsComeFirstUnderTheirShortNames() {
        val (seen, empty) = ProjectRef(1, "/w/seen") to ProjectRef(1, "/w/empty")
        val rows = mapOf(1L to listOf(SessionRow(cwd = "/w/new", lastActivity = 9), SessionRow(cwd = seen.folder)))
        val remembered = RememberedProjects(
            pinned = setOf(seen, empty, ProjectRef(2, "/gone")),
            aliases = mapOf(seen to "Mine"),
        )
        val known = knownProjects(rows, remembered)
        assertEquals(listOf("empty", "Mine", "new"), known.map { it.name }.sortedBy { it != "empty" })
        assertEquals(listOf(true, true, false), known.map { it.isPinned })
    }

    private val rows = mapOf(
        1L to listOf(SessionRow(cwd = "/w/a", lastActivity = 10), SessionRow(cwd = "/w/b", lastActivity = 20)),
        2L to listOf(SessionRow(cwd = "/w/a", lastActivity = 30)),
    )

    private fun folders(remembered: RememberedProjects) =
        knownProjects(rows, remembered).map { "${it.ref.computerId}${it.ref.folder}" }

    @Test
    fun pickedProjectsComeBeforeTheOnesWithSessions() {
        val picked = mapOf(ProjectRef(1, "/w/a") to 5L, ProjectRef(1, "/w/new") to 9L, ProjectRef(3, "/gone") to 99L)
        assertEquals(listOf("1/w/new", "1/w/a", "2/w/a", "1/w/b"), folders(RememberedProjects(picked = picked)))
        assertEquals(listOf("2/w/a", "1/w/b", "1/w/a"), folders(RememberedProjects()))
    }

    @Test
    fun theCurrentProjectIsMarkedOnItsOwnComputerOnly() {
        val known = knownProjects(rows, RememberedProjects(current = mapOf(1L to "/w/a")))
        assertEquals(listOf(ProjectRef(1, "/w/a")), known.filter { it.isCurrent }.map { it.ref })
    }

    @Test
    fun aRemovedProjectComesBackOnlyWithANewerSession() {
        fun removedAt(time: Long) = RememberedProjects(removed = mapOf(ProjectRef(1, "/w/b") to time))
        assertEquals(listOf("2/w/a", "1/w/a"), folders(removedAt(20)))
        assertEquals(listOf("2/w/a", "1/w/b", "1/w/a"), folders(removedAt(19)))
    }

    @Test
    fun aNewSessionStartsInTheLastProjectOrTheNewestOne() {
        val known = knownProjects(rows, RememberedProjects())
        assertEquals(ProjectRef(1, "/w/a"), projectToStartIn(known, ProjectRef(1, "/w/a")))
        assertEquals(ProjectRef(2, "/w/a"), projectToStartIn(known, ProjectRef(9, "/w/a")))
        assertEquals(ProjectRef(2, "/w/a"), projectToStartIn(known, last = null))
        assertNull(projectToStartIn(emptyList(), ProjectRef(1, "/w/a")))
    }
}
