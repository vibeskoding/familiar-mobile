package com.vibeskoding.familiar.core.organise

import com.vibeskoding.familiar.core.model.SessionId
import com.vibeskoding.familiar.core.project.ProjectRef
import com.vibeskoding.familiar.core.result.getOrNull
import com.vibeskoding.familiar.core.session.ArchiveMark
import com.vibeskoding.familiar.core.session.SessionEntry
import com.vibeskoding.familiar.core.session.SessionPlace
import com.vibeskoding.familiar.core.session.SessionRef
import com.vibeskoding.familiar.core.session.SessionRow
import com.vibeskoding.familiar.core.session.SessionSection
import com.vibeskoding.familiar.core.session.SessionStatus
import kotlin.test.Test
import kotlin.test.assertEquals

class SessionOverviewTest {
    private fun entry(computer: Long, id: String, state: String, at: Long?, cwd: String = "/w") = SessionEntry(
        SessionRef(computer, checkNotNull(SessionId.parse(id).getOrNull())),
        "c$computer",
        SessionRow(
            sessionId = id,
            kind = SessionRow.KIND_BACKGROUND,
            state = state,
            lastActivity = at,
            cwd = cwd,
            name = id,
        ),
    )

    private val wait = entry(1, "wait", "blocked", 5)
    private val work = entry(1, "work", "working", 4, "/w/b")
    private val done = entry(1, "Done", "done", 3, "/w/b/")
    private val stop = entry(2, "stop", "stopped", 2)
    private val old = entry(2, "zeta", "done", 1)
    private val all = listOf(old, stop, done, work, wait)

    private fun ids(parts: List<OverviewSection>): Map<ListHeading, List<String>> =
        parts.associate { part -> part.heading to part.cards.map { it.entry.ref.sessionId.value } }

    private fun state(section: SessionSection) = ListHeading.State(section)

    @Test
    fun allComputersShareOneListInSections() {
        val entries = listOf(
            entry(1, "new", "blocked", 20),
            entry(2, "old", "blocked", 10),
            entry(2, "none", "blocked", null),
            entry(1, "d1", "done", 1),
            entry(2, "d2", "done", 2),
        )
        val expected = mapOf<ListHeading, List<String>>(
            state(SessionSection.NeedsYou) to listOf("old", "new", "none"),
            state(SessionSection.Recent) to listOf("d2", "d1"),
        )
        assertEquals(expected.toList(), ids(overviewOf(entries)).toList())
        assertEquals(emptyList(), overviewOf(emptyList()))
    }

    @Test
    fun thePlaceIsAgainstTheProjectOfTheSessionsOwnComputer() {
        val entries = listOf(entry(1, "a", "done", 2), entry(2, "b", "done", 1))
        val icons = overviewOf(entries, mapOf(1L to "/w")).single().cards.map { it.icon.place }
        assertEquals(listOf(SessionPlace.Project, SessionPlace.Outside), icons)
    }

    @Test
    fun anArchivedSessionIsLastUnlessItNeedsThePerson() {
        val marks = SessionMarks(archived = setOf(wait.ref, work.ref, stop.ref))
        ListGrouping.entries.forEach { grouping ->
            val parts = overviewOf(all, marks = marks, filter = ListFilter(ListView(grouping)))
            assertEquals(ListHeading.Archived, parts.last().heading)
            assertEquals(listOf("work", "stop"), ids(parts).getValue(ListHeading.Archived))
            val waiting = parts.flatMap { it.cards }.single { it.entry == wait }
            assertEquals(ArchiveMark.Archived to SessionStatus.Archived, waiting.mark to waiting.icon.status)
        }
    }

    @Test
    fun projectsFollowTheGroupsAndTheCurrentOneIsFirst() {
        val group = SessionGroup("g", "Release")
        val empty = SessionGroup("e", "Empty")
        val marks = SessionMarks(groups = listOf(empty, group), member = mapOf(stop.ref to "g", old.ref to "gone"))
        val filter = ListFilter(ListView(ListGrouping.Project))
        val expected = listOf<Pair<ListHeading, List<String>>>(
            ListHeading.Group(group) to listOf("stop"),
            ListHeading.Project(ProjectRef(1, "/w/b"), isCurrent = true) to listOf("work", "Done"),
            ListHeading.Project(ProjectRef(1, "/w"), isCurrent = false) to listOf("wait"),
            ListHeading.Project(ProjectRef(2, "/w"), isCurrent = false) to listOf("zeta"),
        )
        assertEquals(expected, ids(overviewOf(all, mapOf(1L to "/w/b/"), marks, filter)).toList())
    }

