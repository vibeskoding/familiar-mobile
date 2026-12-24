package com.vibeskoding.familiar.core.approval

import com.vibeskoding.familiar.core.session.SessionRef

/** What the person is asked. */
public enum class DecisionKind { Approval, Question, PlanReview }

/**
 * One request that waits for the person. It never holds the tool input, so it is safe for lists and notifications;
 * the card reads the verbatim input itself. [title] is written by the computer and is untrusted.
 */
public data class PendingDecision(
    val id: String,
    val session: SessionRef,
    val kind: DecisionKind,
    val title: String,
    val receivedAtMillis: Long,
)
