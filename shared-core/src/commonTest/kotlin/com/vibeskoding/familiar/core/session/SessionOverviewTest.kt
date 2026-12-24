package com.vibeskoding.familiar.core.session

import com.vibeskoding.familiar.core.model.SessionId
import com.vibeskoding.familiar.core.result.getOrNull
import kotlin.test.Test
import kotlin.test.assertEquals

class SessionOverviewTest {
    private fun entry(computer: Long, id: String, state: String, at: Long?, cwd: String = "/w") = SessionEntry(
        SessionRef(computer, checkNotNull(SessionId.parse(id).getOrNull())),
        "c$computer",
        SessionRow(sessionId = id, kind = SessionRow.KIND_BACKGROUND, state = state, lastActivity = at, cwd = cwd),
    )

    @Test
    fun allComputersShareOneListInSections() {
        val entries = listOf(
            entry(1, "new", "blocked", 20),
            entry(2, "old", "blocked", 10),
            entry(2, "none", "blocked", null),
            entry(1, "d1", "done", 1),
            entry(2, "d2", "done", 2),
        )
        val overview = overviewOf(entries).map { it.section to it.cards.map { card -> card.entry.ref.sessionId.value } }
        val expected = listOf(
            SessionSection.NeedsYou to listOf("old", "new", "none"),
            SessionSection.Recent to listOf("d2", "d1"),
        )
        assertEquals(expected, overview)
        assertEquals(emptyList(), overviewOf(emptyList()))
    }

    @Test
    fun thePlaceIsAgainstTheProjectOfTheSessionsOwnComputer() {
        val entries = listOf(entry(1, "a", "done", 2), entry(2, "b", "done", 1))
        val icons = overviewOf(entries, mapOf(1L to "/w")).single().cards.map { it.icon.place }
        assertEquals(listOf(SessionPlace.Project, SessionPlace.Outside), icons)
    }
}
