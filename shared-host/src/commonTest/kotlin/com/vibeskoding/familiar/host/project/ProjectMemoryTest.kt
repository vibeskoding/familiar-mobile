package com.vibeskoding.familiar.host.project

import com.vibeskoding.familiar.core.project.ProjectRef
import com.vibeskoding.familiar.core.project.RememberedProjects
import com.vibeskoding.familiar.host.fake.InMemoryPhoneState
import com.vibeskoding.familiar.host.time.WallClock
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals

class ProjectMemoryTest {
    private var now = 0L
    private val phone = InMemoryPhoneState()
    private val memory = ProjectMemory(phone, WallClock { now })

    /** A folder may hold the character between the parts of a key. */
    private val odd = ProjectRef(1, """/w/a:b "é"""")

    @Test
    fun aChosenProjectIsTheCurrentOneOfItsComputer() = runTest {
        now = 5
        memory.choose(odd)
        now = 6
        memory.choose(ProjectRef(2, "/w/c/"))
        val expected = RememberedProjects(
            current = mapOf(1L to odd.folder, 2L to "/w/c"),
            picked = mapOf(odd to 5L, ProjectRef(2, "/w/c") to 6L),
            last = ProjectRef(2, "/w/c"),
        )
        assertEquals(expected, memory.remembered().first())
        assertEquals(expected, ProjectMemory(phone, WallClock { 0 }).remembered().first())
    }

    @Test
    fun aRemovedProjectIsForgottenUntilItIsChosenAgain() = runTest {
        memory.choose(odd)
        now = 9
        memory.remove(odd)
        val removed = memory.remembered().first()
        assertEquals(emptyMap(), removed.picked)
        assertEquals(mapOf(odd to 9L), removed.removed)
        memory.choose(odd)
        assertEquals(emptyMap(), memory.remembered().first().removed)
    }

    @Test
    fun aPinnedProjectAndItsShortNameAreKept() = runTest {
        memory.remove(odd)
        memory.pin(odd)
        val long = "é".repeat(200)
        memory.rename(odd, " $long\u202E ")
        assertEquals(RememberedProjects(pinned = setOf(odd), aliases = mapOf(odd to long)), memory.remembered().first())
        memory.unpin(odd)
        memory.rename(odd, " \u200B")
        assertEquals(RememberedProjects(), memory.remembered().first())
    }

    @Test
    fun entriesNobodyKnowsAreSkipped() = runTest {
        val unknown = mapOf("later:1:/x" to "1", "picked:x:/w" to "1", "picked:1:/w" to "soon", "last" to "7")
        phone.write("projects", unknown)
        assertEquals(RememberedProjects(), memory.remembered().first())
    }
}
