package com.vibeskoding.familiar.app.ui.sessions

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import com.vibeskoding.familiar.app.presentation.sessions.ComputerNotice
import com.vibeskoding.familiar.app.presentation.sessions.ComputerTrouble
import com.vibeskoding.familiar.app.sessions.R
import com.vibeskoding.familiar.core.connection.OfflineReason
import com.vibeskoding.familiar.core.design.SpacingTokens
import com.vibeskoding.familiar.ui.system.component.FamiliarButton
import com.vibeskoding.familiar.ui.system.component.FamiliarText
import com.vibeskoding.familiar.ui.system.theme.FamiliarTheme
import com.vibeskoding.familiar.ui.system.theme.TextRole
import com.vibeskoding.familiar.ui.system.theme.toColor
import com.vibeskoding.familiar.ui.system.theme.toComposeDp
import com.vibeskoding.familiar.ui.system.R as SystemR

/** Which computers are not live and why, how old their list is, and the one action that helps. */
@Composable
internal fun ComputerNotices(notices: List<ComputerNotice>, commandName: String, actions: SessionListActions) {
    Column(Modifier.fillMaxWidth().background(FamiliarTheme.palette.surface.surfaceVariant.toColor())) {
        notices.forEach { notice ->
            Row(
                modifier = Modifier.padding(SpacingTokens.edgeWide.toComposeDp(), SpacingTokens.rowPad.toComposeDp()),
                horizontalArrangement = Arrangement.spacedBy(SpacingTokens.s2.toComposeDp()),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(Modifier.weight(1f)) {
                    FamiliarText(
                        text = "${notice.label}: ${troubleText(notice.trouble, commandName)}",
                        modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
                    )
                    notice.readAtMillis?.let { FamiliarText(updatedText(it), role = TextRole.Meta) }
                }
                NoticeAction(notice, actions)
            }
        }
    }
}

@Composable
private fun NoticeAction(notice: ComputerNotice, actions: SessionListActions) {
    when (val trouble = notice.trouble) {
        ComputerTrouble.Connecting, is ComputerTrouble.Reconnecting -> Unit

        is ComputerTrouble.NoList -> FamiliarButton(stringResource(SystemR.string.retry_now), actions.onRefresh)

        is ComputerTrouble.Offline -> when (trouble.reason) {
            OfflineReason.Unreachable, null ->
                FamiliarButton(stringResource(SystemR.string.retry_now), actions.onRefresh)

            // It connects again by itself as soon as there is a network.
            OfflineReason.NoNetwork -> Unit

            OfflineReason.SignInRefused, OfflineReason.IdentityNotTrusted, OfflineReason.Incompatible ->
                FamiliarButton(
                    stringResource(R.string.sessions_open_computer),
                    { actions.onComputer(notice.computerId) },
                )
        }
    }
}

@Composable
private fun troubleText(trouble: ComputerTrouble, commandName: String): String = when (trouble) {
    ComputerTrouble.Connecting -> stringResource(SystemR.string.state_connecting)
    is ComputerTrouble.Reconnecting -> stringResource(SystemR.string.state_retrying, trouble.attempt)
    is ComputerTrouble.NoList -> problemText(trouble.problem, commandName)
    is ComputerTrouble.Offline -> stringResource(offlineText(trouble.reason))
}

private fun offlineText(reason: OfflineReason?): Int = when (reason) {
    OfflineReason.Unreachable -> R.string.sessions_unreachable
    OfflineReason.NoNetwork -> R.string.sessions_no_network
    OfflineReason.SignInRefused -> R.string.sessions_sign_in_refused
    OfflineReason.IdentityNotTrusted -> R.string.sessions_identity
    OfflineReason.Incompatible -> R.string.sessions_incompatible
    null -> R.string.sessions_not_connected
}
