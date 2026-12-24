package com.vibeskoding.familiar.app.ui.sessions

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import com.vibeskoding.familiar.app.presentation.computers.PhoneKeyState
import com.vibeskoding.familiar.app.presentation.sessions.Blocker
import com.vibeskoding.familiar.app.presentation.sessions.SessionsUi
import com.vibeskoding.familiar.app.ui.computers.CopyableBlock
import com.vibeskoding.familiar.app.ui.computers.PhoneKeyBlock
import com.vibeskoding.familiar.app.ui.home.HomeActions
import com.vibeskoding.familiar.app.ui.home.Panel
import com.vibeskoding.familiar.core.computer.Computer
import com.vibeskoding.familiar.ui.system.R
import com.vibeskoding.familiar.ui.system.component.ButtonWeight
import com.vibeskoding.familiar.ui.system.component.CodeBlock
import com.vibeskoding.familiar.ui.system.component.FamiliarButton
import com.vibeskoding.familiar.ui.system.component.FamiliarText
import com.vibeskoding.familiar.ui.system.theme.FamiliarTheme
import com.vibeskoding.familiar.ui.system.theme.TextRole

/** What the user has to do before the app can connect; nothing happens in the background meanwhile. */
@Composable
fun BlockerScreen(
    ui: SessionsUi,
    phoneKey: PhoneKeyState,
    actions: HomeActions,
    onLeave: () -> Unit,
    modifier: Modifier = Modifier,
) {
    when (val blocker = ui.blocker) {
        null -> Unit

        is Blocker.VerifyIdentity -> VerifyIdentity(blocker, ui.computer, actions, onLeave, modifier)

        is Blocker.IdentityChanged -> IdentityChanged(blocker, ui.computer, onLeave, modifier)

        is Blocker.AllowPhone -> AllowPhone(blocker, ui.computer, phoneKey, actions, modifier)

        is Blocker.OutdatedServer -> Stopped(
            title = stringResource(R.string.outdated_title),
            body = stringResource(R.string.outdated_body, blocker.offered),
            actions = actions,
            modifier = modifier,
        )

        Blocker.NoPhoneKey -> Stopped(
            title = stringResource(R.string.phone_key),
            body = stringResource(R.string.phone_key_unavailable),
            actions = actions,
            modifier = modifier,
        )
    }
}

/** First contact (US-004). Neither button has the focus, so Enter cannot trust by accident. */
@Composable
private fun VerifyIdentity(
    blocker: Blocker.VerifyIdentity,
    computer: Computer,
    actions: HomeActions,
    onLeave: () -> Unit,
    modifier: Modifier,
) {
    Panel(
        title = stringResource(R.string.verify_title),
        modifier = modifier,
        actions = {
            FamiliarButton(stringResource(R.string.cancel), onLeave)
            FamiliarButton(
                label = stringResource(R.string.trust_and_connect),
                onClick = actions.trustIdentity,
                weight = ButtonWeight.Primary,
            )
        },
    ) {
        FamiliarText(stringResource(R.string.verify_body, addressOf(computer)))
        CodeBlock(blocker.fingerprint)
        FamiliarText(stringResource(R.string.verify_compare))
        CopyableBlock(blocker.checkCommand, actions.copy)
        FamiliarText(stringResource(R.string.verify_warning))
    }
}

/** A hard stop (US-006): the only way on is to leave. */
@Composable
private fun IdentityChanged(
    blocker: Blocker.IdentityChanged,
    computer: Computer,
    onLeave: () -> Unit,
    modifier: Modifier,
) {
    Panel(
        title = stringResource(R.string.changed_title),
        modifier = modifier,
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
private fun AllowPhone(
    blocker: Blocker.AllowPhone,
    computer: Computer,
    phoneKey: PhoneKeyState,
    actions: HomeActions,
    modifier: Modifier,
) {
    val username = computer.address.username
    Panel(
        title = stringResource(R.string.allow_title),
        modifier = modifier,
        actions = {
            FamiliarButton(stringResource(R.string.allow_done), actions.refresh, weight = ButtonWeight.Primary)
        },
    ) {
        if (blocker.refusals > 1) {
            FamiliarText(stringResource(R.string.allow_again, username), colour = FamiliarTheme.palette.accent.danger)
        }
        FamiliarText(stringResource(R.string.allow_body, username, computer.label))
        PhoneKeyBlock(phoneKey, actions) { it.command }
        FamiliarText(stringResource(R.string.allow_how), colour = FamiliarTheme.palette.surface.foregroundMuted)
    }
}

@Composable
private fun Stopped(title: String, body: String, actions: HomeActions, modifier: Modifier) {
    Panel(
        title = title,
        modifier = modifier,
        actions = {
            FamiliarButton(stringResource(R.string.retry_now), actions.refresh, weight = ButtonWeight.Primary)
        },
    ) { FamiliarText(body) }
}

private fun addressOf(computer: Computer): String = with(computer.address) { "$host:$port" }
