package com.vibeskoding.familiar.app.presentation.approvals

import com.vibeskoding.familiar.core.approval.ApprovalRequest
import com.vibeskoding.familiar.core.approval.CardDecision
import com.vibeskoding.familiar.core.approval.CardState
import com.vibeskoding.familiar.core.approval.ExpiryReason
import com.vibeskoding.familiar.core.approval.PersonAnswer
import com.vibeskoding.familiar.core.report.ProblemReason
import com.vibeskoding.familiar.core.result.Outcome
import com.vibeskoding.familiar.core.session.SessionRef
import com.vibeskoding.familiar.host.agent.HostError
import com.vibeskoding.familiar.host.approval.AnswerError
import com.vibeskoding.familiar.host.approval.ApprovalCard
import com.vibeskoding.familiar.host.approval.DecisionCards
import com.vibeskoding.familiar.host.security.KeyError
import com.vibeskoding.familiar.host.security.PersonCheckError
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

/** What the state holder of the cards shows, and what it says to the record of problems. */
class DecisionModelTest {
    private val open = exampleRequest("a")
    private val other = exampleRequest("b", session = "22222222-2222-4222-8222-222222222222")
    private val desk = Desk()
    private val record = RecordedProblems()
    private val model = DecisionModel(desk, record)

    private class Desk : DecisionCards {
        val all = MutableStateFlow<List<ApprovalCard>>(emptyList())
        val hidden = MutableStateFlow<Set<SessionRef>>(emptySet())
        var answered: List<Pair<String, PersonAnswer>> = emptyList()
            private set
        var result: Outcome<Unit, AnswerError> = Outcome.Success(Unit)

        override fun cards() = all

        override fun terminalOnly() = hidden

        val mode = MutableStateFlow<Map<SessionRef, String>>(emptyMap())

        override fun modes() = mode

        override fun pending() = flowOf(all.value.map { it.request.decision })

        override suspend fun deny(decisionId: String): Outcome<Unit, HostError> = Outcome.Success(Unit)

        override suspend fun answer(id: String, answer: PersonAnswer, reason: String): Outcome<Unit, AnswerError> {
            answered += id to answer
            return result
        }
    }

    private fun card(request: ApprovalRequest, state: CardState = CardState.Pending) = ApprovalCard(request, state)

    private val session get() = open.decision.session

    @Test
    fun aSessionShowsOnlyItsOwnCardsThatStillWait() = runTest {
        assertEquals(SessionDecisions(), model.session(session).first())
        val closed = listOf(
            CardState.AnsweredHere(CardDecision.Allowed),
            CardState.AnsweredOnComputer,
            CardState.AnsweredElsewhere,
            CardState.Expired(ExpiryReason.Unknown),
        ).mapIndexed { index, state -> card(exampleRequest("closed$index"), state) }
        desk.all.value = closed + card(open) + card(other)
        assertEquals(listOf(CardUi(open, CardState.Pending)), model.session(session).first().cards)
        desk.hidden.value = setOf(session)
        assertEquals(true, model.session(session).first().terminalOnly)
        assertEquals(false, model.session(other.decision.session).first().terminalOnly)
    }

    private fun closed(id: String, at: Long, state: CardState = CardState.AnsweredOnComputer) =
        ApprovalCard(exampleRequest(id), state, closedAtMillis = at)

    @Test
    fun thePopupHoldsTheClosedRequestsNewestFirstAndCountsTheUnseen() = runTest {
        assertEquals(false, model.outcomes(session).first().isHeld)
        desk.all.value = listOf(closed("old", at = 1), closed("new", at = 2), card(other))
        val shown = model.outcomes(session).first()
        assertEquals(listOf("new", "old"), shown.closed.map { it.request.decision.id })
        assertEquals(2, shown.unseen)
        assertEquals(false, shown.isWaiting)
        model.markSeen(shown.closed)
        assertEquals(0, model.outcomes(session).first().unseen)
        desk.all.value += closed("late", at = 3)
        assertEquals(1, model.outcomes(session).first().unseen)
        // Another session holds nothing of this one.
        assertEquals(emptyList(), model.outcomes(other.decision.session).first().closed)
    }

    @Test
    fun onlyBypassIsSaidToRarelyAskAndAWaitingRequestIsKnown() = runTest {
        listOf("default", "acceptEdits", "plan", "auto").forEach { mode ->
            desk.mode.value = mapOf(session to mode)
            assertEquals(false, model.outcomes(session).first().isBypass, mode)
        }
        desk.mode.value = mapOf(session to "bypassPermissions")
        val bypass = model.outcomes(session).first()
        assertEquals(true, bypass.isBypass)
        assertEquals(true, bypass.isHeld)
        desk.all.value = listOf(card(open))
        assertEquals(true, model.outcomes(session).first().isWaiting)
        desk.all.value = emptyList()
        desk.hidden.value = setOf(session)
        assertEquals(true, model.outcomes(session).first().isWaiting)
    }

    @Test
    fun oneCardIsFoundOpenOrClosedAndAnUnknownOneIsNot() = runTest {
        desk.all.value = listOf(card(open, CardState.Expired(ExpiryReason.Unknown)))
        assertEquals(CardUi(open, CardState.Expired(ExpiryReason.Unknown)), model.card("a").first())
        assertNull(model.card("gone").first())
    }

    @Test
    fun anAnswerGoesToExactlyItsOwnRequest() = runTest {
        // Two calls with the same tool and the same input: only the id tells them apart.
        desk.all.value = listOf(card(open), card(exampleRequest("twin")))
        model.answer("twin", PersonAnswer.AllowOnce, "why")
        assertEquals(listOf<Pair<String, PersonAnswer>>("twin" to PersonAnswer.AllowOnce), desk.answered)
        assertEquals(emptyList(), record.reasons)
        assertEquals(1, record.answers)
    }

    @Test
    fun aFailureStaysOnItsCardUntilTheNextTryAndIsRecorded() = runTest {
        desk.all.value = listOf(card(open), card(exampleRequest("twin")))
        desk.result = Outcome.Failure(AnswerError.Host(HostError.TimedOut))
        model.answer("a", PersonAnswer.Deny, "why")
        assertEquals(listOf(CardProblem.NotSent, null), model.session(session).first().cards.map { it.problem })
        desk.result = Outcome.Success(Unit)
        model.answer("a", PersonAnswer.Deny, "why")
        assertEquals(listOf(null, null), model.session(session).first().cards.map { it.problem })
        assertEquals(listOf<ProblemReason?>(ProblemReason.Timeout), record.reasons)
    }

    @Test
    fun onlyWhatWentWrongIsRecordedAndNotWhatAPersonDid() = runTest {
        val expected = listOf(
            AnswerError.NotOpen to null,
            AnswerError.Key(KeyError.NotConfirmed(PersonCheckError.Cancelled)) to null,
            AnswerError.Key(KeyError.Unusable) to ProblemReason.Auth,
            AnswerError.CardsOff to ProblemReason.Refused,
            AnswerError.DoesNotFit to ProblemReason.Refused,
            AnswerError.TooLong(1) to ProblemReason.Refused,
            AnswerError.Host(HostError.NotConnected) to ProblemReason.Offline,
            AnswerError.Host(HostError.Failed("secret")) to ProblemReason.Refused,
        )
        expected.forEach { (error, reason) ->
            val before = record.reasons
            desk.result = Outcome.Failure(error)
            model.answer("a", PersonAnswer.AllowOnce, "why")
            assertEquals(before + listOfNotNull(reason), record.reasons, "$error")
        }
    }
}
