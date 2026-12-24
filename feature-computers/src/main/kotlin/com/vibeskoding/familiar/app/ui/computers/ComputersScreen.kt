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
import com.vibeskoding.familiar.app.presentation.computers.ComputersUi
import com.vibeskoding.familiar.app.presentation.computers.HealthUi
import com.vibeskoding.familiar.core.computer.Computer
import com.vibeskoding.familiar.core.connection.ConnectionState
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

/** Every computer with the state of its connection, this phone's key, and the log of US-057.5. */
@Composable
fun ComputersScreen(ui: ComputersUi, health: HealthUi, actions: ComputersActions, modifier: Modifier = Modifier) {
    var removing by rememberSaveable { mutableLongStateOf(NONE) }
    Panel(
        title = stringResource(R.string.computers),
        modifier = modifier,
        actions = {
            FamiliarButton(stringResource(R.string.back), actions.back)
            FamiliarButton(
                label = stringResource(R.string.add_computer),
                onClick = actions.add,
                weight = ButtonWeight.Primary,
                icon = FamiliarIcon.Add,
            )
        },
    ) {
        health.unseen?.let { BackgroundStopNotice(it, actions.putStopAway) }
        if (ui.computers is ComputersState.Unavailable) FamiliarText(stringResource(R.string.store_unavailable))
        (ui.computers as? ComputersState.Loaded)?.computers.orEmpty().forEach { computer ->
            ComputerRow(
                computer = computer,
                state = ui.states[computer.id] ?: ConnectionState.Idle,
                onOpen = { actions.open(computer) },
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
        PhoneKeyBlock(ui.phoneKey, actions.text) { it.line }
        ConnectionHealth(health.stops)
    }
}

@Composable
private fun ComputerRow(computer: Computer, state: ConnectionState, onOpen: () -> Unit, onRemove: () -> Unit) {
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
            FamiliarText(wordOf(state), role = TextRole.Meta)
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
