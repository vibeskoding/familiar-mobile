package com.vibeskoding.familiar.host.notify

import com.vibeskoding.familiar.core.model.SessionId
import com.vibeskoding.familiar.core.notify.ToldWait
import com.vibeskoding.familiar.core.result.getOrNull
import com.vibeskoding.familiar.core.session.SessionRef
import com.vibeskoding.familiar.host.data.PhoneState
import kotlinx.coroutines.flow.first

private const val NAMESPACE = "computers.waits"
private const val KEY_SEPARATOR = "/"
private const val OPEN = "+"
private const val ENDED = "-"

/**
 * Remembers on the phone which waits the person was told about (US-054.10), one entry for each session: whether the
 * wait lasts, and the id of its request. An entry that cannot be read is no memory, so its wait is told again.
 */
public class ToldWaits(private val store: PhoneState) {
    public suspend fun load(): Map<SessionRef, ToldWait> =
        store.entries(NAMESPACE).first().getOrNull().orEmpty().mapNotNull { (key, value) ->
            val session = sessionOf(key)
            val isOpen = value.startsWith(OPEN)
            if (session == null || (!isOpen && !value.startsWith(ENDED))) return@mapNotNull null
            session to ToldWait(value.drop(1).ifEmpty { null }, isOpen)
        }.toMap()

    /** Writes only what differs. O(waits). */
    public suspend fun save(before: Map<SessionRef, ToldWait>, now: Map<SessionRef, ToldWait>) {
        val gone = (before.keys - now.keys).associate { keyOf(it) to null }
        val changed = now.filter { (session, wait) -> before[session] != wait }
            .map { (session, wait) -> keyOf(session) to (if (wait.isOpen) OPEN else ENDED) + wait.decisionId.orEmpty() }
        store.write(NAMESPACE, gone + changed)
    }

    private fun keyOf(session: SessionRef) = "${session.computerId}$KEY_SEPARATOR${session.sessionId.value}"

    private fun sessionOf(key: String): SessionRef? {
        val computerId = key.substringBefore(KEY_SEPARATOR).toLongOrNull()
        val sessionId = SessionId.parse(key.substringAfter(KEY_SEPARATOR, "")).getOrNull()
        return if (computerId == null || sessionId == null) null else SessionRef(computerId, sessionId)
    }
}
