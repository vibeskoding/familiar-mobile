package com.vibeskoding.familiar.host.session

import com.vibeskoding.familiar.core.model.SessionId
import com.vibeskoding.familiar.core.organise.ListGrouping
import com.vibeskoding.familiar.core.organise.ListSort
import com.vibeskoding.familiar.core.organise.ListView
import com.vibeskoding.familiar.core.organise.SessionGroup
import com.vibeskoding.familiar.core.organise.SessionMarks
import com.vibeskoding.familiar.core.result.getOrNull
import com.vibeskoding.familiar.core.session.SessionRef
import com.vibeskoding.familiar.host.fake.InMemoryPhoneState
import com.vibeskoding.familiar.host.time.WallClock
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class SessionMemoryTest {
    private val phone = InMemoryPhoneState()
    private val memory = SessionMemory(phone, WallClock { 7 })
    private val groups = GroupMemory(memory, phone, WallClock { 7 })
    private val here = SessionRef(1, checkNotNull(SessionId.parse("a").getOrNull()))
    private val there = here.copy(computerId = 2)

    private suspend fun marks() = memory.marks().first()

    @Test
    fun anArchivedSessionIsTheOneOfItsComputer() = runTest {
        memory.archive(listOf(here, there))
        memory.unarchive(listOf(there))
        assertEquals(SessionMarks(archived = setOf(here)), marks())
        assertEquals(SessionMarks(archived = setOf(here)), SessionMemory(phone, WallClock { 0 }).marks().first())
    }

    @Test
    fun groupsKeepTheirOrderAndTheirMembersWhenTheyAreRenamed() = runTest {
        val first = checkNotNull(groups.create(" -a:b \u202E🙂 "))
        val second = checkNotNull(groups.create("same"))
        memory.assign(listOf(here), first.id)
        groups.rename(first, "new")
        groups.rename(first, " \u200B")
        assertEquals("-a:b 🙂", first.name)
        assertEquals(listOf(SessionGroup(first.id, "new"), second), marks().groups)
        assertEquals("new", marks().groupOf(here)?.name)
        assertNull(groups.create("  "))
    }

    @Test
    fun aDeletedGroupLeavesItsSessionsAndComesBackWithThem() = runTest {
        val group = checkNotNull(groups.create("g"))
        val other = checkNotNull(groups.create("o"))
        memory.assign(listOf(here), group.id)
        memory.assign(listOf(there), other.id)
        val before = marks()
        val members = groups.delete(group)
        assertEquals(listOf(here), members)
        assertEquals(SessionMarks(groups = listOf(other), member = mapOf(there to other.id)), marks())
        groups.restore(group, members)
        assertEquals(before, marks())
        memory.assign(listOf(there), null)
        assertNull(marks().groupOf(there))
    }

    @Test
    fun aForgottenSessionHasNoMarks() = runTest {
        val group = checkNotNull(groups.create("g"))
        memory.archive(listOf(here))
        memory.assign(listOf(here), group.id)
        memory.forget(here)
        assertEquals(SessionMarks(groups = listOf(group)), marks())
    }

    @Test
    fun theViewIsKept() = runTest {
        assertEquals(ListView(), memory.view().first())
        val view = ListView(ListGrouping.Project, ListSort.NameDown, isBackgroundOnly = true)
        memory.show(view)
        assertEquals(view, memory.view().first())
        assertEquals(SessionMarks(), marks())
    }

    @Test
    fun entriesNobodyKnowsAreSkipped() = runTest {
        val unknown = mapOf(
            "archived:x:a" to "1",
            "archived:1:" to "1",
            "archived:1" to "1",
            "later:1:a" to "1",
            "sort" to "Newer",
            "grouping" to "",
            "background-only" to "yes",
        )
        phone.write("session-marks", unknown)
        assertEquals(SessionMarks(), marks())
        assertEquals(ListView(), memory.view().first())
    }
}
