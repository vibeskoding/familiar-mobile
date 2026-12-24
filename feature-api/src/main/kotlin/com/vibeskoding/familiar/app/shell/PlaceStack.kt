package com.vibeskoding.familiar.app.shell

import com.vibeskoding.familiar.app.feature.Destination
import com.vibeskoding.familiar.core.layout.OpenPanes
import com.vibeskoding.familiar.core.layout.SupportKind
import com.vibeskoding.familiar.core.session.SessionRef

/** One visit of a [place]. The [id] names its state (view models, scroll, text) for as long as it is in the stack. */
internal data class Entry(val id: Long, val place: Destination)

/**
 * The places the person went through, newest last; the session list is the first and is never removed. Immutable: every
 * move gives a new stack. The last two entries decide what the panes show, so one stack serves every window width.
 */
internal data class PlaceStack(
    val entries: List<Entry> = listOf(Entry(0, Destination.Sessions)),
    private val nextId: Long = 1,
) {
    val home: Entry get() = entries.first()

    val current: Entry get() = entries.last()

    val canGoBack: Boolean get() = entries.size > 1

    /** The support pane: a tool of the session whose chat is below it in the stack. */
    val support: Entry? get() = current.takeIf { kindOf(it.place) != null && chatBelow() != null }

    /** The main pane; null while only the list is open. */
    val main: Entry? get() = if (support != null) chatBelow() else current.takeIf { canGoBack }

    val open: OpenPanes
        get() = if (main == null) OpenPanes.ListOnly else OpenPanes.Main(support?.let { kindOf(it.place) })

    /**
     * Goes to [place]; staying where one is adds nothing. A chat that is open below comes back as it was left, and what
     * lay above it is closed, so one conversation is never open twice.
     */
    fun open(place: Destination): PlaceStack {
        val below = if (place is Destination.Chat) entries.indexOfLast { it.place == place } else entries.lastIndex
        return if (below >= 0 && entries[below].place == place) {
            copy(entries = entries.take(below + 1))
        } else {
            copy(entries = entries + Entry(nextId, place), nextId = nextId + 1)
        }
    }

    /** Goes to [place] from the list: what was open before is closed, so Back leads to the list. */
    fun openFromHome(place: Destination): PlaceStack {
        val kept = main?.takeIf { it.place == place }
        return copy(entries = listOfNotNull(home, kept)).open(place)
    }

    /** Goes to [places], one above the other on the list, so Back leads through them to the list (US-054.7). */
    fun openAll(places: List<Destination>): PlaceStack =
        places.drop(1).fold(places.firstOrNull()?.let(::openFromHome) ?: this, PlaceStack::open)

    /**
     * Opens a tool of the chat in the support pane, in place of the tool that is there. Opening the tool that is there
     * closes it, also when a file was opened from it, so one button of the chat's bar does both.
     */
    fun openTool(place: Destination): PlaceStack {
        val chat = chatBelow() ?: return open(place)
        val at = entries.indexOf(chat) + 1
        val closed = copy(entries = entries.take(at))
        return when {
            place is Destination.FileView && place == current.place -> this
            place !is Destination.FileView && place == entries.getOrNull(at)?.place -> closed
            else -> closed.open(place)
        }
    }

    /**
     * The places of the session [former] become places of [next]. Where [next] already had a chat, the two are one: the
     * one that is higher, the open one, stays and the other leaves with its tools. A place that moves gets a new id, so
     * what it holds in memory starts again for the new session. O(depth).
     */
    fun sessionBecame(former: SessionRef, next: SessionRef): PlaceStack {
        if (former == next) return this
        var id = nextId
        val moved = entries.map { entry ->
            val place = entry.place
            if (place is Destination.InSession && place.session == former) Entry(id++, place.of(next)) else entry
        }
        val chat = Destination.Chat(next)
        val kept = moved.indexOfLast { it.place == chat }
        var isDropped = false
        val single = moved.filterIndexed { index, entry ->
            when {
                entry.place == chat -> isDropped = index != kept
                kindOf(entry.place) == null -> isDropped = false
            }
            !isDropped
        }
        return copy(entries = single, nextId = id)
    }

    fun back(): PlaceStack = if (canGoBack) copy(entries = entries.dropLast(1)) else this

    /** The chat that the newest entries belong to: only tools of the same session lie above it. O(depth). */
    private fun chatBelow(): Entry? {
        val session = (current.place as? Destination.InSession)?.session ?: return null
        val below = entries.lastOrNull { kindOf(it.place) == null }
        return below?.takeIf { it.place == Destination.Chat(session) }
    }

    /** This place for another [session]. */
    private fun Destination.InSession.of(session: SessionRef): Destination = when (this) {
        is Destination.Chat -> copy(session = session)
        is Destination.Agents -> copy(session = session)
        is Destination.Terminal -> copy(session = session)
        is Destination.Files -> copy(session = session)
        is Destination.FileView -> copy(session = session)
        is Destination.Changes -> copy(session = session)
    }

    companion object {
        /** Which support pane shows [place], or null when it is a screen of its own. */
        fun kindOf(place: Destination): SupportKind? = when (place) {
            is Destination.Terminal -> SupportKind.Terminal

            is Destination.Files, is Destination.FileView, is Destination.Changes -> SupportKind.Files

            is Destination.Chat, is Destination.Agents, is Destination.Decision, is Destination.ComputerDetails,
            is Destination.AgentTerminal, is Destination.ComputerCards, is Destination.Project,
            is Destination.FolderTerminal, is Destination.Report,
            Destination.Sessions, Destination.Search, Destination.NewSession, Destination.ApprovalHistory,
            Destination.Computers, Destination.AddComputer, Destination.Settings, Destination.About,
            -> null
        }

        /** The stack of [entries] from a saved state; it always starts with the list. */
        fun of(entries: List<Entry>): PlaceStack {
            val opened = entries.filter { it.place != Destination.Sessions }.distinctBy { it.id }
            return PlaceStack(PlaceStack().entries + opened, nextId = (opened.maxOfOrNull { it.id } ?: 0) + 1)
        }
    }
}
