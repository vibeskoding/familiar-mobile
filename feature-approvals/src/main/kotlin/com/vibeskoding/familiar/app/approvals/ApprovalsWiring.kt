package com.vibeskoding.familiar.app.approvals

import com.vibeskoding.familiar.app.feature.AppServices
import com.vibeskoding.familiar.app.feature.Destination
import com.vibeskoding.familiar.app.feature.Feature
import com.vibeskoding.familiar.app.feature.PendingFeature
import com.vibeskoding.familiar.app.feature.SessionSlot
import com.vibeskoding.familiar.app.feature.pendingSlot
import com.vibeskoding.familiar.host.approval.ApprovalDesk
import com.vibeskoding.familiar.host.fake.FakeApprovalDesk
import com.vibeskoding.familiar.host.fake.FakePersonCheck
import com.vibeskoding.familiar.host.security.PersonCheck

/**
 * App lock, keys, the hook package and the decision cards.
 *
 * Package P3 of docs/build/parallel-plan.md. It must not read a port of [services] while it is built.
 */
class ApprovalsWiring(val services: AppServices) {
    /** The open requests of every computer. */
    val desk: ApprovalDesk = FakeApprovalDesk()

    /** The biometric check for things that are not approvals. */
    val personCheck: PersonCheck = FakePersonCheck()

    /** The open requests of a session, drawn above the message box. */
    val decisions: SessionSlot = pendingSlot

    /** The screens of this feature. */
    val feature: Feature = PendingFeature(
        setOf(
            Destination.Decision::class,
            Destination.ApprovalHistory::class,
        ),
    )
}
