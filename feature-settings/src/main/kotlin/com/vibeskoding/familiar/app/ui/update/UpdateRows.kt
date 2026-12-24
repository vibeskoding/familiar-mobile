package com.vibeskoding.familiar.app.ui.update

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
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
import com.vibeskoding.familiar.app.presentation.update.LiveUpdates
import com.vibeskoding.familiar.app.presentation.update.UpdatesUi
import com.vibeskoding.familiar.app.presentation.update.nextStep
import com.vibeskoding.familiar.app.settings.R
import com.vibeskoding.familiar.core.design.SpacingTokens
import com.vibeskoding.familiar.core.update.UpdateState
import com.vibeskoding.familiar.ui.system.component.ButtonWeight
import com.vibeskoding.familiar.ui.system.component.FamiliarButton
import com.vibeskoding.familiar.ui.system.component.FamiliarText
import com.vibeskoding.familiar.ui.system.icons.ActionIcons
import com.vibeskoding.familiar.ui.system.icons.UiAction
import com.vibeskoding.familiar.ui.system.theme.TextRole
import com.vibeskoding.familiar.ui.system.theme.toComposeDp

/** The version, where its update is, and the next step (SC-40 as a part of the settings page). */
@Composable
internal fun UpdateRows(ui: UpdatesUi, isCheckOn: Boolean, actions: UpdateActions) {
    Column(
        modifier = Modifier.fillMaxWidth().padding(SpacingTokens.padding.toComposeDp()),
        verticalArrangement = Arrangement.spacedBy(SpacingTokens.gapBlock.toComposeDp()),
    ) {
        FamiliarText(
            text = stringResource(R.string.settings_update_version, ui.version.name, ui.version.build),
            role = TextRole.Row,
        )
        val live = ui.live
        if (live == null) {
            FamiliarText(stringResource(R.string.settings_update_off_build))
        } else {
            UpdateSteps(actions) { take ->
                FamiliarText(
                    text = statusOf(live),
                    modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
                )
                FlowRow(horizontalArrangement = Arrangement.spacedBy(SpacingTokens.cardButtonGap.toComposeDp())) {
                    live.nextStep()?.let { next ->
                        FamiliarButton(labelOf(next), { take(next) }, weight = ButtonWeight.Primary)
                    }
                    CheckButton(live, isCheckOn, actions.check)
                }
            }
            Notes(live)
        }
    }
}

@Composable
private fun CheckButton(live: LiveUpdates, isCheckOn: Boolean, onCheck: () -> Unit) = FamiliarButton(
    label = stringResource(R.string.settings_update_check),
    onClick = onCheck,
    enabled = isCheckOn && !live.isBusy(),
    icon = ActionIcons.of(UiAction.Refresh),
)

private fun LiveUpdates.isBusy(): Boolean =
    state is UpdateState.Checking || state is UpdateState.Downloading || state is UpdateState.Installing

/** "What's new" of the running version; closed until the person opens it. */
@Composable
private fun Notes(live: LiveUpdates) {
    val notes = live.notes ?: return
    var isOpen by rememberSaveable { mutableStateOf(false) }
    FamiliarButton(
        label = stringResource(R.string.settings_update_notes, notes.versionName),
        onClick = { isOpen = !isOpen },
        icon = ActionIcons.of(UiAction.Details),
    )
    if (isOpen) FamiliarText(notes.text)
}
