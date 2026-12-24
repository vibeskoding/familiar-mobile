package com.vibeskoding.familiar.app.data.chat

import com.vibeskoding.familiar.core.session.SessionRef
import com.vibeskoding.familiar.core.settings.Settings
import com.vibeskoding.familiar.host.data.SettingsStore
import com.vibeskoding.familiar.host.terminal.SessionTerminal
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf

/**
 * The lines of the reply of [session] that is being written, while the person wants to see them (US-222). Switched off,
 * the terminal is not asked for them at all.
 */
@OptIn(ExperimentalCoroutinesApi::class)
internal fun liveReplies(
    settings: SettingsStore,
    terminal: SessionTerminal,
    session: SessionRef,
): Flow<List<String>> = settings.observe(Settings.showLiveReply).flatMapLatest { isWanted ->
    if (isWanted) terminal.liveReply(session) else flowOf(emptyList())
}