    @Test
    fun everySortOrdersEachPartButNeedsYou() {
        val waits = listOf(entry(1, "b", "blocked", 9), entry(1, "a", "blocked", 8))
        val unnamed = entry(1, "x", "done", 0).let { it.copy(row = it.row.copy(name = null)) }
        val expected = mapOf(
            ListSort.NameUp to listOf("Done", "stop", "zeta", "x"),
            ListSort.NameDown to listOf("zeta", "stop", "Done", "x"),
            ListSort.NewestFirst to listOf("Done", "stop", "zeta", "x"),
            ListSort.OldestFirst to listOf("x", "zeta", "stop", "Done"),
            ListSort.NeedsYouFirst to listOf("Done", "stop", "zeta", "x"),
            ListSort.NeedsYouLast to listOf("stop", "Done", "zeta", "x"),
        )
        assertEquals(ListSort.entries.toSet(), expected.keys)
        val entries = waits + listOf(unnamed, old, stop, done)
        expected.forEach { (sort, order) ->
            val parts = ids(overviewOf(entries, filter = ListFilter(ListView(sort = sort))))
            assertEquals(listOf("a", "b"), parts[state(SessionSection.NeedsYou)], "$sort")
            assertEquals(order, parts[state(SessionSection.Recent)], "$sort")
        }
    }

    @Test
    fun insideAProjectTheStateComesBeforeTheAge() {
        val same = listOf(entry(1, "done", "done", 9), entry(1, "work", "working", 1), entry(1, "wait", "blocked", 0))
        val filter = ListFilter(ListView(ListGrouping.Project))
        assertEquals(listOf(listOf("wait", "work", "done")), ids(overviewOf(same, filter = filter)).values.toList())
    }

    @Test
    fun aProjectShowsItsFoldersAndNothingBesideIt() {
        val held = entry(1, "held", "done", 9).let { it.copy(row = it.row.copy(inPanel = true)) }
        val archived = entry(1, "archived", "done", 9)
        val entries = listOf(
            entry(1, "deep", "done", 1, "/w/src/api"),
            entry(1, "root", "done", 1, "/w/"),
            entry(1, "besides", "done", 1, "/web"),
            entry(2, "other", "done", 1),
            held,
            archived,
        )
        val marks = SessionMarks(archived = setOf(archived.ref))
        val expected = listOf<Pair<ListHeading, List<String>>>(
            ListHeading.OpenOnComputer to listOf("held"),
            ListHeading.Folder("") to listOf("root"),
            ListHeading.Folder("src/api") to listOf("deep"),
            ListHeading.Archived to listOf("archived"),
        )
        assertEquals(expected, ids(projectOverviewOf(entries, ProjectRef(1, "/w"), marks)).toList())
        val everything = ids(projectOverviewOf(entries, ProjectRef(1, "/")))
        assertEquals(listOf("web"), everything.keys.filterIsInstance<ListHeading.Folder>().map { it.path }.takeLast(1))
        assertEquals(emptyList(), projectOverviewOf(entries, ProjectRef(3, "/w")))
    }

    @Test
    fun filtersNarrowTheListTogether() {
        val saved = entry(1, "saved", "done", 9).let { it.copy(row = it.row.copy(kind = null, name = "Work, saved")) }
        val search = SessionSearch("WORK") { it }
        fun found(filter: ListFilter) = overviewOf(all + saved, filter = filter).flatMap { it.cards }
            .map { it.entry.ref.sessionId.value }.toSet()
        assertEquals(setOf("work", "saved"), found(ListFilter(search = search)))
        assertEquals(setOf("work"), found(ListFilter(ListView(isBackgroundOnly = true), search)))
        assertEquals(setOf("stop", "zeta"), found(ListFilter(computerId = 2)))
        assertEquals(emptySet(), found(ListFilter(search = search, computerId = 2)))
    }
}
