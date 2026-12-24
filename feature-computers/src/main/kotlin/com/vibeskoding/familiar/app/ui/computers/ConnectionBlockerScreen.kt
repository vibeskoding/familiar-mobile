package com.vibeskoding.familiar.app.ui.computers

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import com.vibeskoding.familiar.app.presentation.computers.ConnectionBlocker
import com.vibeskoding.familiar.core.computer.Computer
import com.vibeskoding.familiar.ui.system.R
import com.vibeskoding.familiar.ui.system.component.ButtonWeight
import com.vibeskoding.familiar.ui.system.component.CodeBlock
import com.vibeskoding.familiar.ui.system.component.FamiliarButton
import com.vibeskoding.familiar.ui.system.component.FamiliarText
import com.vibeskoding.familiar.ui.system.theme.FamiliarTheme
import com.vibeskoding.familiar.ui.system.theme.TextRole

/** What the person has to do before the app can connect; nothing happens in the background meanwhile. */
@Composable
internal fun ConnectionBlockerScreen(ui: BlockerUi, actions: DetailsActions, modifier: Modifier = Modifier) {
    when (val blocker = ui.blocker) {
        is ConnectionBlocker.VerifyIdentity -> VerifyIdentity(blocker, ui, actions, modifier)

        is ConnectionBlocker.IdentityChanged -> IdentityChanged(blocker, ui.computer, actions.leave, modifier)

        ConnectionBlocker.AllowPhone -> AllowPhone(ui, actions, modifier)

        is ConnectionBlocker.OutdatedServer -> Stopped(
            computer = ui.computer,
            heading = stringResource(R.string.outdated_title),
            body = stringResource(R.string.outdated_body, blocker.offered),
            actions = actions,
            modifier = modifier,
        )

        ConnectionBlocker.NoPhoneKey -> Stopped(
            computer = ui.computer,
            heading = stringResource(R.string.phone_key),
            body = stringResource(R.string.phone_key_unavailable),
            actions = actions,
            modifier = modifier,
        )
    }
}

/** First contact (US-004). Neither button has the focus, so Enter cannot trust by accident. */
@Composable
private fun VerifyIdentity(
    blocker: ConnectionBlocker.VerifyIdentity,
    ui: BlockerUi,
    actions: DetailsActions,
    modifier: Modifier,
) {
    Panel(
        title = ui.computer.label,
        modifier = modifier,
        onBack = actions.leave,
        heading = stringResource(R.string.verify_title),
        actions = {
            FamiliarButton(stringResource(R.string.cancel), actions.leave)
            FamiliarButton(
                label = stringResource(R.string.trust_and_connect),
                onClick = { actions.trust(blocker) },
                weight = ButtonWeight.Primary,
            )
        },
    ) {
        if (ui.notStored) {
            FamiliarText(stringResource(R.string.problem_storage), colour = FamiliarTheme.palette.accent.danger)
        }
        FamiliarText(stringResource(R.string.verify_body, addressOf(ui.computer)))
        CodeBlock(blocker.fingerprint)
        FamiliarText(stringResource(R.string.verify_compare))
        CopyableBlock(blocker.checkCommand, actions.text.copy)
        FamiliarText(stringResource(R.string.verify_warning))
    }
}

/** A hard stop (US-006): the only way on is to leave. */
@Composable
private fun IdentityChanged(
    blocker: ConnectionBlocker.IdentityChanged,
    computer: Computer,
    onLeave: () -> Unit,
    modifier: Modifier,
) {
    Panel(
        title = computer.label,
        modifier = modifier,
        heading = stringResource(R.string.changed_title),
        actions = { FamiliarButton(stringResource(R.string.computers), onLeave) },
    ) {
        FamiliarText(
            text = stringResource(R.string.changed_body, addressOf(computer)),
            colour = FamiliarTheme.palette.accent.danger,
        )
        FamiliarText(stringResource(R.string.changed_saved), role = TextRole.Section)
        CodeBlock(blocker.pinnedFingerprint)
        FamiliarText(stringResource(R.string.changed_offered), role = TextRole.Section)
        CodeBlock(blocker.offeredFingerprint)
        FamiliarText(stringResource(R.string.changed_causes))
        FamiliarText(stringResource(R.string.changed_what_now))
    }
}

/** The computer does not know this phone's key yet (US-003.2). */
@Composable
private fun AllowPhone(ui: BlockerUi, actions: DetailsActions, modifier: Modifier) {
    val username = ui.computer.address.username
    Panel(
        title = ui.computer.label,
        modifier = modifier,
        onBack = actions.leave,
        heading = stringResource(R.string.allow_title),
        actions = {
            FamiliarButton(stringResource(R.string.allow_done), actions.retry, weight = ButtonWeight.Primary)
        },
    ) {
        if (ui.ranCommand) {
            FamiliarText(stringResource(R.string.allow_again, username), colour = FamiliarTheme.palette.accent.danger)
        }
        FamiliarText(stringResource(R.string.allow_body, username, ui.computer.label))
        PhoneKeyBlock(ui.phoneKey, actions.text) { it.command }
        FamiliarText(stringResource(R.string.allow_how), colour = FamiliarTheme.palette.surface.foregroundMuted)
    }
}

@Composable
private fun Stopped(computer: Computer, heading: String, body: String, actions: DetailsActions, modifier: Modifier) {
    Panel(
        title = computer.label,
        modifier = modifier,
        onBack = actions.leave,
        heading = heading,
        actions = {
            FamiliarButton(stringResource(R.string.retry_now), actions.retry, weight = ButtonWeight.Primary)
        },
    ) { FamiliarText(body) }
}

internal fun addressOf(computer: Computer): String = with(computer.address) { "$host:$port" }
