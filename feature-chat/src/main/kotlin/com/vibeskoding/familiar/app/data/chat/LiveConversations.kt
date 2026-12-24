package com.vibeskoding.familiar.app.data.chat

import com.vibeskoding.familiar.core.result.Outcome
import com.vibeskoding.familiar.core.session.SessionRef
import com.vibeskoding.familiar.core.transcript.ConversationProgress
import com.vibeskoding.familiar.host.transcript.ConversationReader
import com.vibeskoding.familiar.host.transcript.LiveConversation
import com.vibeskoding.familiar.host.transcript.after
import com.vibeskoding.familiar.host.transcript.failedBy
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onCompletion
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.flow.scan
import kotlinx.coroutines.flow.shareIn
import kotlinx.coroutines.flow.update
import kotlin.time.Duration.Companion.seconds

/** Leaving a screen and coming back within this time, as a rotation does, does not end the following. */
private val LINGER = 5.seconds

/**
 * Conversations whose text is kept after the last reader left, so that returning shows them at once and reads only
 * what is new. A memory safeguard: a conversation can hold many megabytes, and the computer has all of them.
 */
private const val KEPT_CONVERSATIONS = 3

/**
 * The one place that follows conversations (pattern: repository). However many readers a conversation has, it is
 * followed once, and not at all without a reader. Everything stays in memory (SR-44).
 */
class LiveConversations(
    private val reader: () -> ConversationReader,
    private val scope: CoroutineScope,
    private val work: CoroutineDispatcher,
) {
    private val lock = Any()
    private val shared = mutableMapOf<SessionRef, Flow<LiveConversation>>()
    private val kept = object : LinkedHashMap<SessionRef, LiveConversation.Open>(0, LOAD_FACTOR, true) {
        override fun removeEldestEntry(eldest: Map.Entry<SessionRef, LiveConversation.Open>) = size > KEPT_CONVERSATIONS
    }
    private var openings = 0L
    private val followed = MutableStateFlow<Map<SessionRef, ConversationProgress>>(emptyMap())

    /** The conversation now and after every change, for as long as it is collected. */
    fun of(session: SessionRef): Flow<LiveConversation> =
        synchronized(lock) { shared.getOrPut(session) { sharedFlow(session) } }

    /** What the conversation proves, or `null` while nobody follows it. This alone never starts to follow it. */
    fun progressIfFollowed(session: SessionRef): Flow<ConversationProgress?> =
        followed.map { it[session] }.distinctUntilChanged()

    private fun sharedFlow(session: SessionRef): Flow<LiveConversation> = follow(session)
        .onEach { live -> remember(session, live) }
        .onCompletion { followed.update { it - session } }
        .flowOn(work)
        .shareIn(
            scope,
            SharingStarted.WhileSubscribed(LINGER.inWholeMilliseconds, replayExpirationMillis = 0L),
            replay = 1,
        )

    private fun follow(session: SessionRef): Flow<LiveConversation> = flow {
        val start = synchronized(lock) { kept[session] }?.copy(isCurrent = false, problem = null)
        val updates = reader().follow(session, start?.mark)
        emitAll(
            updates.scan(start ?: LiveConversation.Loading as LiveConversation) { live, update ->
                when (update) {
                    is Outcome.Failure -> live.failedBy(update.error)
                    is Outcome.Success -> live.after(update.value, ::nextOpening)
                }
            },
        )
    }

    private fun remember(session: SessionRef, live: LiveConversation) {
        if (live !is LiveConversation.Open) return
        synchronized(lock) { kept[session] = live }
        // A conversation that is not all here proves nothing about now.
        followed.update { if (live.isCurrent) it + (session to live.progress) else it - session }
    }

    private fun nextOpening(): Long = synchronized(lock) { ++openings }

    private companion object {
        /** The default of the platform; the constructor that orders by access wants it named. */
        const val LOAD_FACTOR = 0.75f
    }
}
