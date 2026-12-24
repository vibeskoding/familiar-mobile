package com.vibeskoding.familiar.app.ui.approvals

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import com.vibeskoding.familiar.app.approvals.R
import com.vibeskoding.familiar.app.presentation.approvals.CardProblem
import com.vibeskoding.familiar.core.design.SpacingTokens
import com.vibeskoding.familiar.ui.system.component.ButtonWeight
import com.vibeskoding.familiar.ui.system.component.FamiliarButton
import com.vibeskoding.familiar.ui.system.component.FamiliarText
import com.vibeskoding.familiar.ui.system.theme.TextRole
import com.vibeskoding.familiar.ui.system.theme.toComposeDp

/** The page that stands in place of the whole app while it is locked (US-071). [problem] is why it did not open. */
@Composable
internal fun LockPage(
    problem: CardProblem?,
    onUnlock: () -> Unit,
    onTurnOff: () -> Unit,
    modifier: Modifier = Modifier,
) {
    SecureSurface {
        Column(
            modifier = modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(SpacingTokens.s6.toComposeDp()),
            verticalArrangement = Arrangement.spacedBy(SpacingTokens.s3.toComposeDp(), Alignment.CenterVertically),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            FamiliarText(
                text = stringResource(R.string.approvals_lock_title),
                modifier = Modifier.semantics { heading() },
                role = TextRole.Title,
            )
            FamiliarText(stringResource(bodyOf(problem)))
            FamiliarButton(stringResource(R.string.approvals_lock_unlock), onUnlock, weight = ButtonWeight.Primary)
            if (problem == CardProblem.NoScreenLock) {
                // Without a screen lock nobody could ever open the app, so the lock may be turned off here only.
                FamiliarButton(
                    label = stringResource(R.string.approvals_lock_turn_off),
                    onClick = onTurnOff,
                    weight = ButtonWeight.Danger,
                )
            }
        }
    }
}

private fun bodyOf(problem: CardProblem?): Int = when (problem) {
    null -> R.string.approvals_lock_body

    CardProblem.LockedOut -> R.string.approvals_lock_locked_out

    CardProblem.NoScreenLock -> R.string.approvals_lock_no_screen_lock

    // Only the check of the person can fail here; every other problem belongs to a card and never opens the app.
    CardProblem.NotConfirmed, CardProblem.KeyLost, CardProblem.CardsOff, CardProblem.DoesNotFit,
    CardProblem.TooLong, CardProblem.NotSent, CardProblem.AlreadyAnswered,
    -> R.string.approvals_lock_failed
}
