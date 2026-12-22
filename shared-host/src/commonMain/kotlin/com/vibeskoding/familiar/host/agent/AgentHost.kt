package com.vibeskoding.familiar.host.agent

import com.vibeskoding.familiar.core.model.SessionId
import com.vibeskoding.familiar.core.result.Outcome
import kotlinx.coroutines.flow.Flow

/** Why a host operation failed. Adapters map every exception to one of these at their boundary. */
public sealed interface HostError {
    /** There is no live connection to the host. */
    public data object NotConnected : HostError

    /** The adapter does not declare [capability], so the operation was not attempted. */
    public data class Unsupported(val capability: AgentCapability) : HostError

    /** The host has no session with this id. */
    public data class NotFound(val id: SessionId) : HostError

    /** The host refused the request. */
    public data class Rejected(val reason: String) : HostError

    /** The operation exceeded its time budget. */
    public data object TimedOut : HostError

    /** Any other failure, with a short description that is safe to log. */
    public data class Failed(val reason: String) : HostError
}

/** A session as the host lists it. */
public data class AgentSession(val id: SessionId, val workingDirectory: String, val title: String?)

/** How a message reaches a running session. */
public enum class MessageDelivery { Immediate, Queued }

/** One line of a session transcript with its byte [offset] in the host file; [text] is untrusted. */
@ConsistentCopyVisibility
public data class TranscriptLine private constructor(val offset: Long, val text: String) {
    public companion object {
        /** A line at [offset]; a negative offset from the host is a typed rejection, never an exception. */
        public fun of(offset: Long, text: String): Outcome<TranscriptLine, HostError> = if (offset >= 0) {
            Outcome.Success(TranscriptLine(offset, text))
        } else {
            Outcome.Failure(HostError.Rejected("negative transcript offset"))
        }
    }
}

/** A live attachment to a session; closing it releases the host-side process or channel. */
public interface AttachHandle : AutoCloseable {
    public val sessionId: SessionId
}

/** Follows a session transcript. */
public fun interface TranscriptSource {
    /** Emits every line from [fromOffset] on, then new lines as they are written; cold, one reader per collection. */
    public fun follow(fromOffset: Long): Flow<Outcome<TranscriptLine, HostError>>
}

/** What the person decides about an approval request. */
public enum class ApprovalAnswer { AllowOnce, Deny }

/** An approval request exactly as the host reports it; [toolInput] is shown verbatim and is untrusted. */
public data class ApprovalRequest(
    val requestId: String,
    val sessionId: SessionId,
    val toolName: String,
    val toolInput: String,
)

/** Channel for approval requests and the person's answers. Only a person's action may call [answer]. */
public interface ApprovalChannel {
    /** Requests as they arrive; cold, one collector per call. */
    public fun requests(): Flow<Outcome<ApprovalRequest, HostError>>

    /** Delivers the person's [answer] for [requestId]. */
    public suspend fun answer(requestId: String, answer: ApprovalAnswer): Outcome<Unit, HostError>
}

/**
 * Port to an agent running on the user's computer (pattern: ports and adapters). The UI and domain depend on this
 * interface only; one adapter implements it per agent. No identifier here or in any module names an agent.
 */
public interface AgentHost {
    /** What this adapter can do; empty until its probes have run. */
    public val capabilities: CapabilitySet

    /** Lists the sessions the host knows. */
    public suspend fun listSessions(): Outcome<List<AgentSession>, HostError>

    /** Attaches to a running session; the caller closes the handle. */
    public suspend fun attach(id: SessionId): Outcome<AttachHandle, HostError>

    /** The transcript of [id]. */
    public fun transcriptSource(id: SessionId): TranscriptSource

    /** The approval channel, or [HostError.Unsupported] while [AgentCapability.APPROVAL_HOOKS] is not declared. */
    public fun approvalChannel(): Outcome<ApprovalChannel, HostError>

    /** Sends [text] to session [id]. Queued delivery needs [AgentCapability.QUEUE_MESSAGE]. */
    public suspend fun sendMessage(id: SessionId, text: String, delivery: MessageDelivery): Outcome<Unit, HostError>

    /** Stops session [id]; it can be resumed. */
    public suspend fun stop(id: SessionId): Outcome<Unit, HostError>

    /** Removes session [id] from the host's list without deleting its files. */
    public suspend fun remove(id: SessionId): Outcome<Unit, HostError>

    /** Resumes a stopped or saved session [id]. */
    public suspend fun resume(id: SessionId): Outcome<Unit, HostError>
}
