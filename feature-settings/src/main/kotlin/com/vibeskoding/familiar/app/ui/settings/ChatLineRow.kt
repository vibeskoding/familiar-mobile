package com.vibeskoding.familiar.app.ui.settings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import com.vibeskoding.familiar.app.presentation.settings.SettingsRow
import com.vibeskoding.familiar.app.settings.R
import com.vibeskoding.familiar.core.design.SpacingTokens
import com.vibeskoding.familiar.core.settings.ChatLineHeight
import com.vibeskoding.familiar.core.settings.LineHeightChoice
import com.vibeskoding.familiar.ui.system.component.FamiliarButton
import com.vibeskoding.familiar.ui.system.component.FamiliarIconImage
import com.vibeskoding.familiar.ui.system.component.FamiliarText
import com.vibeskoding.familiar.ui.system.component.SliderTexts
import com.vibeskoding.familiar.ui.system.component.StepSlider
import com.vibeskoding.familiar.ui.system.theme.FamiliarTheme
import com.vibeskoding.familiar.ui.system.theme.TextRole
import com.vibeskoding.familiar.ui.system.theme.toComposeDp

/**
 * The line height of the chat (US-227): a slider over every value, a way back to the value of the density, and two
 * lines of a reply as they would look.
 */
@Composable
internal fun ChatLineRow(row: SettingsRow.Slider, actions: SettingsActions) {
    val texts = textsOf(row.item)
    val muted = FamiliarTheme.palette.surface.foregroundMuted
    val chosen = ChatLineHeight.of(row.stored)
    val shown = chosen ?: ChatLineHeight.FOLLOWED
    val value = if (chosen == null) {
        stringResource(R.string.settings_chat_line_follows)
    } else {
        stringResource(R.string.settings_chat_line_value, chosen)
    }
    val name = stringResource(texts.title)
    Row(
        modifier = Modifier.fillMaxWidth().padding(SpacingTokens.padding.toComposeDp()),
        horizontalArrangement = Arrangement.spacedBy(SpacingTokens.s3.toComposeDp()),
    ) {
        FamiliarIconImage(texts.icon, label = null, colour = muted)
        Column(Modifier.weight(1f), Arrangement.spacedBy(SpacingTokens.s2.toComposeDp())) {
            FamiliarText(name, role = TextRole.Row)
            Row(
                horizontalArrangement = Arrangement.spacedBy(SpacingTokens.s3.toComposeDp()),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                FamiliarText(value, Modifier.weight(1f), role = TextRole.Meta, colour = muted)
                if (chosen != null) {
                    FamiliarButton(stringResource(R.string.settings_chat_line_reset), { actions.slide(row.item, "") })
                }
            }
            StepSlider(
                count = ChatLineHeight.keys.size,
                index = LineHeightChoice.of(row.stored).ordinal,
                onIndex = { actions.slide(row.item, ChatLineHeight.keys[it]) },
                texts = SliderTexts(name, value),
            )
            Sample(shown)
            texts.help?.let { FamiliarText(stringResource(it), role = TextRole.Meta, colour = muted) }
        }
    }
}

@Composable
private fun Sample(lineHeight: Float) {
    FamiliarTheme(FamiliarTheme.palette, FamiliarTheme.density, lineHeight) {
        FamiliarText(stringResource(R.string.settings_chat_line_sample), role = TextRole.Chat)
    }
}
