package com.vibeskoding.familiar.app.ui.settings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import com.vibeskoding.familiar.app.presentation.settings.SettingsRow
import com.vibeskoding.familiar.app.settings.R
import com.vibeskoding.familiar.app.ui.update.UpdateRows
import com.vibeskoding.familiar.core.design.SpacingTokens
import com.vibeskoding.familiar.core.format.formatBytes
import com.vibeskoding.familiar.ui.system.component.ActionRow
import com.vibeskoding.familiar.ui.system.component.FamiliarIconImage
import com.vibeskoding.familiar.ui.system.component.FamiliarText
import com.vibeskoding.familiar.ui.system.component.RowTexts
import com.vibeskoding.familiar.ui.system.component.Segment
import com.vibeskoding.familiar.ui.system.component.SegmentedRow
import com.vibeskoding.familiar.ui.system.component.SwitchRow
import com.vibeskoding.familiar.ui.system.icons.ActionIcons
import com.vibeskoding.familiar.ui.system.icons.UiAction
import com.vibeskoding.familiar.ui.system.theme.FamiliarTheme
import com.vibeskoding.familiar.ui.system.theme.TextRole
import com.vibeskoding.familiar.ui.system.theme.toComposeDp

@Composable
internal fun ItemTexts.toRow(): RowTexts = RowTexts(stringResource(title), help?.let { stringResource(it) }, icon)

/** One row of a category. [ask] takes the changes that need a second look first. */
@Composable
internal fun SettingsRowView(row: SettingsRow, actions: SettingsActions, ask: (Question) -> Unit) {
    when (row) {
        is SettingsRow.Switch -> SwitchRow(
            texts = textsOf(row.item).toRow(),
            checked = row.on,
            onChange = { on ->
                if (Question.needed(row.item, on)) ask(Question.TurnOffLock) else actions.switch(row.item, on)
            },
        )

        is SettingsRow.Choice -> ChoiceRow(row, actions)

        is SettingsRow.Slider -> ChatLineRow(row, actions)

        is SettingsRow.Place -> ActionRow(textsOf(row.item).toRow(), onClick = { actions.moves.open(row.item) })

        is SettingsRow.Updates -> UpdateRows(row.updates, row.isCheckOn, actions.updates)

        is SettingsRow.Clear -> ActionRow(clearTexts(row), onClick = { ask(Question.ClearCache(row.computer)) })
    }
}

@Composable
private fun clearTexts(row: SettingsRow.Clear): RowTexts {
    val computer = row.computer
    val size = row.sizeBytes?.let { stringResource(R.string.settings_clear_size, formatBytes(it)) }
    return if (computer == null) {
        RowTexts(
            title = stringResource(R.string.settings_clear_all),
            help = listOfNotNull(size, stringResource(R.string.settings_clear_help)).joinToString(" "),
            icon = ActionIcons.of(UiAction.Delete),
        )
    } else {
        RowTexts(stringResource(R.string.settings_clear_one, computer.label), size, ActionIcons.of(UiAction.Computers))
    }
}

/** The name of the choice, the choices side by side, and what the chosen one means. */
@Composable
private fun ChoiceRow(row: SettingsRow.Choice, actions: SettingsActions) {
    val muted = FamiliarTheme.palette.surface.foregroundMuted
    ControlRow(textsOf(row.item)) {
        SegmentedRow(
            segments = row.item.choices.map { Segment(it.key, stringResource(textsOf(it).label)) },
            selected = row.chosen,
            onSelect = { key -> actions.choose(row.item, row.item.choices.first { it.key == key }) },
        )
        row.item.choices.firstOrNull { it.key == row.chosen }?.let { chosen ->
            FamiliarText(stringResource(textsOf(chosen).meaning), role = TextRole.Meta, colour = muted)
        }
    }
}

/** A row whose control stands below its name: the icon at the side, then the title and [control]. */
@Composable
internal fun ControlRow(texts: ItemTexts, control: @Composable ColumnScope.() -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(SpacingTokens.padding.toComposeDp()),
        horizontalArrangement = Arrangement.spacedBy(SpacingTokens.s3.toComposeDp()),
    ) {
        FamiliarIconImage(texts.icon, label = null, colour = FamiliarTheme.palette.surface.foregroundMuted)
        Column(Modifier.weight(1f), Arrangement.spacedBy(SpacingTokens.block.toComposeDp())) {
            FamiliarText(stringResource(texts.title), role = TextRole.Row)
            control()
        }
    }
}
