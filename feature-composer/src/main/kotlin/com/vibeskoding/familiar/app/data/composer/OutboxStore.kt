package com.vibeskoding.familiar.app.data.composer

import com.vibeskoding.familiar.core.compose.CompactionWatch
import com.vibeskoding.familiar.core.compose.Outbox
import com.vibeskoding.familiar.core.compose.OutboxState
import com.vibeskoding.familiar.core.compose.OutgoingPrompt
import com.vibeskoding.familiar.core.compose.OutgoingPromptCodec
import com.vibeskoding.familiar.core.compose.TextList
import com.vibeskoding.familiar.core.model.SessionId
import com.vibeskoding.familiar.core.result.Outcome
import com.vibeskoding.familiar.core.result.getOrNull
import com.vibeskoding.familiar.core.result.map
import com.vibeskoding.familiar.core.session.SessionRef
import com.vibeskoding.familiar.host.data.PhoneState
import com.vibeskoding.familiar.host.repository.RepositoryError
import kotlinx.coroutines.flow.first

/**
 * Keeps the messages of every session on the phone (pattern: Repository). Each message has its own key, so a change
 * writes that message only; one more key for each session holds their order and the last failure dealt with.
 */
internal class OutboxStore(private val phone: PhoneState) {
    /** What every session had when the app stopped. O(stored text). */
    suspend fun load(): Outcome<Map<SessionRef, OutboxState>, RepositoryError> =
        phone.entries(NAMESPACE).first().map { entries ->
            entries.keys.mapNotNull(::sessionOf).associateWith { restored(it, entries) }
        }

    /** Stores what changed from [before] to [after] in one transaction. O(messages) plus the changed text. */
    suspend fun save(session: SessionRef, before: OutboxState, after: OutboxState): Outcome<Unit, RepositoryError> {
        val changes = changes(session, before, after)
        return if (changes.isEmpty()) Outcome.Success(Unit) else phone.write(NAMESPACE, changes)
    }

    private fun changes(session: SessionRef, before: OutboxState, after: OutboxState): Map<String, String?> {
        val old = before.items.associateBy { it.id }
        val kept = after.items.mapTo(HashSet()) { it.id }
        val gone = old.keys.filterNot { it in kept }.associate { itemKey(session, it) to null }
        val changed = after.items.filter { old[it.id] != it }
            .associate { itemKey(session, it.id) to OutgoingPromptCodec.encode(it) }
        val head = head(after)
        return gone + changed + if (head == head(before)) emptyMap() else mapOf(headKey(session) to head)
    }

    private fun head(state: OutboxState): String? {
        val handled = state.compaction.handledRecord
        val nothing = state.items.isEmpty() && handled == CompactionWatch.NO_RECORD
        return if (nothing) null else TextList.encode(listOf(handled.toString()) + state.items.map { it.id })
    }

    private fun restored(session: SessionRef, entries: Map<String, String>): OutboxState {
        val head = entries[headKey(session)]?.let(TextList::decode).orEmpty()
        val items: List<OutgoingPrompt> = head.drop(1).mapNotNull { id ->
            entries[itemKey(session, id)]?.let(OutgoingPromptCodec::decode)
        }
        return Outbox.restore(items, head.firstOrNull()?.toIntOrNull() ?: CompactionWatch.NO_RECORD)
    }

    private fun sessionOf(key: String): SessionRef? {
        val parts = key.removePrefix(HEAD).split(SEPARATOR).takeIf { key.startsWith(HEAD) && it.size == 2 }
        val computer = parts?.first()?.toLongOrNull()
        val id = parts?.last()?.let { SessionId.parse(it).getOrNull() }
        return if (computer == null || id == null) null else SessionRef(computer, id)
    }

    private fun headKey(session: SessionRef) = "$HEAD${session.computerId}$SEPARATOR${session.sessionId}"

    private fun itemKey(session: SessionRef, id: String) =
        "$ITEM${session.computerId}$SEPARATOR${session.sessionId}$SEPARATOR$id"

    private companion object {
        const val NAMESPACE = "composer.outbox"
        const val HEAD = "order/"
        const val ITEM = "message/"
        const val SEPARATOR = "/"
    }
}
