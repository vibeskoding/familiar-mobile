package com.vibeskoding.familiar.app.ui.computers

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import com.vibeskoding.familiar.app.presentation.computers.PhoneKeyState
import com.vibeskoding.familiar.app.ui.home.HomeActions
import com.vibeskoding.familiar.core.design.SpacingTokens
import com.vibeskoding.familiar.ui.system.R
import com.vibeskoding.familiar.ui.system.component.CodeBlock
import com.vibeskoding.familiar.ui.system.component.FamiliarButton
import com.vibeskoding.familiar.ui.system.component.FamiliarText
import com.vibeskoding.familiar.ui.system.icons.ActionIcons
import com.vibeskoding.familiar.ui.system.icons.FamiliarIcon
import com.vibeskoding.familiar.ui.system.icons.UiAction
import com.vibeskoding.familiar.ui.system.theme.FamiliarTheme
import com.vibeskoding.familiar.ui.system.theme.toComposeDp

/** A text for the computer with Copy, and Share where the user has to carry it there. */
@Composable
fun CopyableBlock(
    text: String,
    copy: (String) -> Unit,
    modifier: Modifier = Modifier,
    share: ((String) -> Unit)? = null,
) {
    var copied by remember(text) { mutableStateOf(false) }
    Column(modifier) {
        CodeBlock(text)
        Row(horizontalArrangement = Arrangement.spacedBy(SpacingTokens.s2.toComposeDp())) {
            FamiliarButton(
                label = stringResource(if (copied) R.string.copied else R.string.copy),
                onClick = {
                    copy(text)
                    copied = true
                },
                icon = if (copied) FamiliarIcon.Check else ActionIcons.of(UiAction.Copy),
            )
            share?.let {
                FamiliarButton(stringResource(R.string.share), { it(text) }, icon = ActionIcons.of(UiAction.Share))
            }
        }
    }
}

/** This phone's key, once it exists, as [text] picks it: the bare line or the command that installs it. */
@Composable
fun PhoneKeyBlock(key: PhoneKeyState, actions: HomeActions, text: (PhoneKeyState.Ready) -> String) {
    LaunchedEffect(Unit) { actions.loadPhoneKey() }
    when (key) {
        PhoneKeyState.Creating -> FamiliarText(stringResource(R.string.phone_key_creating))

        PhoneKeyState.Unavailable ->
            FamiliarText(stringResource(R.string.phone_key_unavailable), colour = FamiliarTheme.palette.accent.danger)

        is PhoneKeyState.Ready -> CopyableBlock(text(key), actions.copy, share = actions.share)
    }
}
