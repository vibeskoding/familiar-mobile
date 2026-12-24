package com.vibeskoding.familiar.app.shell

import com.vibeskoding.familiar.app.feature.Destination
import com.vibeskoding.familiar.core.layout.OpenPanes
import com.vibeskoding.familiar.core.layout.SupportKind
import com.vibeskoding.familiar.core.model.SessionId
import com.vibeskoding.familiar.core.report.ProblemCode
import com.vibeskoding.familiar.core.result.getOrNull
import com.vibeskoding.familiar.core.session.SessionRef
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull

class PlaceStackTest {
    private val session = SessionRef(1L, id("s-1"))
    private val other = SessionRef(1L, id("s-2"))
    private val chat = Destination.Chat(session)
    private val files = Destination.Files(session)
    private val terminal = Destination.Terminal(session)
    private val start = PlaceStack()

    private fun id(text: String) = assertNotNull(SessionId.parse(text).getOrNull())

    private fun places(stack: PlaceStack) = stack.entries.map { it.place }

    @Test
    fun theListIsNeverRemovedAndTheSamePlaceIsNotOpenedTwice() {
        val stack = start.open(Destination.Settings).open(Destination.Settings)
        assertEquals(listOf(Destination.Sessions, Destination.Settings), places(stack))
        assertEquals(start.entries, stack.back().back().entries)
        assertEquals(OpenPanes.ListOnly, stack.back().open)
    }

    @Test
    fun aToolOfTheOpenChatIsASupportPaneAndAnyOtherPlaceIsNot() {
        val withFiles = start.open(chat).open(files).open(Destination.FileView(session, "/a", 3))
        assertEquals(OpenPanes.Main(SupportKind.Files), withFiles.open)
        assertEquals(chat, withFiles.main?.place)
        assertEquals(OpenPanes.Main(SupportKind.Terminal), start.open(chat).open(terminal).open)
        assertEquals(OpenPanes.Main(), start.open(files).open)
        assertEquals(files, start.open(files).main?.place)
        assertEquals(OpenPanes.Main(), start.open(chat).open(Destination.Terminal(other)).open)
        assertEquals(OpenPanes.Main(), start.open(chat).open(Destination.Settings).open)
        assertNull(start.open(chat).support)
    }

    @Test
    fun aToolButtonOpensClosesAndReplacesItsTool() {
        val opened = start.open(chat).openTool(files)
        assertEquals(listOf(Destination.Sessions, chat, files), places(opened))
        val deeper = opened.open(Destination.FileView(session, "/a"))
        assertEquals(listOf(Destination.Sessions, chat), places(deeper.openTool(files)))
        assertEquals(listOf(Destination.Sessions, chat, terminal), places(deeper.openTool(terminal)))
        assertEquals(listOf(Destination.Sessions, terminal), places(start.openTool(terminal)))
        val file = Destination.FileView(session, "/a")
        assertEquals(listOf(Destination.Sessions, chat, file), places(opened.openTool(file)))
        assertEquals(opened.openTool(file), opened.openTool(file).openTool(file))
    }

    @Test
    fun aSessionThatBecomesAnotherTakesItsPlacesAlong() {
        val opened = start.open(chat).open(files).open(Destination.FileView(session, "/a"))

        val moved = opened.sessionBecame(session, other)

        val expected = listOf(
            Destination.Sessions,
            Destination.Chat(other),
            Destination.Files(other),
            Destination.FileView(other, "/a"),
        )
        assertEquals(expected, places(moved))
        assertEquals(OpenPanes.Main(SupportKind.Files), moved.open)
        assertNotEquals(opened.current.id, moved.current.id)
        assertEquals(moved.entries, moved.sessionBecame(session, other).entries)
        assertEquals(opened.entries, opened.sessionBecame(session, session).entries)
    }

    @Test
    fun twoPlacesOfOneSessionBecomeOneAndTheOpenOneStays() {
        val next = Destination.Chat(other)
        val newOnTop = start.open(chat).open(terminal).open(Destination.Settings).open(next)

        val fromBelow = newOnTop.sessionBecame(session, other)

        assertEquals(listOf(Destination.Sessions, Destination.Settings, next), places(fromBelow))
        assertEquals(newOnTop.current, fromBelow.current)

        val oldOnTop = start.open(next).open(Destination.Terminal(other)).open(chat).open(terminal)

        val fromAbove = oldOnTop.sessionBecame(session, other)

        assertEquals(listOf(Destination.Sessions, next, Destination.Terminal(other)), places(fromAbove))
        assertEquals(OpenPanes.Main(SupportKind.Terminal), fromAbove.open)
    }

