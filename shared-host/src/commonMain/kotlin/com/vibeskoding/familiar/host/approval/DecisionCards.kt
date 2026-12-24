package com.vibeskoding.familiar.host.approval

import com.vibeskoding.familiar.core.approval.ApprovalRequest
import com.vibeskoding.familiar.core.approval.CardState
import com.vibeskoding.familiar.core.approval.PersonAnswer
import com.vibeskoding.familiar.core.result.Outcome
import com.vibeskoding.familiar.core.session.SessionRef
import com.vibeskoding.familiar.host.agent.HostError
import com.vibeskoding.familiar.host.security.KeyError
import com.vibeskoding.familiar.host.security.PersonProof
import kotlinx.coroutines.flow.Flow

/** One request and where it stands. */
public data class ApprovalCard(val request: ApprovalRequest, val state: CardState)

/** Why an answer was not sent. The computer's own dialog stays open in every case. */
public sealed interface AnswerError {
    /** The request is already answered, expired or being answered. */
    public data object NotOpen : AnswerError

    /** The hook files on the computer are not the ones this phone installed. */
    public data object CardsOff : AnswerError

    /** The answer does not fit the request. */
    public data object DoesNotFit : AnswerError

    /** The answer has more than [maxBytes] bytes, the most the computer's hook reads. */
    public data class TooLong(val maxBytes: Int) : AnswerError

    public data class Key(val cause: KeyError) : AnswerError

    public data class Host(val cause: HostError) : AnswerError
}

/** The cards themselves: only the approval screens use this; every other feature uses [ApprovalDesk]. */
public interface DecisionCards : ApprovalDesk {
    /** Open cards and the latest closed ones, oldest first; emits now and after every change. */
    public fun cards(): Flow<List<ApprovalCard>>

    /** Sessions with a request that has no card, because it is too large or cannot be shown truthfully. */
    public fun terminalOnly(): Flow<Set<SessionRef>>

    /** The permission mode that each session last reported; a session without a report is missing. */
    public fun modes(): Flow<Map<SessionRef, String>>

    /**
     * Checks the computer's hook files, asks for the person where [answer] needs it, signs and sends. The system
     * prompt shows [reason]. A success means the answer was written; the card's state says what the computer did.
     */
    public suspend fun answer(id: String, answer: PersonAnswer, reason: String): Outcome<Unit, AnswerError>
}

/** One answer for the local history (US-040). It never has the tool input, only its hash. */
public data class AnsweredRequest(
    val session: SessionRef,
    val tool: String,
    val inputHash: String,
    val answer: PersonAnswer,
    val proof: PersonProof,
    val answeredAtMillis: Long,
)

/** Keeps the history of the answers given from this phone. */
public fun interface AnswerLog {
    /** Adds [entry]; a failure to write must not undo or delay the answer. */
    public suspend fun record(entry: AnsweredRequest)
}
