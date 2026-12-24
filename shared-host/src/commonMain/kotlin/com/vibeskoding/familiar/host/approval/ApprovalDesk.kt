package com.vibeskoding.familiar.host.approval

import com.vibeskoding.familiar.core.approval.PendingDecision
import com.vibeskoding.familiar.core.result.Outcome
import com.vibeskoding.familiar.host.agent.HostError
import kotlinx.coroutines.flow.Flow

/** The requests that wait for the person. Allowing, answering and "Always allow" exist only inside the card. */
public interface ApprovalDesk {
    /** Every open request, oldest first; emits now and after every change. */
    public fun pending(): Flow<List<PendingDecision>>

    /** Denies [decisionId] with no text, for the notification action. It needs no biometric check (DEC-04). */
    public suspend fun deny(decisionId: String): Outcome<Unit, HostError>
}
