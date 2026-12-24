package com.vibeskoding.familiar.app.shell

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelStore
import com.vibeskoding.familiar.app.feature.Destination
import com.vibeskoding.familiar.app.feature.Shortcuts
import com.vibeskoding.familiar.core.layout.SidebarMode

/**
 * Where the person is, kept across a rotation, a fold and the end of the process. It also owns one [ViewModelStore] per
 * entry of the stack: what a place holds in memory is released when the person leaves it for good, not when the app
 * ends.
 */
class ShellModel(private val saved: SavedStateHandle) : ViewModel() {
    /** The activity asks them too, because a key reaches no pane while nothing has the focus. */
    val shortcuts: Shortcuts = Shortcuts()

    private val stores = mutableMapOf<Long, ViewModelStore>()
    private val shown = mutableSetOf<Long>()

    internal var stack: PlaceStack by mutableStateOf(restored())
        private set

    /** The open places, the list first and the newest last. */
    val places: List<Destination> get() = stack.entries.map { it.place }

    internal var sidebar: SidebarMode by mutableStateOf(
        if (saved.get<Boolean>(RAIL) == true) SidebarMode.Rail else SidebarMode.Open,
    )
        private set

    internal fun move(change: (PlaceStack) -> PlaceStack) {
        stack = change(stack)
        saved[PLACES] = ArrayList(stack.entries.map(::texts))
        stores.keys.filter { it !in shown }.forEach(::releaseIfGone)
    }

    /** Goes where a notification leads; what was open before is closed. No places change nothing. */
    fun openLink(places: List<Destination>) {
        if (places.isNotEmpty()) move { it.openAll(places) }
    }

    /** Esc, when nothing else used it, closes the support pane (US-126.1); false when there is none. */
    fun closeTool(): Boolean {
        val chat = stack.main?.takeIf { stack.support != null }
        chat?.let { below -> move { it.open(below.place) } }
        return chat != null
    }

    internal fun toggleSidebar() {
        sidebar = if (sidebar == SidebarMode.Open) SidebarMode.Rail else SidebarMode.Open
        saved[RAIL] = sidebar == SidebarMode.Rail
    }

    internal fun storeOf(entry: Entry): ViewModelStore = stores.getOrPut(entry.id, ::ViewModelStore)

    internal fun shown(entry: Entry) {
        shown += entry.id
    }

    /** The entry left the screen. A place that is still in the stack keeps its state for the way back. */
    internal fun hidden(entry: Entry) {
        shown -= entry.id
        releaseIfGone(entry.id)
    }

    override fun onCleared() {
        stores.values.forEach(ViewModelStore::clear)
        stores.clear()
    }

    private fun releaseIfGone(id: Long) {
        if (stack.entries.none { it.id == id }) stores.remove(id)?.clear()
    }

    private fun texts(entry: Entry) = ArrayList(listOf(entry.id.toString()) + PlaceCodec.encode(entry.place))

    private fun restored(): PlaceStack {
        val places = saved.get<ArrayList<ArrayList<String?>>>(PLACES).orEmpty()
        return PlaceStack.of(
            places.mapNotNull { texts ->
                val id = texts.firstOrNull()?.toLongOrNull()
                val place = PlaceCodec.decode(texts.drop(1))
                if (id == null || place == null) null else Entry(id, place)
            },
        )
    }

    private companion object {
        const val PLACES = "places"
        const val RAIL = "sidebar.rail"
    }
}
