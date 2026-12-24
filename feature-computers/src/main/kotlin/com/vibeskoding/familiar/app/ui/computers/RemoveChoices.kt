package com.vibeskoding.familiar.app.ui.computers

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import com.vibeskoding.familiar.app.computers.R
import com.vibeskoding.familiar.app.presentation.computers.PhoneKeyState
import com.vibeskoding.familiar.app.presentation.computers.RemovalReport
import com.vibeskoding.familiar.core.computer.Computer
import com.vibeskoding.familiar.core.computer.KeyRemoval
import com.vibeskoding.familiar.core.design.IconTokens
import com.vibeskoding.familiar.core.design.SpacingTokens
import com.vibeskoding.familiar.ui.system.component.CheckRow
import com.vibeskoding.familiar.ui.system.component.FamiliarButton
import com.vibeskoding.familiar.ui.system.component.FamiliarText
import com.vibeskoding.familiar.ui.system.component.RowTexts
import com.vibeskoding.familiar.ui.system.icons.ActionIcons
import com.vibeskoding.familiar.ui.system.icons.UiAction
import com.vibeskoding.familiar.ui.system.theme.toComposeDp
import com.vibeskoding.familiar.ui.system.R as SystemR

/** What the question to remove a computer needs beside the computer. */
internal class RemoveChoices(val isConnected: Boolean, val phoneKey: PhoneKeyState, val actions: ComputersActions)

/**
 * The question before a computer is removed. While it is connected the key can be taken off it too (US-009.2); else
 * the line that stays there is shown, to delete it by hand (US-009.3).
 */
@Composable
internal fun RemoveQuestion(computer: Computer, choices: RemoveChoices, onKeep: () -> Unit) {
    val indent = IconTokens.bar.toComposeDp() + SpacingTokens.rowIcon.toComposeDp()
    var isKeyToo by rememberSaveable(computer.id) { mutableStateOf(true) }
    Column(Modifier.fillMaxWidth().padding(start = indent)) {
        if (choices.isConnected) {
            FamiliarText(stringResource(R.string.computers_remove_forget, computer.label))
            CheckRow(RowTexts(stringResource(R.string.computers_remove_key)), isKeyToo, { isKeyToo = it })
        } else {
            FamiliarText(stringResource(SystemR.string.remove_explained, computer.label))
            PhoneKeyBlock(choices.phoneKey, choices.actions.text) { it.line }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(SpacingTokens.cardButtonGap.toComposeDp())) {
            FamiliarButton(stringResource(SystemR.string.cancel), onKeep)
            FamiliarButton(
                label = stringResource(SystemR.string.remove_confirm),
                onClick = {
                    val remove = if (choices.isConnected && isKeyToo) {
                        choices.actions.removeWithKey
                    } else {
                        choices.actions.remove
                    }
                    remove(computer)
                },
                icon = ActionIcons.of(UiAction.Delete),
            )
        }
    }
}

/** What the removal did, until the person has read it. */
@Composable
internal fun RemovalNotice(report: RemovalReport, onPutAway: () -> Unit) {
    val name = report.computer
    val text = when (val result = report.result) {
        KeyRemoval.Removed -> stringResource(R.string.computers_removed_key, name)
        KeyRemoval.StillSignsIn -> stringResource(R.string.computers_remove_still_signs_in, name)
        KeyRemoval.Unchecked -> stringResource(R.string.computers_remove_unchecked, name)
        is KeyRemoval.Conflict -> stringResource(R.string.computers_remove_conflict, name, result.backup)
        KeyRemoval.Failed -> stringResource(R.string.computers_remove_failed, name)
    }
    Column(Modifier.fillMaxWidth()) {
        FamiliarText(text)
        FamiliarButton(stringResource(R.string.computers_put_away), onPutAway)
    }
}
