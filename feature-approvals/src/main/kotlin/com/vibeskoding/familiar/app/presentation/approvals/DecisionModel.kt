package com.vibeskoding.familiar.app.presentation.approvals

import com.vibeskoding.familiar.core.approval.PersonAnswer
import com.vibeskoding.familiar.core.approval.isOpen
import com.vibeskoding.familiar.core.driver.SessionMode
import com.vibeskoding.familiar.core.report.ProblemRecorder
import com.vibeskoding.familiar.core.report.ProblemState
import com.vibeskoding.familiar.core.report.ReportAction
import com.vibeskoding.familiar.core.result.errorOrNull
import com.vibeskoding.familiar.core.session.SessionRef
import com.vibeskoding.familiar.host.approval.ApprovalCard
import com.vibeskoding.familiar.host.approval.DecisionCards
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.update

/** State holder of the cards (MVVM): it shows what the desk knows and passes the person's answer on. */
class DecisionModel(private val desk: DecisionCards, private val record: ProblemRecorder) {
    private val problems = MutableStateFlow<Map<String, CardProblem>>(emptyMap())

    /** The closed cards that a popup has shown already. */
    private val seen = MutableStateFlow<Set<String>>(emptySet())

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

    /** What became of the requests of [session], for the popup of its Approvals button. O(n log n) for n cards. */
    fun outcomes(session: SessionRef): Flow<OutcomesUi> =
        combine(desk.cards(), desk.modes(), desk.terminalOnly(), seen) { cards, modes, terminalOnly, seen ->
            val own = cards.filter { it.request.decision.session == session }
            val closed = own.filterNot { it.state.isOpen }.sortedByDescending { it.closedAtMillis }
            OutcomesUi(
                closed = closed.map { it.withProblem(emptyMap()) },
                unseen = closed.count { it.request.decision.id !in seen },
                isBypass = modes[session] == SessionMode.Bypass.key,
                isWaiting = session in terminalOnly || own.any { it.state.isOpen },
            )
        }.distinctUntilChanged()

    /** The popup showed [shown]. The ids are a few dozen for each computer and end with the process. */
    fun markSeen(shown: List<CardUi>) = seen.update { old -> old + shown.map { it.request.decision.id } }

    private fun ApprovalCard.withProblem(all: Map<String, CardProblem>) =
        CardUi(request, state, all[request.decision.id], closedAtMillis)

    /** Sends [answer]; the system prompt shows [reason]. The caller's scope ends the prompt with the screen. */
    suspend fun answer(id: String, answer: PersonAnswer, reason: String) {
        problems.update { it - id }
        record.action(ReportAction.AnswerCard)
        val error = desk.answer(id, answer, reason).errorOrNull()
        if (error != null) {
            problems.update { it + (id to problemOf(error)) }
            record.cardFailed(reasonOf(error), ProblemState.WaitingForAnswer)
        }
    }
}
