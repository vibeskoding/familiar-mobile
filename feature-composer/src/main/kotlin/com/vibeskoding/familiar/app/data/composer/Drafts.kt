package com.vibeskoding.familiar.app.data.composer

import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.foundation.text.input.placeCursorAtEnd
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.snapshots.Snapshot
import com.vibeskoding.familiar.core.result.getOrNull
import com.vibeskoding.familiar.core.session.SessionRef
import com.vibeskoding.familiar.host.data.PhoneState
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * The unsent text of every session. One [TextFieldState] for each session is the only copy: the message box edits it,
 * another feature appends to it, and it is stored a moment after the last change. Used on the [main] dispatcher only.
 */
internal class Drafts(
    private val phone: PhoneState,
    private val scope: CoroutineScope,
    private val main: CoroutineDispatcher,
) {
    private val fields = mutableMapOf<SessionRef, TextFieldState>()

    /** The message box of [session], with the text it had. */
    suspend fun of(session: SessionRef): TextFieldState = withContext(main) {
        fields[session] ?: stored(session).let { text ->
            // Another caller may have built it while the text was read.
            fields.getOrPut(session) { TextFieldState(text).also { keep(session, it) } }
        }
    }

    /** Puts [text] after what is in the box of [session], on its own line, for the person to edit and send. */
    suspend fun append(session: SessionRef, text: String) {
        val field = of(session)
        withContext(main) {
            field.edit {
                if (length > 0 && charAt(length - 1) != '\n') append("\n")
                append(text)
                placeCursorAtEnd()
            }
            // Without a screen nobody announces the change, and it would not be stored.
            Snapshot.sendApplyNotifications()
        }
    }

    private suspend fun stored(session: SessionRef): String {
        val all = phone.entries(NAMESPACE).first()
        return all.getOrNull()?.get(keyOf(session)).orEmpty()
    }

    @OptIn(FlowPreview::class)
    private fun keep(session: SessionRef, field: TextFieldState) {
        scope.launch {
            snapshotFlow { field.text }
                .distinctUntilChanged { a, b -> a.contentEquals(b) }
                .debounce(STORE_AFTER_MILLIS)
                .collect { text -> phone.write(NAMESPACE, mapOf(keyOf(session) to text.toString().ifEmpty { null })) }
        }
    }

    private fun keyOf(session: SessionRef) = "${session.computerId}/${session.sessionId}"

    private companion object {
        /** Read by the updater too, which waits while a draft is unsent (US-075.2). */
        const val NAMESPACE = "composer.drafts"
        const val STORE_AFTER_MILLIS = 300L
    }
}
