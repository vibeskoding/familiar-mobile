package com.vibeskoding.familiar.app.presentation.approvals

import com.vibeskoding.familiar.core.approval.ApprovalRequest
import com.vibeskoding.familiar.core.approval.DecisionKind
import com.vibeskoding.familiar.core.approval.InputField
import com.vibeskoding.familiar.core.approval.PendingDecision
import com.vibeskoding.familiar.core.approval.RequestContent
import com.vibeskoding.familiar.core.approval.RequestOrigin
import com.vibeskoding.familiar.core.model.SessionId
import com.vibeskoding.familiar.core.report.ProblemCode
import com.vibeskoding.familiar.core.report.ProblemReason
import com.vibeskoding.familiar.core.report.ProblemRecorder
import com.vibeskoding.familiar.core.report.ProblemState
import com.vibeskoding.familiar.core.report.ReportAction
import com.vibeskoding.familiar.core.result.getOrNull
import com.vibeskoding.familiar.core.session.SessionRef

/** A request to run the same command as every other example; only [id] and [session] differ. */
internal fun exampleRequest(id: String, session: String = "11111111-1111-4111-8111-111111111111"): ApprovalRequest {
    val ref = SessionRef(1L, checkNotNull(SessionId.parse(session).getOrNull()))
    return ApprovalRequest(
        decision = PendingDecision(id, ref, DecisionKind.Approval, "Bash", receivedAtMillis = 0L),
        hash = "ab".repeat(32),
        tool = "Bash",
        origin = RequestOrigin(folder = null, mode = null, agent = null),
        content = RequestContent.Tool("npm test"),
        input = """{"command":"npm test"}""",
        fields = listOf(InputField("command", "npm test")),
        proposal = null,
    )
}

/** Keeps what a state holder reports; every problem of this feature has the same code. */
internal class RecordedProblems : ProblemRecorder {
    private val recorded = mutableListOf<ProblemReason?>()
    val reasons: List<ProblemReason?> get() = recorded.toList()
    var answers = 0
        private set

    override fun problem(code: ProblemCode, state: ProblemState?, error: ProblemReason?) {
        check(code == ProblemCode.CardFailed)
        recorded += error
    }

    override fun action(action: ReportAction) {
        check(action == ReportAction.AnswerCard)
        answers++
    }
}
