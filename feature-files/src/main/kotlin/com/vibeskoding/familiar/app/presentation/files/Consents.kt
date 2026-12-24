package com.vibeskoding.familiar.app.presentation.files

import com.vibeskoding.familiar.core.files.below

/**
 * The real paths outside one project that the person agreed to open, for as long as the app runs. What is below an
 * agreed folder needs no second question; a link that now leads elsewhere does.
 */
class Consents {
    private val targets = mutableSetOf<String>()

    fun agree(target: String) {
        targets += target
    }

    fun covers(target: String): Boolean = targets.any { target.below(it) != null }
}
