package com.vibeskoding.familiar.app.presentation.composer

import com.vibeskoding.familiar.core.compose.SessionHolder
import com.vibeskoding.familiar.core.compose.holderOf
import com.vibeskoding.familiar.core.render.visibleText
import com.vibeskoding.familiar.core.session.SessionEntry

/** Why the session is read-only: its [holder], the [computer] to go to, and the [title] to look for there. */
internal data class SessionHold(val holder: SessionHolder, val computer: String, val title: String?)

/** The hold on the session of [entry], or null when the phone may write to it. */
internal fun holdOf(entry: SessionEntry): SessionHold? = holderOf(entry.row)?.let { holder ->
    val title = listOf(entry.row.name, entry.row.title).firstOrNull { !it.isNullOrBlank() }
    SessionHold(holder, visibleText(entry.computerLabel).text, title?.let { visibleText(it).text })
}
