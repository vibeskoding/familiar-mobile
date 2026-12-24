package com.vibeskoding.familiar.app.presentation.approvals

import com.vibeskoding.familiar.core.report.ProblemCode
import com.vibeskoding.familiar.core.report.ProblemReason
import com.vibeskoding.familiar.core.report.ProblemRecorder
import com.vibeskoding.familiar.core.report.ProblemState
import com.vibeskoding.familiar.host.agent.HostError
import com.vibeskoding.familiar.host.approval.AnswerError
import com.vibeskoding.familiar.host.approval.InstallError
import com.vibeskoding.familiar.host.security.KeyError

/** Records that a card could not do its work. A null [reason] is what a person did, and nothing went wrong. */
internal fun ProblemRecorder.cardFailed(reason: ProblemReason?, state: ProblemState? = null) {
    if (reason != null) problem(ProblemCode.CardFailed, state, reason)
}

internal fun reasonOf(error: AnswerError): ProblemReason? = when (error) {
    AnswerError.CardsOff, AnswerError.DoesNotFit, is AnswerError.TooLong -> ProblemReason.Refused
    is AnswerError.Host -> reasonOf(error.cause)
    is AnswerError.Key -> reasonOf(error.cause)
    AnswerError.NotOpen -> null
}

internal fun reasonOf(error: InstallError): ProblemReason? = when (error) {
    is InstallError.Host -> reasonOf(error.cause)

    is InstallError.Key -> reasonOf(error.cause)

    InstallError.HooksDisabled, InstallError.SettingsChanged, InstallError.SettingsUnreadable,
    is InstallError.ToolMissing, is InstallError.TwoConfigFolders, is InstallError.UnsafeFolder,
    -> ProblemReason.Refused
}

internal fun reasonOf(error: HostError): ProblemReason = when (error) {
    is HostError.Failed, is HostError.Rejected, is HostError.Unsupported -> ProblemReason.Refused
    HostError.NotConnected -> ProblemReason.Offline
    is HostError.NotFound -> ProblemReason.NotFound
    HostError.TimedOut -> ProblemReason.Timeout
}

private fun reasonOf(error: KeyError): ProblemReason? = when (error) {
    is KeyError.NotConfirmed -> null
    KeyError.Unusable -> ProblemReason.Auth
}
