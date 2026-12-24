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
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.onCompletion
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.flow.onStart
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

/** What a conversation proves about its session. */
sealed interface ConversationProof {
    /** Nobody reads it, so it says nothing. */
    data object NotFollowed : ConversationProof

    /** It is being read, but not every line that exists is here: what it says may be over. */
    data object Incomplete : ConversationProof

    data class Whole(val progress: ConversationProgress) : ConversationProof
}

/** The progress when every line is here; a session that has written nothing yet has made none. */
private fun LiveConversation.wholeProgress(): ConversationProgress? = when (this) {
    LiveConversation.Loading -> null
    is LiveConversation.Failed -> if (isUnwritten) ConversationProgress() else null
    is LiveConversation.Open -> if (isCurrent) progress else null
}

private fun Map<SessionRef, Int>.withoutOne(session: SessionRef): Map<SessionRef, Int> {
    val left = getOrElse(session) { 0 } - 1
    return if (left > 0) this + (session to left) else this - session
}

/** Follows [session] from [start] on; [opening] gives a number no opening had before. Cold. */
fun ConversationReader.live(
    session: SessionRef,
    start: LiveConversation.Open?,
    opening: () -> Long,
): Flow<LiveConversation> =
    follow(session, start?.mark).scan(start ?: LiveConversation.Loading as LiveConversation) { live, update ->
        when (update) {
            is Outcome.Failure -> live.failedBy(update.error)
            is Outcome.Success -> live.after(update.value, opening)
        }
    }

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

    /** How many readers each conversation has. */
    private val readers = MutableStateFlow<Map<SessionRef, Int>>(emptyMap())

    /** What each conversation proves that is followed and whole. */
    private val proven = MutableStateFlow<Map<SessionRef, ConversationProgress>>(emptyMap())

    /** The conversation now and after every change, for as long as it is collected. */
    fun of(session: SessionRef): Flow<LiveConversation> =
        synchronized(lock) { shared.getOrPut(session) { sharedFlow(session) } }
            .onStart { readers.update { all -> all + (session to all.getOrElse(session) { 0 } + 1) } }
            .onCompletion { readers.update { all -> all.withoutOne(session) } }

    /** What the conversation proves now. Asking alone never starts to follow it. */
    fun proof(session: SessionRef): Flow<ConversationProof> = combine(readers, proven) { readers, proven ->
        when {
            session !in readers -> ConversationProof.NotFollowed
            else -> proven[session]?.let(ConversationProof::Whole) ?: ConversationProof.Incomplete
        }
    }.distinctUntilChanged()

    /** The texts of the conversations that are in memory now, so that a report can tell what came from a chat. */
    fun texts(): Sequence<String> = synchronized(lock) { kept.values.toList() }.asSequence().flatMap { it.texts() }

    private fun sharedFlow(session: SessionRef): Flow<LiveConversation> = follow(session)
        .onEach { live -> remember(session, live) }
        .onCompletion { proven.update { all -> all - session } }
        .flowOn(work)
        .shareIn(
            scope,
            SharingStarted.WhileSubscribed(LINGER.inWholeMilliseconds, replayExpirationMillis = 0L),
            replay = 1,
        )

    private fun follow(session: SessionRef): Flow<LiveConversation> = flow {
        val start = synchronized(lock) { kept[session] }?.copy(isCurrent = false, problem = null)
        emitAll(reader().live(session, start, ::nextOpening))
    }

    private fun remember(session: SessionRef, live: LiveConversation) {
        if (live is LiveConversation.Open) synchronized(lock) { kept[session] = live }
        val progress = live.wholeProgress()
        proven.update { all -> if (progress == null) all - session else all + (session to progress) }
    }

    private fun nextOpening(): Long = synchronized(lock) { ++openings }

    private companion object {
        /** The default of the platform; the constructor that orders by access wants it named. */
        const val LOAD_FACTOR = 0.75f
    }
}
