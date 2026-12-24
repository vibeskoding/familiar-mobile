package com.vibeskoding.familiar.core.approval

import kotlin.test.Test
import kotlin.test.assertEquals

class CardStateTest {
    private fun after(state: CardState, event: CardEvent) = CardTransition.next(state, event)

    private val sending = CardState.Sending(CardDecision.Allowed)

    @Test
    fun anAnswerOfThisPhoneIsOnlyItsOwnWhenItWasSent() {
        assertEquals(CardState.AnsweredHere(CardDecision.Allowed), after(sending, CardEvent.Accepted))
        assertEquals(CardState.AnsweredElsewhere, after(CardState.Pending, CardEvent.Accepted))
        assertEquals(CardState.AnsweredElsewhere, after(CardState.Failed, CardEvent.Accepted))
        assertEquals(CardState.AnsweredElsewhere, after(sending, CardEvent.TooLate))
    }

    @Test
    fun aCardThatWasNotAnsweredIsFreeAgain() {
        assertEquals(CardState.Pending, after(sending, CardEvent.Withdrawn))
        assertEquals(CardState.Failed, after(sending, CardEvent.NotSent))
    }

    @Test
    fun aClosedCardNeverChanges() {
        val closed = listOf(
            CardState.AnsweredHere(CardDecision.Denied),
            CardState.AnsweredOnComputer,
            CardState.AnsweredElsewhere,
            CardState.Expired(ExpiryReason.NoAnswer),
        )
        closed.forEach { state -> CardEvent.entries.forEach { assertEquals(state, after(state, it)) } }
        val reasons = mapOf(
            CardEvent.NoAnswer to ExpiryReason.NoAnswer,
            CardEvent.TurnEnded to ExpiryReason.TurnEnded,
            CardEvent.Refused to ExpiryReason.Refused,
            CardEvent.Ended to ExpiryReason.Unknown,
        )
        reasons.forEach { (event, why) -> assertEquals(CardState.Expired(why), after(CardState.Pending, event)) }
        assertEquals(CardState.AnsweredOnComputer, after(CardState.Failed, CardEvent.SeenOnComputer))
    }

    @Test
    fun everyAnswerHasItsWord() {
        assertEquals(CardDecision.Allowed, PersonAnswer.AlwaysAllow.decision)
        assertEquals(CardDecision.Denied, PersonAnswer.DenyWithReason("x").decision)
        assertEquals(CardDecision.Answered, PersonAnswer.Answers(emptyMap()).decision)
    }
}
