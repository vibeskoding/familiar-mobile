package com.vibeskoding.familiar.app.ui.computers

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import com.vibeskoding.familiar.app.presentation.computers.ComputersState
import com.vibeskoding.familiar.app.presentation.home.HomeUi
import com.vibeskoding.familiar.app.ui.home.HomeActions
import com.vibeskoding.familiar.app.ui.home.Panel
import com.vibeskoding.familiar.core.computer.Computer
import com.vibeskoding.familiar.core.design.IconTokens
import com.vibeskoding.familiar.core.design.RowTokens
import com.vibeskoding.familiar.core.design.SpacingTokens
import com.vibeskoding.familiar.ui.system.R
import com.vibeskoding.familiar.ui.system.component.ButtonWeight
import com.vibeskoding.familiar.ui.system.component.FamiliarButton
import com.vibeskoding.familiar.ui.system.component.FamiliarIconImage
import com.vibeskoding.familiar.ui.system.component.FamiliarText
import com.vibeskoding.familiar.ui.system.component.IconAction
import com.vibeskoding.familiar.ui.system.icons.ActionIcons
import com.vibeskoding.familiar.ui.system.icons.FamiliarIcon
import com.vibeskoding.familiar.ui.system.icons.UiAction
import com.vibeskoding.familiar.ui.system.theme.FamiliarTheme
import com.vibeskoding.familiar.ui.system.theme.TextRole
import com.vibeskoding.familiar.ui.system.theme.toComposeDp

private const val NONE = 0L

/** Every computer of this phone, and this phone's key (US-009, US-003). */
@Composable
fun ComputersScreen(
    ui: HomeUi,
    actions: HomeActions,
    onAdd: () -> Unit,
    onClose: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var removing by rememberSaveable { mutableLongStateOf(NONE) }
    Panel(
        title = stringResource(R.string.computers),
        modifier = modifier,
        actions = {
            FamiliarButton(stringResource(R.string.back), onClose)
            FamiliarButton(
                label = stringResource(R.string.add_computer),
                onClick = onAdd,
                weight = ButtonWeight.Primary,
                icon = FamiliarIcon.Add,
            )
        },
    ) {
        (ui.computers as? ComputersState.Loaded)?.computers.orEmpty().forEach { computer ->
            ComputerRow(
                computer = computer,
                onScreen = computer.id == ui.sessions?.computer?.id,
                onOpen = {
                    actions.select(computer)
                    onClose()
                },
                onRemove = { removing = computer.id },
            )
            if (removing == computer.id) {
                RemoveQuestion(computer, onKeep = { removing = NONE }, onRemove = { actions.remove(computer) })
            }
        }
        FamiliarText(stringResource(R.string.phone_key), Modifier.semantics { heading() }, TextRole.Row)
        FamiliarText(
            text = stringResource(R.string.phone_key_explained),
            colour = FamiliarTheme.palette.surface.foregroundMuted,
        )
        PhoneKeyBlock(ui.phoneKey, actions) { it.line }
    }
}

@Composable
private fun ComputerRow(computer: Computer, onScreen: Boolean, onOpen: () -> Unit, onRemove: () -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Row(
            modifier = Modifier
                .weight(1f)
                .clickable(role = Role.Button, onClick = onOpen)
                .heightIn(min = RowTokens.sessionTwoLineCompact.toComposeDp()),
            horizontalArrangement = Arrangement.spacedBy(SpacingTokens.s3.toComposeDp()),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            FamiliarIconImage(ActionIcons.of(UiAction.Computers), label = null, size = IconTokens.bar)
            Column(Modifier.weight(1f)) {
                FamiliarText(computer.label, role = TextRole.Row, maxLines = 2)
                FamiliarText(
                    text = with(computer.address) { "$username@$host:$port" },
                    role = TextRole.Meta,
                    colour = FamiliarTheme.palette.surface.foregroundMuted,
                )
            }
            if (onScreen) FamiliarText(stringResource(R.string.computer_on_screen), role = TextRole.Meta)
        }
        IconAction(UiAction.Delete, stringResource(R.string.remove), onRemove)
    }
}

@Composable
private fun RemoveQuestion(computer: Computer, onKeep: () -> Unit, onRemove: () -> Unit) {
    Column(Modifier.fillMaxWidth().padding(start = SpacingTokens.s7.toComposeDp())) {
        FamiliarText(stringResource(R.string.remove_explained, computer.label))
        Row(horizontalArrangement = Arrangement.spacedBy(SpacingTokens.s2.toComposeDp())) {
            FamiliarButton(stringResource(R.string.cancel), onKeep)
            FamiliarButton(stringResource(R.string.remove_confirm), onRemove, icon = ActionIcons.of(UiAction.Delete))
        }
    }
}
