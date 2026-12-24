package com.vibeskoding.familiar.app.ui.computers

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import com.vibeskoding.familiar.app.computers.R
import com.vibeskoding.familiar.app.presentation.computers.PhoneKeyState
import com.vibeskoding.familiar.app.presentation.computers.limitedTo
import com.vibeskoding.familiar.ui.system.component.ButtonWeight
import com.vibeskoding.familiar.ui.system.component.ErrorLine
import com.vibeskoding.familiar.ui.system.component.FamiliarButton
import com.vibeskoding.familiar.ui.system.component.FamiliarText
import com.vibeskoding.familiar.ui.system.component.RowTexts
import com.vibeskoding.familiar.ui.system.component.SwitchRow
import com.vibeskoding.familiar.ui.system.theme.FamiliarTheme
import com.vibeskoding.familiar.ui.system.theme.TextRole
import com.vibeskoding.familiar.ui.system.R as SystemR

/** The computer does not know this phone's key yet (US-003.2). */
@Composable
internal fun AllowPhone(ui: BlockerUi, actions: DetailsActions, modifier: Modifier = Modifier) {
    val username = ui.computer.address.username
    var isLimited by rememberSaveable { mutableStateOf(false) }
    val bare = ui.phoneKey
    val key = if (isLimited && bare is PhoneKeyState.Ready) bare.limitedTo(ui.networks) else bare
    Panel(
        title = ui.computer.label,
        modifier = modifier,
        onBack = actions.leave,
        heading = stringResource(SystemR.string.allow_title),
        actions = {
            FamiliarButton(stringResource(SystemR.string.allow_done), actions.retry, weight = ButtonWeight.Primary)
        },
    ) {
        if (ui.ranCommand) {
            ErrorLine(stringResource(SystemR.string.allow_again, username))
        }
        FamiliarText(stringResource(SystemR.string.allow_body, username, ui.computer.label))
        PhoneKeyBlock(key, actions.text) { it.command }
        FamiliarText(stringResource(SystemR.string.allow_how), colour = FamiliarTheme.palette.surface.foregroundMuted)
        SwitchRow(RowTexts(stringResource(R.string.computers_limit)), isLimited, { isLimited = it })
        if (isLimited) LimitWarning(ui.networks)
        val install = actions.installWithPassword
        if (install != null && key is PhoneKeyState.Ready) {
            PasswordOnce(username, ui.password) { install(it, key.line) }
        }
    }
}

/** What the limit costs, in words (US-003.3). */
@Composable
private fun LimitWarning(networks: List<String>) {
    val text = if (networks.isEmpty()) {
        stringResource(R.string.computers_limit_tailscale)
    } else {
        stringResource(R.string.computers_limit_networks, networks.joinToString())
    }
    FamiliarText(text, role = TextRole.Meta, colour = FamiliarTheme.palette.accent.warning)
}
