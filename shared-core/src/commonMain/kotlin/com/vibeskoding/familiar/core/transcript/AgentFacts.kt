package com.vibeskoding.familiar.core.transcript

import com.vibeskoding.familiar.core.model.SessionId
import com.vibeskoding.familiar.core.result.getOrNull
import kotlin.jvm.JvmInline

/** Identifier of an agent that a session started. It comes from a file name and is as path-safe as a [SessionId]. */
@JvmInline
public value class AgentId private constructor(public val value: String) {
    override fun toString(): String = value

    public companion object {
        /** [raw] as an identifier, or `null` when it is none. O(n). */
        public fun parse(raw: String): AgentId? = SessionId.parse(raw).getOrNull()?.let { AgentId(it.value) }
    }
}

/** How the file of an agent ends when the agent does not go on. */
public enum class AgentEnd { Done, Failed, Stopped }

/** The last thing an agent did: a call of [kind] with [text] as its target, or [text] it wrote when that is `null`. */
public data class AgentAction(val kind: ToolKind?, val text: String)

/**
 * What the file of one agent says. [callId] is the call that started it and [calls] are the calls with which it
 * started others. [tokens] fill its context. Times are the computer's; every text is untrusted, and what the file does
 * not say is `null`.
 */
public data class AgentFacts(
    val id: AgentId,
    val callId: String? = null,
    val type: String? = null,
    val task: String? = null,
    val startedAtMillis: Long? = null,
    val lastAtMillis: Long? = null,
    val tools: Long = 0L,
    val tokens: Long? = null,
    val model: String? = null,
    val end: AgentEnd? = null,
    val last: AgentAction? = null,
    val calls: Set<String> = emptySet(),
)
