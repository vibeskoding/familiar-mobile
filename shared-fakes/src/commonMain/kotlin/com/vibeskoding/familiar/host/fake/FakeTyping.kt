package com.vibeskoding.familiar.host.fake

import com.vibeskoding.familiar.core.compose.OutgoingPrompt
import com.vibeskoding.familiar.core.driver.SessionMode
import com.vibeskoding.familiar.core.result.Outcome
import com.vibeskoding.familiar.core.result.map
import com.vibeskoding.familiar.core.session.SessionRef
import com.vibeskoding.familiar.host.composer.PromptDesk
import com.vibeskoding.familiar.host.terminal.GuardedAction
import com.vibeskoding.familiar.host.terminal.GuardedFlow
import com.vibeskoding.familiar.host.terminal.SeenMode
import com.vibeskoding.familiar.host.terminal.SessionTerminal
import com.vibeskoding.familiar.host.terminal.TypeError
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update

/** Records what would be typed. [answer] is the result of every call. */
public class FakeSessionTerminal(public var answer: Outcome<Unit, TypeError> = Outcome.Success(Unit)) :
    SessionTerminal {
    public val submitted: MutableList<Pair<SessionRef, String>> = mutableListOf()

    public val performed: MutableList<Pair<SessionRef, GuardedFlow>> = mutableListOf()

    public val interrupted: MutableList<SessionRef> = mutableListOf()

    /** What [offered] emits; every action until a test changes it. */
    public val actions: MutableStateFlow<Set<GuardedAction>> = MutableStateFlow(GuardedAction.entries.toSet())

    /** What [mode] answers while [answer] is a success. */
    public var mode: SessionMode = SessionMode.AskFirst

    /** What [seenMode] emits; nothing is seen until a test says so. */
    public val seen: MutableStateFlow<SeenMode?> = MutableStateFlow(null)

    override fun seenMode(session: SessionRef): Flow<SeenMode?> = seen

    override fun offered(session: SessionRef): Flow<Set<GuardedAction>> = actions

    override suspend fun mode(session: SessionRef): Outcome<SessionMode, TypeError> = answer.map { mode }

    override suspend fun submit(
        session: SessionRef,
        text: String,
        unanswered: String?,
        onProgress: (Float) -> Unit,
    ): Outcome<Unit, TypeError> {
        submitted += session to text
        if (answer is Outcome.Success) onProgress(1f)
        return answer
    }

    override suspend fun interrupt(session: SessionRef): Outcome<Unit, TypeError> {
        interrupted += session
        return answer
    }

    override suspend fun perform(session: SessionRef, flow: GuardedFlow): Outcome<Unit, TypeError> {
        performed += session to flow
        return answer
    }

    override fun liveReply(session: SessionRef): Flow<List<String>> = flowOf(emptyList())
}

/** Holds every message; nothing leaves by itself. Drafts are recorded in [drafts]. */
public class FakePromptDesk : PromptDesk {
    private val held = MutableStateFlow<Map<SessionRef, List<OutgoingPrompt>>>(emptyMap())

    public val drafts: MutableList<Pair<SessionRef, String>> = mutableListOf()

    override fun outgoing(session: SessionRef): Flow<List<OutgoingPrompt>> = held.map { it[session].orEmpty() }

    override suspend fun send(session: SessionRef, text: String): Unit = held.update { all ->
        val before = all[session].orEmpty()
        all + (session to before + OutgoingPrompt(id = "held-${before.size}", text = text))
    }

    override suspend fun draft(session: SessionRef, text: String) {
        drafts += session to text
    }
}
