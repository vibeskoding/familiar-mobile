package com.vibeskoding.familiar.core.approval

import com.vibeskoding.familiar.core.fsm.FsmState
import com.vibeskoding.familiar.core.fsm.Transition

/** What an answer did, for the words on the card and in the history. */
public enum class CardDecision { Allowed, Denied, Answered }

/** Which side the answer of a [PersonAnswer] is on. */
public val PersonAnswer.decision: CardDecision
    get() = when (this) {
        PersonAnswer.AllowOnce, PersonAnswer.AlwaysAllow, PersonAnswer.ApprovePlan -> CardDecision.Allowed
        PersonAnswer.Deny, is PersonAnswer.DenyWithReason -> CardDecision.Denied
        is PersonAnswer.Answers -> CardDecision.Answered
    }

/** The life of one card (US-038). Only [Pending] and [Failed] take an answer, so a request is answered once. */
public sealed interface CardState : FsmState {
    /** Waits for the person. */
    public data object Pending : CardState

    /** The person is being confirmed or the answer is on its way. */
    public data class Sending(val decision: CardDecision) : CardState

    /** The answer did not reach the computer; it can be given again. */
    public data object Failed : CardState

    /** The computer took the answer of this phone. */
    public data class AnsweredHere(val decision: CardDecision) : CardState

    public data object AnsweredOnComputer : CardState

    /** Another phone was first. */
    public data object AnsweredElsewhere : CardState

    /** The computer stopped waiting for the phone: the request is answered in the terminal. */
    public data class Expired(val why: ExpiryReason) : CardState
}

/** How long a request waits for an answer from a phone before the computer's own dialog is all there is. */
public const val ANSWER_WAIT_MINUTES: Int = 10

/** Why a card closed without an answer, as far as the app saw it (DEC-227). */
public enum class ExpiryReason {
    /** Nobody answered in time. */
    NoAnswer,

    /** The turn or the session stopped. */
    TurnEnded,

    /** The computer did not take the answer: the request had changed or closed. */
    Refused,

    /** Nothing says why. */
    Unknown,
}

/** True while the card can still end in an answer from here. */
public val CardState.isOpen: Boolean
    get() = when (this) {
        CardState.Pending, is CardState.Sending, CardState.Failed -> true

        is CardState.AnsweredHere,
        CardState.AnsweredOnComputer,
        CardState.AnsweredElsewhere,
        is CardState.Expired,
        -> false
    }

/** What happens to a card. */
public enum class CardEvent {
    /** The person was not confirmed; nothing was sent. */
    Withdrawn,

    /** The answer could not be written. */
    NotSent,

    /** The hook printed an answer. */
    Accepted,

    /** The session went on without an answer from a phone. */
    SeenOnComputer,

    /** An answer was there already when this phone wrote its own. */
    TooLate,

    /** The hook waited its whole time. */
    NoAnswer,

    /** The turn or the session stopped while the hook waited. */
    TurnEnded,

    /** The hook did not take the answer. */
    Refused,

    /** The hook ended without an answer, and nothing says why. */
    Ended,
}

/** An answer that this phone did not send came from another one. */
private fun acceptedFrom(state: CardState): CardState =
    (state as? CardState.Sending)?.let { CardState.AnsweredHere(it.decision) } ?: CardState.AnsweredElsewhere

/** The rules of a card's life. A closed card never changes again. O(1). */
public val CardTransition: Transition<CardState, CardEvent> = Transition { state, event ->
    if (!state.isOpen) {
        state
    } else {
        when (event) {
            CardEvent.Withdrawn -> CardState.Pending
            CardEvent.NotSent -> CardState.Failed
            CardEvent.Accepted -> acceptedFrom(state)
            CardEvent.SeenOnComputer -> CardState.AnsweredOnComputer
            CardEvent.TooLate -> CardState.AnsweredElsewhere
            CardEvent.NoAnswer -> CardState.Expired(ExpiryReason.NoAnswer)
            CardEvent.TurnEnded -> CardState.Expired(ExpiryReason.TurnEnded)
            CardEvent.Refused -> CardState.Expired(ExpiryReason.Refused)
            CardEvent.Ended -> CardState.Expired(ExpiryReason.Unknown)
        }
    }
}
