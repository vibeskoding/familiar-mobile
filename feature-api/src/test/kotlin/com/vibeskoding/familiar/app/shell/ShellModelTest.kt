package com.vibeskoding.familiar.app.shell

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import com.vibeskoding.familiar.app.feature.Destination
import com.vibeskoding.familiar.core.layout.SidebarMode
import kotlin.test.Test
import kotlin.test.assertEquals

class ShellModelTest {
    private val saved = SavedStateHandle()
    private val model = ShellModel(saved)
    private val released = mutableListOf<String>()

    /** Opens [place], shows it and gives it a view model. */
    private fun visit(place: Destination): Entry {
        model.move { it.open(place) }
        val entry = model.stack.current
        model.shown(entry)
        model.storeOf(entry).put(
            "held",
            object : ViewModel() {
                override fun onCleared() {
                    released += place.toString()
                }
            },
        )
        return entry
    }

    @Test
    fun aPlaceIsReleasedOnceItLeftTheStackAndTheScreen() {
        val computers = visit(Destination.Computers)
        val settings = visit(Destination.Settings)
        model.hidden(computers)
        assertEquals(emptyList(), released, "still in the stack")
        model.move { it.back() }
        assertEquals(emptyList(), released, "still drawn")
        model.hidden(settings)
        assertEquals(listOf(settings.place.toString()), released)
        model.move { it.back() }
        assertEquals(2, released.size, "a hidden place is released at once")
    }

    @Test
    fun aNewProcessStartsWhereTheOldOneEnded() {
        visit(Destination.Computers)
        visit(Destination.ComputerDetails(4))
        model.toggleSidebar()
        val next = ShellModel(SavedStateHandle(saved.keys().associateWith { saved.get<Any>(it) }))
        assertEquals(model.stack, next.stack)
        assertEquals(SidebarMode.Rail, next.sidebar)
    }

    @Test
    fun aLinkOpensItsPlacesAndAnEmptyOneChangesNothing() {
        visit(Destination.Settings)
        model.openLink(emptyList())
        assertEquals(Destination.Settings, model.stack.current.place)
        model.openLink(listOf(Destination.Computers, Destination.ComputerCards(4)))
        val expected = listOf(Destination.Sessions, Destination.Computers, Destination.ComputerCards(4))
        assertEquals(expected, model.stack.entries.map { it.place })
    }

    @Test
    fun aFirstStartShowsTheList() {
        assertEquals(PlaceStack(), model.stack)
        assertEquals(SidebarMode.Open, model.sidebar)
    }
}
