package com.vibeskoding.familiar.app.ui.approvals

import androidx.compose.runtime.Composable
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import com.vibeskoding.familiar.app.approvals.R
import com.vibeskoding.familiar.app.presentation.approvals.CardUi
import com.vibeskoding.familiar.core.approval.ANSWER_WAIT_MINUTES
import com.vibeskoding.familiar.core.approval.CardDecision
import com.vibeskoding.familiar.core.approval.CardState
import com.vibeskoding.familiar.core.approval.ExpiryReason
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle

/** The outcome of a closed card in a word or two; null while it is open. */
@Composable
internal fun outcomeWord(state: CardState): String? = when (state) {
    CardState.Pending, CardState.Failed, is CardState.Sending -> null

    is CardState.AnsweredHere -> stringResource(
        when (state.decision) {
            CardDecision.Allowed -> R.string.approvals_state_allowed
            CardDecision.Denied -> R.string.approvals_state_denied
            CardDecision.Answered -> R.string.approvals_state_answered
        },
    )

    CardState.AnsweredOnComputer -> stringResource(R.string.approvals_state_computer)

    CardState.AnsweredElsewhere -> stringResource(R.string.approvals_state_elsewhere)

    is CardState.Expired -> stringResource(R.string.approvals_outcome_expired)
}

/** Why a card expired, only as far as the app saw it (US-038.8); null for every other state. */
@Composable
internal fun expiryText(state: CardState): String? {
    if (state !is CardState.Expired) return null
    return when (state.why) {
        ExpiryReason.NoAnswer ->
            pluralStringResource(R.plurals.approvals_expired_no_answer, ANSWER_WAIT_MINUTES, ANSWER_WAIT_MINUTES)

        ExpiryReason.TurnEnded -> stringResource(R.string.approvals_expired_turn)

        ExpiryReason.Refused -> stringResource(R.string.approvals_expired_refused)

        ExpiryReason.Unknown -> stringResource(R.string.approvals_state_expired)
    }
}

/** The outcome and the time, such as "Denied by you · 14:03": what a closed card begins with. */
@Composable
internal fun outcomeLine(card: CardUi): String {
    val word = outcomeWord(card.state).orEmpty()
    val time = card.closedAtMillis ?: return word
    return stringResource(R.string.approvals_outcome_line, word, clockTime(time))
}

/** The time of day of this phone, in the form of its language. */
private fun clockTime(millis: Long): String = DateTimeFormatter.ofLocalizedTime(FormatStyle.SHORT)
    .format(Instant.ofEpochMilli(millis).atZone(ZoneId.systemDefault()))
