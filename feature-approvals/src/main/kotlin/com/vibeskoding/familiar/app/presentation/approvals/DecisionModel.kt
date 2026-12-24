package com.vibeskoding.familiar.app.presentation.approvals

import com.vibeskoding.familiar.core.approval.PersonAnswer
import com.vibeskoding.familiar.core.approval.isOpen
import com.vibeskoding.familiar.core.result.errorOrNull
import com.vibeskoding.familiar.core.session.SessionRef
import com.vibeskoding.familiar.host.approval.AnswerError
import com.vibeskoding.familiar.host.approval.ApprovalCard
import com.vibeskoding.familiar.host.approval.DecisionCards
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update

/** A card and why its last answer was not sent. */
data class CardUi(val card: ApprovalCard, val problem: AnswerError?)

/** What stands above the message box of a session. */
data class SessionDecisions(val cards: List<CardUi> = emptyList(), val terminalOnly: Boolean = false)

/** State holder of the cards (MVVM): it shows what the desk knows and passes the person's answer on. */
class DecisionModel(private val desk: DecisionCards) {
    private val problems = MutableStateFlow<Map<String, AnswerError>>(emptyMap())

    /** Only the cards that still wait for an answer (DEC-194), oldest first. */
    fun session(session: SessionRef): Flow<SessionDecisions> =
        combine(desk.cards(), problems, desk.terminalOnly()) { cards, problems, terminalOnly ->
            val open = cards.filter { it.request.decision.session == session && it.state.isOpen }
            SessionDecisions(open.map { it.withProblem(problems) }, terminalOnly = session in terminalOnly)
        }.distinctUntilChanged()

    /** One card, open or closed; null when nobody knows it any more. */
    fun card(id: String): Flow<CardUi?> = combine(desk.cards(), problems) { cards, problems ->
        cards.find { it.request.decision.id == id }?.withProblem(problems)
    }.distinctUntilChanged()

    private fun ApprovalCard.withProblem(all: Map<String, AnswerError>) = CardUi(this, all[request.decision.id])

    /** Sends [answer]; the system prompt shows [reason]. The caller's scope ends the prompt with the screen. */
    suspend fun answer(id: String, answer: PersonAnswer, reason: String) {
        problems.update { it - id }
        val error = desk.answer(id, answer, reason).errorOrNull()
        if (error != null) problems.update { it + (id to error) }
    }
}
