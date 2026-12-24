package com.vibeskoding.familiar.app.presentation.update

import com.vibeskoding.familiar.core.result.getOrNull
import com.vibeskoding.familiar.core.update.UpdateState
import com.vibeskoding.familiar.host.approval.ApprovalDesk
import com.vibeskoding.familiar.host.data.PhoneNamespaces
import com.vibeskoding.familiar.host.data.PhoneState
import com.vibeskoding.familiar.host.update.AppUpdates
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onStart
import kotlinx.coroutines.flow.update

/** What the updater must not interrupt: an open card and a written message (US-075.2). */
class UnfinishedWork(approvals: ApprovalDesk, phoneState: PhoneState) {
    val hold: Flow<InstallHold?> = combine(
        approvals.pending(),
        phoneState.entries(PhoneNamespaces.DRAFTS),
    ) { cards, drafts ->
        when {
            cards.isNotEmpty() -> InstallHold.OpenCard
            drafts.getOrNull().orEmpty().values.any(String::isNotBlank) -> InstallHold.UnsentDraft
            else -> null
        }
    }.distinctUntilChanged()
}

/** The updates of a build that looks for them (US-073 to US-077). Every download and install starts with a tap here. */
class UpdatesModel(
    private val updates: AppUpdates,
    private val installed: InstalledVersion,
    work: UnfinishedWork,
    private val mayInstall: () -> Boolean,
) {
    private val isAllowed = MutableStateFlow(mayInstall())
    private val isWaiting = MutableStateFlow(false)
    private val isJustUpdated = MutableStateFlow(false)

    /** The versions whose line was put away; it comes back with the next process, because the update is still there. */
    private val dismissed = MutableStateFlow<Set<Long>>(emptySet())
    private val hold = combine(isAllowed, work.hold) { allowed, unfinished ->
        if (allowed) unfinished else InstallHold.NotAllowed
    }

    val live: Flow<LiveUpdates> = combine(
        updates.state,
        hold,
        isWaiting,
        updates.warning,
        isJustUpdated.map { installed.notes() },
    ) { state, held, waits, problem, notes ->
        LiveUpdates(state, held.takeIf { state is UpdateState.Ready }, waits, problem, notes)
    }

    val notice: Flow<UpdateNotice?> = combine(live, isJustUpdated, dismissed) { now, updated, away ->
        noticeOf(now, updated)?.takeUnless { it.mayDismiss() && it.version() in away }
    }.onStart { isJustUpdated.value = installed.isJustUpdated() }

    suspend fun check() = updates.check()

    suspend fun download() = updates.download()

    /**
     * Installs the verified update as soon as nothing is unfinished. It changes nothing while Android does not allow
     * the install: the screen explains that first.
     */
    suspend fun install() {
        recheckPermission()
        if (!isAllowed.value) return
        isWaiting.value = true
        try {
            hold.first { it == null }
            updates.install()
        } finally {
            isWaiting.value = false
        }
    }

    /** The person may have come back from Android's page. */
    fun recheckPermission() {
        isAllowed.value = mayInstall()
    }

    suspend fun dismiss(notice: UpdateNotice) {
        if (notice is UpdateNotice.Updated) {
            installed.markSeen()
            isJustUpdated.value = false
        } else {
            dismissed.update { it + notice.version() }
        }
    }

    private fun UpdateNotice.mayDismiss() = this !is UpdateNotice.KnownProblem || mayDismiss

    /** A known problem is about the running version, the others about the offered one. */
    private fun UpdateNotice.version(): Long = when (this) {
        is UpdateNotice.KnownProblem, is UpdateNotice.Updated -> installed.version.build
        is UpdateNotice.Offer -> next.offer.versionCode
    }
}