    @Test
    fun aChatThatIsOpenBelowComesBackInsteadOfOpeningTwice() {
        val opened = start.open(chat)
        assertEquals(opened.current, opened.open(terminal).open(chat).current)
        assertEquals(opened.entries, opened.open(files).open(Destination.FileView(session, "/a")).open(chat).entries)
        assertEquals(listOf(Destination.Sessions, terminal, chat), places(start.open(terminal).open(chat)))
        val twoChats = listOf(Destination.Sessions, chat, Destination.Chat(other))
        assertEquals(twoChats, places(opened.open(Destination.Chat(other))))
    }

    @Test
    fun choosingFromTheListClosesWhatWasOpenAndKeepsAnOpenChat() {
        val stack = start.open(chat).openTool(files)
        val next = stack.openFromHome(Destination.Chat(other))
        assertEquals(listOf(Destination.Sessions, Destination.Chat(other)), places(next))
        assertEquals(stack.main, stack.openFromHome(chat).main)
        assertEquals(listOf(Destination.Sessions, chat), places(stack.openFromHome(chat)))
    }

    @Test
    fun aLinkPutsItsPlacesAboveTheListAndClosesWhatWasOpen() {
        val card = Destination.Decision("d")
        val linked = start.open(Destination.Settings).openAll(listOf(chat, card))
        assertEquals(listOf(Destination.Sessions, chat, card), places(linked))
        assertEquals(chat, linked.back().current.place)
        val opened = start.open(chat)
        assertEquals(opened.current, opened.open(files).openAll(listOf(chat)).current, "the open chat stays as it is")
        assertEquals(opened, opened.openAll(emptyList()))
    }

    @Test
    fun everyVisitHasAnIdOfItsOwn() {
        val first = start.open(chat)
        assertNotEquals(first.current.id, first.back().open(chat).current.id)
    }

    @Test
    fun everyPlaceSurvivesTheSavedState() {
        val all = listOf(
            Destination.Sessions, Destination.Search, Destination.NewSession, chat, Destination.Agents(session),
            terminal,
            Destination.AgentTerminal(3),
            files, Destination.Files(session, "/پ 🚀"), Destination.FileView(session, ""),
            Destination.FileView(session, "/a", 7), Destination.Changes(session), Destination.Decision("d"),
            Destination.ApprovalHistory, Destination.Computers, Destination.AddComputer, Destination.ComputerDetails(9),
            Destination.ComputerCards(9), Destination.Project(9, "/پ 🚀/a b"), Destination.Project(9, ""),
            Destination.FolderTerminal(9, "/پ 🚀/a b"), Destination.Settings, Destination.About,
            Destination.Report(), Destination.Report(ProblemCode.SendFailed),
        )
        assertEquals(all, all.map { PlaceCodec.decode(PlaceCodec.encode(it)) })
    }

    @Test
    fun aRestoredStackKeepsItsIdsAndStartsWithTheList() {
        val stack = start.open(chat).back().open(chat).open(files)
        assertEquals(stack, PlaceStack.of(stack.entries))
        assertEquals(stack, PlaceStack.of(stack.entries.drop(1)))
        assertEquals(start, PlaceStack.of(emptyList()))
    }

    @Test
    fun aSavedPlaceThatCannotBeReadIsDropped() {
        val broken = listOf(
            emptyList(),
            listOf(null),
            listOf("later"),
            listOf("chat"),
            listOf("chat", "x", "s"),
            listOf("chat", "1", ""),
            listOf("file", "1", "s"),
            listOf("computer", "x"),
            listOf("computer-cards"),
            listOf("folder-terminal", "1"),
            listOf("project", "1"),
            listOf("project", "x", "/a"),
            listOf("decision"),
            listOf("report", "no.such.problem"),
        )
        assertEquals(emptyList(), broken.mapNotNull(PlaceCodec::decode))
    }
}
