package com.vibeskoding.familiar.core.notify

import com.vibeskoding.familiar.core.approval.DecisionKind
import com.vibeskoding.familiar.core.approval.PendingDecision
import com.vibeskoding.familiar.core.session.SessionEntry
import com.vibeskoding.familiar.core.session.SessionRow
import com.vibeskoding.familiar.core.session.SessionStatus

private const val FAILED = "failed"
private const val STOPPED = "stopped"

internal fun waitingAlert(entry: SessionEntry): SessionAlert =
    SessionAlert(entry.ref, AlertKind.Waiting, entry.computerLabel, nameOf(entry.row), entry.row.waitingFor)

internal fun requestAlert(request: PendingDecision, entry: SessionEntry?, computer: ComputerReach?) = SessionAlert(
    session = request.session,
    kind = when (request.kind) {
        DecisionKind.Approval -> AlertKind.Approval
        DecisionKind.Question -> AlertKind.Question
        DecisionKind.PlanReview -> AlertKind.PlanReview
    },
    computer = computer?.label.orEmpty(),
    name = entry?.let { nameOf(it.row) },
    detail = request.title,
    decisionId = request.id,
)

internal fun nameOf(row: SessionRow): String? = listOf(row.name, row.title).firstOrNull { !it.isNullOrBlank() }

/** The end that [status] tells of. A raw state this version does not know shows as stopped, but is no news. */
internal fun endOf(row: SessionRow, status: SessionStatus?): AlertKind? = when (status) {
    SessionStatus.Done -> AlertKind.Finished
    SessionStatus.Stopped -> AlertKind.Stopped.takeIf { row.state in setOf(FAILED, STOPPED) || row.endState == FAILED }
    SessionStatus.Idle, SessionStatus.Working, SessionStatus.NeedsYou, SessionStatus.Archived, null -> null
}
