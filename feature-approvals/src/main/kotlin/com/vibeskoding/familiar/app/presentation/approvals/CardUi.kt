package com.vibeskoding.familiar.app.presentation.approvals

import androidx.compose.runtime.Immutable
import com.vibeskoding.familiar.core.approval.ApprovalRequest
import com.vibeskoding.familiar.core.approval.CardState
import com.vibeskoding.familiar.host.approval.AnswerError
import com.vibeskoding.familiar.host.security.KeyError
import com.vibeskoding.familiar.host.security.PersonCheckError

/** Why the last answer was not sent, in the steps that the person can take. */
enum class CardProblem {
    NotConfirmed,
    LockedOut,
    NoScreenLock,

    /** This phone's approval key is gone or no longer valid. */
    KeyLost,

    /** The hook files on the computer are not the ones this phone installed. */
    CardsOff,
    DoesNotFit,
    TooLong,
    NotSent,
    AlreadyAnswered,
}

/** One request, where it stands and why its last answer was not sent; [closedAtMillis] once it takes none. */
@Immutable
data class CardUi(
    val request: ApprovalRequest,
    val state: CardState,
    val problem: CardProblem? = null,
    val closedAtMillis: Long? = null,
)

/**
 * What the Approvals popup of a session holds (DEC-194): the [closed] requests, newest first, of which [unseen] were
 * not shown yet; whether the session rarely asks in its mode, and whether a request waits now.
 */
@Immutable
data class OutcomesUi(
    val closed: List<CardUi> = emptyList(),
    val unseen: Int = 0,
    val isBypass: Boolean = false,
    val isWaiting: Boolean = false,
) {
    /** The button of the popup is there only while the popup holds something. */
    val isHeld: Boolean get() = closed.isNotEmpty() || isBypass
}

/** What stands above the message box of a session. */
@Immutable
data class SessionDecisions(val cards: List<CardUi> = emptyList(), val terminalOnly: Boolean = false)

internal fun problemOf(error: AnswerError): CardProblem = when (error) {
    AnswerError.CardsOff -> CardProblem.CardsOff
    AnswerError.DoesNotFit -> CardProblem.DoesNotFit
    AnswerError.NotOpen -> CardProblem.AlreadyAnswered
    is AnswerError.Host -> CardProblem.NotSent
    is AnswerError.Key -> problemOf(error.cause)
    is AnswerError.TooLong -> CardProblem.TooLong
}

private fun problemOf(error: KeyError): CardProblem = when (error) {
    KeyError.Unusable -> CardProblem.KeyLost
    is KeyError.NotConfirmed -> problemOf(error.cause)
}

internal fun problemOf(error: PersonCheckError): CardProblem = when (error) {
    PersonCheckError.Cancelled -> CardProblem.NotConfirmed
    PersonCheckError.LockedOut -> CardProblem.LockedOut
    PersonCheckError.NotSetUp -> CardProblem.NoScreenLock
}
