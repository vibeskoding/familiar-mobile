package com.vibeskoding.familiar.app.ui.composer

import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.res.stringResource
import com.vibeskoding.familiar.app.composer.R
import com.vibeskoding.familiar.core.compose.OutgoingPrompt
import com.vibeskoding.familiar.core.compose.bareCommandOf
import com.vibeskoding.familiar.core.compose.promptText
import com.vibeskoding.familiar.core.design.SpacingTokens
import com.vibeskoding.familiar.ui.system.component.ButtonWeight
import com.vibeskoding.familiar.ui.system.component.ContentSheet
import com.vibeskoding.familiar.ui.system.component.FamiliarButton
import com.vibeskoding.familiar.ui.system.component.FamiliarText
import com.vibeskoding.familiar.ui.system.theme.toComposeDp

/**
 * Changes the text of a waiting message (US-184.3). [current] is null or on its way once it left the queue: then the
 * text can still be copied, but not saved.
 */
@Composable
internal fun EditQueuedMessage(
    original: String,
    current: OutgoingPrompt?,
    onSave: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    val field = rememberTextFieldState(original)
    val focus = remember { FocusRequester() }
    val interaction = remember { MutableInteractionSource() }
    val gone = current == null || current.inFlight
    val text = promptText(field.text)
    // A shell command is meant to run; only a message must not turn into one (US-174) or into a side question.
    val bar = current?.copy(text = text)?.bar
    // A bare command opens a screen on the computer; the box answers it, a waiting message cannot turn into one.
    val refusal = bar?.let(::textOf) ?: R.string.composer_edit_command.takeIf { bareCommandOf(text) != null }
    val title = stringResource(R.string.composer_edit_title)
    ContentSheet(title, onDismiss) {
        Column(
            modifier = Modifier.fillMaxWidth().padding(SpacingTokens.padding.toComposeDp()),
            verticalArrangement = Arrangement.spacedBy(SpacingTokens.s3.toComposeDp()),
        ) {
            if (gone) FamiliarText(stringResource(R.string.composer_already_sent))
            refusal?.let { FamiliarText(stringResource(it)) }
            MessageField(
                state = field,
                texts = MessageFieldTexts(title, placeholder = ""),
                enterSends = false,
                onSend = {},
                interaction = interaction,
                modifier = Modifier.focusRequester(focus),
            )
            val gap = SpacingTokens.cardButtonGap.toComposeDp()
            FlowRow(Modifier.fillMaxWidth(), Arrangement.spacedBy(gap, Alignment.End)) {
                FamiliarButton(stringResource(R.string.composer_cancel), onDismiss)
                FamiliarButton(
                    label = stringResource(R.string.composer_save),
                    onClick = {
                        onSave(text)
                        onDismiss()
                    },
                    weight = ButtonWeight.Primary,
                    enabled = !gone && refusal == null && text.isNotEmpty(),
                )
            }
        }
        LaunchedEffect(Unit) { focus.requestFocus() }
    }
}
