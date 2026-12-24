package com.vibeskoding.familiar.app.ui.computers

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import com.vibeskoding.familiar.app.computers.R
import com.vibeskoding.familiar.app.presentation.computers.ConnectionBlocker
import com.vibeskoding.familiar.ui.system.component.CodeBlock
import com.vibeskoding.familiar.ui.system.component.ErrorLine
import com.vibeskoding.familiar.ui.system.component.FamiliarButton
import com.vibeskoding.familiar.ui.system.component.FamiliarText
import com.vibeskoding.familiar.ui.system.theme.FamiliarTheme
import com.vibeskoding.familiar.ui.system.theme.TextRole
import com.vibeskoding.familiar.ui.system.R as SystemR

/** Where the person is on the way from the stop to a replaced key. */
private enum class Replacing { No, Comparing, Confirming }

/**
 * A hard stop (US-006): nothing connects. The one way to a new key is small, asks twice and shows what to compare
 * (US-006.5). No button has the focus, so Enter replaces nothing by accident.
 */
@Composable
internal fun IdentityChanged(
    blocker: ConnectionBlocker.IdentityChanged,
    ui: BlockerUi,
    actions: DetailsActions,
    modifier: Modifier = Modifier,
) {
    var replacing by rememberSaveable { mutableStateOf(Replacing.No) }
    val cancel: @Composable () -> Unit = {
        FamiliarButton(stringResource(SystemR.string.cancel), { replacing = Replacing.No })
    }
    val replace = actions.replaceKey
    when (if (replace == null) Replacing.No else replacing) {
        Replacing.No -> Stop(blocker, ui, actions, modifier) { replacing = Replacing.Comparing }

        Replacing.Comparing -> Panel(
            title = ui.computer.label,
            modifier = modifier,
            heading = stringResource(R.string.computers_replace_title),
            actions = {
                cancel()
                FamiliarButton(stringResource(R.string.computers_replace_match), { replacing = Replacing.Confirming })
            },
        ) {
            FamiliarText(stringResource(R.string.computers_replace_when))
            CopyableBlock(blocker.checkCommand, actions.text.copy)
            FamiliarText(stringResource(SystemR.string.changed_offered), role = TextRole.Section)
            CodeBlock(blocker.offeredFingerprint)
        }

        Replacing.Confirming -> Panel(
            title = ui.computer.label,
            modifier = modifier,
            heading = stringResource(R.string.computers_replace_confirm_title),
            actions = {
                cancel()
                FamiliarButton(stringResource(R.string.computers_replace_confirm), { replace?.invoke(blocker) })
            },
        ) {
            if (ui.notStored) ErrorLine(stringResource(SystemR.string.problem_storage))
            FamiliarText(stringResource(R.string.computers_replace_effect, addressOf(ui.computer)))
            Fingerprints(blocker)
        }
    }
}

@Composable
private fun Stop(
    blocker: ConnectionBlocker.IdentityChanged,
    ui: BlockerUi,
    actions: DetailsActions,
    modifier: Modifier,
    onReplace: () -> Unit,
) {
    Panel(
        title = ui.computer.label,
        modifier = modifier,
        heading = stringResource(SystemR.string.changed_title),
        actions = {
            if (actions.replaceKey != null) {
                FamiliarButton(stringResource(R.string.computers_replace_how), onReplace)
            }
            FamiliarButton(stringResource(SystemR.string.computers), actions.leave)
        },
    ) {
        FamiliarText(
            text = stringResource(SystemR.string.changed_body, addressOf(ui.computer)),
            colour = FamiliarTheme.palette.accent.danger,
        )
        Fingerprints(blocker)
        FamiliarText(stringResource(SystemR.string.changed_causes))
        FamiliarText(stringResource(SystemR.string.changed_what_now))
    }
}

@Composable
private fun Fingerprints(blocker: ConnectionBlocker.IdentityChanged) {
    FamiliarText(stringResource(SystemR.string.changed_saved), role = TextRole.Section)
    CodeBlock(blocker.pinnedFingerprint)
    FamiliarText(stringResource(SystemR.string.changed_offered), role = TextRole.Section)
    CodeBlock(blocker.offeredFingerprint)
}
