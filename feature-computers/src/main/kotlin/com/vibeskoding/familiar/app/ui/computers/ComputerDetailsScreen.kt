package com.vibeskoding.familiar.app.ui.computers

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import com.vibeskoding.familiar.app.computers.R
import com.vibeskoding.familiar.app.presentation.computers.ComputerDetailsUi
import com.vibeskoding.familiar.app.presentation.computers.ConnectionBlocker
import com.vibeskoding.familiar.core.connection.ConnectionState
import com.vibeskoding.familiar.core.connection.OfflineReason
import com.vibeskoding.familiar.ui.system.component.ButtonWeight
import com.vibeskoding.familiar.ui.system.component.FamiliarButton
import com.vibeskoding.familiar.ui.system.component.FamiliarText
import com.vibeskoding.familiar.ui.system.theme.FamiliarTheme
import com.vibeskoding.familiar.ui.system.theme.TextRole
import com.vibeskoding.familiar.ui.system.R as SystemR

/** One computer: what it needs from the person, or how its connection is. [notStored]: the last trust was not saved. */
@Composable
fun ComputerDetailsScreen(
    ui: ComputerDetailsUi,
    notStored: Boolean,
    actions: DetailsActions,
    modifier: Modifier = Modifier,
    networks: List<String> = emptyList(),
    checkUp: @Composable () -> Unit = {},
) {
    var ranCommand by rememberSaveable { mutableStateOf(false) }
    val blocker = ui.blocker
    if (blocker == null) {
        ConnectionStatus(ui, actions, modifier, checkUp)
    } else {
        ConnectionBlockerScreen(
            ui = BlockerUi(blocker, ui.computer, ui.phoneKey, ranCommand, notStored, networks, ui.password),
            actions = actions.copy(
                retry = {
                    ranCommand = blocker == ConnectionBlocker.AllowPhone
                    actions.retry()
                },
            ),
            modifier = modifier,
        )
    }
}

@Composable
private fun ConnectionStatus(
    ui: ComputerDetailsUi,
    actions: DetailsActions,
    modifier: Modifier,
    checkUp: @Composable () -> Unit,
) {
    val online = ui.state is ConnectionState.Online
    Panel(
        title = ui.computer.label,
        modifier = modifier,
        onBack = actions.leave,
        actions = { if (online) Done(actions) else StillTrying(ui.state, actions) },
    ) {
        FamiliarText(addressOf(ui.computer), colour = FamiliarTheme.palette.surface.foregroundMuted)
        actions.rename?.let { RenameComputer(ui.computer.label, it) }
        FamiliarText(
            text = wordOf(ui.state),
            modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
            role = TextRole.Row,
        )
        explanationOf(ui)?.let { FamiliarText(it) }
        if (mayNeedVpn(ui.state)) FamiliarText(stringResource(R.string.computers_vpn_hint))
        checkUp()
        SavedIdentity(ui.identity)
    }
}

@Composable
private fun Done(actions: DetailsActions) {
    FamiliarButton(stringResource(R.string.computers_done), actions.leave, weight = ButtonWeight.Primary)
}

@Composable
private fun StillTrying(state: ConnectionState, actions: DetailsActions) {
    if (state != ConnectionState.Connecting) {
        FamiliarButton(stringResource(SystemR.string.retry_now), actions.retry, weight = ButtonWeight.Primary)
    }
}

/** Without a network the reason of the last failure is no news; that the phone waits for one is. */
@Composable
private fun explanationOf(ui: ComputerDetailsUi): String? = when (ui.state) {
    is ConnectionState.Online -> stringResource(R.string.computers_connected_explained)

    ConnectionState.Offline(OfflineReason.NoNetwork) -> stringResource(R.string.computers_no_network_explained)

    ConnectionState.Idle, ConnectionState.Connecting, is ConnectionState.Reconnecting, is ConnectionState.Offline,
    ConnectionState.Suspended,
    -> ui.failure?.let { textOf(it) }
}
