package com.vibeskoding.familiar.app

import androidx.compose.runtime.mutableStateListOf
import com.vibeskoding.familiar.app.feature.Destination
import com.vibeskoding.familiar.app.feature.Navigator

/** The places the person went through, newest last; home is never removed. */
internal class BackStack(home: Destination) : Navigator {
    private val places = mutableStateListOf(home)

    val current: Destination get() = places.last()

    val canGoBack: Boolean get() = places.size > 1

    override fun open(destination: Destination) {
        if (current != destination) places += destination
    }

    override fun back() {
        if (canGoBack) places.removeAt(places.lastIndex)
    }
}
